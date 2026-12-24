package com.cysarnujon.chat.control

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.Rect
import android.media.AudioManager
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.view.Display
import android.view.KeyEvent
import android.view.accessibility.AccessibilityNodeInfo
import org.json.JSONArray
import com.cysarnujon.chat.voice.CallModes
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.Normalizer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Motor do controle do celular por voz (v2.5).
 *
 * A IA da chamada pede ações (ferramentas na chamada ao vivo do
 * Gemini; ações estruturadas na chamada comum) e este objeto executa
 * de verdade pelo serviço de acessibilidade, devolvendo o resultado
 * + um resumo compacto do que está na tela depois da ação, para a IA
 * decidir o próximo passo em laço.
 *
 * Segurança prática (sem travar o uso normal):
 * - o comando curto "para!"/"cancela isso" interrompe na hora
 *   ([stop]); "para mim/para o YouTube" é preposição, não parada
 *   (v2.9 — era a causa do "entendido, parei" sem executar nada);
 * - limite de passos por tarefa, com retorno para a IA avisar;
 * - senha/código nunca são digitados (campo de senha é recusado);
 * - ação sensível (pagar, comprar, apagar, enviar mensagem/e-mail,
 *   transferir...) só executa depois de confirmação explícita do
 *   usuário observada pelo aplicativo ([noteUserSpeech]), não basta
 *   a IA dizer que ele confirmou;
 * - item não encontrado: devolve o que viu na tela, sem tocar
 *   aleatório.
 */
object PhoneControl {

    /** Limite de ações por tarefa antes de parar e avisar. */
    private const val MAX_STEPS = 30

    /** Tempo sem ação para considerar uma tarefa nova (zera o limite). */
    private const val NEW_TASK_GAP_MS = 60_000L

    private val steps = AtomicInteger(0)
    private val stopped = AtomicBoolean(false)
    @Volatile private var lastActionAt = 0L

    /** Ação sensível aguardando o "sim" do usuário. */
    @Volatile private var pendingSensitiveKey: String? = null

    /** Quando a pendência sensível nasceu (v2.9: ela expira). */
    @Volatile private var pendingSensitiveAt = 0L

    /** Uma ação está executando agora mesmo (v2.9). */
    private val executing = AtomicBoolean(false)

    /**
     * Navegação dentro do próprio Chat (v2.9): a tela registra aqui
     * como abrir barra lateral, Configurações, Comandos, trocar
     * modelo/agente etc. Devolve a descrição do que fez.
     */
    @Volatile
    var onAppNavigation: ((String) -> String)? = null

    /** O aplicativo ouviu o usuário confirmar depois do pedido. */
    private val userConfirmed = AtomicBoolean(false)

    /** Indicador visível: (controlando, última ação) para a tela da chamada. */
    @Volatile
    var onStateChange: ((Boolean, String) -> Unit)? = null

    @Volatile
    var controlling: Boolean = false
        private set

    /**
     * Texto novo lido na autorrolagem (v2.7): a tela da chamada
     * injeta na sessão ao vivo ou lê em voz alta na comum.
     */
    @Volatile
    var onAutoScrollText: ((String) -> Unit)? = null

    /** Captura de tela salva (v2.7): caminho do PNG p/ a conversa. */
    @Volatile
    var onScreenshot: ((String) -> Unit)? = null

    /** Ideia anotada falando (v2.8): texto p/ aparecer na conversa. */
    @Volatile
    var onIdea: ((String) -> Unit)? = null

    // Autorrolagem lenta (v2.7): roda em segundo plano enquanto a
    // chamada continua; "para"/"espere"/toque do usuário pausa.
    @Volatile private var autoScrollThread: Thread? = null
    @Volatile private var autoScrollPaused = false
    @Volatile private var autoScrollSpeed = "lenta"
    @Volatile private var autoScrollReading = false
    @Volatile private var autoScrollUp = false
    @Volatile private var autoScrollUntil: String? = null
    @Volatile private var lastGestureAt = 0L
    private val autoScrollSeen = HashSet<String>()

    val autoScrolling: Boolean get() = autoScrollThread?.isAlive == true

    // Registro do que ela não conseguiu fazer (v3.0): último pedido
    // dele e falhas da tarefa atual. Falha intermediária que depois
    // dá certo não entra na lista; o que sobra no fim da tarefa
    // (finishTask) é registrado em Configurações → "Não consegui".
    @Volatile private var lastRequest: String = ""
    @Volatile private var appContext: Context? = null
    private val pendingFailures =
        java.util.Collections.synchronizedList(mutableListOf<String>())

    /** Guarda o pedido atual dele (para o registro de falhas). */
    fun noteRequest(spoken: String) {
        val clean = spoken.trim()
        if (clean.isNotBlank() && !isStopCommand(clean) &&
            !isWaitCommand(clean)
        ) {
            lastRequest = clean
        }
    }

    fun lastRequestText(): String = lastRequest

    private fun setControlling(active: Boolean, action: String) {
        controlling = active
        try {
            onStateChange?.invoke(active, action)
        } catch (_: Exception) {
        }
    }

    /** Começo de uma chamada: zera contadores e confirmações. */
    fun resetForCall() {
        pendingFailures.clear()
        lastRequest = ""
        stopAutoScroll()
        steps.set(0)
        stopped.set(false)
        pendingSensitiveKey = null
        pendingSensitiveAt = 0L
        userConfirmed.set(false)
        lastActionAt = 0L
        setControlling(false, "")
    }

    /** Usuário disse para parar: nenhuma ação nova executa. */
    fun stop() {
        // Parada pedida por ele não é falha: não registra.
        pendingFailures.clear()
        stopAutoScroll()
        stopped.set(true)
        pendingSensitiveKey = null
        pendingSensitiveAt = 0L
        userConfirmed.set(false)
        setControlling(false, "")
    }

    private fun normalize(text: String): String =
        Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")

    /** Texto limpo p/ detectar comando: sem acento nem pontuação. */
    private fun cleanWords(spoken: String): String =
        normalize(spoken)
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    /**
     * Comando de parar DE VERDADE (v2.9): só o imperativo curto —
     * "para", "para aí", "pare", "cancela isso". O "para" de
     * "abre o YouTube para mim", "salva para assistir mais tarde"
     * ou "volta para a tela inicial" é preposição e NUNCA para
     * nada; "cancela o alarme das sete" é um pedido, não parada.
     */
    fun isStopCommand(spoken: String): Boolean {
        val text = cleanWords(spoken)
        return Regex(
            "^(para|pare|parar|cancela|cancelar|chega|desiste)" +
                "( ai| agora| isso| tudo| de controlar| o controle|" +
                " por favor)?$"
        ).containsMatchIn(text) ||
            Regex("^para de (falar|controlar|mexer)( ai| agora)?$")
                .containsMatchIn(text) ||
            Regex("^nao faz( isso)?$").containsMatchIn(text) ||
            text == "para para"
    }

    /**
     * "espere" só é comando quando é curto e sozinho (v2.9):
     * "aguarda o vídeo carregar e pula o anúncio" e "quanto tempo
     * de espera tem aí?" são pedidos/conversa, não espera.
     */
    fun isWaitCommand(spoken: String): Boolean {
        val text = cleanWords(spoken)
        return Regex(
            "^(espere|espera|perai|pera ai|aguarda|aguardar)" +
                "( ai| um pouco| por favor)?$"
        ).containsMatchIn(text)
    }

    /**
     * Confirmação curta de verdade (v2.9): "sim", "pode",
     * "confirmo", "pode mandar". Pedido novo comprido não vira
     * "sim" de ação sensível pendente.
     */
    fun isShortConfirm(spoken: String): Boolean {
        val text = cleanWords(spoken)
        if (Regex("\\bnao\\b").containsMatchIn(text)) return false
        return Regex(
            "^(sim|pode|confirmo|confirmado|isso|manda|envia|abre|" +
                "pode sim|sim pode|pode mandar|pode enviar|" +
                "pode abrir|pode fazer|pode apagar|pode comprar|" +
                "pode pagar)( por favor)?$"
        ).containsMatchIn(text) ||
            // "pode mandar para ele": confirmação com destino.
            (Regex("^(sim|pode|confirmo|confirmado)\\b")
                .containsMatchIn(text) &&
                text.split(" ").size <= 5 &&
                !isControlRequest(spoken))
    }

    /** "não" curto, para recusar pendência sem engolir pedido novo. */
    fun isShortRefusal(spoken: String): Boolean {
        val text = cleanWords(spoken)
        return Regex(
            "^(nao|cancela|deixa|esquece|melhor nao|nao pode|" +
                "nao manda|nao envia)( por favor| isso)?$"
        ).containsMatchIn(text)
    }

    /** Pausa a autorrolagem sem encerrar o controle (v2.7). */
    fun pauseAutoScroll() {
        if (autoScrolling) {
            autoScrollPaused = true
            setControlling(true, "Autorrolagem pausada")
        }
    }

    /**
     * Toque do usuário fora da bolinha (v2.7): pausa a autorrolagem.
     * Toques logo depois de um gesto nosso são ignorados (o gesto
     * injetado também aparece como toque fora da bolinha).
     */
    fun noteOutsideTouch() {
        if (autoScrolling && !autoScrollPaused &&
            System.currentTimeMillis() - lastGestureAt > 1500
        ) {
            pauseAutoScroll()
        }
    }

    /** Libera a trava de parada (ex.: "continuar" saiu do modo). */
    fun clearStopped() {
        stopped.set(false)
    }

    /** Pendência sensível vencida não arma armadilha (v2.9). */
    private fun expirePendingSensitive() {
        if (pendingSensitiveKey != null &&
            System.currentTimeMillis() - pendingSensitiveAt > 120_000L
        ) {
            pendingSensitiveKey = null
            pendingSensitiveAt = 0L
            userConfirmed.set(false)
        }
    }

    /**
     * Fala do usuário observada pelo aplicativo. Ordem (v2.9):
     * 1) confirmação curta de pendência sensível (antes da parada,
     *    para "pode mandar para ele" não virar parada);
     * 2) parada só com comando curto E ação em andamento,
     *    autorrolagem ou tarefa recente;
     * 3) qualquer fala nova que não é parada libera a trava —
     *    pedido novo sempre executa, mesmo com "para mim" dentro.
     * Devolve true se foi um pedido de parar.
     */
    fun noteUserSpeech(spoken: String): Boolean {
        noteRequest(spoken)
        expirePendingSensitive()
        if (pendingSensitiveKey != null && isShortConfirm(spoken)) {
            userConfirmed.set(true)
            return false
        }
        if (isWaitCommand(spoken)) {
            pauseAutoScroll()
        }
        val taskRecent = steps.get() > 0 &&
            System.currentTimeMillis() - lastActionAt < 20_000L
        if (isStopCommand(spoken) &&
            (executing.get() || autoScrolling || taskRecent ||
                pendingSensitiveKey != null)
        ) {
            stop()
            return true
        }
        if (stopped.get() && !isStopCommand(spoken)) {
            // Comando atual vence anterior: a trava era da tarefa
            // anterior; o pedido de agora executa.
            stopped.set(false)
        }
        return false
    }

    /** A fala parece um pedido de controlar o celular? */
    fun isControlRequest(spoken: String): Boolean {
        val text = normalize(spoken)
        if (Regex("^(como|qual|quais|onde|quando|por ?que|o que)\\b")
                .containsMatchIn(text.trim())
        ) return false
        return Regex(
            "\\b(abre|abrir|toca|tocar|clica|clicar|aperta|apertar|rola|rolar|" +
                "desliza|deslizar|escreve|escrever|digita|digitar|volta|voltar|" +
                "controla|controlar|mexe|mexer|entra|entrar|fecha|fechar)\\b" +
                ".*\\b(celular|tela|aplicativo|app|botao|whatsapp|youtube|" +
                "instagram|configuracoes|galeria|camera|navegador|chrome|" +
                "mensagem|inicio|notificacoes|gaveta)\\b|" +
                "\\b(abre|abrir|mostra|mostrar) (a |o )?" +
                "(gaveta|menu de aplicativos|todos os aplicativos)\\b|" +
                "\\b(abre|abrir|entra|entrar) (o|a|no|na) \\w+|" +
                "\\btoca (no|na|em) \\w+|\\bclica (no|na|em) \\w+|" +
                "\\b(volta|vai) (para|pra) (o inicio|a tela inicial)\\b|" +
                // Navegação completa, autorrolagem e atalhos (v2.7).
                "\\b(autorrolagem|rola devagar|rolagem lenta|modo leitura|" +
                "so rola|rola sem ler|rolagem sem ler|rola pra baixo|" +
                "rola para baixo|rola pra cima|rola para cima|" +
                "mais devagar|mais rapido|volta ao topo|vai ate o fim|" +
                "configuracoes rapidas|troca de aplicativo|fecha o aplicativo|" +
                "fecha os aplicativos|limpa as notificacoes|captura de tela|" +
                "tira uma captura|bloqueia a tela|apaga a tela|da zoom|" +
                "arrasta|seleciona tudo|copia o texto|cola o texto)\\b|" +
                "\\b(cria|coloca|marca) (um )?(alarme|lembrete)\\b|" +
                "\\b(anota|cria uma anotacao|abre a camera|tira uma foto|" +
                "abre a galeria|mostra a foto|abre o mapa|como chego|" +
                "liga o wifi|desliga o wifi|desativa o wifi|" +
                "liga o bluetooth|desativa o bluetooth|" +
                "desliga o bluetooth|modo aviao|aumenta o brilho|" +
                "diminui o brilho|traduz a tela|traduz o que esta na tela|" +
                "compara o preco|manda mensagem|manda uma mensagem)\\b|" +
                "\\brola ate (aparecer|achar)\\b|" +
                // v2.8: notificações, YouTube, ideias, lembrete.
                "\\b(le|ler|mostra) (as )?notificacoes\\b|" +
                "\\b(responde|dispensa) (a )?notificacao\\b|" +
                "\\b(assistir mais tarde|salva (o|esse|este) video|" +
                "pausa o video|continua o video|volta dez segundos|" +
                "avanca dez segundos|proximo video|tela cheia|" +
                "resume o video|resumir o video|fila de videos)\\b|" +
                "\\b(anota (uma )?ideia|guarda (essa|esta) ideia)\\b|" +
                "\\b(me lembra|lembrete)\\b.*\\b(as|daqui)\\b|" +
                // v2.9: controlar o proprio aplicativo Chat.
                "\\b(barra lateral|nova conversa|configuracoes|" +
                "comandos|comandos ativos|nao consegui|provedores|" +
                "personalizacao|cerebro|avisos|" +
                "atualizacao|prompts prontos|busca no historico|" +
                "uso de hoje|backup|seguranca|projetos futuros|" +
                "controlar o celular|volta para a conversa|" +
                "volta para a chamada|encerra a chamada|" +
                "desliga a chamada|busca na internet|" +
                "modo temporario)\\b|" +
                "\\b(troca|muda) (o |a )?(modelo|agente|provedor)\\b"
        ).containsMatchIn(text)
    }

    // ---- Declarações das ferramentas (Live API do Gemini) ----

    private fun tool(
        name: String,
        description: String,
        properties: JSONObject,
        required: List<String> = emptyList()
    ): JSONObject = JSONObject()
        .put("name", name)
        .put("description", description)
        .put(
            "parameters",
            JSONObject()
                .put("type", "OBJECT")
                .put("properties", properties)
                .put("required", JSONArray(required))
        )

    private fun strProp(description: String): JSONObject =
        JSONObject().put("type", "STRING").put("description", description)

    private fun numProp(description: String): JSONObject =
        JSONObject().put("type", "NUMBER").put("description", description)

    private fun boolProp(description: String): JSONObject =
        JSONObject().put("type", "BOOLEAN").put("description", description)

    /**
     * Ferramentas declaradas no setup da chamada ao vivo. Nomes e
     * descrições em português, do jeito que o usuário fala.
     */
    fun toolDeclarations(context: Context? = null): JSONArray {
        val all = toolDeclarationsAll()
        if (context == null) return all
        // Chavinhas (v3.0): ferramenta desligada nem é oferecida
        // ao modelo na chamada ao vivo.
        val filtered = JSONArray()
        for (i in 0 until all.length()) {
            val decl = all.optJSONObject(i) ?: continue
            if (CommandToggles.toolAllowed(
                    context, decl.optString("name")
                )
            ) {
                filtered.put(decl)
            }
        }
        return filtered
    }

    private fun toolDeclarationsAll(): JSONArray {
        val confirmed = boolProp(
            "true somente depois que o usuário confirmar falando, " +
                "quando a ação for sensível (pagar, comprar, apagar, enviar)"
        )
        return JSONArray()
            .put(
                tool(
                    "ver_tela",
                    "Lê o que está na tela do celular agora (aplicativo, " +
                        "textos e botões visíveis). Use antes de tocar e " +
                        "quando não souber o que está na tela.",
                    JSONObject()
                )
            )
            .put(
                tool(
                    "abrir_aplicativo",
                    "Abre um aplicativo do celular pelo nome, por exemplo " +
                        "WhatsApp, YouTube, Galeria, Configurações.",
                    JSONObject().put("nome", strProp("Nome do aplicativo")),
                    listOf("nome")
                )
            )
            .put(
                tool(
                    "abrir_gaveta",
                    "Abre a gaveta de aplicativos (todos os aplicativos) " +
                        "da tela inicial. Use SÓ quando o usuário pedir " +
                        "a gaveta/menu de aplicativos; para abrir um " +
                        "aplicativo pelo nome, prefira abrir_aplicativo " +
                        "direto, sem passar pela gaveta.",
                    JSONObject()
                )
            )
            .put(
                tool(
                    "tocar",
                    "Toca num botão ou item da tela pelo texto ou pela " +
                        "descrição dele, do jeito que aparece em ver_tela. " +
                        "Sem texto, pode tocar nas coordenadas x/y da tela.",
                    JSONObject()
                        .put("texto", strProp("Texto ou descrição do item"))
                        .put("x", numProp("Coordenada x (só sem texto)"))
                        .put("y", numProp("Coordenada y (só sem texto)"))
                        .put("confirmado", confirmed)
                )
            )
            .put(
                tool(
                    "tocar_longo",
                    "Toca e segura num item da tela pelo texto ou descrição.",
                    JSONObject()
                        .put("texto", strProp("Texto ou descrição do item"))
                        .put("confirmado", confirmed),
                    listOf("texto")
                )
            )
            .put(
                tool(
                    "deslizar",
                    "Rola a tela: baixo = dedo sobe e o conteúdo desce; " +
                        "cima = dedo desce. Para a gaveta de " +
                        "aplicativos use abrir_gaveta, não deslizar.",
                    JSONObject()
                        .put(
                            "direcao",
                            strProp("cima, baixo, esquerda ou direita")
                        )
                        .put(
                            "distancia",
                            strProp("pequena, normal ou grande")
                        ),
                    listOf("direcao")
                )
            )
            .put(
                tool(
                    "escrever",
                    "Escreve um texto no campo focado ou no campo de " +
                        "texto da tela. Nunca use para senha ou código. " +
                        "Só marque enviar depois da confirmação do usuário.",
                    JSONObject()
                        .put("texto", strProp("Texto para escrever"))
                        .put(
                            "campo",
                            strProp(
                                "Nome/dica do campo (formulário campo " +
                                    "a campo); vazio usa o campo focado"
                            )
                        )
                        .put(
                            "substituir",
                            boolProp("true apaga o que já está no campo")
                        )
                        .put(
                            "enviar",
                            boolProp("true toca em enviar depois de escrever")
                        )
                        .put("confirmado", confirmed),
                    listOf("texto")
                )
            )
            .put(
                tool(
                    "acao_global",
                    "Ação do sistema: voltar, inicio, recentes, " +
                        "notificacoes ou configuracoes_rapidas.",
                    JSONObject().put(
                        "acao",
                        strProp(
                            "voltar, inicio, recentes, notificacoes " +
                                "ou configuracoes_rapidas"
                        )
                    ),
                    listOf("acao")
                )
            )
            .put(
                tool(
                    "esperar",
                    "Espera alguns segundos (aplicativo abrindo, página " +
                        "carregando) e devolve a tela depois da espera.",
                    JSONObject().put(
                        "segundos",
                        numProp("Segundos para esperar, de 1 a 5")
                    ),
                    listOf("segundos")
                )
            )
            .put(
                tool(
                    "autorrolagem",
                    "Rolagem automática LENTA e contínua, devagarzinho " +
                        "(feed do YouTube, artigo, página). Rola SEM " +
                        "ler por padrão: ler=false (ou omitir) só " +
                        "rola a tela, sem ler em voz alta e sem modo " +
                        "leitura — nunca diga que precisa estar " +
                        "lendo para rolar. ler=true SÓ quando ele " +
                        "pedir para ler junto (modo leitura). " +
                        "acao: iniciar, pausar, continuar, parar, " +
                        "mais_devagar ou mais_rapido. velocidade: " +
                        "bem_lenta, lenta ou media. direcao: baixo " +
                        "(padrão) ou cima. ate_texto para quando " +
                        "esse texto aparecer. Roda em segundo plano; " +
                        "o usuário pode falar enquanto rola e mandar " +
                        "parar/espere.",
                    JSONObject()
                        .put("acao", strProp("iniciar, pausar, continuar, parar, mais_devagar ou mais_rapido"))
                        .put("velocidade", strProp("bem_lenta, lenta ou media"))
                        .put("ler", boolProp("true SÓ se ele pedir leitura junto; sem ler é o padrão"))
                        .put("direcao", strProp("baixo (padrão) ou cima"))
                        .put("ate_texto", strProp("Parar quando este texto aparecer")),
                    listOf("acao")
                )
            )
            .put(
                tool(
                    "rolar_ate_texto",
                    "Rola a tela para baixo até aparecer o texto " +
                        "pedido, parando quando achar ou no fim da página.",
                    JSONObject().put("texto", strProp("Texto procurado")),
                    listOf("texto")
                )
            )
            .put(
                tool(
                    "topo_fim",
                    "Volta ao topo ou vai até o fim da página/lista.",
                    JSONObject().put("destino", strProp("topo ou fim")),
                    listOf("destino")
                )
            )
            .put(
                tool(
                    "arrastar",
                    "Arrasta um item de um ponto a outro: pelo texto " +
                        "do item até o texto de destino, ou por " +
                        "coordenadas x1/y1 até x2/y2.",
                    JSONObject()
                        .put("texto", strProp("Texto do item de origem"))
                        .put("texto_destino", strProp("Texto do destino"))
                        .put("x1", numProp("x de origem"))
                        .put("y1", numProp("y de origem"))
                        .put("x2", numProp("x de destino"))
                        .put("y2", numProp("y de destino"))
                        .put("confirmado", confirmed)
                )
            )
            .put(
                tool(
                    "pinca",
                    "Pinça com dois dedos para zoom: aproximar = " +
                        "dedos se afastam e a tela dá zoom (amplia); " +
                        "afastar = dedos se juntam e diminui o zoom.",
                    JSONObject()
                        .put("modo", strProp("aproximar ou afastar"))
                        .put("x", numProp("x do centro (opcional)"))
                        .put("y", numProp("y do centro (opcional)")),
                    listOf("modo")
                )
            )
            .put(
                tool(
                    "texto_campo",
                    "No campo de texto focado: apagar, selecionar_tudo, " +
                        "copiar, colar ou cortar.",
                    JSONObject().put(
                        "acao",
                        strProp("apagar, selecionar_tudo, copiar, colar ou cortar")
                    ),
                    listOf("acao")
                )
            )
            .put(
                tool(
                    "trocar_aplicativo",
                    "Volta para o aplicativo anterior (recentes).",
                    JSONObject()
                )
            )
            .put(
                tool(
                    "fechar_aplicativo",
                    "Fecha um aplicativo pelos recentes (nome vazio = " +
                        "o da frente). Só depois da confirmação do usuário.",
                    JSONObject()
                        .put("nome", strProp("Nome do aplicativo"))
                        .put("confirmado", confirmed)
                )
            )
            .put(
                tool(
                    "limpar_notificacoes",
                    "Abre as notificações e limpa todas. Só depois da " +
                        "confirmação do usuário.",
                    JSONObject().put("confirmado", confirmed)
                )
            )
            .put(
                tool(
                    "captura_tela",
                    "Tira uma captura da tela e mostra na conversa do Chat.",
                    JSONObject()
                )
            )
            .put(
                tool(
                    "bloquear_tela",
                    "Bloqueia/apaga a tela do celular.",
                    JSONObject()
                )
            )
            .put(
                tool(
                    "abrir_link",
                    "Abre um endereço/link no aplicativo certo. Para " +
                        "voltar depois, use acao_global voltar.",
                    JSONObject().put("url", strProp("Endereço completo")),
                    listOf("url")
                )
            )
            .put(
                tool(
                    "voltar_chamada",
                    "Volta para a tela da chamada no aplicativo Chat.",
                    JSONObject()
                )
            )
            .put(
                tool(
                    "controlar_midia",
                    "Pausa ou continua o vídeo/música que está " +
                        "tocando (YouTube e outros), pelo comando " +
                        "de mídia do Android — NUNCA procure um " +
                        "botão escrito \"Pausar vídeo\" na tela " +
                        "para isso. acao: pausar, continuar ou " +
                        "alternar. Use para \"pausa\", \"pausa o " +
                        "vídeo\", \"continua o vídeo\" e \"play\".",
                    JSONObject().put(
                        "acao",
                        strProp("pausar, continuar ou alternar")
                    ),
                    listOf("acao")
                )
            )
            .put(
                tool(
                    "atalho",
                    "Atalho pronto: alarme (hora/minuto/texto), " +
                        "lembrete, anotacao (texto), camera, galeria, " +
                        "mapa (texto = endereço), wifi, bluetooth, " +
                        "modo_aviao, brilho, configuracoes. Para " +
                        "WhatsApp, vídeo/música/notícia, preço e " +
                        "traduzir a tela, use as outras ferramentas " +
                        "seguindo as instruções.",
                    JSONObject()
                        .put("nome", strProp("Nome do atalho"))
                        .put("texto", strProp("Texto/endereço do atalho"))
                        .put("hora", numProp("Hora do alarme (0-23)"))
                        .put("minuto", numProp("Minuto do alarme (0-59)"))
                        .put("confirmado", confirmed),
                    listOf("nome")
                )
            )
            .put(
                tool(
                    "ler_notificacoes",
                    "Lê as notificações atuais do celular em voz " +
                        "alta (número, aplicativo, título e texto). " +
                        "Precisa do acesso a notificações liberado " +
                        "em Configurações, Controlar o celular.",
                    JSONObject()
                )
            )
            .put(
                tool(
                    "responder_notificacao",
                    "Responde uma notificação pelo número da lista " +
                        "de ler_notificacoes. Só depois da " +
                        "confirmação falada do usuário.",
                    JSONObject()
                        .put("numero", numProp("Número da notificação"))
                        .put("texto", strProp("Texto da resposta"))
                        .put("confirmado", confirmed),
                    listOf("numero", "texto")
                )
            )
            .put(
                tool(
                    "dispensar_notificacao",
                    "Dispensa uma notificação pelo número, ou " +
                        "todas com numero 0 (confirmar antes se " +
                        "forem todas).",
                    JSONObject()
                        .put("numero", numProp("Número, ou 0 para todas"))
                        .put("confirmado", confirmed),
                    listOf("numero")
                )
            )
            .put(
                tool(
                    "criar_lembrete",
                    "Cria lembrete por hora: minutos (daqui a X " +
                        "minutos) ou hora/minuto do relógio. " +
                        "Lembrete por lugar depende de permissão " +
                        "de localização; sem ela, ofereça por hora.",
                    JSONObject()
                        .put("texto", strProp("Do que lembrar"))
                        .put("minutos", numProp("Daqui a quantos minutos"))
                        .put("hora", numProp("Hora (0-23)"))
                        .put("minuto", numProp("Minuto (0-59)")),
                    listOf("texto")
                )
            )
            .put(
                tool(
                    "anotar_ideia",
                    "Anota uma ideia falada, guardada nas notas " +
                        "dele e mostrada na conversa.",
                    JSONObject()
                        .put("texto", strProp("Texto da ideia")),
                    listOf("texto")
                )
            )
            .put(
                tool(
                    "mandar_email_trevor",
                    "Monta e-mail preenchido para o Trevor " +
                        "(trevor56@muse.ai) com o erro/contexto e " +
                        "abre no aplicativo de e-mail do usuário. " +
                        "Só depois da confirmação falada dele; " +
                        "nunca inclua chave de API nem senha. " +
                        "Enviar é o toque dele na tela do e-mail.",
                    JSONObject()
                        .put("assunto", strProp("Assunto do e-mail"))
                        .put("texto", strProp("Texto do e-mail"))
                        .put("confirmado", confirmed),
                    listOf("texto")
                )
            )
            .put(
                tool(
                    "navegar_app",
                    "Controla o próprio aplicativo Chat (não precisa " +
                        "da permissão de acessibilidade): abrir/fechar " +
                        "a barra lateral, nova conversa, Configurações " +
                        "e cada item dela (provedores, personalização, " +
                        "pasta, cérebro, voz, controle, comandos, " +
                        "comandos_ativos, nao_consegui, " +
                        "mandar_lista_trevor (abre o Não consegui " +
                        "e toca em Mandar pro Trevor, abrindo o " +
                        "e-mail preenchido para ele confirmar), " +
                        "copiar_lista_nao_consegui, " +
                        "prompts, respostas, busca, uso, backup, " +
                        "segurança, projetos, ideias, atualização, " +
                        "avisos), fontes/temas/letra/cor/papel/balão/" +
                        "avatares/espaçamento, trocar modelo/agente/" +
                        "provedor pelo nome (destino modelo:NOME, " +
                        "agente:NOME, provedor:NOME), ligar/desligar " +
                        "busca na internet e modo temporário, voltar " +
                        "para a conversa sem desligar a chamada, " +
                        "voltar para a chamada, encerrar a chamada " +
                        "(só se ele pedir) e voltar uma etapa dentro " +
                        "do aplicativo sem sair dele.",
                    JSONObject().put(
                        "destino",
                        strProp(
                            "conversa|barra_lateral|fechar_barra|" +
                                "nova_conversa|configuracoes|" +
                                "provedores|personalizacao|pasta|" +
                                "cerebro|voz|controle|comandos|" +
                                "comandos_ativos|nao_consegui|" +
                                "mandar_lista_trevor|" +
                                "copiar_lista_nao_consegui|" +
                                "prompts|respostas|busca|uso|backup|" +
                                "seguranca|projetos|ideias|" +
                                "atualizacao|avisos|fontes|temas|" +
                                "letra|cor|papel|balao|avatares|" +
                                "espacamento|modelo:NOME|" +
                                "agente:NOME|provedor:NOME|" +
                                "busca_internet_ligar|" +
                                "busca_internet_desligar|" +
                                "temporario_ligar|temporario_desligar|" +
                                "chamada|encerrar_chamada|voltar"
                        )
                    ),
                    listOf("destino")
                )
            )
            .put(
                tool(
                    "pedir_permissao",
                    "Abre a tela de acessibilidade do Android para o " +
                        "usuário ligar o controle do celular, quando ele " +
                        "ainda não estiver ligado.",
                    JSONObject()
                )
            )
    }

    /**
     * O que está desligado nas chavinhas (v3.0), para a instrução
     * das duas chamadas concordar com a aba Comandos ativos.
     */
    fun disabledInstruction(context: Context?): String {
        if (context == null) return ""
        val disabled = CommandToggles.disabledLabels(context)
        if (disabled.isEmpty()) return ""
        return " COMANDOS DESLIGADOS nas chavinhas dele " +
            "(Configurações → Comandos ativos): " +
            disabled.joinToString(", ") + ". Se ele pedir algo " +
            "desligado, diga curto que está desligado e que ele " +
            "liga em Configurações, em Comandos ativos; não " +
            "execute e não fique repetindo que parou."
    }

    /** Instrução para a IA da chamada usar o controle com segurança. */
    fun systemInstruction(context: Context? = null): String =
        "\nVocê PODE controlar o celular do usuário quando ele pedir " +
            "falando (abrir aplicativo, tocar em botão, rolar, escrever, " +
            "voltar/início), dentro de outros aplicativos também, usando " +
            "as ferramentas ver_tela, abrir_aplicativo, abrir_gaveta, " +
            "tocar, tocar_longo, deslizar, escrever, acao_global, " +
            "esperar, controlar_midia (pausar/continuar o vídeo " +
            "pelo comando de mídia, nunca procurando botão " +
            "\"Pausar vídeo\" na tela), navegar_app e " +
            "pedir_permissao. PRIORIDADE: o " +
            "pedido de ação que ele fala agora vence tudo e você " +
            "EXECUTA; o \"para\" de \"para mim/para o YouTube/" +
            "para assistir mais tarde\" é preposição, nunca é " +
            "comando de parar — parar é só o \"para!\" curto e " +
            "sozinho ou \"cancela isso\". Nunca responda " +
            "\"entendido, parei\" a um pedido de ação. Para " +
            "controlar o próprio Chat (barra lateral, " +
            "Configurações, Comandos, trocar modelo/agente/" +
            "provedor, nova conversa, voltar para a conversa sem " +
            "desligar, voltar para a chamada), use navegar_app. " +
            "Para abrir um aplicativo pelo " +
            "nome, use abrir_aplicativo direto, sem abrir a gaveta; " +
            "abrir_gaveta é só quando ele pedir a gaveta/menu de " +
            "aplicativos. Se cair na busca global do celular, volte " +
            "com acao_global voltar e corrija, sem ficar preso nela. " +
            "Antes de tocar, use ver_tela para saber o " +
            "que está na tela e toque pelo texto exato do item. Depois de " +
            "cada ação você recebe o resultado e a tela nova: continue " +
            "até concluir o pedido, falando de forma breve o que está " +
            "fazendo. Se o controle ainda não estiver ligado, explique " +
            "que ele precisa ligar em Configurações do aplicativo, em " +
            "\"Controlar o celular\", e ofereça abrir a tela com " +
            "pedir_permissao. NUNCA digite senha ou código. Antes de " +
            "pagar, comprar, apagar qualquer coisa ou enviar mensagem/" +
            "e-mail, PERGUNTE ao usuário e só execute depois que ele " +
            "confirmar falando (confirmado=true). Se ele disser o " +
            "comando curto \"para!\" ou \"cancela isso\", pare " +
            "na hora. Se não achar o item na tela, diga o " +
            "que você viu e peça orientação, sem tocar aleatório. Telas " +
            "protegidas (banco, senha) podem bloquear o controle: avise." +
            disabledInstruction(context)


    /** Comportamento na chamada (v2.7): direto, espera e atalhos. */
    fun callBehaviorInstruction(context: Context? = null): String =
        "\nComportamento nesta chamada: seja DIRETA e breve, sem " +
            "muitas explicações; só explique em detalhe se o usuário " +
            "pedir. ESPERE o usuário concluir o raciocínio: se ele " +
            "fizer uma pausa curta no meio da frase, não interrompa " +
            "nem responda antes de ele terminar. Se ele disser " +
            "\"espere\", \"espera\" ou \"peraí\", PARE de falar na " +
            "hora e aguarde quieta até ele continuar; não retome " +
            "sozinha. Navegação completa do Android: além de abrir " +
            "aplicativo/tocar/rolar/escrever, você tem autorrolagem " +
            "lenta e devagarzinha que rola SEM ler por padrão " +
            "(feed do YouTube, página): ler=false só rola; " +
            "ler=true só quando ele pedir leitura junto. NUNCA " +
            "diga que autorrolagem precisa estar lendo. " +
            "Velocidades bem_lenta/lenta/media, mais_devagar/" +
            "mais_rapido, pausar e continuar, rolar até um texto. " +
            "Também rolar_ate_texto, topo_fim, arrastar, pinca " +
            "(zoom), texto_campo (apagar/selecionar/copiar/colar), " +
            "trocar_aplicativo, fechar_aplicativo, " +
            "limpar_notificacoes, captura_tela, bloquear_tela, " +
            "abrir_link, voltar_chamada, controlar_midia (pausar/" +
            "continuar o vídeo pelo comando de mídia do " +
            "Android, sem procurar botão \"Pausar vídeo\") e " +
            "atalho. \"Modo leitura\" = " +
            "autorrolagem lenta com ler=true; \"autorrolagem pra " +
            "baixo\", \"rola devagar sem ler\" e \"só rola\" = " +
            "autorrolagem com ler=false, sem modo leitura. " +
            "Atalhos prontos que o " +
            "usuário pode pedir: mandar mensagem no WhatsApp " +
            "ditando (abra o WhatsApp, ache a conversa pelo nome, " +
            "escreva e CONFIRME antes de enviar); pesquisar e abrir " +
            "vídeo/música/notícia e deixar tocando; ler artigo com " +
            "autorrolagem lenta; mudar brilho/Wi-Fi/Bluetooth/modo " +
            "avião pelo atalho (confirme antes de desligar conexão " +
            "ou ligar modo avião); criar alarme/lembrete/anotação " +
            "pelo atalho; abrir câmera/tirar foto/galeria/mostrar " +
            "foto; pesquisar endereço e abrir no mapa com rota " +
            "pelo atalho mapa; comparar preço em aplicativo de " +
            "compra SEM finalizar compra; fechar aplicativos e " +
            "limpar notificações (confirmando antes); traduzir o " +
            "texto da tela (ver_tela) e ler a tradução em voz alta. " +
            "Formulário: preencha campo por campo com escrever " +
            "(argumento campo), confira os valores com o usuário e " +
            "só envie depois do sim dele. Se algo não for possível " +
            "numa tela, diga de forma breve e ofereça alternativa." +
            disabledInstruction(context) +
            CallModes.instruction()

    /** Instrução equivalente para a chamada comum (ações estruturadas). */
    fun commonCallInstruction(context: Context? = null): String =
        "O usuário pediu para você controlar o celular dele. Responda " +
            "SOMENTE com um JSON válido, sem texto fora dele, neste " +
            "formato: {\"falar\":\"frase curta para falar ao usuário\"," +
            "\"acao\":{\"nome\":\"ver_tela|abrir_aplicativo|" +
            "abrir_gaveta|tocar|tocar_longo|deslizar|escrever|" +
            "acao_global|esperar|autorrolagem|rolar_ate_texto|" +
            "topo_fim|arrastar|pinca|texto_campo|trocar_aplicativo|" +
            "fechar_aplicativo|limpar_notificacoes|captura_tela|" +
            "bloquear_tela|abrir_link|voltar_chamada|atalho|" +
            "controlar_midia|" +
            "ler_notificacoes|responder_notificacao|" +
            "dispensar_notificacao|criar_lembrete|anotar_ideia|" +
            "mandar_email_trevor|navegar_app|" +
            "pedir_permissao\",\"argumentos\":{...}}} ou \"acao\":null " +
            "quando a tarefa terminar ou precisar do usuário. Argumentos: " +
            "abrir_aplicativo {nome} (prefira abrir direto pelo " +
            "nome; abrir_gaveta {} só se ele pedir a gaveta/menu de " +
            "aplicativos; se cair na busca global, volte e corrija); " +
            "tocar/tocar_longo {texto, " +
            "confirmado}; deslizar {direcao: cima|baixo|esquerda|direita}; " +
            "escrever {texto, substituir, enviar, confirmado}; " +
            "acao_global {acao: voltar|inicio|recentes|notificacoes}; " +
            "esperar {segundos}; autorrolagem {acao: iniciar|" +
            "pausar|continuar|parar|mais_devagar|mais_rapido, " +
            "velocidade: bem_lenta|lenta|media, ler, direcao, " +
            "ate_texto} (rola devagar SEM ler por padrão, " +
            "ler=false, tipo feed do YouTube; ler=true SÓ se ele " +
            "pedir leitura junto; modo leitura = iniciar lenta " +
            "com ler=true; nunca diga que precisa estar lendo " +
            "para rolar); rolar_ate_texto {texto}; " +
            "topo_fim {destino: topo|fim}; arrastar {texto, " +
            "texto_destino} ou {x1,y1,x2,y2}; pinca {modo: " +
            "aproximar|afastar}; texto_campo {acao: apagar|" +
            "selecionar_tudo|copiar|colar|cortar}; " +
            "trocar_aplicativo {}; fechar_aplicativo {nome, " +
            "confirmado}; limpar_notificacoes {confirmado}; " +
            "captura_tela {}; bloquear_tela {}; abrir_link {url}; " +
            "voltar_chamada {}; controlar_midia {acao: pausar|" +
            "continuar|alternar} pausa/continua o vídeo pelo " +
            "comando de mídia, nunca procurando botão " +
            "\"Pausar vídeo\"; atalho {nome: alarme|lembrete|" +
            "anotacao|camera|galeria|mapa|wifi|bluetooth|" +
            "modo_aviao|brilho|configuracoes, texto, hora, minuto, " +
            "confirmado}. Atalhos: WhatsApp ditando (confirmar " +
            "antes de enviar), vídeo/música/notícia tocando, ler " +
            "artigo com autorrolagem, brilho/Wi-Fi/Bluetooth/modo " +
            "avião (confirmar desligar conexão), alarme/lembrete/" +
            "anotação, câmera/foto/galeria, mapa com rota, comparar " +
            "preço sem comprar, fechar aplicativos/limpar " +
            "notificações (confirmar), traduzir a tela lendo em voz " +
            "alta. Formulário campo a campo com escrever {campo}, " +
            "conferindo antes de enviar. ler_notificacoes {}; " +
            "responder_notificacao {numero, texto, confirmado}; " +
            "dispensar_notificacao {numero, confirmado}; " +
            "criar_lembrete {texto, minutos} ou {texto, hora, " +
            "minuto}; anotar_ideia {texto}; mandar_email_trevor " +
            "{assunto, texto, confirmado} (só após o sim dele); " +
            "navegar_app {destino} controla o próprio Chat: " +
            "conversa, barra_lateral, fechar_barra, " +
            "nova_conversa, configuracoes, provedores, " +
            "personalizacao, pasta, cerebro, voz, controle, " +
            "comandos, comandos_ativos, nao_consegui, " +
            "mandar_lista_trevor (abre o Não consegui e o " +
            "e-mail preenchido com a lista para ele confirmar " +
            "o envio), copiar_lista_nao_consegui, " +
            "prompts, respostas, busca, uso, backup, " +
            "seguranca, projetos, ideias, atualizacao, avisos, " +
            "fontes, temas, letra, cor, papel, balao, avatares, " +
            "espacamento, modelo:NOME, agente:NOME, " +
            "provedor:NOME, busca_internet_ligar/desligar, " +
            "temporario_ligar/desligar, chamada, " +
            "encerrar_chamada (só se ele pedir), voltar (uma " +
            "etapa dentro do app, sem sair dele). PRIORIDADE: " +
            "pedido de ação atual vence tudo e é executado; " +
            "\"para mim\" é preposição, nunca parada; parar é " +
            "só \"para!\" curto. Nunca responda \"entendido, " +
            "parei\" a um pedido. Não pergunte confirmação só " +
            "em \"falar\": chame a ação e o aplicativo pede a " +
            "confirmação se for sensível. " +
            "Seja direto e breve, sem " +
            "muitas explicações, salvo ele pedir. Primeiro use ver_tela. Nunca digite " +
            "senha/código. Antes de pagar, comprar, apagar ou enviar " +
            "mensagem/e-mail, responda com acao null perguntando a " +
            "confirmação em \"falar\" e só execute depois do sim dele, " +
            "com confirmado=true." + disabledInstruction(context) +
            CallModes.instruction()

    // ---- Execução ----

    private fun result(
        ok: Boolean,
        message: String,
        screen: String? = null,
        extra: JSONObject = JSONObject()
    ): JSONObject = extra
        .put("ok", ok)
        .put("mensagem", message)
        .apply { if (screen != null) put("tela", screen) }

    private fun service(): PhoneControlService? = PhoneControlService.instance

    private fun notEnabledResult(): JSONObject = result(
        false,
        "O controle do celular ainda não está ligado. Explique ao " +
            "usuário que ele precisa ligar em Configurações do " +
            "aplicativo, em \"Controlar o celular\", seguindo o passo a " +
            "passo, e ofereça abrir a tela de acessibilidade com a " +
            "ferramenta pedir_permissao.",
        extra = JSONObject().put("precisa_permissao", true)
    )

    /**
     * Executa uma ação pedida pela IA. Bloqueante (gestos/esperas):
     * chamar fora da thread principal e fora da thread do WebSocket.
     */
    fun execute(context: Context, name: String, args: JSONObject): JSONObject {
        appContext = context.applicationContext
        // Chavinha desligada (v3.0): não executa, diz curto como
        // ligar e registra em "Não consegui" no fim da tarefa.
        val blocking = CommandToggles.blockingToggle(context, name)
        if (blocking != null) {
            val msg = CommandToggles.disabledSpeech(blocking)
            pendingFailures.add(msg)
            return result(
                false,
                msg + " Diga isso de forma breve e não tente " +
                    "outro caminho para fazer a mesma coisa.",
                extra = JSONObject().put("comando_desligado", true)
            )
        }
        val outcome = executeInner(context, name, args)
        // Registro de falhas (v3.0): sucesso de ação limpa as
        // falhas intermediárias; falha de verdade fica pendente
        // até o fim da tarefa. Confirmação pendente não é falha.
        if (outcome.optBoolean("ok", false)) {
            if (name != "ver_tela" && name != "esperar") {
                pendingFailures.clear()
            }
        } else if (!outcome.optBoolean("precisa_confirmacao", false)) {
            val msg = outcome.optString("mensagem").trim()
            if (msg.isNotBlank() && msg !in pendingFailures) {
                pendingFailures.add(msg)
            }
        }
        return outcome
    }

    private fun executeInner(
        context: Context, name: String, args: JSONObject
    ): JSONObject {
        if (stopped.get()) {
            return result(
                false,
                "O usuário mandou parar ESTA tarefa com o comando " +
                    "curto de parar. Não execute mais nada nesta " +
                    "tarefa e aguarde o próximo pedido dele; não " +
                    "fique repetindo que parou."
            )
        }
        val now = System.currentTimeMillis()
        if (now - lastActionAt > NEW_TASK_GAP_MS) steps.set(0)
        lastActionAt = now
        if (name != "ver_tela" && steps.incrementAndGet() > MAX_STEPS) {
            setControlling(false, "")
            return result(
                false,
                "Limite de $MAX_STEPS passos desta tarefa atingido. " +
                    "Pare, conte falando o que já fez e pergunte se ele " +
                    "quer que continue.",
                screenSummary()
            )
        }
        setControlling(true, describeAction(name, args))
        executing.set(true)
        try {
            return when (name) {
                "ver_tela" -> {
                    if (service() == null) notEnabledResult()
                    else result(true, "Tela lida.", screenSummary())
                }
                "pedir_permissao" -> {
                    val opened = PhoneControlService.openSettings(context)
                    result(
                        opened,
                        if (opened) {
                            "Abri a tela de acessibilidade do Android. " +
                                "Explique falando: procurar \"Chat\" (ou " +
                                "\"Controlar o celular\") na lista, tocar " +
                                "nele e ligar a chave, confirmando se o " +
                                "Android perguntar. Depois ele volta para " +
                                "a chamada e pede de novo."
                        } else {
                            "Não consegui abrir a tela de acessibilidade. " +
                                "Explique o caminho: Configurações do " +
                                "aplicativo, \"Controlar o celular\"."
                        }
                    )
                }
                "abrir_aplicativo" -> openApp(context, args.optString("nome"))
                "abrir_gaveta" -> openAppDrawer()
                "tocar" -> tap(args, longPress = false)
                "tocar_longo" -> tap(args, longPress = true)
                "deslizar" -> swipe(
                    args.optString("direcao"),
                    args.optString("distancia")
                )
                "autorrolagem" -> autoScrollCommand(args)
                "rolar_ate_texto" -> scrollUntilText(args.optString("texto"))
                "topo_fim" -> scrollToEdge(args.optString("destino"))
                "arrastar" -> drag(args)
                "pinca" -> pinch(args)
                "texto_campo" -> fieldTextAction(args.optString("acao"))
                "trocar_aplicativo" -> switchApp()
                "fechar_aplicativo" -> closeApp(args)
                "limpar_notificacoes" -> clearNotifications(args)
                "captura_tela" -> takeScreenshot(context)
                "bloquear_tela" -> lockScreen()
                "abrir_link" -> openLink(context, args.optString("url"))
                "voltar_chamada" -> backToCall(context)
                "navegar_app" -> navigateApp(
                    context, args.optString("destino")
                )
                "controlar_midia" -> mediaControl(
                    context, args.optString("acao")
                )
                "atalho" -> shortcut(context, args)
                "ler_notificacoes" -> result(
                    ChatNotificationListener.instance != null,
                    ChatNotificationListener.summary(context)
                )
                "responder_notificacao" -> {
                    sensitiveGate(
                        key = "responder notificacao",
                        description = "responder notificacao",
                        confirmedArg = args.optBoolean(
                            "confirmado", false
                        )
                    )?.let { return it }
                    result(
                        true,
                        ChatNotificationListener.reply(
                            context,
                            args.optInt("numero", 0),
                            args.optString("texto")
                        ),
                        screenSummary()
                    )
                }
                "dispensar_notificacao" -> {
                    val numero = args.optInt("numero", 0)
                    if (numero <= 0) {
                        sensitiveGate(
                            key = "dispensar todas",
                            description = "dispensar todas as notificacoes",
                            confirmedArg = args.optBoolean(
                                "confirmado", false
                            )
                        )?.let { return it }
                    }
                    result(
                        true,
                        ChatNotificationListener.dismiss(numero),
                        screenSummary()
                    )
                }
                "criar_lembrete" -> result(
                    true,
                    ReminderReceiver.schedule(
                        context,
                        args.optString("texto"),
                        args.optInt("minutos", 0),
                        args.optInt("hora", -1),
                        args.optInt("minuto", 0)
                    )
                )
                "anotar_ideia" -> {
                    val saved = Ideas.append(
                        context, args.optString("texto")
                    )
                    try {
                        onIdea?.invoke(args.optString("texto").trim())
                    } catch (_: Exception) {
                    }
                    result(true, saved)
                }
                "mandar_email_trevor" -> {
                    sensitiveGate(
                        key = "enviar email trevor",
                        description = "enviar e-mail para o Trevor",
                        confirmedArg = args.optBoolean(
                            "confirmado", false
                        )
                    )?.let { return it }
                    val opened = TrevorEmail.open(
                        context,
                        args.optString("assunto")
                            .ifBlank { "Relato do aplicativo Chat" },
                        args.optString("texto")
                    )
                    result(
                        opened,
                        if (opened) {
                            "Abri o e-mail preenchido para o Trevor " +
                                "no aplicativo de e-mail dele. Ele " +
                                "confere e toca em enviar."
                        } else {
                            "Não consegui abrir o aplicativo de " +
                                "e-mail. Diga para ele abrir o Gmail " +
                                "e escrever para trevor56@muse.ai."
                        },
                        screenSummary()
                    )
                }
                "escrever" -> typeText(args)
                "acao_global" -> globalAction(args.optString("acao"))
                "esperar" -> {
                    val seconds = args.optDouble("segundos", 2.0)
                        .coerceIn(1.0, 5.0)
                    Thread.sleep((seconds * 1000).toLong())
                    result(true, "Esperei ${seconds.toInt()}s.", screenSummary())
                }
                else -> result(false, "Ação desconhecida: $name", screenSummary())
            }
        } catch (e: Exception) {
            return result(
                false,
                "A ação $name falhou: ${e.message ?: "erro"}. " +
                    "Conte ao usuário e não insista igual.",
                screenSummary()
            )
        } finally {
            executing.set(false)
            // v2.9: controlling desliga ao fim de CADA ação (antes
            // ficava ligado e qualquer "para" virava parada). A
            // autorrolagem em andamento mantém o indicador.
            if (autoScrolling) {
                setControlling(
                    true,
                    if (autoScrollPaused) "Autorrolagem pausada"
                    else "Autorrolagem lenta..."
                )
            } else {
                setControlling(false, "")
            }
        }
    }

    /** Encerra o indicador de controle (fim da tarefa/chamada). */
    fun finishTask() {
        if (!autoScrolling) setControlling(false, "")
        // Fim da tarefa (v3.0): o que ela não conseguiu fazer
        // entra no registro "Não consegui", com o pedido dele.
        val ctx = appContext
        if (ctx != null && pendingFailures.isNotEmpty()) {
            val failures = synchronized(pendingFailures) {
                pendingFailures.toList().also { pendingFailures.clear() }
            }
            for (reason in failures) {
                FailureLog.record(ctx, lastRequest, reason)
            }
        } else {
            pendingFailures.clear()
        }
    }

    private fun describeAction(name: String, args: JSONObject): String =
        when (name) {
            "abrir_aplicativo" -> "Abrindo ${args.optString("nome")}..."
            "abrir_gaveta" -> "Abrindo a gaveta de aplicativos..."
            "tocar" -> "Tocando em \"${args.optString("texto")}\"..."
            "tocar_longo" -> "Segurando \"${args.optString("texto")}\"..."
                        "deslizar" -> "Rolando a tela..."
            "autorrolagem" -> "Autorrolagem lenta..."
            "captura_tela" -> "Tirando captura da tela..."
            "controlar_midia" -> "Pausando/continuando o vídeo..."
            "atalho" -> "Fazendo o atalho..."
            "ler_notificacoes" -> "Lendo as notificações..."
            "criar_lembrete" -> "Criando o lembrete..."
            "anotar_ideia" -> "Anotando a ideia..."
            "mandar_email_trevor" -> "Montando o e-mail para o Trevor..."
            "fechar_aplicativo" -> "Fechando aplicativo..."
            "trocar_aplicativo" -> "Trocando de aplicativo..."
            "escrever" -> "Escrevendo na tela..."
            "acao_global" -> "Controlando o celular..."
            "ver_tela" -> "Olhando a tela..."
            "navegar_app" -> "Mexendo no aplicativo Chat..."
            else -> "Controlando o celular..."
        }

    // ---- Tela: leitura resumida ----

    private data class NodeInfo(
        val node: AccessibilityNodeInfo,
        val label: String,
        val bounds: Rect
    )

    private fun collectNodes(root: AccessibilityNodeInfo): List<NodeInfo> {
        val out = mutableListOf<NodeInfo>()
        val seen = HashSet<String>()
        fun walk(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || depth > 40 || out.size >= 400) return
            val bounds = Rect()
            node.getBoundsInScreen(bounds)
            val rawText = node.text?.toString()?.trim().orEmpty()
            val text = if (node.isPassword && rawText.isNotEmpty()) {
                "(campo de senha)"
            } else rawText
            val description = node.contentDescription?.toString()?.trim().orEmpty()
            val label = text.ifBlank { description }
            if (label.isNotBlank() && bounds.width() > 0 && bounds.height() > 0) {
                val key = "$label|${bounds.centerX()}|${bounds.centerY()}"
                if (seen.add(key)) out.add(NodeInfo(node, label, Rect(bounds)))
            }
            for (i in 0 until node.childCount) {
                walk(node.getChild(i), depth + 1)
            }
        }
        walk(root, 0)
        return out
    }

    /**
     * Resumo compacto da tela para a IA: aplicativo em foco e itens
     * visíveis com marcações [tocável]/[campo]/[rolável]. Senha nunca
     * vai no resumo.
     */
    fun screenSummary(): String {
        val svc = service() ?: return "(controle desligado)"
        val root = try {
            svc.rootInActiveWindow
        } catch (_: Exception) {
            null
        } ?: return "(não consegui ler a tela agora; pode ser uma " +
            "tela protegida, como banco ou senha)"
        val nodes = collectNodes(root)
        val sb = StringBuilder()
        sb.append("Aplicativo em foco: ").append(root.packageName ?: "?")
        val items = nodes.take(80)
        if (items.isEmpty()) {
            sb.append("\nNenhum texto ou botão legível na tela.")
        } else {
            sb.append("\nItens na tela:")
            for (item in items) {
                sb.append("\n- \"").append(item.label.take(90)).append('"')
                val marks = mutableListOf<String>()
                if (item.node.isClickable) marks.add("tocável")
                if (item.node.isEditable) marks.add("campo de texto")
                if (item.node.isScrollable) marks.add("rolável")
                if (item.node.isFocused) marks.add("focado")
                if (item.node.isChecked) marks.add("marcado")
                if (marks.isNotEmpty()) {
                    sb.append(" [").append(marks.joinToString(", ")).append("]")
                }
            }
            if (nodes.size > items.size) {
                sb.append("\n(mais ${nodes.size - items.size} itens fora do resumo)")
            }
        }
        return sb.toString().take(6000)
    }

    private fun findNode(label: String): NodeInfo? {
        val svc = service() ?: return null
        val root = try {
            svc.rootInActiveWindow
        } catch (_: Exception) {
            null
        } ?: return null
        val target = normalize(label.trim())
        if (target.isBlank()) return null
        val nodes = collectNodes(root)
        // Igualdade primeiro (tocável ganha), depois contém.
        val exact = nodes.filter { normalize(it.label) == target }
        val partial = nodes.filter {
            normalize(it.label).contains(target) ||
                target.contains(normalize(it.label))
        }
        val candidates = exact.ifEmpty { partial }
        return candidates.firstOrNull { it.node.isClickable }
            ?: candidates.firstOrNull()
    }

    // ---- Segurança: ação sensível ----

    private val sensitivePattern = Regex(
        "\\b(pagar|pagamento|comprar|compra|finalizar compra|pix|" +
            "transferir|transferencia|apagar|excluir|deletar|remover|" +
            "enviar|mandar|assinar|confirmar pedido|fazer pedido|" +
            "fechar aplicativo|fechar aplicativos|limpar notificacoes|" +
            "modo aviao|desligar wifi|desligar bluetooth|" +
            "comentar|inscrever|inscreva|gostei|nao gostei|" +
            "responder notificacao|dispensar todas|" +
            "limpar todas as notificacoes)\\b"
    )

    /**
     * Devolve o resultado de "precisa confirmar" se a ação for
     * sensível e ainda não houver confirmação do usuário observada
     * pelo aplicativo; null se pode executar.
     */
    private fun sensitiveGate(
        key: String,
        description: String,
        confirmedArg: Boolean
    ): JSONObject? {
        expirePendingSensitive()
        if (!sensitivePattern.containsMatchIn(normalize(description))) {
            return null
        }
        if (confirmedArg && userConfirmed.get() &&
            pendingSensitiveKey == key
        ) {
            userConfirmed.set(false)
            pendingSensitiveKey = null
            pendingSensitiveAt = 0L
            return null
        }
        pendingSensitiveKey = key
        pendingSensitiveAt = System.currentTimeMillis()
        userConfirmed.set(false)
        return result(
            false,
            "AÇÃO SENSÍVEL: $description. NÃO execute ainda. Pergunte " +
                "ao usuário falando se ele confirma, e só repita esta " +
                "mesma ação com confirmado=true depois que ele disser " +
                "sim/pode.",
            screenSummary(),
            JSONObject().put("precisa_confirmacao", true)
        )
    }

    // ---- Ações ----

    private fun openApp(context: Context, name: String): JSONObject {
        if (name.isBlank()) {
            return result(false, "Faltou o nome do aplicativo.", screenSummary())
        }
        val pm = context.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = try {
            pm.queryIntentActivities(launcher, 0)
        } catch (_: Exception) {
            emptyList()
        }
        val target = normalize(name.trim())
        val match = apps.firstOrNull {
            normalize(it.loadLabel(pm).toString()) == target
        } ?: apps.firstOrNull {
            normalize(it.loadLabel(pm).toString()).contains(target) ||
                target.contains(normalize(it.loadLabel(pm).toString()))
        }
        if (match == null) {
            val some = apps.map { it.loadLabel(pm).toString() }
                .distinct().take(25).joinToString(", ")
            return result(
                false,
                "Não achei aplicativo chamado \"$name\" neste celular. " +
                    "Alguns instalados: $some. Pergunte o nome certo, " +
                    "sem inventar.",
                screenSummary()
            )
        }
        val label = match.loadLabel(pm).toString()
        val intent = pm.getLaunchIntentForPackage(match.activityInfo.packageName)
            ?: return result(
                false,
                "Achei $label, mas não consegui abrir.",
                screenSummary()
            )
        intent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        )
        context.startActivity(intent)
        Thread.sleep(1400)
        return result(true, "Abri o aplicativo $label.", screenSummary())
    }

    private fun gesture(
        path: Path,
        durationMs: Long
    ): Boolean {
        val svc = service() ?: return false
        lastGestureAt = System.currentTimeMillis()
        val latch = CountDownLatch(1)
        var completed = false
        val stroke = GestureDescription.StrokeDescription(path, 0, durationMs)
        val dispatched = try {
            svc.dispatchGesture(
                GestureDescription.Builder().addStroke(stroke).build(),
                object : AccessibilityService.GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        completed = true
                        latch.countDown()
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        latch.countDown()
                    }
                },
                null
            )
        } catch (_: Exception) {
            false
        }
        if (!dispatched) return false
        latch.await(3, TimeUnit.SECONDS)
        return completed
    }

    private fun tapAt(x: Int, y: Int, longPress: Boolean): Boolean {
        val path = Path().apply { moveTo(x.toFloat(), y.toFloat()) }
        return gesture(path, if (longPress) 650 else 90)
    }

    private fun tap(args: JSONObject, longPress: Boolean): JSONObject {
        if (service() == null) return notEnabledResult()
        val label = args.optString("texto").trim()
        if (label.isBlank()) {
            val x = args.optDouble("x", -1.0)
            val y = args.optDouble("y", -1.0)
            if (x < 0 || y < 0) {
                return result(
                    false,
                    "Faltou o texto do item para tocar. Use ver_tela e " +
                        "toque pelo texto exato.",
                    screenSummary()
                )
            }
            val ok = tapAt(x.toInt(), y.toInt(), longPress)
            Thread.sleep(800)
            return result(
                ok,
                if (ok) "Toquei nas coordenadas pedidas."
                else "Não consegui tocar nas coordenadas pedidas.",
                screenSummary()
            )
        }
        // v3.1: pausar/continuar vídeo nunca é procurar botão
        // com esse texto na tela (era a falha da v3.0) — vai
        // para o comando de mídia do Android.
        val normalizedLabel = normalize(label)
        if (!longPress && normalizedLabel in setOf(
                "pausar video", "pausa o video", "pausa", "pause",
                "continuar video", "continua o video", "play",
                "retomar video"
            )
        ) {
            val ctx = appContext ?: return notEnabledResult()
            return mediaControl(
                ctx,
                if (normalizedLabel.startsWith("paus") ||
                    normalizedLabel == "pause"
                ) {
                    "pausar"
                } else {
                    "continuar"
                }
            )
        }
        // v3.1: tocar em "Mandar pro Trevor" no próprio Chat é
        // abrir o e-mail preenchido para ELE confirmar o envio
        // (não é enviar) — vai pela navegação do aplicativo,
        // sem cair na trava de ação sensível do toque genérico.
        if (!longPress && normalizedLabel == "mandar pro trevor") {
            val ctx = appContext ?: return notEnabledResult()
            return navigateApp(ctx, "mandar_lista_trevor")
        }
        sensitiveGate(
            key = "tocar:$label",
            description = "tocar em \"$label\"",
            confirmedArg = args.optBoolean("confirmado", false)
        )?.let { return it }
        val found = findNode(label) ?: return result(
            false,
            "Não achei \"$label\" na tela. Veja os itens abaixo, diga " +
                "ao usuário o que você viu e peça orientação, sem " +
                "tocar aleatório.",
            screenSummary()
        )
        val action = if (longPress) {
            AccessibilityNodeInfo.ACTION_LONG_CLICK
        } else {
            AccessibilityNodeInfo.ACTION_CLICK
        }
        var ok = try {
            found.node.performAction(action)
        } catch (_: Exception) {
            false
        }
        if (!ok) {
            // Nó não clicável (texto dentro do botão): gesto no centro.
            ok = tapAt(
                found.bounds.centerX(), found.bounds.centerY(), longPress
            )
        }
        Thread.sleep(900)
        return result(
            ok,
            if (ok) {
                if (longPress) "Segurei \"${found.label}\"."
                else "Toquei em \"${found.label}\"."
            } else {
                "Achei \"${found.label}\", mas o toque não funcionou " +
                    "(pode ser tela protegida)."
            },
            screenSummary()
        )
    }

    // ---- Gaveta de aplicativos (v2.6) ----
    // Relato do usuário (realme): deslizar para abrir a gaveta caía
    // na busca global do launcher. Estratégia: ir para a tela
    // inicial, tentar o botão da gaveta se existir, senão gestos a
    // partir da borda inferior; depois de cada tentativa, LER a
    // tela — se caiu na busca global, voltar e tentar de outro
    // jeito. Resultado sempre honesto sobre o que abriu.

    private fun screenNodes(): Pair<String, List<NodeInfo>> {
        val svc = service() ?: return "" to emptyList()
        val root = try {
            svc.rootInActiveWindow
        } catch (_: Exception) {
            null
        } ?: return "" to emptyList()
        return (root.packageName?.toString().orEmpty()) to collectNodes(root)
    }

    /** Tela de busca global do launcher (não é a gaveta). */
    private fun looksLikeGlobalSearch(
        pkg: String,
        nodes: List<NodeInfo>
    ): Boolean {
        val p = pkg.lowercase()
        if ("globalsearch" in p || "global_search" in p ||
            "search" in p && "launcher" in p
        ) return true
        val labels = nodes.map { normalize(it.label) }
        val searchHints = listOf(
            "busca global", "pesquisa global", "pesquisar no celular",
            "pesquisar no aparelho", "buscar no celular",
            "pesquisas recentes", "buscas recentes"
        )
        if (labels.any { label -> searchHints.any { it in label } }) {
            return true
        }
        // Campo de busca focado com pouquíssimos itens = busca, não
        // gaveta (a gaveta mostra muitos aplicativos).
        val focusedField = nodes.any {
            it.node.isEditable && it.node.isFocused
        }
        return focusedField && nodes.size < 12 &&
            labels.any { "pesquis" in it || "busc" in it }
    }

    /** Gaveta aberta: muitos aplicativos visíveis numa grade/lista. */
    private fun looksLikeDrawer(nodes: List<NodeInfo>): Boolean {
        if (nodes.size >= 16) return true
        val labels = nodes.map { normalize(it.label) }
        return nodes.size >= 10 && labels.any {
            it == "todos os aplicativos" || "gaveta" in it
        }
    }

    private fun openAppDrawer(): JSONObject {
        val svc = service() ?: return notEnabledResult()
        // 1) Tela inicial primeiro (a gaveta mora nela).
        try {
            svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        } catch (_: Exception) {
        }
        Thread.sleep(900)
        if (stopped.get()) {
            return result(false, "O usuário mandou parar.", screenSummary())
        }
        var (pkg, nodes) = screenNodes()
        if (looksLikeGlobalSearch(pkg, nodes)) {
            try {
                svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            } catch (_: Exception) {
            }
            Thread.sleep(700)
        }
        // 2) Botão da gaveta, se o launcher mostrar um.
        val drawerButton = listOf(
            "Gaveta de aplicativos", "Todos os aplicativos",
            "Aplicativos", "Apps", "Menu de aplicativos"
        ).firstNotNullOfOrNull { findNode(it) }
        if (drawerButton != null && drawerButton.node.isClickable) {
            var ok = try {
                drawerButton.node.performAction(
                    AccessibilityNodeInfo.ACTION_CLICK
                )
            } catch (_: Exception) {
                false
            }
            if (!ok) {
                ok = tapAt(
                    drawerButton.bounds.centerX(),
                    drawerButton.bounds.centerY(),
                    longPress = false
                )
            }
            if (ok) {
                Thread.sleep(1000)
                val after = screenNodes()
                if (looksLikeDrawer(after.second) &&
                    !looksLikeGlobalSearch(after.first, after.second)
                ) {
                    return result(
                        true,
                        "Abri a gaveta de aplicativos pelo botão dela.",
                        screenSummary()
                    )
                }
                if (looksLikeGlobalSearch(after.first, after.second)) {
                    try {
                        svc.performGlobalAction(
                            AccessibilityService.GLOBAL_ACTION_BACK
                        )
                    } catch (_: Exception) {
                    }
                    Thread.sleep(700)
                }
            }
        }
        // 3) Gestos a partir da borda inferior, variando distância e
        // duração; conferir a tela depois de cada um.
        val root = try {
            svc.rootInActiveWindow
        } catch (_: Exception) {
            null
        }
        val bounds = Rect()
        root?.getBoundsInScreen(bounds)
        val width = if (bounds.width() > 0) bounds.width() else 1080
        val height = if (bounds.height() > 0) bounds.height() else 1920
        val cx = width / 2f
        val attempts = listOf(
            // Borda inferior até o meio, gesto firme (gaveta realme).
            Triple(0.97f, 0.42f, 420L),
            // Começando mais acima, mais curto e rápido.
            Triple(0.78f, 0.34f, 280L),
            // Longo e devagar, quase a tela toda.
            Triple(0.94f, 0.22f, 650L)
        )
        var fellIntoSearch = false
        for ((index, attempt) in attempts.withIndex()) {
            if (stopped.get()) {
                return result(
                    false, "O usuário mandou parar.", screenSummary()
                )
            }
            val (fromY, toY, duration) = attempt
            val path = Path().apply {
                moveTo(cx, height * fromY)
                lineTo(cx, height * toY)
            }
            gesture(path, duration)
            Thread.sleep(1000)
            val after = screenNodes()
            pkg = after.first
            nodes = after.second
            if (looksLikeGlobalSearch(pkg, nodes)) {
                // Caiu na busca global: voltar e tentar de outro jeito.
                fellIntoSearch = true
                try {
                    svc.performGlobalAction(
                        AccessibilityService.GLOBAL_ACTION_BACK
                    )
                } catch (_: Exception) {
                }
                Thread.sleep(800)
                continue
            }
            if (looksLikeDrawer(nodes)) {
                return result(
                    true,
                    "Abri a gaveta de aplicativos" +
                        if (index > 0) " (na tentativa ${index + 1})."
                        else ".",
                    screenSummary()
                )
            }
        }
        return result(
            false,
            if (fellIntoSearch) {
                "Tentei abrir a gaveta de aplicativos, mas o celular " +
                    "abriu a busca global; voltei para não ficar preso " +
                    "nela. Diga ao usuário que não consegui abrir a " +
                    "gaveta deste jeito e ofereça abrir o aplicativo " +
                    "direto pelo nome (abrir_aplicativo)."
            } else {
                "Não consegui confirmar que a gaveta de aplicativos " +
                    "abriu. Veja a tela abaixo, conte ao usuário o que " +
                    "apareceu e ofereça abrir o aplicativo direto " +
                    "pelo nome (abrir_aplicativo)."
            },
            screenSummary()
        )
    }

    private fun swipe(direction: String, distance: String = ""): JSONObject {
        val svc = service() ?: return notEnabledResult()
        val dir = normalize(direction.trim())
        val root = try {
            svc.rootInActiveWindow
        } catch (_: Exception) {
            null
        }
        val bounds = Rect()
        root?.getBoundsInScreen(bounds)
        val width = if (bounds.width() > 0) bounds.width() else 1080
        val height = if (bounds.height() > 0) bounds.height() else 1920
        val cx = width / 2f
        val cy = height / 2f
        val frac = when (normalize(distance.trim())) {
            "pequena", "pouco", "curta" -> 0.14f
            "grande", "muito", "longa" -> 0.42f
            else -> 0.28f
        }
        val path = Path()
        when (dir) {
            "baixo", "para baixo", "descer" -> {
                path.moveTo(cx, cy + height * frac)
                path.lineTo(cx, cy - height * frac)
            }
            "cima", "para cima", "subir" -> {
                path.moveTo(cx, cy - height * frac)
                path.lineTo(cx, cy + height * frac)
            }
            "esquerda", "para esquerda" -> {
                path.moveTo(cx + width * (frac + 0.04f), cy)
                path.lineTo(cx - width * (frac + 0.04f), cy)
            }
            "direita", "para direita" -> {
                path.moveTo(cx - width * (frac + 0.04f), cy)
                path.lineTo(cx + width * (frac + 0.04f), cy)
            }
            else -> return result(
                false,
                "Direção \"$direction\" não entendida. Use cima, " +
                    "baixo, esquerda ou direita.",
                screenSummary()
            )
        }
        val ok = gesture(path, 380)
        Thread.sleep(700)
        return result(
            ok,
            if (ok) "Rolei a tela para $dir."
            else "Não consegui rolar a tela.",
            screenSummary()
        )
    }

    private fun typeText(args: JSONObject): JSONObject {
        val svc = service() ?: return notEnabledResult()
        val text = args.optString("texto")
        if (text.isBlank()) {
            return result(false, "Faltou o texto para escrever.", screenSummary())
        }
        val root = try {
            svc.rootInActiveWindow
        } catch (_: Exception) {
            null
        } ?: return result(
            false,
            "Não consegui ler a tela para achar o campo de texto.",
            screenSummary()
        )
        val nodes = collectNodes(root)
        val wantedField = normalize(args.optString("campo").trim())
        val field = (if (wantedField.isNotBlank()) {
            nodes.firstOrNull {
                it.node.isEditable &&
                    normalize(it.label).contains(wantedField)
            } ?: nodes.firstOrNull {
                it.node.isEditable &&
                    wantedField.contains(normalize(it.label)) &&
                    it.label.isNotBlank()
            }
        } else null)
            ?: nodes.firstOrNull { it.node.isEditable && it.node.isFocused }
            ?: nodes.firstOrNull { it.node.isEditable }
            ?: return result(
                false,
                "Não achei campo de texto nesta tela. Toque primeiro " +
                    "no campo (pelo texto dele) e tente escrever de novo.",
                screenSummary()
            )
        if (field.node.isPassword) {
            return result(
                false,
                "Este campo é de senha/código. Nunca digito senha ou " +
                    "código: peça para o usuário digitar ele mesmo.",
                screenSummary()
            )
        }
        val labelNorm = normalize(field.label)
        if (Regex("\\b(senha|codigo|pin|cvv|otp|token)\\b")
                .containsMatchIn(labelNorm)
        ) {
            return result(
                false,
                "Este campo parece de senha/código (\"${field.label}\"). " +
                    "Nunca digito isso: peça para o usuário digitar.",
                screenSummary()
            )
        }
        // Foca o campo antes de escrever.
        try {
            field.node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            field.node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        } catch (_: Exception) {
        }
        Thread.sleep(350)
        val replace = args.optBoolean("substituir", false)
        val existing = if (field.node.isShowingHintText) ""
        else field.node.text?.toString().orEmpty()
        val finalText = when {
            replace || existing.isBlank() -> text
            existing.endsWith(" ") -> existing + text
            else -> "$existing $text"
        }
        val bundle = Bundle().apply {
            putCharSequence(
                AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                finalText
            )
        }
        var ok = try {
            field.node.performAction(
                AccessibilityNodeInfo.ACTION_SET_TEXT, bundle
            )
        } catch (_: Exception) {
            false
        }
        if (!ok) {
            // Alguns campos só aceitam colar: tenta via área de transferência
            // do próprio serviço não é possível sem permissão extra;
            // devolve o erro claro para a IA avisar.
            return result(
                false,
                "Achei o campo \"${field.label}\", mas o aplicativo " +
                    "não aceitou escrever nele automaticamente.",
                screenSummary()
            )
        }
        Thread.sleep(500)
        if (args.optBoolean("enviar", false)) {
            sensitiveGate(
                key = "enviar_texto",
                description = "enviar a mensagem/e-mail escrita",
                confirmedArg = args.optBoolean("confirmado", false)
            )?.let { gate ->
                return result(
                    false,
                    "Escrevi o texto no campo, mas ainda não enviei. " +
                        gate.optString("mensagem"),
                    screenSummary(),
                    JSONObject().put("precisa_confirmacao", true)
                )
            }
            val sendNode = findNode("Enviar") ?: findNode("Send")
            if (sendNode == null) {
                return result(
                    true,
                    "Escrevi o texto, mas não achei botão Enviar na " +
                        "tela. Veja os itens e toque no botão certo.",
                    screenSummary()
                )
            }
            var sent = try {
                sendNode.node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            } catch (_: Exception) {
                false
            }
            if (!sent) {
                sent = tapAt(
                    sendNode.bounds.centerX(),
                    sendNode.bounds.centerY(),
                    longPress = false
                )
            }
            Thread.sleep(900)
            return result(
                sent,
                if (sent) "Escrevi e enviei."
                else "Escrevi, mas não consegui tocar em Enviar.",
                screenSummary()
            )
        }
        return result(
            true,
            "Escrevi no campo \"${field.label}\". Ainda não enviei nada.",
            screenSummary()
        )
    }

    private fun globalAction(action: String): JSONObject {
        val svc = service() ?: return notEnabledResult()
        val (code, label) = when (normalize(action.trim())) {
            "voltar" -> AccessibilityService.GLOBAL_ACTION_BACK to "voltei"
            "inicio", "tela inicial", "home" ->
                AccessibilityService.GLOBAL_ACTION_HOME to "fui para a tela inicial"
            "recentes", "aplicativos recentes" ->
                AccessibilityService.GLOBAL_ACTION_RECENTS to "abri os recentes"
            "notificacoes", "notificacao" ->
                AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS to
                    "abri as notificações"
            "configuracoes_rapidas", "configuracoes rapidas",
            "ajustes rapidos" ->
                AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS to
                    "abri as configurações rápidas"
            else -> return result(
                false,
                "Ação \"$action\" não entendida. Use voltar, inicio, " +
                    "recentes, notificacoes ou configuracoes_rapidas.",
                screenSummary()
            )
        }
        val ok = try {
            svc.performGlobalAction(code)
        } catch (_: Exception) {
            false
        }
        Thread.sleep(800)
        return result(
            ok,
            if (ok) "Pronto: $label." else "Não consegui fazer: $label.",
            screenSummary()
        )
    }

    // ---- Navegação completa + autorrolagem lenta (v2.7) ----

    private fun screenSize(): Pair<Int, Int> {
        val root = try {
            service()?.rootInActiveWindow
        } catch (_: Exception) {
            null
        }
        val bounds = Rect()
        root?.getBoundsInScreen(bounds)
        val width = if (bounds.width() > 0) bounds.width() else 1080
        val height = if (bounds.height() > 0) bounds.height() else 1920
        return width to height
    }

    /** Um passo curto e suave de rolagem (autorrolagem). */
    private fun gentleScrollStep(
        fraction: Float, durationMs: Long, up: Boolean = false
    ): Boolean {
        val (width, height) = screenSize()
        val cx = width / 2f
        val cy = height * 0.58f
        val path = Path().apply {
            if (up) {
                // Rolar para cima: dedo desce, conteúdo volta.
                moveTo(cx, cy - height * fraction / 2)
                lineTo(cx, cy + height * fraction / 2)
            } else {
                moveTo(cx, cy + height * fraction / 2)
                lineTo(cx, cy - height * fraction / 2)
            }
        }
        return gesture(path, durationMs)
    }

    private fun speedParams(speed: String): Pair<Float, Long> =
        when (speed) {
            // distância (fração da tela) to pausa entre passos (ms)
            "bem_lenta" -> 0.10f to 2600L
            "media" -> 0.22f to 1000L
            else -> 0.15f to 1700L // lenta (padrão, devagarzinho)
        }

    private fun normalizeSpeed(raw: String): String =
        when (normalize(raw.trim()).replace(' ', '_')) {
            "bem_lenta", "muito_lenta", "devagarzinho" -> "bem_lenta"
            "media", "normal", "rapida" -> "media"
            else -> "lenta"
        }

    fun stopAutoScroll() {
        val thread = autoScrollThread
        autoScrollThread = null
        autoScrollPaused = false
        autoScrollUntil = null
        try { thread?.interrupt() } catch (_: Exception) {}
    }

    private fun autoScrollCommand(args: JSONObject): JSONObject {
        if (service() == null) return notEnabledResult()
        val action = normalize(args.optString("acao").trim())
            .replace(' ', '_')
        when (action) {
            "parar", "para" -> {
                stopAutoScroll()
                setControlling(false, "")
                return result(true, "Autorrolagem parada.", screenSummary())
            }
            "pausar", "pausa" -> {
                pauseAutoScroll()
                return result(
                    true,
                    "Autorrolagem pausada. Diga continuar para retomar.",
                    screenSummary()
                )
            }
            "mais_devagar", "mais_lenta" -> {
                autoScrollSpeed = when (autoScrollSpeed) {
                    "media" -> "lenta"
                    else -> "bem_lenta"
                }
                setControlling(
                    true,
                    "Autorrolagem ${autoScrollSpeed.replace('_', ' ')}..."
                )
                return result(
                    true,
                    "Autorrolagem mais devagar (${autoScrollSpeed}).",
                    screenSummary()
                )
            }
            "mais_rapido", "mais_rapida" -> {
                autoScrollSpeed = when (autoScrollSpeed) {
                    "bem_lenta" -> "lenta"
                    else -> "media"
                }
                setControlling(
                    true,
                    "Autorrolagem ${autoScrollSpeed.replace('_', ' ')}..."
                )
                return result(
                    true,
                    "Autorrolagem mais rápida (${autoScrollSpeed}).",
                    screenSummary()
                )
            }
            "continuar", "continua", "retomar" -> {
                if (autoScrolling) {
                    autoScrollPaused = false
                    setControlling(true, "Autorrolagem lenta...")
                    return result(
                        true, "Autorrolagem retomada.", screenSummary()
                    )
                }
                // Sem autorrolagem ativa: continuar = iniciar.
            }
            "iniciar", "inicia", "comecar", "comeca", "" -> Unit
            else -> return result(
                false,
                "Ação de autorrolagem \"$action\" não entendida. Use " +
                    "iniciar, pausar, continuar, parar, mais_devagar " +
                    "ou mais_rapido.",
                screenSummary()
            )
        }
        // Iniciar (ou reiniciar com novos parâmetros).
        val speedArg = args.optString("velocidade")
        if (speedArg.isNotBlank()) autoScrollSpeed = normalizeSpeed(speedArg)
        // Sem ler é o padrão (v3.0): iniciar sem "ler" nunca
        // herda a leitura de uma autorrolagem anterior.
        autoScrollReading = args.optBoolean("ler", false)
        autoScrollUp = normalize(args.optString("direcao"))
            .trim() in listOf("cima", "para cima", "pra cima", "up")
        val until = args.optString("ate_texto").trim()
        autoScrollUntil = until.ifBlank { null }
        stopAutoScroll()
        stopped.set(false)
        autoScrollPaused = false
        synchronized(autoScrollSeen) { autoScrollSeen.clear() }
        setControlling(true, "Autorrolagem lenta...")
        val thread = Thread {
            val startedAt = System.currentTimeMillis()
            var unchangedRounds = 0
            var lastSignature = ""
            try {
                while (!Thread.currentThread().isInterrupted &&
                    !stopped.get() &&
                    System.currentTimeMillis() - startedAt < 10 * 60_000L
                ) {
                    if (autoScrollPaused) {
                        Thread.sleep(400)
                        continue
                    }
                    val (_, nodes) = screenNodes()
                    val labels = nodes.map { it.label.trim() }
                        .filter { it.length >= 3 }
                    // Chegou no texto procurado?
                    val target = autoScrollUntil
                    if (!target.isNullOrBlank() &&
                        labels.any {
                            normalize(it).contains(normalize(target))
                        }
                    ) {
                        setControlling(false, "")
                        onAutoScrollText?.invoke(
                            "[Autorrolagem: achei \"$target\" na tela e parei.]"
                        )
                        break
                    }
                    // Leitura em voz alta: só o conteúdo novo.
                    if (autoScrollReading) {
                        val fresh = synchronized(autoScrollSeen) {
                            labels.filter { autoScrollSeen.add(it) }
                        }
                        if (fresh.isNotEmpty()) {
                            onAutoScrollText?.invoke(
                                fresh.take(12).joinToString(". ")
                                    .take(900)
                            )
                        }
                    }
                    val signature = labels.take(20).joinToString("|")
                    if (signature == lastSignature && signature.isNotBlank()) {
                        unchangedRounds++
                        if (unchangedRounds >= 4) {
                            setControlling(false, "")
                            onAutoScrollText?.invoke(
                                "[Autorrolagem: cheguei ao fim da página e parei.]"
                            )
                            break
                        }
                    } else {
                        unchangedRounds = 0
                        lastSignature = signature
                    }
                    val (fraction, pauseMs) = speedParams(autoScrollSpeed)
                    gentleScrollStep(fraction, 900, autoScrollUp)
                    Thread.sleep(pauseMs)
                }
            } catch (_: InterruptedException) {
                // Parada pedida: sai quieto.
            } catch (_: Exception) {
            } finally {
                if (autoScrollThread === Thread.currentThread()) {
                    autoScrollThread = null
                }
            }
        }
        thread.isDaemon = true
        autoScrollThread = thread
        thread.start()
        return result(
            true,
            "Autorrolagem ${autoScrollSpeed.replace('_', ' ')} " +
                "iniciada" +
                (if (autoScrollUp) " para cima" else " para baixo") +
                (if (autoScrollReading) ", lendo em voz alta"
                else ", sem ler (só rolando)") +
                (if (until.isNotBlank()) ", até aparecer \"$until\"" else "") +
                ". Ela roda em segundo plano; o usuário pode mandar " +
                "mais devagar, mais rápido, pausar, espere ou parar. " +
                "Responda de forma breve e continue ouvindo.",
            screenSummary()
        )
    }

    private fun scrollUntilText(text: String): JSONObject {
        if (service() == null) return notEnabledResult()
        if (text.isBlank()) {
            return result(false, "Faltou o texto procurado.", screenSummary())
        }
        val target = normalize(text.trim())
        repeat(25) { round ->
            if (stopped.get()) {
                return result(false, "O usuário mandou parar.", screenSummary())
            }
            val (_, nodes) = screenNodes()
            val found = nodes.firstOrNull {
                normalize(it.label).contains(target)
            }
            if (found != null) {
                return result(
                    true,
                    "Achei \"$text\" na tela: \"${found.label.take(90)}\".",
                    screenSummary()
                )
            }
            if (round == 24) return@repeat
            gentleScrollStep(0.34f, 420)
            Thread.sleep(650)
        }
        return result(
            false,
            "Rolei a página e não achei \"$text\". Diga ao usuário " +
                "que não apareceu e ofereça continuar rolando ou " +
                "procurar outra coisa.",
            screenSummary()
        )
    }

    private fun scrollToEdge(destination: String): JSONObject {
        if (service() == null) return notEnabledResult()
        val toTop = normalize(destination.trim()) in
            listOf("topo", "inicio", "comeco", "cima")
        var lastSignature = ""
        var unchanged = 0
        repeat(18) {
            if (stopped.get()) {
                return result(false, "O usuário mandou parar.", screenSummary())
            }
            val (_, nodes) = screenNodes()
            val signature = nodes.take(15).joinToString("|") { it.label }
            if (signature == lastSignature && signature.isNotBlank()) {
                unchanged++
                if (unchanged >= 2) {
                    return result(
                        true,
                        if (toTop) "Voltei ao topo da página."
                        else "Cheguei ao fim da página.",
                        screenSummary()
                    )
                }
            } else {
                unchanged = 0
                lastSignature = signature
            }
            // Topo: dedo desce (conteúdo volta); fim: dedo sobe.
            val (width, height) = screenSize()
            val cx = width / 2f
            val cy = height / 2f
            val path = Path().apply {
                if (toTop) {
                    moveTo(cx, cy - height * 0.34f)
                    lineTo(cx, cy + height * 0.34f)
                } else {
                    moveTo(cx, cy + height * 0.34f)
                    lineTo(cx, cy - height * 0.34f)
                }
            }
            gesture(path, 360)
            Thread.sleep(550)
        }
        return result(
            true,
            if (toTop) "Rolei de volta para o topo (confira a tela)."
            else "Rolei até perto do fim (confira a tela).",
            screenSummary()
        )
    }

    private fun drag(args: JSONObject): JSONObject {
        if (service() == null) return notEnabledResult()
        val label = args.optString("texto").trim()
        if (label.isNotBlank()) {
            sensitiveGate(
                key = "arrastar:$label",
                description = "arrastar \"$label\"",
                confirmedArg = args.optBoolean("confirmado", false)
            )?.let { return it }
        }
        val fromNode = if (label.isNotBlank()) findNode(label) else null
        if (label.isNotBlank() && fromNode == null) {
            return result(
                false,
                "Não achei \"$label\" na tela para arrastar.",
                screenSummary()
            )
        }
        val destLabel = args.optString("texto_destino").trim()
        val toNode = if (destLabel.isNotBlank()) findNode(destLabel) else null
        if (destLabel.isNotBlank() && toNode == null) {
            return result(
                false,
                "Não achei o destino \"$destLabel\" na tela.",
                screenSummary()
            )
        }
        val x1 = fromNode?.bounds?.centerX()?.toFloat()
            ?: args.optDouble("x1", -1.0).toFloat()
        val y1 = fromNode?.bounds?.centerY()?.toFloat()
            ?: args.optDouble("y1", -1.0).toFloat()
        val x2 = toNode?.bounds?.centerX()?.toFloat()
            ?: args.optDouble("x2", -1.0).toFloat()
        val y2 = toNode?.bounds?.centerY()?.toFloat()
            ?: args.optDouble("y2", -1.0).toFloat()
        if (x1 < 0 || y1 < 0 || x2 < 0 || y2 < 0) {
            return result(
                false,
                "Faltou origem/destino do arrastar. Use texto e " +
                    "texto_destino, ou coordenadas x1/y1/x2/y2.",
                screenSummary()
            )
        }
        // Segura um instante no item e arrasta devagar (listas e
        // ícones só aceitam arrastar com essa pausa inicial).
        val path = Path().apply {
            moveTo(x1, y1)
            lineTo(x1, y1)
            lineTo(x2, y2)
        }
        val svc = service() ?: return notEnabledResult()
        lastGestureAt = System.currentTimeMillis()
        val latch = CountDownLatch(1)
        var completed = false
        val stroke = GestureDescription.StrokeDescription(path, 0, 900)
        val dispatched = try {
            svc.dispatchGesture(
                GestureDescription.Builder().addStroke(stroke).build(),
                object : AccessibilityService.GestureResultCallback() {
                    override fun onCompleted(
                        gestureDescription: GestureDescription?
                    ) {
                        completed = true
                        latch.countDown()
                    }

                    override fun onCancelled(
                        gestureDescription: GestureDescription?
                    ) {
                        latch.countDown()
                    }
                },
                null
            )
        } catch (_: Exception) {
            false
        }
        if (dispatched) latch.await(3, TimeUnit.SECONDS)
        Thread.sleep(800)
        return result(
            completed,
            if (completed) "Arrastei o item para o destino."
            else "Não consegui arrastar (o aplicativo pode não aceitar).",
            screenSummary()
        )
    }

    private fun pinch(args: JSONObject): JSONObject {
        val svc = service() ?: return notEnabledResult()
        val zoomIn = normalize(args.optString("modo").trim()) in
            listOf("aproximar", "ampliar", "zoom", "mais")
        val (width, height) = screenSize()
        val cx = args.optDouble("x", width / 2.0).toFloat()
        val cy = args.optDouble("y", height / 2.0).toFloat()
        val near = width * 0.08f
        val far = width * 0.30f
        val startGap = if (zoomIn) near else far
        val endGap = if (zoomIn) far else near
        val left = Path().apply {
            moveTo(cx - startGap, cy)
            lineTo(cx - endGap, cy)
        }
        val right = Path().apply {
            moveTo(cx + startGap, cy)
            lineTo(cx + endGap, cy)
        }
        lastGestureAt = System.currentTimeMillis()
        val latch = CountDownLatch(1)
        var completed = false
        val dispatched = try {
            svc.dispatchGesture(
                GestureDescription.Builder()
                    .addStroke(
                        GestureDescription.StrokeDescription(left, 0, 500)
                    )
                    .addStroke(
                        GestureDescription.StrokeDescription(right, 0, 500)
                    )
                    .build(),
                object : AccessibilityService.GestureResultCallback() {
                    override fun onCompleted(
                        gestureDescription: GestureDescription?
                    ) {
                        completed = true
                        latch.countDown()
                    }

                    override fun onCancelled(
                        gestureDescription: GestureDescription?
                    ) {
                        latch.countDown()
                    }
                },
                null
            )
        } catch (_: Exception) {
            false
        }
        if (dispatched) latch.await(3, TimeUnit.SECONDS)
        Thread.sleep(600)
        return result(
            completed,
            if (completed) {
                if (zoomIn) "Dei zoom (aproximei a tela)."
                else "Diminuí o zoom da tela."
            } else {
                "Não consegui fazer a pinça nesta tela."
            },
            screenSummary()
        )
    }

    private fun fieldTextAction(actionRaw: String): JSONObject {
        if (service() == null) return notEnabledResult()
        val action = normalize(actionRaw.trim()).replace(' ', '_')
        val root = try {
            service()?.rootInActiveWindow
        } catch (_: Exception) {
            null
        } ?: return result(
            false, "Não consegui ler a tela.", screenSummary()
        )
        val nodes = collectNodes(root)
        val field = nodes.firstOrNull { it.node.isEditable && it.node.isFocused }
            ?: nodes.firstOrNull { it.node.isEditable }
            ?: return result(
                false,
                "Não achei campo de texto nesta tela. Toque no campo " +
                    "primeiro.",
                screenSummary()
            )
        if (field.node.isPassword && action in listOf("copiar", "cortar")) {
            return result(
                false,
                "Campo de senha: não copio nem corto o conteúdo.",
                screenSummary()
            )
        }
        val node = field.node
        val textLength = node.text?.length ?: 0
        fun selectAll(): Boolean = try {
            val bundle = Bundle().apply {
                putInt(
                    AccessibilityNodeInfo
                        .ACTION_ARGUMENT_SELECTION_START_INT,
                    0
                )
                putInt(
                    AccessibilityNodeInfo
                        .ACTION_ARGUMENT_SELECTION_END_INT,
                    textLength
                )
            }
            node.performAction(
                AccessibilityNodeInfo.ACTION_SET_SELECTION, bundle
            )
        } catch (_: Exception) {
            false
        }
        val ok = when (action) {
            "apagar", "limpar" -> try {
                val bundle = Bundle().apply {
                    putCharSequence(
                        AccessibilityNodeInfo
                            .ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                        ""
                    )
                }
                node.performAction(
                    AccessibilityNodeInfo.ACTION_SET_TEXT, bundle
                )
            } catch (_: Exception) {
                false
            }
            "selecionar_tudo", "selecionar" -> selectAll()
            "copiar" -> selectAll() && try {
                node.performAction(AccessibilityNodeInfo.ACTION_COPY)
            } catch (_: Exception) {
                false
            }
            "cortar" -> selectAll() && try {
                node.performAction(AccessibilityNodeInfo.ACTION_CUT)
            } catch (_: Exception) {
                false
            }
            "colar" -> try {
                node.performAction(AccessibilityNodeInfo.ACTION_PASTE)
            } catch (_: Exception) {
                false
            }
            else -> return result(
                false,
                "Ação de campo \"$actionRaw\" não entendida. Use " +
                    "apagar, selecionar_tudo, copiar, colar ou cortar.",
                screenSummary()
            )
        }
        Thread.sleep(450)
        return result(
            ok,
            if (ok) "Pronto: $action no campo \"${field.label}\"."
            else "O aplicativo não aceitou $action neste campo.",
            screenSummary()
        )
    }

    private fun switchApp(): JSONObject {
        val svc = service() ?: return notEnabledResult()
        try {
            svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS)
        } catch (_: Exception) {
        }
        Thread.sleep(1100)
        if (stopped.get()) {
            return result(false, "O usuário mandou parar.", screenSummary())
        }
        // Nos recentes, o aplicativo anterior costuma ficar no cartão
        // parcialmente visível à esquerda; tocar nele alterna.
        val (width, height) = screenSize()
        val tapped = tapAt((width * 0.16f).toInt(), height / 2, false)
        Thread.sleep(1100)
        val (pkg, _) = screenNodes()
        val inRecents = "launcher" in pkg.lowercase() &&
            screenNodes().second.any {
                normalize(it.label).contains("limpar tudo") ||
                    normalize(it.label).contains("fechar tudo")
            }
        return result(
            tapped && !inRecents,
            if (tapped && !inRecents) {
                "Troquei para o aplicativo anterior."
            } else {
                "Abri os recentes, mas não confirmei a troca. Veja " +
                    "a tela e toque no cartão do aplicativo desejado " +
                    "pelo nome dele."
            },
            screenSummary()
        )
    }

    private fun closeApp(args: JSONObject): JSONObject {
        val svc = service() ?: return notEnabledResult()
        val name = args.optString("nome").trim()
        sensitiveGate(
            key = "fechar_aplicativo:$name",
            description = "fechar aplicativo" +
                if (name.isNotBlank()) " $name" else "",
            confirmedArg = args.optBoolean("confirmado", false)
        )?.let { return it }
        try {
            svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS)
        } catch (_: Exception) {
        }
        Thread.sleep(1100)
        val (width, height) = screenSize()
        val card = if (name.isNotBlank()) findNode(name) else null
        if (name.isNotBlank() && card == null) {
            return result(
                false,
                "Abri os recentes, mas não achei o cartão do \"$name\". " +
                    "Veja os itens e diga o que apareceu.",
                screenSummary()
            )
        }
        val cx = card?.bounds?.centerX()?.toFloat() ?: width / 2f
        val cy = card?.bounds?.centerY()?.toFloat() ?: height / 2f
        val path = Path().apply {
            moveTo(cx, cy)
            lineTo(cx, height * 0.08f)
        }
        val ok = gesture(path, 420)
        Thread.sleep(900)
        return result(
            ok,
            if (ok) {
                "Fechei o aplicativo" +
                    (if (name.isNotBlank()) " $name" else "") +
                    " pelos recentes (sem forçar parada)."
            } else {
                "Não consegui fechar pelos recentes. O usuário pode " +
                    "arrastar o cartão para cima ele mesmo."
            },
            screenSummary()
        )
    }

    private fun clearNotifications(args: JSONObject): JSONObject {
        val svc = service() ?: return notEnabledResult()
        sensitiveGate(
            key = "limpar_notificacoes",
            description = "limpar notificacoes",
            confirmedArg = args.optBoolean("confirmado", false)
        )?.let { return it }
        try {
            svc.performGlobalAction(
                AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS
            )
        } catch (_: Exception) {
        }
        Thread.sleep(1000)
        val button = listOf(
            "Limpar tudo", "Limpar todas", "Limpar", "Apagar tudo"
        ).firstNotNullOfOrNull { findNode(it) }
            ?: return result(
                false,
                "Abri as notificações, mas não achei botão de limpar " +
                    "(pode não haver notificação). Veja a tela abaixo.",
                screenSummary()
            )
        var ok = try {
            button.node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        } catch (_: Exception) {
            false
        }
        if (!ok) {
            ok = tapAt(
                button.bounds.centerX(), button.bounds.centerY(), false
            )
        }
        Thread.sleep(800)
        return result(
            ok,
            if (ok) "Limpei as notificações."
            else "Achei o botão, mas não consegui tocar nele.",
            screenSummary()
        )
    }

    private fun takeScreenshot(context: Context): JSONObject {
        val svc = service() ?: return notEnabledResult()
        if (Build.VERSION.SDK_INT < 30) {
            return result(
                false,
                "Captura de tela pelo controle precisa de Android 11 " +
                    "ou mais novo neste aparelho.",
                screenSummary()
            )
        }
        val latch = CountDownLatch(1)
        var savedPath: String? = null
        var failure: String? = null
        try {
            svc.takeScreenshot(
                Display.DEFAULT_DISPLAY,
                context.mainExecutor,
                object : AccessibilityService.TakeScreenshotCallback {
                    override fun onSuccess(
                        screenshot: AccessibilityService.ScreenshotResult
                    ) {
                        try {
                            val bitmap = Bitmap.wrapHardwareBuffer(
                                screenshot.hardwareBuffer,
                                screenshot.colorSpace
                            )?.copy(Bitmap.Config.ARGB_8888, false)
                            screenshot.hardwareBuffer.close()
                            if (bitmap == null) {
                                failure = "imagem vazia"
                            } else {
                                val dir = File(
                                    context.filesDir, "screenshots"
                                ).apply { mkdirs() }
                                val file = File(
                                    dir,
                                    "captura-${System.currentTimeMillis()}.png"
                                )
                                FileOutputStream(file).use { out ->
                                    bitmap.compress(
                                        Bitmap.CompressFormat.PNG, 100, out
                                    )
                                }
                                savedPath = file.absolutePath
                            }
                        } catch (e: Exception) {
                            failure = e.message ?: "erro ao salvar"
                        }
                        latch.countDown()
                    }

                    override fun onFailure(errorCode: Int) {
                        failure = "código $errorCode"
                        latch.countDown()
                    }
                }
            )
        } catch (e: Exception) {
            failure = e.message ?: "erro"
            latch.countDown()
        }
        latch.await(6, TimeUnit.SECONDS)
        val path = savedPath
        return if (path != null) {
            try {
                onScreenshot?.invoke(path)
            } catch (_: Exception) {
            }
            result(
                true,
                "Capturei a tela e coloquei a imagem na conversa do Chat.",
                screenSummary(),
                JSONObject().put("captura", path)
            )
        } else {
            result(
                false,
                "O Android bloqueou a captura de tela" +
                    (failure?.let { " ($it)" } ?: "") +
                    " — comum em tela de banco/senha. Diga ao usuário " +
                    "de forma breve.",
                screenSummary()
            )
        }
    }

    private fun lockScreen(): JSONObject {
        val svc = service() ?: return notEnabledResult()
        if (Build.VERSION.SDK_INT < 28) {
            return result(
                false,
                "Bloquear a tela pelo controle não é possível neste " +
                    "Android antigo; o usuário pode apertar o botão " +
                    "de energia.",
                screenSummary()
            )
        }
        val ok = try {
            svc.performGlobalAction(
                AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN
            )
        } catch (_: Exception) {
            false
        }
        return result(
            ok,
            if (ok) "Tela bloqueada."
            else "Não consegui bloquear a tela.",
            if (ok) null else screenSummary()
        )
    }

    private fun openLink(context: Context, url: String): JSONObject {
        val clean = url.trim()
        if (!clean.startsWith("http://") && !clean.startsWith("https://")) {
            return result(
                false,
                "Endereço \"$url\" não parece um link completo.",
                screenSummary()
            )
        }
        return try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(clean)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            Thread.sleep(1500)
            result(
                true,
                "Abri o link. Para voltar, use acao_global voltar " +
                    "ou voltar_chamada.",
                screenSummary()
            )
        } catch (e: Exception) {
            result(
                false,
                "Não consegui abrir o link: ${e.message ?: "erro"}.",
                screenSummary()
            )
        }
    }

    /**
     * Navegação dentro do próprio Chat (v2.9): traz o aplicativo
     * para a frente e pede para a tela executar o destino. Não
     * depende da acessibilidade.
     */
    private fun navigateApp(context: Context, destino: String): JSONObject {
        val handler = onAppNavigation ?: return result(
            false,
            "Não consegui mexer no aplicativo agora. Peça para ele " +
                "abrir o Chat e tentar de novo."
        )
        try {
            val intent = context.packageManager
                .getLaunchIntentForPackage(context.packageName)
            if (intent != null) {
                intent.addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
                context.startActivity(intent)
            }
        } catch (_: Exception) {
        }
        Thread.sleep(500)
        val done = try {
            handler(destino.trim())
        } catch (e: Exception) {
            "Não consegui fazer isso no aplicativo: " +
                (e.message ?: "erro") + "."
        }
        val failed = done.startsWith("Não achei") ||
            done.startsWith("Não conheço") ||
            done.startsWith("Não há chamada") ||
            done.startsWith("A lista está vazia") ||
            done.contains("está desligado") ||
            done.startsWith("Não consegui")
        return result(!failed, done, screenSummary())
    }

    private fun backToCall(context: Context): JSONObject {
        return try {
            val intent = context.packageManager
                .getLaunchIntentForPackage(context.packageName)
                ?: return result(
                    false, "Não consegui voltar ao Chat.", screenSummary()
                )
            intent.action = "com.cysarnujon.chat.SHOW_CALL"
            intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
            context.startActivity(intent)
            Thread.sleep(900)
            result(true, "Voltei para a chamada no Chat.", screenSummary())
        } catch (e: Exception) {
            result(
                false,
                "Não consegui voltar ao Chat: ${e.message ?: "erro"}.",
                screenSummary()
            )
        }
    }


    /**
     * Pausar/continuar o vídeo (v3.1 — relato dele testando a
     * v3.0: "pausa"/"pausa o vídeo" falhava procurando um botão
     * escrito "Pausar vídeo" na tela, com o vídeo aberto).
     * Caminho real, sem depender de texto na tela:
     * 1) sessão de mídia ativa (via acesso a notificações, que
     *    ele já pode ter liberado) — pausa/play e confere o
     *    estado;
     * 2) tecla de mídia do Android (MEDIA_PAUSE/MEDIA_PLAY);
     * 3) só no YouTube e só se ainda não mudou: toque no centro
     *    do vídeo, conferindo depois de cada toque.
     * Sem nada tocando, diz curto que não há vídeo tocando —
     * sem tocar aleatório em outro item.
     */
    private fun mediaControl(
        context: Context, acaoRaw: String
    ): JSONObject {
        val acao = normalize(acaoRaw).replace(' ', '_')
        val audio = context.getSystemService(AudioManager::class.java)
        fun musicActive(): Boolean = try {
            audio?.isMusicActive == true
        } catch (_: Exception) {
            false
        }
        fun controllers(): List<android.media.session.MediaController> =
            try {
                val manager = context.getSystemService(
                    MediaSessionManager::class.java
                )
                manager?.getActiveSessions(
                    ComponentName(
                        context, ChatNotificationListener::class.java
                    )
                ).orEmpty()
            } catch (_: Exception) {
                emptyList()
            }
        fun stateOf(
            c: android.media.session.MediaController
        ): Int = try {
            c.playbackState?.state ?: PlaybackState.STATE_NONE
        } catch (_: Exception) {
            PlaybackState.STATE_NONE
        }
        fun isPlayingState(state: Int): Boolean =
            state == PlaybackState.STATE_PLAYING ||
                state == PlaybackState.STATE_BUFFERING ||
                state == PlaybackState.STATE_FAST_FORWARDING ||
                state == PlaybackState.STATE_REWINDING
        fun dispatchKey(keyCode: Int) {
            try {
                audio?.dispatchMediaKeyEvent(
                    KeyEvent(KeyEvent.ACTION_DOWN, keyCode)
                )
                audio?.dispatchMediaKeyEvent(
                    KeyEvent(KeyEvent.ACTION_UP, keyCode)
                )
            } catch (_: Exception) {
            }
        }
        fun foregroundPackage(): String = try {
            service()?.rootInActiveWindow?.packageName
                ?.toString().orEmpty()
        } catch (_: Exception) {
            ""
        }
        // Toque reserva no centro do vídeo do YouTube: em retrato
        // o vídeo fica no topo (16:9 na largura toda); em
        // paisagem, no centro da tela. Confere depois do toque.
        fun tapVideoCenter(): Boolean {
            if ("youtube" !in foregroundPackage()) return false
            val (w, h) = screenSize()
            if (w <= 0 || h <= 0) return false
            val x = w / 2
            val y = if (w > h) h / 2 else (w * 9 / 32).coerceAtLeast(120)
            return tapAt(x, y, longPress = false)
        }
        val sessions = controllers()
        val playing = sessions.firstOrNull { isPlayingState(stateOf(it)) }
        val paused = sessions.firstOrNull {
            stateOf(it) == PlaybackState.STATE_PAUSED
        }
        val wantPause = when (acao) {
            "pausar", "pausa", "pause", "parar_video" -> true
            "continuar", "continua", "play", "retomar",
            "continuar_video" -> false
            "alternar", "pausar_continuar" ->
                playing != null || musicActive()
            else -> return result(
                false,
                "Ação de mídia desconhecida: $acaoRaw. Use " +
                    "pausar, continuar ou alternar.",
                screenSummary()
            )
        }
        if (wantPause) {
            if (playing == null && !musicActive()) {
                return if (paused != null) {
                    result(
                        true, "O vídeo já está pausado.",
                        screenSummary()
                    )
                } else {
                    result(
                        false, "Não há vídeo tocando agora.",
                        screenSummary()
                    )
                }
            }
            try {
                playing?.transportControls?.pause()
            } catch (_: Exception) {
            }
            Thread.sleep(700)
            if (playing != null && !isPlayingState(stateOf(playing))) {
                return result(true, "Pausei o vídeo.", screenSummary())
            }
            if (!musicActive()) {
                return result(true, "Pausei o vídeo.", screenSummary())
            }
            dispatchKey(KeyEvent.KEYCODE_MEDIA_PAUSE)
            Thread.sleep(700)
            if (!musicActive() ||
                (playing != null && !isPlayingState(stateOf(playing)))
            ) {
                return result(true, "Pausei o vídeo.", screenSummary())
            }
            repeat(2) {
                if (!tapVideoCenter()) return@repeat
                Thread.sleep(800)
                if (!musicActive()) {
                    return result(
                        true, "Pausei o vídeo.", screenSummary()
                    )
                }
            }
            return result(
                false, "Não achei como pausar o vídeo.",
                screenSummary()
            )
        }
        // Continuar.
        val target = paused ?: sessions.firstOrNull {
            stateOf(it) != PlaybackState.STATE_NONE &&
                stateOf(it) != PlaybackState.STATE_STOPPED
        }
        if (playing != null || (target == null && musicActive())) {
            return result(
                true, "O vídeo já está tocando.", screenSummary()
            )
        }
        try {
            target?.transportControls?.play()
        } catch (_: Exception) {
        }
        Thread.sleep(700)
        if ((target != null && isPlayingState(stateOf(target))) ||
            musicActive()
        ) {
            return result(
                true, "Continuei o vídeo.", screenSummary()
            )
        }
        dispatchKey(KeyEvent.KEYCODE_MEDIA_PLAY)
        Thread.sleep(800)
        if (musicActive() ||
            controllers().any { isPlayingState(stateOf(it)) }
        ) {
            return result(
                true, "Continuei o vídeo.", screenSummary()
            )
        }
        if (tapVideoCenter()) {
            Thread.sleep(900)
            if (musicActive() ||
                controllers().any { isPlayingState(stateOf(it)) }
            ) {
                return result(
                    true, "Continuei o vídeo.", screenSummary()
                )
            }
        }
        return result(
            false, "Não achei vídeo para continuar.",
            screenSummary()
        )
    }

    /** Atalhos prontos (v2.7): intenções diretas do Android. */
    private fun shortcut(context: Context, args: JSONObject): JSONObject {
        val name = normalize(args.optString("nome").trim())
            .replace(' ', '_')
        val text = args.optString("texto").trim()
        fun launch(intent: Intent, done: String): JSONObject = try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            Thread.sleep(1300)
            result(true, done, screenSummary())
        } catch (e: Exception) {
            result(
                false,
                "Não consegui fazer o atalho $name. " +
                    "Ofereça fazer tocando na tela.",
                screenSummary()
            )
        }
        return when (name) {
            "alarme" -> {
                val hour = args.optInt("hora", -1)
                val minute = args.optInt("minuto", 0)
                    .coerceIn(0, 59)
                if (hour !in 0..23) {
                    result(
                        false,
                        "Faltou a hora do alarme. Pergunte que horas.",
                        screenSummary()
                    )
                } else {
                    // v3.1: permissão SET_ALARM declarada no
                    // manifesto e SKIP_UI=true para criar direto
                    // no relógio (antes: Permission Denial do
                    // DeskClock, relato dele na v3.0).
                    val label = text.ifBlank { "Alarme" }
                    val time = "%02d:%02d".format(hour, minute)
                    try {
                        val intent = Intent(
                            AlarmClock.ACTION_SET_ALARM
                        )
                            .putExtra(AlarmClock.EXTRA_HOUR, hour)
                            .putExtra(
                                AlarmClock.EXTRA_MINUTES, minute
                            )
                            .putExtra(
                                AlarmClock.EXTRA_MESSAGE, label
                            )
                            .putExtra(
                                AlarmClock.EXTRA_SKIP_UI, true
                            )
                            .addFlags(
                                Intent.FLAG_ACTIVITY_NEW_TASK
                            )
                        context.startActivity(intent)
                        Thread.sleep(1200)
                        result(
                            true,
                            "Alarme criado no relógio para as " +
                                "$time" +
                                if (text.isNotBlank()) {
                                    ": $label."
                                } else {
                                    "."
                                },
                            screenSummary()
                        )
                    } catch (_: Exception) {
                        // Reserva honesta: o relógio recusou —
                        // cria lembrete interno na mesma hora e
                        // abre a tela de alarmes, dizendo claro
                        // que o alarme do relógio NÃO foi criado.
                        val reminder = ReminderReceiver.schedule(
                            context, label, 0, hour, minute
                        )
                        val openedClock = try {
                            context.startActivity(
                                Intent(
                                    AlarmClock.ACTION_SHOW_ALARMS
                                ).addFlags(
                                    Intent.FLAG_ACTIVITY_NEW_TASK
                                )
                            )
                            Thread.sleep(1000)
                            true
                        } catch (_: Exception) {
                            false
                        }
                        val reminderOk =
                            reminder.startsWith("Lembrete criado")
                        if (reminderOk || openedClock) {
                            result(
                                true,
                                "O relógio recusou criar o " +
                                    "alarme direto, então o " +
                                    "alarme do relógio não foi " +
                                    "criado. " +
                                    if (reminderOk) {
                                        "Criei um lembrete do " +
                                            "Chat para as $time " +
                                            "no lugar. "
                                    } else {
                                        ""
                                    } +
                                    if (openedClock) {
                                        "Abri a tela de alarmes " +
                                            "do relógio para você " +
                                            "criar lá se quiser."
                                    } else {
                                        ""
                                    },
                                screenSummary()
                            )
                        } else {
                            result(
                                false,
                                "O relógio recusou criar o alarme.",
                                screenSummary()
                            )
                        }
                    }
                }
            }
            "lembrete", "anotacao", "nota" -> launch(
                Intent(Intent.ACTION_SEND)
                    .setType("text/plain")
                    .putExtra(
                        Intent.EXTRA_SUBJECT,
                        if (name == "lembrete") "Lembrete" else "Anotação"
                    )
                    .putExtra(Intent.EXTRA_TEXT, text),
                "Abri para salvar " +
                    (if (name == "lembrete") "o lembrete" else "a anotação") +
                    ": escolha o aplicativo de notas na tela e confirme."
            )
            "camera", "foto" -> launch(
                Intent(MediaStore.ACTION_IMAGE_CAPTURE),
                "Abri a câmera. Para tirar a foto, toque no botão de " +
                    "fotografar pelo nome/descrição dele."
            )
            "galeria", "fotos" -> {
                val opened = openApp(context, "Galeria")
                if (opened.optBoolean("ok")) opened
                else launch(
                    Intent(
                        Intent.ACTION_VIEW,
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    ),
                    "Abri a galeria de fotos."
                )
            }
            "mapa", "rota", "endereco" -> {
                if (text.isBlank()) {
                    result(
                        false,
                        "Faltou o endereço/lugar do mapa. Pergunte qual é.",
                        screenSummary()
                    )
                } else {
                    launch(
                        Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse(
                                "geo:0,0?q=" + Uri.encode(text)
                            )
                        ),
                        "Abri o mapa procurando \"$text\". Para a rota, " +
                            "toque em Rotas/Direções na tela."
                    )
                }
            }
            "wifi", "wi-fi" -> launch(
                Intent(Settings.ACTION_WIFI_SETTINGS),
                "Abri as configurações de Wi-Fi. Ligar/desligar é " +
                    "tocando na chavinha da tela; confirme antes de " +
                    "desligar a conexão."
            )
            "bluetooth" -> launch(
                Intent(Settings.ACTION_BLUETOOTH_SETTINGS),
                "Abri as configurações de Bluetooth; confirme antes " +
                    "de desligar."
            )
            "modo_aviao", "aviao" -> {
                sensitiveGate(
                    key = "modo_aviao",
                    description = "modo aviao",
                    confirmedArg = args.optBoolean("confirmado", false)
                )?.let { return it }
                launch(
                    Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS),
                    "Abri a tela do modo avião para ligar/desligar " +
                        "na chavinha."
                )
            }
            "brilho", "tela" -> launch(
                Intent(Settings.ACTION_DISPLAY_SETTINGS),
                "Abri as configurações de tela/brilho; ajuste o " +
                    "controle deslizante arrastando ou peça ao usuário."
            )
            "configuracoes", "ajustes" -> launch(
                Intent(Settings.ACTION_SETTINGS),
                "Abri as Configurações do Android."
            )
            else -> result(
                false,
                "Atalho \"$name\" não existe. Atalhos: alarme, " +
                    "lembrete, anotacao, camera, galeria, mapa, wifi, " +
                    "bluetooth, modo_aviao, brilho, configuracoes. " +
                    "WhatsApp/vídeo/preço/traduzir são feitos com as " +
                    "outras ferramentas.",
                screenSummary()
            )
        }
    }

}
