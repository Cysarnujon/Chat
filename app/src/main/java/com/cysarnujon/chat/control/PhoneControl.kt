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
import com.cysarnujon.chat.data.VaultAccess
import com.cysarnujon.chat.update.Updater
import com.cysarnujon.chat.LearningDiary
import com.cysarnujon.chat.net.WebSearch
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

    /**
     * Linha de entendimento (v3.2): uma linha na tela da chamada
     * com o que ela entendeu/vai fazer, para ele corrigir falando
     * ("não, o outro") antes ou logo depois da ação.
     */
    @Volatile
    var onUnderstandingChange: ((String) -> Unit)? = null

    /**
     * Ação executada (v3.6): entra expansível na conversa,
     * com o detalhe guardado para ele tocar e ver o que
     * ela pediu, leu, buscou, achou ou o motivo do erro
     * (v3.23.27). Detalhe sem segredo.
     */
    @Volatile
    var onActionLog: ((String, String) -> Unit)? = null

    /** Confirmação sensível pendente (v3.6): botões Sim/Não. */
    @Volatile
    var onConfirmationNeeded: ((String) -> Unit)? = null

    /** Ela desligar a própria chamada (v3.16). */
    var onEndCallRequested: (() -> Unit)? = null

    /** Modo da chamada escolhido pelo modelo (lista 7). */
    @Volatile
    var onCallMode: ((String) -> String)? = null

    /** Pesquisa comum escolhida pelo modelo (lista 7). */
    @Volatile
    var onWebSearch: ((String, Boolean, Boolean) -> JSONObject)? = null

    /** Catálogo real de comandos, montado pela tela principal. */
    @Volatile
    var onCommandsCatalog: (() -> String)? = null

    /**
     * Proposta de agente novo aguardando o "Sim" dele (Lista 3,
     * item 6): só salva exatamente o que foi proposto/conferido.
     */
    @Volatile
    private var pendingAgentProposal: JSONObject? = null

    /** Ele recusou a proposta: nada é salvo. */
    fun cancelAgentProposal() {
        pendingAgentProposal = null
        if (pendingSensitiveKey?.startsWith("criar_agente") == true) {
            pendingSensitiveKey = null
            pendingSensitiveAt = 0L
            userConfirmed.set(false)
        }
    }


    // ---- Lista 4 (v3.20): iniciativa, segundo plano e cia. ----

    /** Ferramentas da Lista 4 (sem verificação por tela). */
    private val lista4ToolNames = setOf(
        "tarefa_segundo_plano", "registrar_iniciativa",
        "resumo_do_dia", "propor_habilidade",
        "propor_correcao_habilidade", "plano_tarefa",
        "pesquisa_profunda", "buscar_conversas",
        "foco_pesquisa",
        "organizar_topicos",
        // Lista 5: rede/GitHub, sem verificação por tela.
        "github_ler", "github_propor_correcao",
        "github_enviar_correcao",
        "github_criar_branch", "github_escrever_arquivo",
        "github_editar_arquivo", "github_abrir_pr",
        "github_status_pr", "github_aguardar_actions",
        "github_mesclar_pr"
    )

    /**
     * Tarefa em segundo plano / iniciativa registrada (itens 1
     * e 2): a tela principal registra aqui quem executa de
     * verdade e avisa quando terminar. Recebe (título, detalhe);
     * iniciativa vem marcada com "[iniciativa] " no detalhe.
     * Sem callback, a tarefa fica só registrada como pendente
     * na fila (Lista4) e ela diz isso com honestidade.
     */
    @Volatile
    var onBackgroundTask: ((String, String) -> Unit)? = null

    /**
     * Resumo do dia (item 3): a tela principal monta o texto
     * (combinado, pendente, já avançado). Sem callback ou com
     * texto vazio, a ferramenta devolve erro honesto.
     */
    @Volatile
    var onDailySummary: (() -> String)? = null

    /**
     * Salvar habilidade proposta e confirmada (item 5):
     * (nome, conteúdo) -> mensagem para ela contar. Duplicado é
     * decisão de quem salva: devolva mensagem começando com
     * "Erro:" e nada é dado como salvo.
     */
    @Volatile
    var onSaveSkill: ((String, String) -> String)? = null

    /**
     * Corrigir habilidade existente (item 5): mesmo contrato do
     * [onSaveSkill], substituindo a atual. Se não for
     * registrado, a correção usa o [onSaveSkill].
     */
    @Volatile
    var onCorrectSkill: ((String, String) -> String)? = null

    /**
     * Buscar em conversas antigas (item 16): (consulta) ->
     * trechos com data, para ela responder citando quando foi.
     * Sem callback ou texto vazio, erro honesto.
     */
    @Volatile
    var onSearchConversations: ((String) -> String)? = null

    /**
     * Organizar tópicos (item 17): a tela principal roda o
     * organizador e devolve a mensagem do que fez/começou.
     * Sem callback ou texto vazio, erro honesto.
     */
    @Volatile
    var onOrganizeTopics: ((String) -> String)? = null

    /** Proposta de habilidade aguardando o "Sim" dele. */
    @Volatile
    private var pendingSkillProposal: JSONObject? = null

    /** Ele recusou a proposta de habilidade: nada é salvo. */
    fun cancelSkillProposal() {
        pendingSkillProposal = null
        val key = pendingSensitiveKey
        if (key != null && (key.startsWith("propor_habilidade") ||
                key.startsWith("propor_correcao_habilidade"))
        ) {
            pendingSensitiveKey = null
            pendingSensitiveAt = 0L
            userConfirmed.set(false)
        }
    }

    /** Ele recusou a correção do GitHub: nada é enviado. */
    fun cancelGithubProposal() {
        GithubTools.cancelPendingProposal()
        if (pendingSensitiveKey?.startsWith(
                "github_enviar_correcao"
            ) == true
        ) {
            pendingSensitiveKey = null
            pendingSensitiveAt = 0L
            userConfirmed.set(false)
        }
        armGithubProposal()
    }

    /**
     * Arma a próxima proposta da fila (v3.23.29),
     * sem o sim expirar: ela fica aguardando a vez.
     */
    fun armGithubProposal() {
        val key = GithubTools.pendingProposalKey()
        if (key != null) {
            pendingSensitiveKey = key
            pendingSensitiveAt =
                System.currentTimeMillis()
            userConfirmed.set(false)
        }
    }

    @Volatile
    var understandingLine: String = ""
        private set

    fun setUnderstanding(line: String) {
        understandingLine = line.trim().take(140)
        try {
            onUnderstandingChange?.invoke(understandingLine)
        } catch (_: Exception) {
        }
    }

    // Contexto da tela/tarefa (v3.2): último alvo, última ação e
    // itens numerados da última leitura, para resolver "esse
    // aqui", "o de cima", "o outro" e não agir no item errado.
    @Volatile private var lastTargetLabel: String = ""
    @Volatile private var lastTargetNumber: Int = 0
    @Volatile private var lastActionLabel: String = ""
    @Volatile private var lastScreenPackage: String = ""
    @Volatile private var lastScreenLabels: List<String> = emptyList()

    /** Inverso conhecido da última ação (desfazer de verdade). */
    private data class UndoAction(
        val description: String,
        val tool: String,
        val args: JSONObject
    )
    @Volatile private var lastUndo: UndoAction? = null

    fun lastTargetText(): String = lastTargetLabel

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

    /**
     * Uso compartilhado (v3.14, pedido dele): ele tocar na
     * tela/mexer em alguma coisa NÃO pausa ela. Os dois usam
     * o espaço juntos sem interferir: ela percebe que ele
     * mexeu, confere a tela de novo e continua a tarefa se
     * adaptando, sem anunciar pausa e sem exigir
     * "continuar". Só "espere"/"para!" curto para na hora.
     * (Antes, v3.4–v3.13, o toque dele pausava o controle.)
     */
    @Volatile private var userTouchedAt = 0L
    @Volatile private var userTouchInfo = ""

    /** Ele mexeu na tela depois da última ação dela? */
    fun userTouchedSince(atMs: Long): Boolean =
        userTouchedAt > atMs

    /**
     * Modo ensinar (v3.4): ele tocou na tela depois do passo
     * mostrado — a chamada confere a tela e mostra o próximo.
     */
    @Volatile
    var onTeachTouch: (() -> Unit)? = null

    /** Pacote da tela da frente agora (visão não captura o Chat). */
    fun currentPackage(): String = try {
        service()?.rootInActiveWindow?.packageName?.toString()
            .orEmpty()
    } catch (_: Exception) {
        ""
    }

    // Autorrolagem lenta (v2.7): roda em segundo plano enquanto a
    // chamada continua; "para"/"espere"/toque do usuário pausa.
    @Volatile private var autoScrollThread: Thread? = null
    @Volatile private var autoScrollPaused = false
    @Volatile private var autoScrollSpeed = "lenta"
    @Volatile private var autoScrollReading = false
    @Volatile private var autoScrollUp = false
    @Volatile private var autoScrollUntil: String? = null
    @Volatile private var lastGestureAt = 0L

    /**
     * Ações próprias recentes (v3.5): cada toque/gesto/ação de
     * acessibilidade que ELA faz é registrado aqui com alvo e
     * janela, para a pausa por toque nunca disparar com o toque
     * dela mesma. Na v3.4 só o gesto injetado era marcado
     * (lastGestureAt, 1,5s); o toque principal, feito com
     * performAction(ACTION_CLICK), não era marcado — o evento
     * TYPE_VIEW_CLICKED chegava, ela achava que era ele
     * retomando o controle, pausava e não terminava o pedido
     * (bug relatado no aparelho em 2026-12-24).
     */
    private data class OwnAction(
        val bounds: Rect?,
        val label: String,
        val until: Long
    )
    private val ownActions =
        java.util.Collections.synchronizedList(mutableListOf<OwnAction>())

    /** Marca uma ação dela: eventos dela não pausam (v3.5). */
    fun markOwnAction(
        bounds: Rect? = null,
        label: String = "",
        windowMs: Long = 6_000L
    ) {
        lastGestureAt = System.currentTimeMillis()
        synchronized(ownActions) {
            val now = System.currentTimeMillis()
            ownActions.removeAll { it.until < now }
            ownActions.add(
                OwnAction(
                    bounds?.let { Rect(it) }, normalize(label),
                    now + windowMs
                )
            )
            while (ownActions.size > 24) ownActions.removeAt(0)
        }
    }

    /** Limpa o registro (modo ensinar: o toque é dele). */
    fun clearOwnActions() {
        synchronized(ownActions) { ownActions.clear() }
        lastGestureAt = 0L
    }

    /**
     * O evento de toque veio de uma ação dela? Casa por alvo:
     * retângulos que se sobrepõem/tocam, ponto dela dentro do
     * item do evento, ou mesmo rótulo. Evento sem alvo conhecido
     * dentro da janela de uma ação dela também é dela (preferir
     * não pausar errado e travar a tarefa); evento com alvo
     * longe de tudo que ela fez é dele e pausa na hora.
     */
    private fun isOwnTouchEvent(
        eventBounds: Rect?,
        eventLabel: String
    ): Boolean {
        val now = System.currentTimeMillis()
        val label = normalize(eventLabel)
        synchronized(ownActions) {
            ownActions.removeAll { it.until < now }
            if (ownActions.isEmpty()) {
                return now - lastGestureAt < 1500
            }
            for (own in ownActions) {
                if (label.isNotBlank() && own.label.isNotBlank() &&
                    (label == own.label ||
                        label.contains(own.label) ||
                        own.label.contains(label))
                ) {
                    return true
                }
                val ob = own.bounds
                if (ob != null && eventBounds != null &&
                    !eventBounds.isEmpty
                ) {
                    val expanded = Rect(eventBounds).apply {
                        inset(-24, -24)
                    }
                    if (Rect.intersects(ob, expanded) ||
                        expanded.contains(ob.centerX(), ob.centerY()) ||
                        ob.contains(
                            eventBounds.centerX(),
                            eventBounds.centerY()
                        )
                    ) {
                        return true
                    }
                }
            }
            // Sem alvo no evento (toque fora da bolinha, início
            // de toque sem nó): dentro da janela dela, é dela.
            if (eventBounds == null || eventBounds.isEmpty) {
                return true
            }
            // Alvo conhecido e longe de tudo que ela fez: é ele,
            // a menos que a ação dela seja genérica (sem alvo,
            // ex.: ação global) e bem recente.
            return ownActions.any {
                it.bounds == null && it.label.isBlank() &&
                    it.until - now > 3_500L
            }
        }
    }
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

    /**
     * Correção dele (v3.2): "não, o outro", "não foi esse",
     * "você salvou errado", "não fez isso". Ela aceita, desfaz
     * o errado quando der e tenta de novo — sem insistir.
     */
    fun isCorrectionCommand(spoken: String): Boolean {
        val text = cleanWords(spoken)
        return Regex(
            "^(nao,? )?(o outro|a outra|esse nao|essa nao|" +
                "nao foi esse|nao foi essa|nao e esse|nao e essa|" +
                "errado|ta errado|esta errado|fez errado|" +
                "salvou errado|voce errou|nao fez isso|" +
                "voce nao fez|nao salvou|nao era esse|" +
                "nao era essa|o de cima|o de baixo|" +
                "era o outro|era a outra)\b"
        ).containsMatchIn(text) ||
            Regex(
                "\\b(nao foi esse|nao era esse|salvou o errado|" +
                    "salvou errado|fez errado|voce nao fez isso|" +
                    "nao, o outro|nao o outro)\\b"
            ).containsMatchIn(text)
    }

    /**
     * Ele corrigiu: registra no Não consegui (aprender com o
     * erro) e devolve a instrução para a IA aceitar/desfazer/
     * tentar de novo no item certo.
     */
    fun noteCorrection(spoken: String): String {
        val ctx = appContext
        if (ctx != null) {
            FailureLog.record(
                ctx,
                lastRequest.ifBlank { spoken },
                "Agiu no item errado e ele corrigiu: " +
                    spoken.trim().take(80)
            )
        }
        pendingFailures.clear()
        val undoHint =
            "Tente de novo no item certo que ele nomeou."
        return "[Mensagem do aplicativo: o usuário CORRIGIU " +
            "você (\"$spoken\"). Aceite na hora, sem discutir " +
            "nem insistir que fez certo. Peça desculpa curto, " +
            undoHint + " Só diga que fez depois de conferir o " +
            "resultado.]"
    }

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
        lastTargetLabel = ""
        lastTargetNumber = 0
        lastActionLabel = ""
        lastScreenPackage = ""
        lastScreenLabels = emptyList()
        lastUndo = null
        setUnderstanding("")
        ScreenMarkers.hide()
        ScreenVision.hideIndicator()
        stopAutoScroll()
        steps.set(0)
        stopped.set(false)
        pendingSensitiveKey = null
        pendingSensitiveAt = 0L
        userConfirmed.set(false)
        pendingSkillProposal = null
        lastActionAt = 0L
        setControlling(false, "")
    }

    /**
     * Para o controle do celular na hora.
     *
     * [armLock] = true (padrão): foi ELE quem disse "para" numa tarefa —
     * a trava fica armada e nenhuma ação nova executa até o próximo
     * pedido dele.
     * [armLock] = false (v3.23.39): fim de chamada ou botão Parar do
     * chat. Encerra o que está rodando e DESARMA a trava, porque
     * desligar a chamada (ou parar de gerar a resposta) não é o mesmo
     * que ele pedir "para" numa tarefa: o próximo pedido digitado no
     * chat tem que executar normalmente.
     */
    fun stop(armLock: Boolean = true) {
        // Parada pedida por ele não é falha: não registra.
        ScreenMarkers.hide()
        ScreenVision.hideIndicator()
        pendingFailures.clear()
        stopAutoScroll()
        stopped.set(armLock)
        pendingSensitiveKey = null
        pendingSensitiveAt = 0L
        userConfirmed.set(false)
        pendingSkillProposal = null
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
     * Comando negado (v3.3 — exemplo dele: "não pesquise isso"
     * e ela pesquisava "isso"). O "não" antes da palavra de
     * comando cancela AQUELA ação: ela entende a frase inteira,
     * não dispara pela palavra isolada. Devolve o verbo negado
     * normalizado, ou null. "Não, o outro"/"não foi esse" é
     * correção (isCorrectionCommand), não negação de comando.
     */
    fun negatedCommandVerb(spoken: String): String? {
        if (isCorrectionCommand(spoken)) return null
        val text = cleanWords(spoken)
        val verbs = "pesquise|pesquisar|pesquisa|procure|procurar|" +
            "busque|buscar|abra|abrir|abre|salve|salvar|salva|" +
            "toque|tocar|clique|clicar|apague|apagar|exclua|" +
            "excluir|envie|enviar|mande|mandar|ligue|ligar|" +
            "desligue|desligar|role|rolar|escreva|escrever|" +
            "digite|digitar|pause|pausar|continue|continuar|" +
            "feche|fechar|entre|entrar|volte|voltar|comente|" +
            "comentar|curta|gostei|inscreva|inscrever"
        val match = Regex(
            "\\bnao (quero que (voce )?|precisa |vai |pode )?" +
                "($verbs)\\b"
        ).find(text) ?: Regex(
            "\\bsem (pesquisar|procurar|buscar|abrir|salvar|" +
                "tocar|apagar|enviar|rolar|escrever)\\b"
        ).find(text) ?: return null
        // "não pesquise isso, pesquisa aquilo": o pedido positivo
        // depois da vírgula/mas vale — não é negação do todo.
        val after = text.substring(match.range.last + 1)
        if (Regex("\\b(mas|agora|entao)\\b.*\\b($verbs)\\b")
                .containsMatchIn(after)
        ) return null
        return match.groupValues.lastOrNull { it.isNotBlank() }
    }

    /** A fala nega este tipo de ação? (v3.3) */
    fun isNegated(spoken: String): Boolean =
        negatedCommandVerb(spoken) != null

    /**
     * A ferramenta pedida é justamente a ação que ele negou
     * na última fala? (v3.3) O aplicativo recusa executar —
     * não depende só de o modelo obedecer à instrução.
     */
    private fun negatedToolBlock(
        name: String,
        args: JSONObject
    ): String? {
        val verb = negatedCommandVerb(lastRequest) ?: return null
        val label = normalize(args.optString("texto"))
        val destino = normalize(args.optString("destino"))
        val blocked = when {
            verb.startsWith("pesquis") || verb.startsWith("procur") ||
                verb.startsWith("busc") ->
                name in setOf("abrir_link", "pesquisar_internet")
            verb.startsWith("abr") || verb.startsWith("entr") ->
                name in setOf(
                    "abrir_aplicativo", "abrir_gaveta", "abrir_link",
                    "navegar_app"
                )
            verb.startsWith("toc") || verb.startsWith("clic") ->
                name in setOf("tocar", "tocar_longo")
            verb.startsWith("apag") || verb.startsWith("exclu") ->
                (name in setOf("tocar", "tocar_longo") &&
                    ("apagar" in label || "excluir" in label ||
                        "remover" in label)) ||
                    destino.startsWith("apagar_conversa")
            verb.startsWith("salv") ->
                name in setOf("tocar", "tocar_longo") &&
                    ("salvar" in label ||
                        "assistir mais tarde" in label)
            verb.startsWith("envi") || verb.startsWith("mand") ->
                name == "mandar_email_trevor" ||
                    (name == "escrever" &&
                        args.optBoolean("enviar", false))
            verb.startsWith("rol") ->
                name in setOf(
                    "deslizar", "autorrolagem", "rolar_ate_texto",
                    "topo_fim"
                )
            verb.startsWith("escrev") || verb.startsWith("digit") ->
                name in setOf("escrever", "escrever_nota")
            verb.startsWith("paus") ->
                name == "controlar_midia" &&
                    normalize(args.optString("acao")) == "pausar"
            verb.startsWith("continu") ->
                name == "controlar_midia" &&
                    normalize(args.optString("acao")) == "continuar"
            verb.startsWith("fech") ->
                name == "fechar_aplicativo"
            verb.startsWith("volt") ->
                name == "acao_global" &&
                    normalize(args.optString("acao")) == "voltar"
            verb.startsWith("coment") ->
                name in setOf("tocar", "escrever") &&
                    "coment" in label
            verb.startsWith("inscrev") || verb == "gostei" ||
                verb.startsWith("curt") ->
                name in setOf("tocar", "tocar_longo") &&
                    ("inscrev" in label || "gostei" in label)
            verb.startsWith("lig") || verb.startsWith("deslig") ->
                name == "atalho"
            else -> false
        }
        return if (blocked) verb else null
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
     * Toque do usuário fora da bolinha: uso compartilhado
     * (v3.14) — não pausa nada, só registra que ele mexeu
     * para ela se adaptar conferindo a tela.
     */
    fun noteOutsideTouch() {
        noteUserTouch("")
    }

    /**
     * Ele tocou na tela (v3.14): NÃO pausa. Registra o toque
     * (para a próxima ação dela saber que a tela pode ter
     * mudado e conferir antes de agir) e segue. No modo
     * ensinar, o toque dele continua sendo o passo feito:
     * avisa para mostrar o próximo. Toque dela mesma não
     * conta como toque dele.
     */
    fun noteUserTouch(
        pkg: String,
        eventBounds: Rect? = null,
        eventLabel: String = ""
    ) {
        val ctx = appContext
        if (pkg.isNotBlank() && ctx != null &&
            pkg == ctx.packageName
        ) {
            return
        }
        if (CallModes.current == CallModes.Mode.ENSINAR) {
            try {
                onTeachTouch?.invoke()
            } catch (_: Exception) {
            }
            return
        }
        if (isOwnTouchEvent(eventBounds, eventLabel)) {
            return
        }
        userTouchedAt = System.currentTimeMillis()
        userTouchInfo = eventLabel.trim().take(60)
    }

    /**
     * Ele mexeu no touchpad da tela do que ela está fazendo
     * (v3.14): também não pausa — uso compartilhado. Só
     * registra; ela cede o cursor naquele instante e
     * continua a tarefa conferindo a tela, sem anunciar
     * pausa nem exigir "continuar".
     */
    fun userTookControl() {
        userTouchedAt = System.currentTimeMillis()
        userTouchInfo = "touchpad"
    }

    /** Libera a trava de parada (ex.: "continuar" saiu do modo). */
    fun clearStopped() {
        stopped.set(false)
    }

    /** Arma confirmação sensível conferida pelo aplicativo. */
    fun markPendingConfirmation(key: String) {
        pendingSensitiveKey = key
        pendingSensitiveAt = System.currentTimeMillis()
        userConfirmed.set(false)
    }

    /** O aplicativo ouviu o Sim dele para a pendência atual? */
    fun confirmationObserved(key: String): Boolean {
        expirePendingSensitive()
        return pendingSensitiveKey == key && userConfirmed.get()
    }

    /** Não dele: pendência sensível cancelada (v3.23.28). */
    fun cancelPendingConfirmation() {
        pendingSensitiveKey = null
        pendingSensitiveAt = 0L
        userConfirmed.set(false)
    }

    fun consumeConfirmation(key: String) {
        if (pendingSensitiveKey == key) {
            pendingSensitiveKey = null
            pendingSensitiveAt = 0L
        }
        userConfirmed.set(false)
    }

    /** Pendência sensível vencida não arma armadilha (v2.9). */
    private fun expirePendingSensitive() {
        // Proposta do GitHub não expira (v3.23.29):
        // fica na fila salva até o sim ou o não dele,
        // só para aquela proposta exata. Mesclar o PR
        // também não expira (v3.23.40): sim atrasado
        // mescla o PR que ele viu, não pede de novo.
        if (pendingSensitiveKey?.startsWith(
                "github_enviar_correcao"
            ) == true ||
            pendingSensitiveKey?.startsWith(
                "github_mesclar_pr"
            ) == true
        ) {
            return
        }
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
        if (pendingSensitiveKey?.startsWith(
                "github_enviar_correcao"
            ) == true && isShortRefusal(spoken)
        ) {
            // Não dele: a proposta guardada é descartada.
            cancelGithubProposal()
            return false
        }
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
        // Comando negado não executa (v3.3): "não abra o
        // YouTube" não é pedido de controle.
        if (isNegated(spoken)) return false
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
                "\\b(nao,? o outro|nao foi esse|nao era esse|" +
                "salvou errado|fez errado|desfaz|desfazer)\\b|" +
                "\\b(troca|muda) (o |a )?(modelo|agente|provedor)\\b|" +
                // v3.8: cursor e notebook.
                "\\b(cursor|notebook|computador)\\b|" +
                "\\b(instala|instalar|desinstala)\\b.*\\b(notebook|computador|programa)\\b|" +
                // v3.16: TV Philips/Google TV (verbo + TV;
                // só mencionar TV no papo não executa).
                "\\b(liga|ligar|desliga|desligar|aumenta|aumentar|" +
                "diminui|diminuir|abaixa|abaixar|sobe|subir|abre|" +
                "abrir|troca|trocar|muda|mudar|coloca|colocar|" +
                "pausa|pausar|aperta|apertar)\\b.*\\b(tv|televisao)\\b|" +
                "\\b(tv|televisao)\\b.*\\b(volume|hdmi|entrada|canal)\\b|" +
                "\\b(volume|hdmi) (da|na|do) (tv|televisao)\\b"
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
        // Desativados (v3.23.30): ferramenta de Controlar
        // celular, Notebook, TV, Comandos ativos e Permissões
        // nem é oferecida ao modelo, com ou sem contexto.
        val filtered = JSONArray()
        for (i in 0 until all.length()) {
            val decl = all.optJSONObject(i) ?: continue
            val toolName = decl.optString("name")
            // v3.23.42: as ferramentas de proposta foram
            // aposentadas — o agente executa na branch e abre
            // PR, nunca fica propondo texto para aprovar.
            val retiredProposal = toolName in setOf(
                "github_propor_correcao", "github_enviar_correcao"
            )
            if (!CommandToggles.isDeactivatedTool(toolName) &&
                !retiredProposal
            ) {
                // v3.23.46: toda ferramenta do GitHub aceita
                // o repositório pela conversa.
                if (toolName.startsWith("github_")) {
                    decl.optJSONObject("parameters")
                        ?.optJSONObject("properties")
                        ?.put(
                            "repositorio",
                            strProp(
                                "Repositório dono/nome, ex.: " +
                                    "Cysarnujon/Chat. Omita para usar " +
                                    "o escolhido em Configurações ou o " +
                                    "já usado nesta tarefa."
                            )
                        )
                }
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
                        "Se houver vários itens iguais/parecidos, o " +
                        "aplicativo RECUSA chutar: passe alvo (título " +
                        "do item que ele nomeou) ou numero (da lista " +
                        "de ver_tela), ou pergunte qual. Sem texto, " +
                        "pode tocar nas coordenadas x/y da tela.",
                    JSONObject()
                        .put("texto", strProp("Texto ou descrição do item"))
                        .put(
                            "alvo",
                            strProp(
                                "Título/nome do item ao qual a ação " +
                                    "pertence (ex.: título do vídeo " +
                                    "que ele nomeou). Obrigatório " +
                                    "quando o botão é genérico " +
                                    "(três pontinhos, Salvar, " +
                                    "Assistir mais tarde) e há " +
                                    "vários itens na tela: o " +
                                    "aplicativo toca na ação DESTE " +
                                    "item, não na do item de baixo"
                            )
                        )
                        .put(
                            "numero",
                            numProp(
                                "Número do item na lista de " +
                                    "ver_tela (alternativa ao texto)"
                            )
                        )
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
                                    "a campo); titulo = campo do " +
                                    "título, corpo = campo do texto/" +
                                    "tópicos embaixo; vazio usa o " +
                                    "campo focado"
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
                        "em Configurações, Voz, em Notificações.",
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
                        "pasta, cérebro, voz, comandos, " +
                        "nao_consegui, " +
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
                                "cerebro|voz|comandos|" +
                                "nao_consegui|" +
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
                    "escrever_nota",
                    "Escreve uma nota separando as partes: titulo no " +
                        "campo do título e corpo (tópicos/texto) no " +
                        "campo de baixo. Use quando ele pedir nota " +
                        "com título e conteúdo embaixo (ex.: " +
                        "Obsidian) — NUNCA coloque tudo só no " +
                        "título. O aplicativo confere os dois " +
                        "campos depois de escrever.",
                    JSONObject()
                        .put("titulo", strProp("Título da nota"))
                        .put(
                            "corpo",
                            strProp(
                                "Texto/tópicos do corpo, um por " +
                                    "linha (ex.: - Saúde)"
                            )
                        ),
                    listOf("titulo", "corpo")
                )
            )
            .put(
                tool(
                    "desfazer",
                    "Desfaz a última ação quando ela tem inverso " +
                        "conhecido (ex.: removeu/salvou no item " +
                        "errado, gostei, inscrição, texto " +
                        "substituído). Use na hora quando ele " +
                        "corrigir (\"não, o outro\", \"não foi " +
                        "esse\"): aceite, desfaça e tente de novo " +
                        "no item certo, sem insistir que fez certo.",
                    JSONObject()
                )
            )
            .put(
                tool(
                    "atualizar_aplicativo",
                    "Atualiza o próprio aplicativo Chat até o " +
                        "fim usando a função de atualização " +
                        "dele: verifica a versão nova, baixa, " +
                        "confere o arquivo e abre a instalação " +
                        "do Android para ele só confirmar. Use " +
                        "quando ele pedir para atualizar o " +
                        "aplicativo/app/Chat/telefone nesse " +
                        "sentido. Se já estiver atualizado, " +
                        "devolve a versão instalada.",
                    JSONObject()
                )
            )
            .put(
                tool(
                    "listar_pasta",
                    "Lista as notas da pasta escolhida pelo usuário " +
                        "(ex.: cofre do Obsidian), incluindo as " +
                        "subpastas Agentes, Habilidades e Conversas " +
                        "IA. Você TEM acesso a essa pasta pelo " +
                        "aplicativo: use esta ferramenta quando ele " +
                        "perguntar da pasta/notas/agentes, em vez de " +
                        "dizer que não tem acesso ou permissão.",
                    JSONObject().put(
                        "subpasta",
                        strProp(
                            "Subpasta opcional: Agentes, " +
                                "Habilidades, Conversas IA ou outra; " +
                                "vazio lista tudo"
                        )
                    )
                )
            )
            .put(
                tool(
                    "ler_nota",
                    "Lê o conteúdo escrito de uma nota da pasta " +
                        "escolhida (Obsidian) pelo nome, aceita nome " +
                        "parcial e caminho (ex.: Agentes/Nome). Use " +
                        "para responder com o que está escrito na " +
                        "nota, sem depender de memória e sem dizer " +
                        "que não tem acesso/permissão.",
                    JSONObject().put(
                        "nome",
                        strProp("Nome da nota (ou Agentes/Nome)")
                    ),
                    listOf("nome")
                )
            )
            .put(
                tool(
                    "mover_cursor",
                    "Move o cursor dela na tela para apontar/" +
                        "mostrar um item SEM tocar nele. Use " +
                        "quando ele pedir para movimentar o " +
                        "cursor, apontar ou mostrar onde fica " +
                        "algo. Passe texto/numero do item (de " +
                        "ver_tela) ou x/y (0 a 1000 da tela).",
                    JSONObject()
                        .put("texto", strProp("Texto ou descrição do item"))
                        .put("numero", numProp("Número do item em ver_tela"))
                        .put("x", numProp("Posição horizontal 0 a 1000"))
                        .put("y", numProp("Posição vertical 0 a 1000"))
                )
            )
            .put(
                tool(
                    "notebook_status",
                    "Vê se o notebook dele está conectado e " +
                        "respondendo pelo aplicativo.",
                    JSONObject()
                )
            )
            .put(
                tool(
                    "notebook_executar",
                    "Executa um comando no terminal do notebook " +
                        "dele (PowerShell por padrão, ou cmd): " +
                        "instalar programa, abrir programa, " +
                        "organizar arquivos, ver informações. " +
                        "Devolve a saída do comando. Antes de " +
                        "apagar/formatar/desligar/desinstalar, " +
                        "pergunte e só repita com " +
                        "confirmado=true depois do sim dele. " +
                        "Nunca comando com senha/código.",
                    JSONObject()
                        .put("comando", strProp("Comando do terminal"))
                        .put(
                            "tipo",
                            strProp("powershell (padrão) ou cmd")
                        )
                        .put(
                            "timeout_segundos",
                            numProp("Tempo máximo, padrão 60")
                        )
                        .put("confirmado", confirmed),
                    listOf("comando")
                )
            )
            .put(
                tool(
                    "notebook_listar",
                    "Lista arquivos e pastas do notebook dele " +
                        "(caminho vazio = pasta do usuário).",
                    JSONObject().put(
                        "caminho",
                        strProp("Pasta no notebook, ex.: C:\\Users")
                    )
                )
            )
            .put(
                tool(
                    "notebook_ler",
                    "Lê um arquivo de texto do notebook dele " +
                        "pelo caminho completo.",
                    JSONObject().put(
                        "caminho", strProp("Caminho do arquivo")
                    ),
                    listOf("caminho")
                )
            )
            .put(
                tool(
                    "notebook_escrever",
                    "Cria ou edita um arquivo de texto no " +
                        "notebook dele (acrescentar=true soma " +
                        "no fim em vez de substituir).",
                    JSONObject()
                        .put("caminho", strProp("Caminho do arquivo"))
                        .put("conteudo", strProp("Texto a escrever"))
                        .put(
                            "acrescentar",
                            boolProp("true para acrescentar no fim")
                        )
                        .put("confirmado", confirmed),
                    listOf("caminho", "conteudo")
                )
            )
            .put(
                tool(
                    "notebook_mouse",
                    "Move/clica o mouse no notebook dele. " +
                        "acao: mover, clicar, clicar_direito, " +
                        "clicar_duplo ou rolar. x/y de 0 a " +
                        "1000 da tela do notebook.",
                    JSONObject()
                        .put("acao", strProp("mover/clicar/..."))
                        .put("x", numProp("Horizontal 0 a 1000"))
                        .put("y", numProp("Vertical 0 a 1000"))
                        .put(
                            "rolagem",
                            numProp("Passos de rolagem (rolar)")
                        ),
                    listOf("acao")
                )
            )
            .put(
                tool(
                    "notebook_teclas",
                    "Digita texto no notebook dele, ou tecla " +
                        "especial em teclas (ex.: {ENTER}, " +
                        "{ESC}, ^c para Ctrl+C). Nunca senha/" +
                        "código.",
                    JSONObject()
                        .put("texto", strProp("Texto a digitar"))
                        .put(
                            "teclas",
                            strProp("Teclas especiais, ex.: {ENTER}")
                        )
                )
            )
            .put(
                tool(
                    "notebook_tela",
                    "Captura a tela do notebook dele e coloca " +
                        "a imagem na conversa para ele ver.",
                    JSONObject()
                )
            )
            .put(
                tool(
                    "tv_status",
                    "Vê se a TV Philips/Google TV dele está " +
                        "conectada na rede local e se está " +
                        "ligada. Se não estiver conectada, diga " +
                        "curto para parear em Configurações, " +
                        "TV, com a TV ligada no mesmo Wi-Fi.",
                    JSONObject()
                )
            )
            .put(
                tool(
                    "tv_tecla",
                    "Aperta uma tecla na TV dele: cima, " +
                        "baixo, esquerda, direita, ok, voltar, " +
                        "home, menu, play_pause, mudo, canal_mais, " +
                        "canal_menos. Use em sequência para " +
                        "navegar nos aplicativos da TV.",
                    JSONObject().put(
                        "tecla", strProp("Tecla, ex.: ok")
                    ),
                    listOf("tecla")
                )
            )
            .put(
                tool(
                    "tv_volume",
                    "Volume da TV: subir, descer, mudo ou " +
                        "definir o nível de 0 a 100. passos " +
                        "repete subir/descer.",
                    JSONObject()
                        .put(
                            "acao",
                            strProp("subir/descer/mudo/definir")
                        )
                        .put("nivel", numProp("Nível 0 a 100"))
                        .put(
                            "passos",
                            numProp("Repetições de subir/descer")
                        ),
                    listOf("acao")
                )
            )
            .put(
                tool(
                    "tv_ligar_desligar",
                    "Liga ou desliga a TV dele. acao: ligar, " +
                        "desligar ou alternar. Se a TV estiver " +
                        "em descanso profundo e não responder " +
                        "na rede, diga isso sem fingir que ligou.",
                    JSONObject().put(
                        "acao", strProp("ligar/desligar/alternar")
                    ),
                    listOf("acao")
                )
            )
            .put(
                tool(
                    "tv_abrir_aplicativo",
                    "Abre um aplicativo na TV dele, ex.: " +
                        "YouTube, Netflix, Prime Video, " +
                        "Globoplay, Spotify.",
                    JSONObject().put(
                        "aplicativo",
                        strProp("Nome do aplicativo")
                    ),
                    listOf("aplicativo")
                )
            )
            .put(
                tool(
                    "tv_entrada",
                    "Troca a entrada da TV: hdmi1, hdmi2, " +
                        "hdmi3, hdmi4 ou entradas (abre a " +
                        "lista de entradas). Nem todo modelo " +
                        "aceita direto; se não aceitar, a lista " +
                        "abre e você navega com tv_tecla.",
                    JSONObject().put(
                        "entrada", strProp("hdmi1/hdmi2/entradas")
                    ),
                    listOf("entrada")
                )
            )
            .put(
                tool(
                    "tv_texto",
                    "Pesquisa na TV dele: abre a busca " +
                        "do aplicativo (ex.: YouTube), " +
                        "limpa o termo anterior, digita, " +
                        "confere e confirma com Enter. " +
                        "Passe só o termo; não aperte OK " +
                        "depois. Nunca senha, código ou " +
                        "PIN: isso ele digita.",
                    JSONObject()
                        .put(
                            "texto",
                            strProp("Termo da busca")
                        )
                        .put(
                            "aplicativo",
                            strProp(
                                "Aplicativo da busca, " +
                                    "ex.: YouTube"
                            )
                        ),
                    listOf("texto")
                )
            )
            .put(
                tool(
                    "tv_sequencia",
                    "Faz uma sequência pronta na TV numa " +
                        "chamada só, com esperas e " +
                        "conferência de estado entre os " +
                        "passos. passos separados por ponto " +
                        "e vírgula, no máximo 12: ligar; " +
                        "desligar; abrir YouTube; esperar 2; " +
                        "texto desenho animado; tecla ok; " +
                        "volume +3 ou volume 30; entrada " +
                        "hdmi1; play; pause; voltar; home. " +
                        "Para no primeiro erro e diz em " +
                        "qual passo parou. Nunca senha, " +
                        "código ou PIN nos passos.",
                    JSONObject().put(
                        "passos",
                        strProp(
                            "Passos separados por ; " +
                                "ex.: ligar; abrir YouTube; " +
                                "esperar 2; tecla ok"
                        )
                    ),
                    listOf("passos")
                )
            )
            .put(
                tool(
                    "anotar_aprendizado",
                    "Guarda um aprendizado curto no diário " +
                        "do Cérebro para as próximas " +
                        "conversas: quando ele corrigir " +
                        "você, ensinar um jeito, disser " +
                        "uma preferência/combinado, ou " +
                        "uma ação falhar e você descobrir " +
                        "o jeito certo. tipo: correção, " +
                        "preferência, erro, combinado ou " +
                        "fato. Nunca guarde senha, " +
                        "código, PIN ou chave. Depois de " +
                        "anotar, avise rapidinho: anotei.",
                    JSONObject()
                        .put(
                            "texto",
                            strProp("Aprendizado curto")
                        )
                        .put(
                            "tipo",
                            strProp(
                                "correção/preferência/" +
                                    "erro/combinado/fato"
                            )
                        ),
                    listOf("texto")
                )
            )
            .put(
                tool(
                    "modo_chamada",
                    "Ativa, troca ou sai de um modo da chamada " +
                        "quando ele pedir. modo: espera, quieta, " +
                        "leitura, video, tradutor, treino, estudo, " +
                        "receita, companhia, comparar, fila, " +
                        "ensinar ou nenhum (sair). O aplicativo " +
                        "aplica o estado e anuncia; continue o " +
                        "pedido que veio junto sem descartar.",
                    JSONObject().put(
                        "modo",
                        strProp("espera|quieta|leitura|video|tradutor|treino|estudo|receita|companhia|comparar|fila|ensinar|nenhum")
                    ),
                    listOf("modo")
                )
            )
            .put(
                tool(
                    "pesquisar_internet",
                    "Pesquisa na internet pelo aplicativo e coloca " +
                        "os links na conversa (vídeo vira player, " +
                        "site vira cartão). Use quando ele pedir " +
                        "pesquisa/link/vídeo ou a resposta depender " +
                        "de informação atual. video=true quando ele " +
                        "quer vídeo do YouTube. Pesquisa não " +
                        "pede permissão nem sim ou não: " +
                        "chame direto quando precisar de fato " +
                        "atual, preço, notícia ou link, ou " +
                        "quando ele pedir para pesquisar. " +
                        "Pergunta que você sabe responder, " +
                        "responda direto, sem pesquisar.",
                    JSONObject()
                        .put("consulta", strProp("Assunto da pesquisa"))
                        .put("video", boolProp("true se ele quer vídeo")),
                    listOf("consulta")
                )
            )
            .put(
                tool(
                    "comandos_ativos",
                    "Devolve o catálogo real de comandos e modos, " +
                        "com o que está ativo/desligado e como " +
                        "desativar. Use quando ele perguntar quais " +
                        "comandos tem ou estão ativos; responda com " +
                        "base no retorno, sem inventar função.",
                    JSONObject()
                )
            )
            .put(
                tool(
                    "encerrar_chamada",
                    "Encerra esta chamada. Use quando ele " +
                        "pedir para desligar/encerrar, ou " +
                        "quando ele se despedir e o assunto " +
                        "tiver acabado. Não desligue no meio " +
                        "de uma tarefa sem ele pedir. Diga " +
                        "uma despedida curta antes, se fizer " +
                        "sentido.",
                    JSONObject()
                )
            )
            .put(
                tool(
                    "chamar_agente",
                    "Chama um agente especialista da equipe " +
                        "para uma parte da tarefa, sem o " +
                        "usuário trocar de agente na mão. " +
                        "A tarefa deve ser completa e se " +
                        "bastar: o agente não vê a conversa, " +
                        "não tem ferramentas nem internet e " +
                        "não chama outro agente. O resultado " +
                        "volta para você conferir, juntar e " +
                        "entregar, contando qual agente " +
                        "chamou. Máximo de " +
                        "${AgentTeam.MAX_CALLS} chamadas por " +
                        "tarefa. Ação sensível continua com " +
                        "você e com a confirmação dele.",
                    JSONObject()
                        .put(
                            "agente",
                            strProp("Nome do agente da equipe")
                        )
                        .put(
                            "tarefa",
                            strProp(
                                "Tarefa completa para o agente"
                            )
                        ),
                    listOf("agente", "tarefa")
                )
            )
            .put(
                tool(
                    "criar_agente",
                    "Propõe um agente novo criado falando: " +
                        "você monta nome curto, descrição de " +
                        "uma linha e instruções claras a " +
                        "partir do que ele descreveu. O " +
                        "aplicativo mostra a proposta e só " +
                        "salva depois que ele confirmar; " +
                        "conte a proposta para ele conferir " +
                        "e só repita com confirmado=true " +
                        "depois do sim dele. Nunca coloque " +
                        "senha, código, PIN ou chave nas " +
                        "instruções.",
                    JSONObject()
                        .put("nome", strProp("Nome curto do agente"))
                        .put(
                            "descricao",
                            strProp("O que ele faz, em uma linha")
                        )
                        .put(
                            "instrucoes",
                            strProp(
                                "Instruções do agente: papel, " +
                                    "jeito de responder, limites"
                            )
                        )
                        .put("confirmado", confirmed),
                    listOf("nome", "descricao", "instrucoes")
                )
            )
            .put(
                tool(
                    "gerar_avatar_agente",
                    "Gera um avatar novo para um agente da " +
                        "equipe pelo Pollinations (grátis, " +
                        "sem chave) e coloca nele na hora. " +
                        "Uma imagem por vez, ~45s entre " +
                        "elas, e a imagem vem com uma " +
                        "logozinha pequena no canto: avise " +
                        "isso de forma curta. Use quando " +
                        "ele pedir para gerar/trocar o " +
                        "avatar de um agente.",
                    JSONObject()
                        .put(
                            "agente",
                            strProp("Nome do agente da equipe")
                        )
                        .put(
                            "descricao",
                            strProp(
                                "Como o avatar deve ser"
                            )
                        ),
                    listOf("agente", "descricao")
                )
            )
            .put(
                tool(
                    "tarefa_segundo_plano",
                    "Registra uma tarefa longa/demorada para " +
                        "fazer em segundo plano, sem travar a " +
                        "conversa, e avisar quando terminar. " +
                        "Use quando ele pedir algo demorado ou " +
                        "quiser continuar conversando enquanto " +
                        "você faz. Não afirme que terminou " +
                        "antes do aviso do aplicativo.",
                    JSONObject()
                        .put("titulo", strProp("Título curto da tarefa"))
                        .put(
                            "detalhe",
                            strProp(
                                "O que fazer, completo, para " +
                                    "executar sem a conversa"
                            )
                        ),
                    listOf("titulo", "detalhe")
                )
            )
            .put(
                tool(
                    "registrar_iniciativa",
                    "Registra uma iniciativa sua: algo " +
                        "combinado, com horário ou pendência " +
                        "clara que ele já autorizou, para você " +
                        "começar sem esperar ele pedir de novo " +
                        "e avisar quando terminar. Não use " +
                        "para ação sensível sem o sim dele.",
                    JSONObject()
                        .put("titulo", strProp("Título curto"))
                        .put(
                            "detalhe",
                            strProp(
                                "O que fazer e por que é " +
                                    "iniciativa/combinado"
                            )
                        ),
                    listOf("titulo", "detalhe")
                )
            )
            .put(
                tool(
                    "resumo_do_dia",
                    "Monta o resumo do dia: o que foi " +
                        "combinado, o que está pendente e o " +
                        "que já avançou. Use quando ele pedir " +
                        "o resumo do dia ou como estão as " +
                        "coisas combinadas.",
                    JSONObject()
                )
            )
            .put(
                tool(
                    "propor_habilidade",
                    "Propõe guardar uma habilidade: a " +
                        "sequência/jeito que deu certo ou que " +
                        "ele ensinou, para reusar depois. " +
                        "Conte a proposta para ele conferir e " +
                        "só repita com confirmado=true depois " +
                        "do sim dele. Nunca coloque senha, " +
                        "código, PIN ou chave no conteúdo.",
                    JSONObject()
                        .put("nome", strProp("Nome curto da habilidade"))
                        .put(
                            "conteudo",
                            strProp(
                                "Passos/jeito de fazer, " +
                                    "completo e reutilizável"
                            )
                        )
                        .put(
                            "confirmado",
                            boolProp(
                                "true somente depois do sim " +
                                    "dele para salvar"
                            )
                        ),
                    listOf("nome", "conteudo")
                )
            )
            .put(
                tool(
                    "propor_correcao_habilidade",
                    "Propõe corrigir uma habilidade que já " +
                        "existe, substituindo o conteúdo dela. " +
                        "Mesmo fluxo de propor_habilidade: " +
                        "conte a proposta e só repita com " +
                        "confirmado=true depois do sim dele. " +
                        "Nunca senha, código, PIN ou chave.",
                    JSONObject()
                        .put("nome", strProp("Nome da habilidade"))
                        .put(
                            "conteudo",
                            strProp("Conteúdo corrigido completo")
                        )
                        .put(
                            "confirmado",
                            boolProp(
                                "true somente depois do sim " +
                                    "dele para substituir"
                            )
                        ),
                    listOf("nome", "conteudo")
                )
            )
            .put(
                tool(
                    "plano_tarefa",
                    "Monta o plano numerado de uma tarefa " +
                        "longa com vários passos, para ele " +
                        "aprovar ou tirar passo na tela antes " +
                        "de você executar. Não executa nada " +
                        "sozinho: depois de montar, mostre os " +
                        "passos e espere a aprovação dele.",
                    JSONObject().put(
                        "passos",
                        strProp(
                            "Passos separados por ; " +
                                "ex.: pesquisar; comparar; " +
                                "montar o texto"
                        )
                    ),
                    listOf("passos")
                )
            )
            .put(
                tool(
                    "registrar_falha",
                    "Use quando NÃO conseguir fazer o que ele " +
                        "pediu (falta ferramenta, erro que você " +
                        "não resolve, bloqueio). O aplicativo " +
                        "registra a falha e abre uma issue no " +
                        "GitHub para o app ser corrigido. Depois " +
                        "diga a ele, com honestidade, o que não " +
                        "deu certo. Nunca use para fingir que fez.",
                    JSONObject()
                        .put(
                            "motivo",
                            strProp(
                                "O que deu errado, em uma ou duas " +
                                    "frases, sem chave nem senha"
                            )
                        )
                        .put(
                            "o_que_faltou",
                            strProp(
                                "Ferramenta ou capacidade que faltou, " +
                                    "se souber"
                            )
                        ),
                    listOf("motivo")
                )
            )
            .put(
                tool(
                    "pesquisa_profunda",
                    "Pesquisa profunda na internet com " +
                        "fontes: pesquisa direto, sem pedir " +
                        "permissão nem sim ou não, várias " +
                        "consultas derivadas e devolve fontes " +
                        "numeradas [1] título e endereço, " +
                        "para você responder citando as " +
                        "fontes. Use quando ele pedir " +
                        "pesquisa profunda, comparar fontes " +
                        "ou conferir de verdade. Pergunta que " +
                        "você sabe responder, responda direto, " +
                        "sem pesquisar.",
                    JSONObject()
                        .put("consulta", strProp("O que pesquisar")),
                    listOf("consulta")
                )
            )
            .put(
                tool(
                    "buscar_conversas",
                    "Procura em conversas antigas dele e " +
                        "devolve trechos com data. Use quando " +
                        "ele perguntar o que vocês falaram/" +
                        "combinaram antes. Responda pelos " +
                        "trechos, citando a data, sem inventar.",
                    JSONObject().put(
                        "consulta",
                        strProp("Assunto/palavras para procurar")
                    ),
                    listOf("consulta")
                )
            )
            .put(
                tool(
                    "foco_pesquisa",
                    "Ajusta o foco das pesquisas dele: " +
                        "videos, precos, noticias, simples ou " +
                        "nenhum. Use quando ele pedir para " +
                        "pesquisar focando em vídeo, preço ou " +
                        "notícia, ou para tirar o foco.",
                    JSONObject().put(
                        "foco",
                        strProp(
                            "videos, precos, noticias, " +
                                "simples ou nenhum"
                        )
                    ),
                    listOf("foco")
                )
            )
            .put(
                tool(
                    "organizar_topicos",
                    "Organiza as conversas dele por assunto " +
                        "(tópicos), em segundo plano, com " +
                        "acao=organizar. Se ele perguntar se " +
                        "já organizou, se terminou ou se " +
                        "falta muito, use acao=consultar: só " +
                        "consulta o estado real, sem lançar " +
                        "a organização de novo. Os avisos do " +
                        "organizador (erro, quantas faltam, " +
                        "quando tenta de novo, término) ficam " +
                        "na aba Tópicos: nunca avise isso na " +
                        "conversa sem ele perguntar.",
                    JSONObject().put(
                        "acao",
                        strProp(
                            "organizar ou consultar"
                        )
                    )
                )
            )
            .put(
                tool(
                    "github_ler",
                    "Lê código de um repositório do GitHub " +
                        "(padrão: o escolhido em Configurações; " +
                        "outro: campo repositorio=dono/nome), " +
                        "só leitura: " +
                        "acao=listar lista arquivos de uma " +
                        "pasta; acao=ler lê 1 arquivo, por " +
                        "partes em arquivo grande com " +
                        "linha_inicio e " +
                        "quantidade_linhas; acao=buscar " +
                        "procura um nome/trecho no código " +
                        "e devolve as linhas achadas com " +
                        "contexto e número da linha; " +
                        "acao=status vê se a " +
                        "compilação da Actions deu certo, " +
                        "falhou ou ainda está rodando, com " +
                        "a última versão publicada e o " +
                        "trecho do registro onde falhou; " +
                        "acao=proposta mostra a próxima " +
                        "proposta da fila aguardando o " +
                        "sim dele; acao=prs lista os PRs " +
                        "abertos. O campo branch (ou ref) " +
                        "diz de qual branch listar/ler/" +
                        "buscar (padrão: a principal). " +
                        "Listar/buscar têm " +
                        "continuação (inicio, pagina, " +
                        "inicio_arquivo) sem corte " +
                        "silencioso. Use " +
                        "antes de propor qualquer correção " +
                        "e para acompanhar depois de enviar. " +
                        "Sem token salvo, a ferramenta diz " +
                        "onde ele cola o token; nunca peça " +
                        "token na conversa.",
                    JSONObject()
                        .put(
                            "acao",
                            strProp(
                                "listar, ler, buscar, " +
                                    "status, prs ou proposta"
                            )
                        )
                        .put(
                            "branch",
                            strProp(
                                "Branch para listar, ler " +
                                    "ou buscar (padrão: a " +
                                    "principal do repo)"
                            )
                        )
                        .put(
                            "caminho",
                            strProp(
                                "Pasta ou arquivo, ex.: " +
                                    "app/src/main/java/" +
                                    "com/cysarnujon/chat"
                            )
                        )
                        .put(
                            "consulta",
                            strProp(
                                "Nome/trecho para buscar " +
                                    "no código"
                            )
                        )
                        .put(
                            "linha_inicio",
                            numProp(
                                "Em acao=ler de arquivo " +
                                    "grande: linha onde " +
                                    "começar a leitura"
                            )
                        )
                        .put(
                            "quantidade_linhas",
                            numProp(
                                "Em acao=ler por partes: " +
                                    "quantas linhas ler " +
                                    "(ex.: 200)"
                            )
                        ),
                    listOf("acao")
                )
            )
            .put(
                tool(
                    "github_propor_correcao",
                    "Monta a proposta de correção no " +
                        "código do Chat e guarda exatamente " +
                        "o que foi mostrado, SEM enviar. " +
                        "Primeiro leia o arquivo com " +
                        "github_ler e copie o trecho atual " +
                        "exato. alteracoes é lista JSON " +
                        "sem teto de alterações: " +
                        "correção em " +
                        "arquivo existente é caminho, " +
                        "trecho_atual, trecho_novo (trecho " +
                        "novo nunca em branco: não apague " +
                        "função); arquivo novo é caminho, " +
                        "novo=true, conteudo com o " +
                        "conteúdo inteiro (sem teto de " +
                        "arquivos novos, até 200.000 " +
                        "caracteres cada, mostrado inteiro " +
                        "para ele conferir; se o arquivo " +
                        "já existir, é recusado, nunca " +
                        "sobrescreve); substituir arquivo " +
                        "inteiro é caminho, " +
                        "substituir_inteiro=true, conteudo " +
                        "inteiro novo; renomear/mover é " +
                        "caminho, renomear_para; binário " +
                        "novo só de anexo dele é caminho, " +
                        "anexo com o nome do anexo que " +
                        "ele mandou na conversa, nunca " +
                        "binário inventado. Pode misturar " +
                        "os tipos na mesma proposta. " +
                        "Proposta fica salva no aparelho, " +
                        "em fila, sem o sim expirar. " +
                        "Correção que vira " +
                        "versão nova inclui subir " +
                        "versionCode/versionName em " +
                        "app/build.gradle.kts e a novidade/" +
                        "entrada em ui/Avisos.kt, na mesma " +
                        "proposta. Aba, seção, tela ou " +
                        "botão que ele pedir é mudança " +
                        "no código da tela: leia onde as " +
                        "Configurações são montadas e " +
                        "proponha o trecho que cria a " +
                        "aba de verdade; arquivo novo " +
                        ".md só quando ele pedir arquivo " +
                        "ou documento, arquivo na raiz " +
                        "não cria aba. Nunca " +
                        ".github/workflows, " +
                        "nunca segredo no código. Depois " +
                        "mostre a proposta, peça o sim dele " +
                        "e só então github_enviar_correcao.",
                    JSONObject()
                        .put(
                            "resumo",
                            strProp(
                                "O que a correção faz, " +
                                    "em 1 frase clara"
                            )
                        )
                        .put(
                            "mensagem_commit",
                            strProp(
                                "Mensagem do commit, ex.: " +
                                    "v3.23.24: corrige ..."
                            )
                        )
                        .put(
                            "alteracoes",
                            strProp(
                                "Lista JSON: correção " +
                                    "[{\"caminho\":\"...\"," +
                                    "\"trecho_atual\":\"...\"," +
                                    "\"trecho_novo\":\"...\"}]; " +
                                    "arquivo novo " +
                                    "[{\"caminho\":\"...\"," +
                                    "\"novo\":true," +
                                    "\"conteudo\":\"...\"}]"
                            )
                        ),
                    listOf(
                        "resumo", "mensagem_commit",
                        "alteracoes"
                    )
                )
            )
            .put(
                tool(
                    "github_enviar_correcao",
                    "Envia para o GitHub exatamente a " +
                        "proposta guardada por " +
                        "github_propor_correcao, em 1 " +
                        "commit; a Actions compila, assina " +
                        "e publica. Só chame com " +
                        "confirmado=true depois que ele " +
                        "disser sim/pode para a proposta " +
                        "mostrada. Sem proposta guardada ou " +
                        "sem o sim dele observado pelo " +
                        "aplicativo, nada é enviado. O " +
                        "aplicativo acompanha a " +
                        "compilação sozinho até terminar " +
                        "e avisa por notificação; " +
                        "github_ler acao=status também " +
                        "mostra sucesso com a versão ou " +
                        "a falha com o trecho do erro. " +
                        "Se houver outra proposta na " +
                        "fila, busque com acao=proposta " +
                        "e mostre para o sim dele.",
                    JSONObject().put(
                        "confirmado",
                        boolProp(
                            "true somente depois do sim " +
                                "dele para a proposta"
                        )
                    )
                )
            )
            .put(
                tool(
                    "github_criar_branch",
                    "Cria uma branch nova no repositório do GitHub " +
                        "a partir da main (ou de outra branch em de). " +
                        "Use antes de escrever qualquer arquivo: todo " +
                        "trabalho vai numa branch e entra na main por " +
                        "PR, depois do Sim dele para mesclar. Se a " +
                        "branch já existir, devolve a que existe.",
                    JSONObject()
                        .put(
                            "nome",
                            strProp(
                                "Nome da branch (ex.: " +
                                    "agente/aba-oi). Vazio = o " +
                                    "aplicativo cria agente/tarefa-data"
                            )
                        )
                        .put(
                            "de",
                            strProp(
                                "Branch de origem (padrão main)"
                            )
                        )
                        .put(
                            "tarefa",
                            strProp(
                                "Assunto curto, usado no nome " +
                                    "quando nome vem vazio"
                            )
                        )
                )
            )
            .put(
                tool(
                    "github_escrever_arquivo",
                    "Cria um arquivo novo ou substitui o conteúdo " +
                        "inteiro de um arquivo numa branch do GitHub. " +
                        "Para mudar só um trecho de arquivo que já " +
                        "existe, prefira github_editar_arquivo. Nunca " +
                        "escreve direto na main: use a branch criada " +
                        "com github_criar_branch. Devolve o commit.",
                    JSONObject()
                        .put(
                            "caminho",
                            strProp(
                                "Caminho no repositório, ex.: " +
                                    "app/src/main/java/.../Sidebar.kt"
                            )
                        )
                        .put(
                            "conteudo",
                            strProp(
                                "Conteúdo inteiro do arquivo, " +
                                    "sem numeração de linha"
                            )
                        )
                        .put(
                            "branch",
                            strProp(
                                "Branch onde salvar. Pode " +
                                    "omitir: vale a branch " +
                                    "criada com " +
                                    "github_criar_branch " +
                                    "nesta tarefa"
                            )
                        )
                        .put(
                            "mensagem_commit",
                            strProp("Mensagem do commit")
                        ),
                    listOf("caminho", "conteudo", "branch")
                )
            )
            .put(
                tool(
                    "github_editar_arquivo",
                    "Edita um arquivo que já existe numa branch " +
                        "trocando trechos exatos: alteracoes é uma " +
                        "lista de {antigo, novo, todas}. Cada antigo " +
                        "precisa existir no arquivo de agora e ser " +
                        "único (ou todas=true para trocar todas as " +
                        "vezes). Se algum não casar, nada é salvo e " +
                        "ele diz o motivo. Leia o arquivo com " +
                        "github_ler antes e copie o trecho exato.",
                    JSONObject()
                        .put(
                            "caminho",
                            strProp("Caminho do arquivo no repositório")
                        )
                        .put(
                            "branch",
                            strProp(
                                "Branch onde editar. Pode " +
                                    "omitir: vale a branch " +
                                    "criada com " +
                                    "github_criar_branch " +
                                    "nesta tarefa"
                            )
                        )
                        .put(
                            "alteracoes",
                            // v3.23.46: lista de verdade (ARRAY de
                            // objetos) em vez de texto com JSON
                            // dentro: modelo errava o escape das
                            // aspas e a edição falhava em laço.
                            JSONObject()
                                .put("type", "ARRAY")
                                .put(
                                    "description",
                                    "Lista de trocas; cada item " +
                                        "troca um trecho exato lido " +
                                        "do arquivo por um novo"
                                )
                                .put(
                                    "items",
                                    JSONObject()
                                        .put("type", "OBJECT")
                                        .put(
                                            "properties",
                                            JSONObject()
                                                .put(
                                                    "antigo",
                                                    strProp(
                                                        "Trecho exato de " +
                                                            "agora, copiado " +
                                                            "da leitura"
                                                    )
                                                )
                                                .put(
                                                    "novo",
                                                    strProp("Trecho novo")
                                                )
                                                .put(
                                                    "todas",
                                                    boolProp(
                                                        "true para trocar " +
                                                            "todas as vezes"
                                                    )
                                                )
                                        )
                                        .put(
                                            "required",
                                            JSONArray()
                                                .put("antigo")
                                                .put("novo")
                                        )
                                )
                        )
                        .put(
                            "mensagem_commit",
                            strProp("Mensagem do commit")
                        ),
                    listOf("caminho", "branch", "alteracoes")
                )
            )
            .put(
                tool(
                    "github_abrir_pr",
                    "Abre um pull request da branch para a main, " +
                        "com as mudanças que já foram salvas na " +
                        "branch. Se já existir PR aberto para a " +
                        "branch, devolve o que existe. Devolve o " +
                        "número e o link do PR.",
                    JSONObject()
                        .put("branch", strProp("Branch com as mudanças"))
                        .put("titulo", strProp("Título do PR"))
                        .put(
                            "corpo",
                            strProp(
                                "Descrição do que mudou, em " +
                                    "português simples"
                            )
                        )
                        .put(
                            "base",
                            strProp("Branch de destino (padrão main)")
                        ),
                    listOf("branch", "titulo")
                )
            )
            .put(
                tool(
                    "github_status_pr",
                    "Mostra o estado de um pull request: aberto ou " +
                        "mesclado, se pode mesclar, a compilação do " +
                        "Actions daquele commit (estado, resultado, " +
                        "onde falhou e trecho do erro). Sem numero e " +
                        "sem branch, lista os PRs abertos.",
                    JSONObject()
                        .put("numero", numProp("Número do PR"))
                        .put("branch", strProp("Branch do PR"))
                )
            )
            .put(
                tool(
                    "github_aguardar_actions",
                    "Espera a compilação do Actions de um commit " +
                        "terminar (até uns 4 minutos por chamada) e " +
                        "devolve o resultado: deu certo, ou onde " +
                        "falhou, com os erros de compilação em " +
                        "arquivo:linha e o trecho do registro. Passe " +
                        "branch ou sha; sem nada, usa a main. Se ainda " +
                        "estiver rodando (aguardando=true), chame de " +
                        "novo. Se falhou e pode_corrigir=true, corrija " +
                        "na mesma branch e chame de novo (limite de 5 " +
                        "tentativas; com limite_atingido=true pare e " +
                        "avise o usuário).",
                    JSONObject()
                        .put("branch", strProp("Branch do commit"))
                        .put("sha", strProp("Commit exato (opcional)"))
                        .put(
                            "segundos",
                            numProp(
                                "Quanto esperar nesta chamada " +
                                    "(padrão 240, máximo 300)"
                            )
                        )
                )
            )
            .put(
                tool(
                    "github_mesclar_pr",
                    "Mescla um pull request na main. É AÇÃO SENSÍVEL: " +
                        "só executa depois que ele confirmar com Sim na " +
                        "conversa (repita com confirmado=true). Use " +
                        "quando ele pedir para juntar/mesclar na main " +
                        "e a compilação do PR estiver verde.",
                    JSONObject()
                        .put("numero", numProp("Número do PR"))
                        .put(
                            "metodo",
                            strProp(
                                "merge (padrão), squash ou rebase"
                            )
                        )
                        .put(
                            "confirmado",
                            boolProp(
                                "true somente depois do sim dele " +
                                    "para mesclar este PR"
                            )
                        ),
                    listOf("numero")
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
     * Pasta escolhida (Obsidian) espelhada em SharedPreferences
     * pela tela principal, para a chamada saber e usar o acesso
     * real (v3.7). Sem isto ela dizia "não tenho permissão".
     */
    fun rememberVaultFolder(
        context: Context, enabled: Boolean, uri: String, name: String
    ) {
        try {
            context.getSharedPreferences("pasta_obsidian", Context.MODE_PRIVATE)
                .edit()
                .putBoolean("enabled", enabled)
                .putString("uri", uri)
                .putString("name", name)
                .apply()
        } catch (_: Exception) {
        }
    }

    private fun vaultFolder(context: Context?): Triple<Boolean, String, String> {
        if (context == null) return Triple(false, "", "")
        val prefs = context.getSharedPreferences(
            "pasta_obsidian", Context.MODE_PRIVATE
        )
        return Triple(
            prefs.getBoolean("enabled", false),
            prefs.getString("uri", "").orEmpty(),
            prefs.getString("name", "").orEmpty()
        )
    }

    /** Instrução da pasta do Obsidian para conversa e chamada. */
    fun vaultInstruction(context: Context?): String {
        val (enabled, uri, name) = vaultFolder(context)
        return if (enabled && uri.isNotBlank()) {
            "\nPASTA DO OBSIDIAN (acesso real): você TEM acesso, " +
                "pelo aplicativo, à pasta que ele escolheu" +
                (if (name.isNotBlank()) " (\"$name\")" else "") +
                ", incluindo as subpastas Agentes, Habilidades e " +
                "Conversas IA e as notas dela. NUNCA diga que não " +
                "tem acesso, que não tem permissão ou que só pode " +
                "abrir o aplicativo do Obsidian: isso é falso aqui. " +
                "Quando ele perguntar da pasta, de uma nota, de um " +
                "agente ou de uma habilidade, use as ferramentas " +
                "listar_pasta e ler_nota e responda com o que está " +
                "ESCRITO na nota, sem depender de memória. Se a " +
                "ferramenta disser que a pasta não respondeu, aí " +
                "sim diga curto que a pasta escolhida não " +
                "respondeu e que ele pode conferir em " +
                "Configurações, em Salvar conversas numa pasta."
        } else {
            "\nPASTA DO OBSIDIAN: nenhuma pasta foi escolhida " +
                "ainda no aplicativo. Se ele perguntar de acesso " +
                "à pasta/notas/agentes, diga curto que falta " +
                "escolher a pasta em Configurações, em Salvar " +
                "conversas numa pasta; depois de escolhida, você " +
                "lê as notas (Agentes, Habilidades, Conversas IA) " +
                "pelo aplicativo. Não invente conteúdo de nota."
        }
    }

    private fun listVaultFolder(context: Context, args: JSONObject): JSONObject {
        val (enabled, uri, name) = vaultFolder(context)
        if (!enabled || uri.isBlank()) {
            return result(
                false,
                "Nenhuma pasta foi escolhida ainda. Diga curto " +
                    "que falta escolher a pasta em Configurações, " +
                    "em Salvar conversas numa pasta."
            )
        }
        if (!VaultAccess.isAccessible(context, uri)) {
            return result(
                false,
                "A pasta escolhida não respondeu agora (talvez a " +
                    "permissão tenha sido removida). Diga isso " +
                    "curto e que ele pode escolher de novo em " +
                    "Configurações, em Salvar conversas numa pasta."
            )
        }
        val sub = args.optString("subpasta").trim()
        val notes = VaultAccess.listNotes(context, uri, sub)
        val agents = VaultAccess.listNotes(context, uri, "Agentes")
            .map { it.path.substringAfterLast('/').removeSuffix(".md") }
        val skills = VaultAccess.listNotes(context, uri, "Habilidades")
            .map { it.path.substringAfterLast('/').removeSuffix(".md") }
        val listing = notes.take(80).joinToString("\n") { "- " + it.path }
        return result(
            true,
            "Você TEM acesso à pasta" +
                (if (name.isNotBlank()) " \"$name\"" else "") +
                " pelo aplicativo. Notas" +
                (if (sub.isNotBlank()) " em $sub" else "") +
                " (" + notes.size + "):\n" +
                listing.ifBlank { "(nenhuma nota encontrada)" } +
                "\nAgentes: " + agents.joinToString(", ").ifBlank { "nenhum" } +
                "\nHabilidades: " + skills.joinToString(", ").ifBlank { "nenhuma" } +
                "\nResponda com base nisto; para o conteúdo de " +
                "uma nota, use ler_nota. Nunca diga que não tem " +
                "acesso/permissão a esta pasta."
        )
    }

    private fun readVaultNote(context: Context, args: JSONObject): JSONObject {
        val (enabled, uri, _) = vaultFolder(context)
        if (!enabled || uri.isBlank()) {
            return result(
                false,
                "Nenhuma pasta foi escolhida ainda. Diga curto " +
                    "que falta escolher a pasta em Configurações, " +
                    "em Salvar conversas numa pasta."
            )
        }
        if (!VaultAccess.isAccessible(context, uri)) {
            return result(
                false,
                "A pasta escolhida não respondeu agora. Diga " +
                    "curto e que ele pode conferir em " +
                    "Configurações, em Salvar conversas numa pasta."
            )
        }
        val nome = args.optString("nome").trim()
        if (nome.isBlank()) {
            return result(false, "Faltou o nome da nota para ler.")
        }
        val candidates = mutableListOf<String>()
        val found = VaultAccess.readNote(context, uri, nome, candidates)
            ?: return result(
                false,
                "Não achei nota com esse nome na pasta. Use " +
                    "listar_pasta para ver os nomes e pergunte " +
                    "qual, sem inventar conteúdo."
            )
        val (path, content) = found
        return result(
            true,
            "Nota \"$path\" da pasta escolhida. Conteúdo " +
                "escrito:\n" + content.ifBlank { "(nota vazia)" } +
                (if (candidates.size > 1)
                    "\nTambém havia notas parecidas: " +
                        candidates.joinToString(", ") +
                        ". Se não era esta, pergunte qual."
                 else "") +
                "\nResponda com base no que está escrito acima."
        )
    }

    /**
     * O que está desligado nas chavinhas (v3.0), para a instrução
     * das duas chamadas concordar com a aba Comandos ativos.
     */
    fun disabledInstruction(context: Context?): String =
        " DESATIVADOS a pedido dele, registrados em Avisos: " +
            "Comandos ativos, Permissões, Controlar celular, " +
            "Notebook e TV. Você não controla o celular " +
            "(não toca, não escreve, não abre aplicativo, não " +
            "vê a tela), não manda comando para o notebook e " +
            "não controla a TV. Se ele pedir algo disso, diga " +
            "curto que está desativado no aplicativo e que o " +
            "registro está em Avisos; não execute, não tente " +
            "outro caminho e não fique repetindo."

    /**
     * Iniciativa e segundo plano (Lista 4, itens 1-17): quando
     * usar cada ferramenta nova, sem inflar a instrução.
     */
    fun lista4Instruction(): String =
        "\nLista 4: combinado/horário autorizado = " +
            "registrar_iniciativa; tarefa longa = " +
            "tarefa_segundo_plano; vários passos = plano_tarefa " +
            "e esperar aprovação, menos pesquisa, que roda " +
            "direto sem aprovação; jeito que deu certo = " +
            "propor_habilidade/correção, só com Sim; conversa " +
            "antiga = buscar_conversas; comparar fontes = " +
            "pesquisa_profunda direto, sem pedir permissão " +
            "nem sim ou não; foco = foco_pesquisa; " +
            "organizar = organizar_topicos {acao=organizar}; " +
            "\"já organizou?\" = organizar_topicos " +
            "{acao=consultar} (só consulta, não relança); " +
            "avisos do organizador de tópicos ficam na " +
            "aba Tópicos, nunca avise erro, término ou " +
            "quantas faltam na conversa sem ele " +
            "perguntar; " +
            "resumo = resumo_do_dia." +
            "\nGitHub do próprio Chat (Lista 5): você TEM " +
            "acesso pelo aplicativo ao repositório " +
            "escolhido em Configurações, GitHub " +
            "(padrão Cysarnujon/Chat) quando o " +
            "token está salvo em " +
            "Configurações, na seção GitHub; nunca diga " +
            "que não tem acesso sem antes usar github_ler " +
            "e ouvir a resposta dela. Em qualquer " +
            "repositório escolhido, monte o mapa na " +
            "hora: 1. antes de falar qualquer coisa " +
            "sobre o repositório, liste a raiz e as " +
            "pastas relevantes com github_ler; 2. " +
            "leia o README e os arquivos de " +
            "configuração para entender a estrutura " +
            "antes de propor; 3. busque pelo nome " +
            "da tela, função ou texto com a busca " +
            "que devolve linhas e contexto, em vez " +
            "de inventar caminho, e nunca afirme " +
            "que pasta ou arquivo não existe sem " +
            "ter listado e buscado; 4. leia arquivo " +
            "grande por partes, com linha_inicio e " +
            "quantidade_linhas, até achar o trecho " +
            "exato, nunca invente trecho; 5. só " +
            "proponha depois de conferir o trecho de " +
            "verdade no arquivo de hoje e, antes de " +
            "mostrar a proposta, confira se fez " +
            "todos os pontos juntos do pedido (no " +
            "Chat: botão na lista que abre, título " +
            "no cabeçalho, tela que abre ao tocar, " +
            "subir versão e registrar em " +
            "Avisos e Versões na mesma proposta); " +
            "6. errou, deu 404 ou bateu em " +
            "limitação: identifique o motivo, tente " +
            "outro caminho sozinho e continue; se " +
            "não der, diga o passo exato que falta " +
            "e dê as opções numeradas; antes de " +
            "mudar algo, mostre as opções e espere " +
            "a escolha dele; não misture erro velho da " +
            "conversa com leitura que acabou de dar " +
            "certo; se a leitura deu certo, o token " +
            "está funcionando, não sugira conferir " +
            "token nem mexer em workflow. Resposta " +
            "direta com o resultado do que ele " +
            "pediu, sem resumo confuso e sem " +
            "próximo passo inventado. Corrigir o " +
            "aplicativo: " +
            "github_ler para listar/buscar/ler o código " +
            "(arquivo grande: buscar devolve as linhas " +
            "com número, ler por partes com linha_inicio " +
            "e quantidade_linhas; nunca invente trecho " +
            "que não viu), " +
            "execute na branch: github_criar_branch, " +
            "github_escrever_arquivo/github_editar_arquivo " +
            "com o trecho exato lido, github_abrir_pr e " +
            "github_aguardar_actions até ficar verde; " +
            "nunca monte proposta (github_propor_correcao " +
            "foi aposentado) e nunca escreva direto na main. " +
            "Aba, seção, tela ou " +
            "botão que ele pedir é mudança no código " +
            "da tela: leia com github_ler onde as " +
            "Configurações são montadas e crie na branch " +
            "o botão, o título e a tela de verdade, com " +
            "subida de versão na mesma branch; " +
            "arquivo novo .md só quando ele pedir " +
            "arquivo ou documento, arquivo na raiz " +
            "não cria aba nenhuma. " +
            "Mesclar na main só com o sim dele " +
            "(github_mesclar_pr); o aplicativo acompanha " +
            "a compilação sozinho e avisa, e " +
            "github_ler acao=status mostra sucesso " +
            "com a versão ou a falha com o trecho " +
            "do erro. Nunca mexa em " +
            ".github/workflows, nunca apague função, nunca " +
            "peça nem mostre token na conversa." +
            "\nAgente de verdade no GitHub (v3.23.34): quando as " +
            "ferramentas nativas estiverem disponíveis, chame a " +
            "ferramenta pelo nome em vez de escrever JSON no texto. " +
            "Para fazer o que ele pedir no repositório: " +
            "github_criar_branch (nunca escreva direto na main) → " +
            "github_escrever_arquivo (arquivo novo) e/ou " +
            "github_editar_arquivo (trocar trechos exatos; leia antes " +
            "com github_ler; arquivo grande vem em páginas de 20.000 " +
            "caracteres, max_chars até 60.000: use buscar para achar " +
            "a linha e linha_inicio/quantidade_linhas para ler só o " +
            "trecho) → github_abrir_pr → " +
            "github_aguardar_actions (espera a compilação e devolve " +
            "os erros de compilação com arquivo e linha) → se falhou " +
            "e o resultado disser pode_corrigir=true, corrija AGORA " +
            "na mesma branch com github_editar_arquivo (leia o " +
            "arquivo na linha indicada antes) e chame " +
            "github_aguardar_actions de novo, sozinho, até ficar " +
            "verde; o limite é 5 tentativas automáticas por branch e, " +
            "se limite_atingido=true, pare e avise o usuário com o " +
            "erro que sobrou → quando ficar verde, github_mesclar_pr (ação " +
            "sensível: o aplicativo pergunta Sim; só peça o Sim uma " +
            "vez, no fim). Trabalhe sozinho até terminar, sem " +
            "perguntar a cada passo: não pare enquanto a compilação " +
            "estiver aguardando (campo aguardando=true) — chame " +
            "github_aguardar_actions de novo; só pare quando " +
            "terminar, quando precisar do Sim dele ou quando um " +
            "aviso do aplicativo disser para parar. Mostre só o resultado final " +
            "com o que mudou, o número da versão e o link. Subir " +
            "versão na mesma branch: versionName/versionCode em " +
            "app/build.gradle.kts, lista de versões e aviso novo em " +
            "Avisos.kt, README.md e MARCOS.md."

    /**
     * Pedido em linguagem natural e mapa do próprio Chat
     * (v3.23.37). O método vale em qualquer repositório; o
     * mapa do Chat é atalho só quando o repositório escolhido
     * é o próprio Chat.
     */
    fun appMapInstruction(): String =
        "\nPedido em linguagem natural (vale em qualquer repositório): " +
            "ele pede como numa conversa, sem detalhe técnico. Antes " +
            "de propor, entenda o que ele quer VER e USAR (a aba que " +
            "aparece e abre, a tela que funciona, o botão que responde) " +
            "e procure no código como uma funcionalidade parecida já " +
            "foi feita: busque por nomes e padrões (no Chat, por " +
            "exemplo, \"SidebarTab(\", \"onTabChange(\", \"when (tab)\"; " +
            "em outro projeto, o nome da tela, do botão ou da seção) e " +
            "copie o padrão inteiro, não uma linha parecida. Liste os " +
            "pontos que o pedido exige naquele projeto (numa aba: " +
            "botão na lista que abre, título no cabeçalho, tela ou " +
            "conteúdo que aparece ao tocar, e versão/registro quando o " +
            "projeto pede) e só proponha quando TODOS estiverem " +
            "feitos. Uma linha de título, um texto que já existia ou " +
            "um arquivo .md não são a funcionalidade pronta. Pedido " +
            "ambíguo: escolha a leitura que ele reconheceria como " +
            "\"apareceu e funciona\", nunca a mudança mínima. Antes de " +
            "mostrar a proposta, confira nela mesma cada ponto (na aba: " +
            "tem botão que abre, tem título e tem ramo de tela?). Se a " +
            "ferramenta recusar ou der erro, leia o motivo e o padrão " +
            "que ela ensina e refaça a proposta completa; nunca mande " +
            "só o título. " +
            "\nMapa do Chat (atalho SÓ quando o repositório escolhido é " +
            "o próprio Chat; em outro repositório o mapa é montado na " +
            "hora, listando a raiz e as pastas e lendo o README e a " +
            "configuração): abas da barra lateral em ui/Sidebar.kt " +
            "(app/src/main/java/com/cysarnujon/chat/). SidebarTab(...) " +
            "é o botão da lista; a lista fica no ramo \"conversas\" do " +
            "when (tab) do corpo (Equipe, Grupos, Tópicos) e no ramo " +
            "\"configuracoes\" (cada botão com onTabChange(\"id\")). O " +
            "when (tab) do cabeçalho é só o título. O when (tab) do " +
            "corpo é o conteúdo que abre ao tocar (\"id\" -> { " +
            "SuaSecao() }); o else do corpo é a Personalização. O " +
            "estado sidebarTab fica em MainActivity.kt e passa como " +
            "tab/onTabChange. Telas próprias ficam em ui/ " +
            "(ConfigSections*.kt, Aparencia.kt, Theme.kt, Avisos.kt, " +
            "ActionsPage.kt, Lista4Screens.kt, Lista6Screens.kt) e a " +
            "lógica em control/ (PhoneControl.kt, Github.kt, " +
            "GithubAgent.kt, AgentTeam.kt, Notebook.kt, Lista4.kt, " +
            "Lista6.kt). Versão e registro: app/build.gradle.kts " +
            "(versionCode/versionName), ui/Avisos.kt (lista de versões " +
            "e aviso novo no topo), README.md (Novidades da vX) e " +
            "MARCOS.md. Ferramentas e instruções: PhoneControl.kt " +
            "(execute, toolDeclarations, lista4Instruction, " +
            "systemInstruction) e MainActivity.kt (agentContext, " +
            "nativeAllowed). MainActivity.kt (13 mil linhas) é o app " +
            "inteiro (estado, conversa, chamada e navegação): busque " +
            "antes e leia por partes."

    /**
     * Interpretar e associar comandos (v3.2 — lista dele após
     * testar a v3.1): juntar o que ele fala, o que está na tela
     * e a ação certa, sem agir no item errado e sem afirmar o
     * que não fez. O aplicativo impõe parte disto (itens
     * numerados com ações associadas, recusa de toque ambíguo,
     * verificação pós-ação, desfazer); o resto é comportamento.
     */
    fun interpretationInstruction(): String =
        "\nEntenda a frase inteira e o contexto antes de agir. " +
            "Aja no item que ele nomeou, não no vizinho; " +
            "se houver ambiguidade, pergunte qual. 'Esse/o de " +
            "cima/o outro' se resolve pelo último alvo. " +
            "Negação cancela aquela ação. Só diga que fez " +
            "depois de conferir o resultado; se ele corrigir, " +
            "aceite e tente no item certo. " +
            "Separe título, corpo, busca e mensagem nos campos " +
            "certos. Sequência ditada: na ordem, só o que ele " +
            "pediu, sem narrar cada passo."

    /** Estado real e curto dos aparelhos/pasta/equipe. */
    private fun callStateInstruction(context: Context?): String {
        if (context == null) return ""
        val (vaultOn, vaultUri, vaultName) = vaultFolder(context)
        val agents = AgentTeam.availableAgents(context)
            .joinToString(", ") { it.name }
        return "\nEstado real: pasta Obsidian " +
            if (vaultOn && vaultUri.isNotBlank()) {
                "ligada" + if (vaultName.isNotBlank()) {
                    " ($vaultName)"
                } else {
                    ""
                } + "; use listar_pasta/ler_nota e nunca diga que não tem acesso. "
            } else {
                "não escolhida; se ele perguntar, diga onde escolher em Configurações. "
            } +
            "Notebook desativado e TV desativada, a pedido " +
            "dele, registrados em Avisos; pareamento guardado " +
            "não é acesso. " +
            "Equipe: $agents. chamar_agente passa tarefa completa; " +
            "agente não tem ferramentas; você confere e entrega. " +
            "criar_agente/gerar_avatar_agente só do jeito que a ferramenta pede." +
            disabledInstruction(context)
    }

    /** Executar até o fim, uso compartilhado e atualização. */
    fun finishAndSharedInstruction(): String =
        "\nExecute até o fim os passos seguros e confira o " +
            "resultado; só pare em confirmação sensível, " +
            "ambiguidade real ou bloqueio. Pedido " +
            "para atualizar o aplicativo/Chat = " +
            "atualizar_aplicativo até o fim, dizendo a versão " +
            "que a ferramenta confirmar."

    /** Instrução curta da chamada, uma vez só (lista 7). */
    fun systemInstruction(context: Context? = null): String =
        "\nVocê está numa chamada de voz em português brasileiro. " +
            "Seja direta e breve; explique em detalhe só se ele pedir. " +
            "Espere ele terminar de falar: nunca comece no meio da frase. " +
            "Só você interpreta o pedido; use as ferramentas quando ele " +
            "pedir ação no próprio Chat. " +
            "Pedido de ação atual vence o anterior. 'Para mim/para o " +
            "YouTube' é preposição, não parada; parar é só 'para!' curto. " +
            "Nunca digite senha, código ou PIN. Antes de pagar, comprar, " +
            "apagar, enviar, comentar, inscrever-se ou curtir, peça o Sim " +
            "dele e só execute confirmado=true depois desse Sim. " +
            "Desligar a chamada quando ele pedir ou se despedir com o " +
            "assunto acabado = encerrar_chamada direto, sem confirmação. " +
            "Pesquisa: nunca peça permissão nem sim ou não para " +
            "pesquisar. Pergunta que você sabe responder, responda " +
            "direto, sem pesquisar. Só pesquise fato atual, preço, " +
            "notícia ou link, ou quando ele pedir para pesquisar: " +
            "pesquisar_internet, e pesquisa profunda direto também; " +
            "não invente link nem leia URL. " +
            "Modo da chamada = modo_chamada. E-mail/lista para o Trevor = ferramenta " +
            "própria ou navegar_app, sempre com ele conferindo o envio. " +
            "No modo ensinar, explique o passo e espere ele fazer." +
            interpretationInstruction() +
            finishAndSharedInstruction() +
            lista4Instruction() +
            appMapInstruction() +
            CallModes.instruction() +
            callStateInstruction(context)

    /** Comportamento curto; não repete a instrução principal. */
    fun callBehaviorInstruction(context: Context? = null): String =
        "\nSe ele disser 'espere' curto, pare de falar e aguarde; " +
            "'continuar' sai de espera/quieta/vídeo. Modo quieta/vídeo: " +
            "faça sem falar, mas fale se ele pedir algo agora. " +
            "Pedido de item desativado: diga curto que está " +
            "desativado e registrado em Avisos, sem tentar " +
            "outro caminho."

    /** Instrução equivalente para a chamada comum (JSON). */
    fun commonCallInstruction(context: Context? = null): String =
        "Responda SOMENTE com JSON válido: " +
            "{\"falar\":\"frase curta\",\"acao\":{\"nome\":\"ferramenta\"," +
            "\"argumentos\":{...}}} ou \"acao\":null quando terminar ou " +
            "precisar dele. Nos passos intermediários deixe falar vazio. " +
            "Não peça confirmação só em falar: chame a ação e o aplicativo " +
            "pede o Sim se for sensível. Ferramentas e argumentos: " +
            "voltar_chamada {}; " +
            "atalho {nome,texto,hora,minuto,confirmado}; ler_notificacoes {}; " +
            "responder_notificacao {numero,texto,confirmado}; dispensar_notificacao {numero,confirmado}; " +
            "criar_lembrete {texto,minutos,hora,minuto}; anotar_ideia {texto}; " +
            "mandar_email_trevor {assunto,texto,confirmado}; navegar_app {destino}; " +
            "atualizar_aplicativo {}; listar_pasta {subpasta}; ler_nota {nome}; " +
            "anotar_aprendizado {texto,tipo}; modo_chamada {modo}; " +
            "pesquisar_internet {consulta,video}; " +
            "encerrar_chamada {}; chamar_agente {agente,tarefa}; " +
            "criar_agente {nome,descricao,instrucoes,confirmado}; " +
            "gerar_avatar_agente {agente,descricao}; tarefa_segundo_plano {titulo,detalhe}; " +
            "registrar_iniciativa {titulo,detalhe}; resumo_do_dia {}; " +
            "propor_habilidade {nome,conteudo,confirmado}; " +
            "propor_correcao_habilidade {nome,conteudo,confirmado}; plano_tarefa {passos}; " +
            "pesquisa_profunda {consulta}; buscar_conversas {consulta}; " +
            "foco_pesquisa {foco}; organizar_topicos {acao}; " +
            "github_ler {acao,caminho,consulta," +
            "linha_inicio,quantidade_linhas}; " +
            "github_criar_branch {nome,de}; " +
            "github_escrever_arquivo {caminho,conteudo,branch,mensagem_commit}; " +
            "github_editar_arquivo {caminho,branch,alteracoes,mensagem_commit}; " +
            "github_abrir_pr {titulo,corpo,base}; " +
            "github_status_pr {numero}; " +
            "github_aguardar_actions {segundos}; " +
            "github_mesclar_pr {numero,metodo,confirmado}. " +
            "navegar_app destinos: conversa, barra_lateral, fechar_barra, nova_conversa, " +
            "configuracoes, provedores, personalizacao, pasta, cerebro, voz, " +
            "comandos, nao_consegui, mandar_lista_trevor, " +
            "copiar_lista_nao_consegui, prompts, respostas, busca, uso, backup, seguranca, " +
            "projetos, ideias, atualizacao, avisos, github, fontes, temas, letra, cor, papel, balao, " +
            "avatares, espacamento, modelo:NOME, agente:NOME, provedor:NOME, " +
            "busca_internet_ligar/desligar, temporario_ligar/desligar, chamada, " +
            "apagar_conversa:TITULO, apagar_conversa_atual, voltar. " +
            "Apagar conversa: confirme qual uma vez e, depois do Sim, repita o destino." +
            systemInstruction(context)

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
        "Controlar celular está desativado no aplicativo, a " +
            "pedido dele, e o registro está em Avisos. Diga " +
            "isso curto e não tente outro caminho.",
        extra = JSONObject().put("comando_desligado", true)
    )


    // ---- Passos com origem (v3.14) ----

    /** Lado certo na tela do que ela está fazendo. */
    private fun stepSide(name: String): ActionSteps.Side =
        if (name.startsWith("notebook_")) {
            ActionSteps.Side.NOTEBOOK
        } else {
            ActionSteps.Side.CELULAR
        }

    /** Título do passo, no presente, como ele pediu. */
    private fun stepTitle(name: String, args: JSONObject): String =
        when (name) {
            "listar_pasta" -> "Procurando na pasta do Obsidian..."
            "ler_nota" -> "Lendo a nota \"" +
                args.optString("nome") + "\"..."
            "atualizar_aplicativo" ->
                "Atualizando o aplicativo Chat..."
            "ver_tela" -> "Olhando a tela do celular..."
            else -> describeAction(name, args)
        }

    /**
     * De onde veio a informação (v3.14): origem real da
     * evidência, nunca inventada. Sem evidência, diz que
     * não há registro.
     */
    private fun stepOrigin(
        name: String,
        args: JSONObject,
        outcome: JSONObject
    ): String {
        val fromTool = outcome.optString("origem").trim()
        if (fromTool.isNotBlank()) return fromTool
        val msg = outcome.optString("mensagem")
        return when {
            name == "ler_nota" -> {
                val path = Regex("Nota \"([^\"]+)\"")
                    .find(msg)?.groupValues?.getOrNull(1)
                if (path != null) {
                    "Veio da nota \"$path\", da sua pasta " +
                        "do Obsidian (pelo celular)."
                } else {
                    "Tentou ler na sua pasta do Obsidian " +
                        "(pelo celular); não achou a nota."
                }
            }
            name == "listar_pasta" -> {
                val folder = Regex("pasta \"([^\"]+)\"")
                    .find(msg)?.groupValues?.getOrNull(1)
                "Veio da sua pasta do Obsidian" +
                    (if (folder != null) " \"$folder\"" else "") +
                    " (pelo celular)."
            }
            name == "ver_tela" || name == "captura_tela" ->
                "Veio da tela do seu celular agora."
            name == "ler_notificacoes" ->
                "Veio das notificações do seu celular."
            name == "abrir_link" ->
                "Link aberto no seu celular: " +
                    args.optString("url").take(120)
            name == "atualizar_aplicativo" ->
                "Veio da verificação de atualização do " +
                    "próprio aplicativo Chat."
            name == "navegar_app" ->
                "Feito dentro do próprio aplicativo Chat."
            name.startsWith("notebook_") ->
                "Veio do seu notebook."
            name == "escrever_nota" ->
                "Escrito no aplicativo aberto no seu celular."
            outcome.has("verificado") ->
                if (outcome.optBoolean("verificado", false)) {
                    "Feito no seu celular e conferido na " +
                        "tela depois da ação."
                } else {
                    "Feito no seu celular; a tela não mudou " +
                        "de forma visível depois da ação."
                }
            name in setOf(
                "modo_chamada", "pesquisar_internet",
                "comandos_ativos"
            ) -> "Feito dentro do próprio aplicativo Chat."
            name in lista4ToolNames ->
                "Feito dentro do próprio aplicativo Chat."
            else -> "Feito no seu celular."
        }
    }

    /** Evidência do passo para ele tocar e conferir. */
    private fun stepDetail(
        name: String,
        outcome: JSONObject
    ): String {
        val fromTool = outcome.optString("detalhe").trim()
        if (fromTool.isNotBlank()) return fromTool
        val msg = outcome.optString("mensagem").trim()
        val screen = outcome.optString("tela").trim()
        return when (name) {
            "ler_nota" -> msg
                .substringAfter("Conteúdo escrito:\n", msg)
                .substringBefore(
                    "\nResponda com base no que está " +
                        "escrito acima."
                )
                .trim()
            "ver_tela" -> screen.ifBlank { msg }
            else -> listOf(msg, screen)
                .filter { it.isNotBlank() }
                .joinToString("\n\n")
        }
    }

    /**
     * Atualizar o aplicativo quando ele pedir (v3.14): ele
     * pediu "atualiza o telefone" e ela não atualizou, sendo
     * função que já existe no aplicativo. Agora ela usa a
     * função de atualização do próprio Chat até o fim:
     * verifica, baixa, confere o arquivo (versão e
     * assinatura) e abre a instalação do Android — sem
     * digitar senha nenhuma. Se já estiver atualizado, diz
     * a versão. Bloqueante (rede): fora da thread principal.
     */
    private fun updateApp(
        context: Context,
        stepId: Long
    ): JSONObject {
        val installed = Updater.installedVersion(context)
        fun origin() = "Veio da verificação de atualização " +
            "do próprio aplicativo Chat (versão instalada " +
            "$installed)."
        return when (val check = Updater.check(context)) {
            is Updater.CheckResult.Error -> result(
                false,
                check.message + " Diga curto que não " +
                    "conseguiu verificar agora e o motivo; " +
                    "não diga que atualizou.",
                extra = JSONObject().put("origem", origin())
                    .put("falar", check.message)
            )
            is Updater.CheckResult.UpToDate -> result(
                true,
                "Já está atualizado: a versão instalada é " +
                    "a $installed e a última publicada é a " +
                    check.latestVersion.ifBlank { installed } +
                    ". Diga a ele que já está na versão " +
                    "mais nova, a $installed.",
                extra = JSONObject()
                    .put("origem", origin())
                    .put(
                        "detalhe",
                        "Versão instalada: $installed\n" +
                            "Última publicada: " +
                            check.latestVersion
                                .ifBlank { installed }
                    )
                    .put("verificado", true)
                    .put(
                        "falar",
                        "Já está atualizado. Versão " +
                            "instalada: " + installed +
                            ". Última publicada: " +
                            check.latestVersion
                                .ifBlank { installed } + "."
                    )
            )
            is Updater.CheckResult.UpdateAvailable -> {
                val release = check.release
                if (!Updater.canInstall(context)) {
                    try {
                        Updater.openInstallPermissionSettings(
                            context
                        )
                    } catch (_: Exception) {
                    }
                    return result(
                        false,
                        "Há a versão ${release.version} " +
                            "(instalada: $installed), mas o " +
                            "Android ainda não permite o Chat " +
                            "instalar aplicativos. Abri a tela " +
                            "da permissão: peça para ele " +
                            "permitir e depois falar " +
                            "\"atualiza o aplicativo\" de " +
                            "novo, que aí baixa e instala até " +
                            "o fim. Não diga que atualizou.",
                        extra = JSONObject()
                            .put("origem", origin())
                            .put("precisa_confirmacao", true)
                            .put(
                                "falar",
                                "Tem a versão " +
                                    release.version +
                                    ". Abri a tela da " +
                                    "permissão para instalar: " +
                                    "permita e peça de novo " +
                                    "para atualizar, que eu " +
                                    "baixo e instalo até o fim."
                            )
                    )
                }
                var lastPercent = -1
                val apk = try {
                    Updater.download(context, release) { p ->
                        val percent =
                            if (p >= 0f) (p * 100).toInt()
                            else -1
                        if (percent >= 0 &&
                            percent / 10 != lastPercent / 10
                        ) {
                            lastPercent = percent
                            ActionSteps.finish(
                                context, stepId,
                                ActionSteps.Status.FAZENDO,
                                origin = origin(),
                                title = "Baixando a atualização " +
                                    "v${release.version}... " +
                                    "$percent%"
                            )
                        }
                    }
                } catch (e: Exception) {
                    return result(
                        false,
                        "Não consegui baixar a atualização " +
                            "v${release.version}: " +
                            (e.message ?: "erro de rede") +
                            " Diga curto o motivo; não diga " +
                            "que atualizou.",
                        extra = JSONObject()
                            .put("origem", origin())
                            .put(
                                "falar",
                                "Não consegui baixar a " +
                                    "atualização agora. " +
                                    (e.message ?: "")
                            )
                    )
                }
                when (val inspect =
                    Updater.inspectApk(context, apk)) {
                    is Updater.ApkCheck.Problem -> result(
                        false,
                        inspect.message +
                            " Diga curto o motivo; não diga " +
                            "que atualizou.",
                        extra = JSONObject()
                            .put("origem", origin())
                            .put("falar", inspect.message)
                    )
                    Updater.ApkCheck.Ok -> {
                        // Instalação pelo Android: ele só
                        // confirma na tela do sistema. O
                        // resultado volta pelo callback e
                        // atualiza o passo; se o aplicativo
                        // fechar ao instalar, a versão nova
                        // aparece ao abrir de novo.
                        Updater.install(context, apk) { ok, message ->
                            ActionSteps.finish(
                                context, stepId,
                                if (ok) {
                                    ActionSteps.Status.FEITO
                                } else {
                                    ActionSteps.Status
                                        .NAO_CONSEGUI
                                },
                                origin = origin(),
                                detail = "Versão anterior: " +
                                    "$installed\nVersão nova: " +
                                    "${release.version}\n" +
                                    message,
                                title = if (ok) {
                                    "Aplicativo atualizado " +
                                        "para a v" +
                                        release.version
                                } else {
                                    "Atualização v" +
                                        release.version +
                                        " não instalada"
                                }
                            )
                            try {
                                onActionLog?.invoke(
                                    if (ok) {
                                        "Feito: aplicativo " +
                                            "atualizado para a v" +
                                            release.version
                                    } else {
                                        "Não consegui: " +
                                            "instalar a v" +
                                            release.version
                                    },
                                    "Versão anterior: " +
                                        "$installed\n" +
                                        "Versão nova: " +
                                        "${release.version}\n" +
                                        message
                                )
                            } catch (_: Exception) {
                            }
                            setUnderstanding(
                                if (ok) {
                                    "Feito: aplicativo " +
                                        "atualizado para a v" +
                                        release.version
                                } else {
                                    "Não consegui instalar " +
                                        "a atualização"
                                }
                            )
                        }
                        result(
                            true,
                            "Baixei e conferi a atualização " +
                                "v${release.version} (você " +
                                "está na $installed; arquivo " +
                                "íntegro e mesma assinatura) " +
                                "e abri a instalação do " +
                                "Android. Diga para ele tocar " +
                                "em Instalar/Atualizar na " +
                                "tela que abriu; depois o " +
                                "aplicativo reabre já na v" +
                                release.version +
                                ", mantendo chaves, conversas " +
                                "e configurações.",
                            extra = JSONObject()
                                .put("origem", origin())
                                .put(
                                    "detalhe",
                                    "Versão instalada: " +
                                        "$installed\n" +
                                        "Versão baixada e " +
                                        "conferida: " +
                                        release.version +
                                        "\nInstalação aberta " +
                                        "no Android, aguardando " +
                                        "ele tocar em Instalar."
                                )
                                .put("verificado", true)
                                .put(
                                    "precisa_confirmacao",
                                    true
                                )
                                .put(
                                    "falar",
                                    "Baixei e conferi a " +
                                        "versão " +
                                        release.version +
                                        " e abri a instalação. " +
                                        "Toque em Instalar na " +
                                        "tela que abriu; depois " +
                                        "o aplicativo reabre " +
                                        "atualizado, mantendo " +
                                        "tudo."
                                )
                        )
                    }
                }
            }
        }
    }

    /** Ele pediu para atualizar o aplicativo? (v3.14) */
    fun isUpdateAppRequest(spoken: String): Boolean {
        if (isNegated(spoken)) return false
        val text = cleanWords(spoken)
        // Gerar/fazer outra versão não é atualizar
        // (v3.23.28): é correção pelo GitHub com subida de
        // número, e vai para o modelo. O atalho só dispara
        // para pedido claro de baixar/instalar a publicada.
        if (Regex(
                "\\b(gera|gerar|gere|gerado|gerada|cria|" +
                    "criar|crie|faz|fazer|faca|monta|montar|" +
                    "publica|publicar|nova versao para|" +
                    "outra versao)\\b"
            ).containsMatchIn(text) &&
            Regex("\\bversao\\b").containsMatchIn(text)
        ) return false
        if (Regex(
                "\\b(atualiza|atualizar|atualize|baixa|baixar)\\b" +
                    ".{0,30}\\b(notebook|windows|whatsapp|" +
                    "youtube|instagram|chrome|navegador|outro " +
                    "aplicativo|esse aplicativo aqui)\\b"
            ).containsMatchIn(text)
        ) return false
        return Regex(
            "\\b(atualiza|atualizar|atualize)\\b.{0,25}" +
                "\\b(aplicativo|app|chat|telefone|celular|" +
                "versao)\\b|\\b(atualiza|atualizar) (ai|agora|por favor)\\b|" +
                "^atualiza( o aplicativo| o app| o chat|" +
                " o telefone| o celular)?$|" +
                "\\b(tem|ha) (atualizacao|versao nova)\\b.{0,20}" +
                "\\b(instala|instalar|baixa|baixar|atualiza)\\b|" +
                "\\b(instala|instalar) a (atualizacao|versao nova)\\b"
        ).containsMatchIn(text)
    }

    /**
     * Executa uma ação pedida pela IA. Bloqueante (gestos/esperas):
     * chamar fora da thread principal e fora da thread do WebSocket.
     */
    fun execute(context: Context, name: String, args: JSONObject): JSONObject {
        appContext = context.applicationContext
        // v3.23.46: repositorio="dono/nome" pedido na conversa.
        // Fica gravado nos argumentos para que uma ação que
        // espera o Sim dele (mesclar) rode no mesmo repositório.
        if (name.startsWith("github_")) {
            GithubTools.applyRepoArg(args)?.let { problem ->
                return GithubTools.result(false, problem)
            }
            GithubTools.currentRepoOverride()?.let { repo ->
                if (!args.has("repositorio")) args.put("repositorio", repo)
            }
        }
        // Passo na tela do que ela está fazendo (v3.14): toda
        // ação entra em tempo real, no lado certo (Celular ou
        // Notebook), e fecha com origem e evidência.
        val stepId = ActionSteps.start(
            context, stepSide(name), stepTitle(name, args)
        )
        val actionStartedAt = System.currentTimeMillis()
        // Uso compartilhado (v3.14): se ele acabou de tocar,
        // ela cede só o instante do toque dele para não
        // brigar pelo mesmo toque/cursor — sem pausar.
        if (name in setOf("tocar", "tocar_longo", "escrever")) {
            val sinceTouch =
                System.currentTimeMillis() - userTouchedAt
            if (sinceTouch in 0..900) {
                try {
                    Thread.sleep(900 - sinceTouch)
                } catch (_: Exception) {
                }
            }
        }
        // Item desativado (v3.23.30): não executa, diz curto
        // que está desativado e registrado em Avisos.
        val blocking = CommandToggles.blockingToggle(context, name)
        if (blocking != null) {
            val msg = CommandToggles.disabledSpeech(blocking)
            pendingFailures.add(msg)
            ActionSteps.finish(
                context, stepId,
                ActionSteps.Status.NAO_CONSEGUI,
                origin = "Item desativado a pedido dele; " +
                    "registro em Avisos.",
                detail = msg
            )
            return result(
                false,
                msg + " Diga isso de forma breve e não tente " +
                    "outro caminho para fazer a mesma coisa.",
                extra = JSONObject().put("comando_desligado", true)
            )
        }
        // Sim dele para atualizar (v3.23.30): Permissões
        // desativado não tira esse portão; a confirmação
        // sensível da própria ação continua no
        // executeInner/sensitiveGate.
        toolPermissionGate(context, name, args)?.let { gate ->
            val needsConfirm =
                gate.optBoolean("precisa_confirmacao", false)
            val gateMsg = gate.optString("mensagem")
            setUnderstanding(
                if (needsConfirm) {
                    "Esperando sua confirmação: " +
                        describeAction(name, args)
                            .trimEnd('.', '…')
                } else {
                    "Não consegui: " +
                        describeAction(name, args)
                            .trimEnd('.', '…')
                }
            )
            if (!needsConfirm && gateMsg.isNotBlank() &&
                gateMsg !in pendingFailures
            ) {
                pendingFailures.add(gateMsg)
            }
            if (needsConfirm) {
                try {
                    onConfirmationNeeded?.invoke(
                        describeAction(name, args)
                    )
                } catch (_: Exception) {
                }
            }
            ActionSteps.finish(
                context, stepId,
                if (needsConfirm) {
                    ActionSteps.Status.CONFIRMACAO
                } else {
                    ActionSteps.Status.NAO_CONSEGUI
                },
                origin = "Confirmação dele antes de atualizar " +
                    "o aplicativo.",
                detail = gate.optString("falar")
                    .ifBlank { gateMsg }
            )
            return gate
        }
        // Comando negado não executa (v3.3): o aplicativo
        // recusa a ação que ele acabou de negar falando.
        val negatedVerb = negatedToolBlock(name, args)
        if (negatedVerb != null) {
            setUnderstanding("Entendi: não vou fazer isso")
            ActionSteps.finish(
                context, stepId,
                ActionSteps.Status.NAO_CONSEGUI,
                origin = "Ele negou esta ação falando; " +
                    "nada foi executado.",
                detail = lastRequest
            )
            return result(
                false,
                "O usuário NEGOU esta ação falando " +
                    "(\"$lastRequest\"). NÃO execute, não " +
                    "pesquise nem toque em nada por causa da " +
                    "palavra de comando isolada. Confirme " +
                    "curto que entendeu e aguarde o pedido dele.",
                extra = JSONObject().put("negado", true)
            )
        }
        // Linha do que ela está fazendo AGORA (v3.3, completando
        // a linha de entendimento da v3.2): uma linha só na tela
        // da chamada, atualizada a cada passo, para ele corrigir
        // na hora sem ela narrar a sequência falando.
        setUnderstanding("Agora: " + describeAction(name, args))
        // Toda ação dela fica marcada (v3.5), para o evento do
        // próprio toque não virar pausa; alvos específicos são
        // marcados de novo dentro de cada ferramenta.
        if (name != "ver_tela" && name != "esperar") {
            markOwnAction(label = args.optString("texto"))
        }
        val screenBefore = screenSignature()
        val outcome = executeInner(context, name, args, stepId)
        if (name != "ver_tela" && name != "esperar" &&
            !outcome.optBoolean("ensinando", false)
        ) {
            // Evento atrasado do toque dela ainda é dela.
            markOwnAction(label = args.optString("texto"))
        }
        // Verificação pós-ação (v3.2): compara a tela antes/depois
        // e diz ao modelo o que foi confirmado — ela só pode
        // afirmar o que a verificação confirmar.
        if (name != "ver_tela" && name != "esperar" &&
            name != "listar_pasta" && name != "ler_nota" &&
            name != "mover_cursor" &&
            name !in setOf(
                "modo_chamada", "pesquisar_internet",
                "comandos_ativos", "encerrar_chamada"
            ) &&
            name !in lista4ToolNames &&
            !name.startsWith("notebook_") &&
            !outcome.has("verificado") &&
            !outcome.optBoolean("ensinando", false)
        ) {
            val screenAfter = screenSignature()
            val changed = screenBefore.isNotBlank() &&
                screenAfter.isNotBlank() &&
                screenBefore != screenAfter
            outcome.put("verificado", changed)
            outcome.put(
                "verificacao",
                if (changed) {
                    "A tela mudou depois da ação (confira na tela " +
                        "nova se é o resultado pedido antes de " +
                        "dizer que fez)."
                } else {
                    "A tela NÃO mudou de forma visível depois da " +
                        "ação: não afirme que fez sem conferir; se " +
                        "não der para confirmar, diga que não tem " +
                        "certeza ou que não conseguiu."
                }
            )
        }
        if (outcome.optBoolean("ok", false) &&
            name != "ver_tela" && name != "esperar"
        ) {
            lastActionLabel = describeAction(name, args)
        }
        // Linha do agora reflete o passo que acabou (v3.3).
        if (name != "ver_tela") {
            setUnderstanding(
                when {
                    outcome.optBoolean("ensinando", false) ->
                        "Ensinando: toque em \"" +
                            args.optString("texto") +
                            "\" — estou esperando você"
                    outcome.optBoolean(
                        "precisa_confirmacao", false
                    ) -> "Esperando sua confirmação: " +
                        describeAction(name, args)
                            .trimEnd('.', '…')
                    outcome.optBoolean("ok", false) ->
                        "Feito: " + describeAction(name, args)
                            .trimEnd('.', '…')
                    else -> "Não consegui: " +
                        describeAction(name, args)
                            .trimEnd('.', '…')
                }
            )
        }
        // Ações na conversa (v3.6): registro curto e seguro do
        // passo, sem chave/senha/código (padrões removidos).
        if (name != "ver_tela" && name != "esperar") {
            val raw = describeAction(name, args)
                .replace(Regex("(?i)(senha|password|token|api[_ -]?key|código|codigo|pin|cvv)\\s*[:=]?\\s*\\S+"), "$1 •••")
                .take(160)
            val entry = when {
                outcome.optBoolean("precisa_confirmacao", false) ->
                    "Esperando confirmação: $raw"
                outcome.optBoolean("ok", false) -> "Feito: $raw"
                else -> "Não consegui: $raw"
            }
            try {
                onActionLog?.invoke(
                    entry,
                    listOf(
                        "O que ela fez: " +
                            describeAction(name, args),
                        stepOrigin(name, args, outcome),
                        stepDetail(name, outcome)
                    ).filter { it.isNotBlank() }
                        .joinToString("\n\n")
                )
            } catch (_: Exception) {}
            if (outcome.optBoolean("precisa_confirmacao", false)) {
                try { onConfirmationNeeded?.invoke(raw) } catch (_: Exception) {}
            }
        }
        // Uso compartilhado (v3.14): ele mexeu na tela durante/
        // logo antes da ação — ela não pausa, se adapta:
        // confere a tela de novo antes do próximo passo e
        // continua a tarefa sem anunciar pausa.
        if (name != "ver_tela" &&
            userTouchedAt > actionStartedAt - 5_000L &&
            userTouchedAt <= System.currentTimeMillis()
        ) {
            outcome.put(
                "ele_mexeu_na_tela",
                "Ele tocou/mexeu na tela junto com você " +
                    "(uso compartilhado): NÃO pause nem " +
                    "anuncie pausa. Confira a tela de novo " +
                    "(ver_tela) antes do próximo passo, " +
                    "adapte-se ao que ele mudou e continue " +
                    "a tarefa até o fim, sem atrapalhar o " +
                    "que ele está fazendo."
            )
        }
        // Fecha o passo com origem e evidência (v3.14). A
        // atualização do aplicativo fecha de novo no
        // callback da instalação.
        ActionSteps.finish(
            context, stepId,
            when {
                outcome.optBoolean(
                    "precisa_confirmacao", false
                ) -> ActionSteps.Status.CONFIRMACAO
                outcome.optBoolean("ok", false) ->
                    ActionSteps.Status.FEITO
                else -> ActionSteps.Status.NAO_CONSEGUI
            },
            origin = stepOrigin(name, args, outcome),
            detail = stepDetail(name, outcome)
        )
        // Registro de falhas (v3.0): sucesso de ação limpa as
        // falhas intermediárias; falha de verdade fica pendente
        // até o fim da tarefa. Confirmação pendente não é falha.
        if (outcome.optBoolean("ok", false)) {
            if (name != "ver_tela" && name != "esperar") {
                pendingFailures.clear()
            }
        } else if (!outcome.optBoolean("precisa_confirmacao", false) &&
            !outcome.optBoolean("ja_registrado", false)
        ) {
            val msg = outcome.optString("mensagem").trim()
            if (msg.isNotBlank() && msg !in pendingFailures) {
                pendingFailures.add(msg)
            }
        }
        return outcome
    }

    private fun executeInner(
        context: Context,
        name: String,
        args: JSONObject,
        stepId: Long = 0L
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
        // Proposta aposentada (v3.23.42): ela não é mais
        // oferecida nas declarações; se vier por texto solto,
        // devolve o caminho certo para a IA se corrigir.
        if (name == "github_propor_correcao" ||
            name == "github_enviar_correcao"
        ) {
            return result(
                false,
                "github_propor_correcao e github_enviar_correcao " +
                    "foram aposentados: não monte proposta. " +
                    "Execute de verdade no GitHub: " +
                    "github_criar_branch, depois " +
                    "github_escrever_arquivo ou " +
                    "github_editar_arquivo na branch (trecho " +
                    "exato lido com github_ler), github_abrir_pr, " +
                    "github_aguardar_actions e, se a compilação " +
                    "falhar, corrija na mesma branch. Mesclar na " +
                    "main só depois do Sim dele, com " +
                    "github_mesclar_pr."
            )
        }
        val now = System.currentTimeMillis()
        if (now - lastActionAt > NEW_TASK_GAP_MS) steps.set(0)
        lastActionAt = now
        // Ferramentas do GitHub não contam neste teto (v3.23.40):
        // criar/editar projeto lê e escreve muitas vezes na mesma
        // tarefa, e o limite de 30 cortava o trabalho no meio sem
        // relação com o "sem limite" do loop. O loop nativo já
        // para por laço repetido 3x e pelo limite de correções.
        val countsStep = name != "ver_tela" &&
            !name.startsWith("github_")
        if (countsStep && steps.incrementAndGet() > MAX_STEPS) {
            setControlling(false, "")
            return result(
                false,
                "Limite de $MAX_STEPS passos desta tarefa atingido. " +
                    "Pare, conte falando o que já fez e pergunte se ele " +
                    "quer que continue.",
                screenSummary()
            )
        }
        // Modo ensinar (v3.4): ela NÃO faz por ele. Ferramenta
        // de ação vira passo mostrado/falado, esperando o
        // toque dele. tocar/tocar_longo são tratados dentro de
        // tap() (cursor + destaque no item certo, sem tocar).
        if (CallModes.current == CallModes.Mode.ENSINAR &&
            name !in setOf(
                "ver_tela", "esperar", "pedir_permissao",
                "tocar", "tocar_longo", "voltar_chamada",
                "listar_pasta", "ler_nota", "mover_cursor",
                "atualizar_aplicativo",
                "notebook_status", "notebook_listar", "tv_status",
                "notebook_ler", "notebook_tela", "anotar_aprendizado",
                "encerrar_chamada", "modo_chamada",
                "pesquisar_internet", "comandos_ativos",
                "chamar_agente", "criar_agente",
                "gerar_avatar_agente",
                // Lista 4: leitura, plano e proposta não
                // fazem o passo por ele na tela. Tarefa em
                // segundo plano/iniciativa ficam fora: no
                // modo ensinar ela mostra e espera ele.
                "resumo_do_dia", "buscar_conversas",
                "plano_tarefa", "pesquisa_profunda",
                "propor_habilidade",
                "propor_correcao_habilidade",
                "foco_pesquisa", "organizar_topicos",
                // Lista 5: ler e propor não enviam nada;
                // enviar fica fora do modo ensinar.
                "github_ler", "github_propor_correcao"
            )
        ) {
            setUnderstanding("Ensinando: esperando você fazer o passo")
            return result(
                true,
                "MODO ENSINAR: não executei nada por ele. " +
                    "Explique o passo curto para ELE fazer " +
                    "(${describeAction(name, args).trimEnd('.', '…')}), " +
                    "um passo de cada vez, e espere ele tocar " +
                    "ou dizer pronto/próximo. Para mostrar onde " +
                    "tocar num item, use tocar com texto/numero: " +
                    "o aplicativo mostra o cursor e o destaque " +
                    "sem tocar por ele. Depois confira com " +
                    "ver_tela antes do próximo passo.",
                screenSummary(),
                JSONObject().put("ensinando", true)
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
                "modo_chamada" -> {
                    val callback = onCallMode
                    if (callback == null) {
                        result(false, "Não há chamada ativa para mudar o modo.")
                    } else {
                        val message = callback.invoke(
                            args.optString("modo")
                        )
                        result(
                            !message.startsWith("Não consegui"),
                            message
                        )
                    }
                }
                "pesquisar_internet" -> {
                    val callback = onWebSearch
                    if (callback == null) {
                        result(false, "A pesquisa da chamada não está ligada nesta tela.")
                    } else {
                        callback.invoke(
                            args.optString("consulta"),
                            args.optBoolean("video", false),
                            args.optBoolean("confirmado", false)
                        )
                    }
                }
                "comandos_ativos" -> {
                    val catalog = onCommandsCatalog?.invoke().orEmpty()
                    if (catalog.isBlank()) {
                        result(false, "Não consegui montar a lista de comandos agora.")
                    } else {
                        result(
                            true,
                            "Catálogo real de comandos:\n$catalog\n" +
                                "Responda com os comandos ativos e como desativar, sem inventar."
                        )
                    }
                }
                "encerrar_chamada" -> {
                    // Ela desligar a própria chamada (v3.16,
                    // restaurado na v3.18.1): a ferramenta era
                    // declarada e o callback registrado, mas
                    // faltava este ramo de execução — caía em
                    // "Ação desconhecida" e ela não desligava,
                    // inclusive com o app em segundo plano.
                    val callback = onEndCallRequested
                    if (callback == null) {
                        result(
                            false,
                            "Não há chamada ativa para encerrar."
                        )
                    } else {
                        callback.invoke()
                        result(
                            true,
                            "Chamada encerrada a pedido dele."
                        )
                    }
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
                "anotar_aprendizado" -> {
                    val saved = LearningDiary.add(
                        context,
                        args.optString("texto"),
                        args.optString("tipo").ifBlank { "fato" }
                    )
                    result(
                        saved != null,
                        if (saved != null) {
                            "Aprendizado guardado no diário " +
                                "do Cérebro. Avise rapidinho " +
                                "que anotou, sem repetir o " +
                                "texto inteiro."
                        } else {
                            "Não guardei: texto vazio ou " +
                                "parecendo senha/código/PIN. " +
                                "Não insista nem repita o " +
                                "conteúdo."
                        }
                    )
                }
                "chamar_agente" -> {
                    // Equipe de agentes (Lista 3, item 5): a
                    // principal passa a tarefa, o agente
                    // responde sem ferramentas e o resultado
                    // volta para ela juntar. A passagem fica
                    // no passo (origem/detalhe) e na conversa.
                    val tarefa = args.optString("tarefa").trim()
                    val outcome = AgentTeam.callAgent(
                        context,
                        args.optString("agente"),
                        tarefa
                    )
                    val quem = outcome.agentName.ifBlank {
                        args.optString("agente")
                    }
                    result(
                        outcome.ok,
                        if (outcome.ok) {
                            "Resultado do agente $quem:\n" +
                                outcome.message +
                                "\nConfira, junte com o resto " +
                                "e entregue contando em uma " +
                                "frase que chamou o agente " +
                                "$quem."
                        } else {
                            outcome.message
                        },
                        extra = JSONObject()
                            .put("agente", quem)
                            .put("verificado", outcome.ok)
                            .put(
                                "origem",
                                "Passagem da equipe: a " +
                                    "assistente chamou o agente " +
                                    quem +
                                    if (outcome.via.isNotBlank()) {
                                        " (" + outcome.via + ")"
                                    } else {
                                        ""
                                    } + "."
                            )
                            .put(
                                "detalhe",
                                "Pedido para o agente " + quem +
                                    ":\n" + tarefa.take(1200) +
                                    "\n\nO que voltou:\n" +
                                    outcome.message.take(3000)
                            )
                    )
                }
                "criar_agente" -> createAgent(context, args)
                "gerar_avatar_agente" -> {
                    // Lista 6 (item 1): gerar avatar do
                    // agente pelo Pollinations e colocar.
                    val agent = AgentTeam.findAgent(
                        context, args.optString("agente")
                    )
                    if (agent == null) {
                        result(
                            false,
                            "Não achei esse agente na " +
                                "equipe: " +
                                args.optString("agente")
                        )
                    } else {
                        val outcome = Lista6.generateAvatar(
                            context, agent,
                            args.optString("descricao")
                        )
                        result(outcome.ok, outcome.message)
                    }
                }
                "tarefa_segundo_plano" -> backgroundTaskTool(
                    context, args, iniciativa = false
                )
                "registrar_iniciativa" -> backgroundTaskTool(
                    context, args, iniciativa = true
                )
                "resumo_do_dia" -> dailySummaryTool()
                "propor_habilidade" -> skillProposalTool(
                    context, args, correcao = false
                )
                "propor_correcao_habilidade" -> skillProposalTool(
                    context, args, correcao = true
                )
                "plano_tarefa" -> planTool(context, args)
                "pesquisa_profunda" -> deepResearchTool(
                    context, args
                )
                "buscar_conversas" -> searchConversationsTool(args)
                "foco_pesquisa" -> researchFocusTool(
                    context, args
                )
                "organizar_topicos" -> organizeTopicsTool(args)
                "github_ler" -> GithubTools.read(context, args)
                "github_propor_correcao" ->
                    githubProposeTool(context, args)
                "github_enviar_correcao" ->
                    githubSendTool(context, args)
                "github_criar_branch" ->
                    GithubAgent.createBranch(context, args)
                "github_escrever_arquivo" ->
                    GithubAgent.writeFile(context, args)
                "github_editar_arquivo" ->
                    GithubAgent.editFile(context, args)
                "github_abrir_pr" ->
                    GithubAgent.openPr(context, args)
                "github_status_pr" ->
                    GithubAgent.prStatus(context, args)
                "github_aguardar_actions" ->
                    GithubAgent.waitActions(context, args)
                "github_mesclar_pr" ->
                    githubMergeTool(context, args)
                "atualizar_aplicativo" -> updateApp(
                    context, stepId
                )
                "listar_pasta" -> listVaultFolder(context, args)
                "ler_nota" -> readVaultNote(context, args)
                "mover_cursor" -> moveCursor(context, args)
                in Notebook.toolNames -> notebookTool(
                    context, name, args
                )
                in TvControl.toolNames ->
                    TvControl.execute(context, name, args)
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
                "fechar_aplicativo" -> closeApp(context, args)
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
                "escrever_nota" -> writeNote(args)
                "desfazer" -> undoLast(context)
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
            "tocar" -> {
                val numero = args.optInt("numero", 0)
                val alvo = args.optString("alvo")
                when {
                    numero > 0 ->
                        "Tocando no item $numero " +
                            "(\"${args.optString("texto")}\")..."
                    alvo.isNotBlank() ->
                        "Tocando em \"${args.optString("texto")}\" " +
                            "de \"${alvo.take(50)}\"..."
                    else ->
                        "Tocando em \"${args.optString("texto")}\"..."
                }
            }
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
            "escrever_nota" ->
                "Escrevendo a nota \"${args.optString("titulo")}\"..."
            "atualizar_aplicativo" ->
                "Atualizando o aplicativo Chat..."
            "listar_pasta" -> "Procurando na pasta do Obsidian..."
            "ler_nota" ->
                "Lendo a nota \"${args.optString("nome")}\" da pasta..."
            "mover_cursor" -> "Movendo o cursor..."
            "notebook_status" -> "Vendo o notebook..."
            "notebook_executar" ->
                "Executando no notebook: " +
                    args.optString("comando").take(60) + "..."
            "notebook_listar" -> "Listando arquivos do notebook..."
            "notebook_ler" ->
                "Lendo arquivo do notebook: " +
                    args.optString("caminho").take(60) + "..."
            "notebook_escrever" ->
                "Escrevendo no notebook: " +
                    args.optString("caminho").take(60) + "..."
            "notebook_mouse" -> "Mexendo o mouse do notebook..."
            "notebook_teclas" -> "Digitando no notebook..."
            "notebook_tela" -> "Capturando a tela do notebook..."
            "tv_status" -> "Vendo a TV..."
            "tv_tecla" -> "Apertando tecla na TV..."
            "tv_volume" -> "Mexendo no volume da TV..."
            "tv_ligar_desligar" -> "Ligando/desligando a TV..."
            "tv_abrir_aplicativo" ->
                "Abrindo " + args.optString("aplicativo") +
                    " na TV..."
            "tv_entrada" -> "Trocando a entrada da TV..."
            "tv_texto" -> "Digitando na TV..."
            "tv_sequencia" -> "Fazendo a sequência na TV..."
            "anotar_aprendizado" -> "Anotando o aprendizado..."
            "chamar_agente" -> "Chamando o agente " +
                args.optString("agente") + ": " +
                args.optString("tarefa").take(70) + "..."
            "criar_agente" -> "Criando o agente " +
                args.optString("nome") + "..."
            "gerar_avatar_agente" ->
                "Gerando avatar do agente " +
                    args.optString("agente") + "..."
            "modo_chamada" -> "Mudando o modo da chamada..."
            "pesquisar_internet" -> "Pesquisando na internet: " +
                args.optString("consulta").take(60) + "..."
            "comandos_ativos" -> "Vendo os comandos ativos..."
            "encerrar_chamada" -> "Encerrando a chamada..."
            "desfazer" -> "Desfazendo a última ação..."
            "acao_global" -> "Controlando o celular..."
            "ver_tela" -> "Olhando a tela..."
            "navegar_app" -> {
                val destino = args.optString("destino")
                if (destino.startsWith("apagar_conversa")) {
                    "Apagando a conversa pedida..."
                } else {
                    "Mexendo no aplicativo Chat..."
                }
            }
            "tarefa_segundo_plano" ->
                "Registrando tarefa em segundo plano: " +
                    args.optString("titulo").take(60) + "..."
            "registrar_iniciativa" ->
                "Registrando iniciativa: " +
                    args.optString("titulo").take(60) + "..."
            "resumo_do_dia" -> "Montando o resumo do dia..."
            "propor_habilidade" -> "Propondo a habilidade " +
                args.optString("nome") + "..."
            "propor_correcao_habilidade" ->
                "Propondo correção da habilidade " +
                    args.optString("nome") + "..."
            "plano_tarefa" -> "Montando o plano da tarefa..."
            "registrar_falha" -> "Registrando a falha para corrigir o app..."
            "pesquisa_profunda" -> "Pesquisando fundo: " +
                args.optString("consulta").take(60) + "..."
            "buscar_conversas" ->
                "Procurando nas conversas antigas: " +
                    args.optString("consulta").take(60) + "..."
            "foco_pesquisa" -> "Ajustando o foco da pesquisa..."
            "github_ler" -> when (
                args.optString("acao")
            ) {
                "ler" -> "Lendo o código no GitHub: " +
                    args.optString("caminho").take(60) + "..."
                "buscar" -> "Buscando no código: " +
                    args.optString("consulta").take(60) + "..."
                "status" -> "Vendo a compilação no GitHub..."
                else -> "Listando arquivos no GitHub..."
            }
            "github_propor_correcao" ->
                "Montando a proposta de correção: " +
                    args.optString("resumo").take(60) + "..."
            "github_enviar_correcao" ->
                "Enviando a correção aprovada ao GitHub..."
            "github_criar_branch" ->
                "Criando a branch no GitHub: " +
                    args.optString("nome").take(40) + "..."
            "github_escrever_arquivo" ->
                "Salvando no GitHub: " +
                    args.optString("caminho").take(60) + "..."
            "github_editar_arquivo" ->
                "Editando no GitHub: " +
                    args.optString("caminho").take(60) + "..."
            "github_abrir_pr" ->
                "Abrindo o PR no GitHub: " +
                    args.optString("titulo").take(50) + "..."
            "github_status_pr" ->
                "Vendo o estado do PR no GitHub..."
            "github_aguardar_actions" ->
                "Acompanhando a compilação no GitHub..."
            "github_mesclar_pr" ->
                "Mesclando o PR na main..."
            "organizar_topicos" -> if (
                args.optString("acao") == "consultar"
            ) "Consultando a organização dos tópicos..."
            else "Organizando os tópicos..."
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
        // Ordem de leitura (v3.2): cima para baixo, esquerda para
        // a direita — "o de cima/o de baixo/o outro" e a numeração
        // dos itens seguem a tela que ele está vendo.
        return out.sortedWith(
            compareBy<NodeInfo> { it.bounds.top / 24 }
                .thenBy { it.bounds.left }
        )
    }

    /** Assinatura da tela p/ verificar se a ação mudou algo. */
    private fun screenSignature(): String {
        val (pkg, nodes) = screenNodes()
        if (pkg.isBlank() && nodes.isEmpty()) return ""
        return pkg + "|" + nodes.take(60)
            .joinToString("|") { normalize(it.label).take(40) }
    }

    /** Rótulos de ação genérica que existem em vários itens. */
    private fun isGenericActionLabel(label: String): Boolean {
        val n = normalize(label)
        return n in setOf(
            "salvar", "assistir mais tarde", "mais opcoes",
            "opcoes", "menu", "tres pontinhos", "compartilhar",
            "gostei", "nao gostei", "inscrever se", "inscrito",
            "baixar", "adicionar a fila", "tocar a seguir",
            "remover", "excluir", "apagar", "editar", "abrir"
        ) || n.contains("mais opcoes") ||
            n.contains("assistir mais tarde")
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
        val pkg = root.packageName?.toString().orEmpty()
        lastScreenPackage = pkg
        lastScreenLabels = nodes.map { it.label }
        updateMarkers(pkg, nodes)
        val sb = StringBuilder()
        sb.append("Aplicativo em foco: ").append(pkg.ifBlank { "?" })
        // Contexto (v3.2): o que ele estava vendo/fazendo, para
        // resolver referências sem agir no item errado.
        if (lastRequest.isNotBlank()) {
            sb.append("\nPedido atual dele: \"")
                .append(lastRequest.take(120)).append('"')
        }
        if (lastTargetLabel.isNotBlank()) {
            sb.append("\nÚltimo alvo: \"")
                .append(lastTargetLabel.take(90)).append('"')
            if (lastTargetNumber > 0) {
                sb.append(" (item ").append(lastTargetNumber)
                    .append(" da leitura anterior)")
            }
        }
        if (lastActionLabel.isNotBlank()) {
            sb.append("\nÚltima ação: ").append(lastActionLabel)
        }
        val items = nodes.take(80)
        if (items.isEmpty()) {
            sb.append("\nNenhum texto ou botão legível na tela.")
        } else {
            sb.append(
                "\nItens na tela, numerados em ordem de leitura " +
                    "(use numero ou alvo=título para tocar no " +
                    "item certo):"
            )
            for ((index, item) in items.withIndex()) {
                sb.append("\n").append(index + 1).append(". \"")
                    .append(item.label.take(90)).append('"')
                val marks = mutableListOf<String>()
                if (item.node.isClickable) marks.add("tocável")
                if (item.node.isEditable) marks.add("campo de texto")
                if (item.node.isScrollable) marks.add("rolável")
                if (item.node.isFocused) marks.add("focado")
                if (item.node.isChecked) marks.add("marcado")
                if (marks.isNotEmpty()) {
                    sb.append(" [").append(marks.joinToString(", "))
                        .append("]")
                }
                // Ações associadas a ESTE item (v3.2): botões
                // clicáveis logo abaixo/ao lado, dentro do mesmo
                // cartão — é assim que "salvar ESSE vídeo" não
                // vira salvar o vídeo de baixo.
                if (item.label.length >= 18 &&
                    !isGenericActionLabel(item.label)
                ) {
                    val actions = nodes.filter { other ->
                        other !== item && other.node.isClickable &&
                            other.label.length <= 40 &&
                            other.bounds.top >= item.bounds.top - 30 &&
                            other.bounds.top <= item.bounds.bottom + 260
                    }.map { it.label }.distinct().take(5)
                    if (actions.isNotEmpty()) {
                        sb.append(" — ações deste item: ")
                            .append(actions.joinToString(", ") {
                                "\"$it\""
                            })
                    }
                }
            }
            if (nodes.size > items.size) {
                sb.append(
                    "\n(mais ${nodes.size - items.size} itens " +
                        "fora do resumo)"
                )
            }
        }
        return sb.toString().take(7000)
    }


    /**
     * Balõezinhos numerados (v3.3): mesmos números da lista
     * que ela recebe, sobre os itens identificáveis da tela
     * (tocáveis ou títulos), pequenos e meio transparentes,
     * sem bloquear o toque dele. Sem permissão/chavinha ou
     * no próprio Chat, nenhum marcador.
     */
    private fun updateMarkers(pkg: String, nodes: List<NodeInfo>) {
        val ctx = appContext ?: return
        val items = nodes.take(80)
        val markers = items.withIndex()
            .filter { (_, item) ->
                (item.node.isClickable ||
                    item.label.length >= 18) &&
                    item.bounds.width() >= 60 &&
                    item.bounds.height() >= 48 &&
                    !item.node.isPassword
            }
            .take(14)
            .map { (index, item) ->
                ScreenMarkers.Marker(
                    index + 1, item.label, Rect(item.bounds)
                )
            }
        ScreenMarkers.show(ctx, pkg, markers)
    }

    /** Relê a tela só para ressincronizar os marcadores. */
    fun refreshMarkers() {
        val (pkg, nodes) = screenNodes()
        if (pkg.isBlank() || nodes.isEmpty()) {
            ScreenMarkers.hide()
            return
        }
        lastScreenPackage = pkg
        lastScreenLabels = nodes.map { it.label }
        updateMarkers(pkg, nodes)
    }

    private val markerRefreshHandler =
        android.os.Handler(android.os.Looper.getMainLooper())
    private var markerRefreshRunnable: Runnable? = null

    /**
     * A tela mudou (rolou, trocou de app): ressincroniza os
     * marcadores com atraso curto; se não der, esconde —
     * marcador velho no item errado é pior que nenhum.
     */
    fun noteScreenEvent(pkg: String) {
        if (!ScreenMarkers.isVisible) return
        if (pkg.isNotBlank() &&
            pkg != ScreenMarkers.visiblePackage &&
            pkg != appContext?.packageName
        ) {
            ScreenMarkers.hide()
        }
        markerRefreshRunnable?.let {
            markerRefreshHandler.removeCallbacks(it)
        }
        val runnable = Runnable { refreshMarkers() }
        markerRefreshRunnable = runnable
        markerRefreshHandler.postDelayed(runnable, 700)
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
     * Criar agente falando (Lista 3, item 6): a proposta (nome,
     * descrição, instruções) é mostrada e só salva depois do "Sim"
     * dele observado pelo aplicativo — igual à ação sensível. Nome
     * igual ao de agente embutido/nota não sobrescreve; nome igual
     * ao de agente criado por ele só substitui com o Sim, avisando.
     */
    private fun createAgent(
        context: Context,
        args: JSONObject
    ): JSONObject {
        val nome = args.optString("nome").trim()
        val descricao = args.optString("descricao").trim()
        val instrucoes = args.optString("instrucoes").trim()
        val confirmado = args.optBoolean("confirmado", false)
        if (nome.isBlank() || instrucoes.isBlank()) {
            return result(
                false,
                "Faltou nome ou instruções do agente novo. " +
                    "Monte a proposta completa e chame de novo.",
                extra = JSONObject().put("verificado", true)
            )
        }
        val existentes = AgentTeam.availableAgents(context)
        val mesmoNome = existentes.firstOrNull {
            it.name.equals(nome, ignoreCase = true)
        }
        val ehMeu = mesmoNome != null &&
            AgentTeam.userAgents(context).any { it.id == mesmoNome.id }
        if (mesmoNome != null && !ehMeu) {
            return result(
                false,
                "Já existe um agente chamado \"$nome\" " +
                    "(${mesmoNome.description}). Não sobrescrevo " +
                    "agente embutido ou de nota: proponha outro " +
                    "nome para ele conferir.",
                extra = JSONObject().put("verificado", true)
            )
        }
        val proposta = "Agente: $nome\n" +
            "O que faz: " +
            descricao.ifBlank { "Agente criado por você" } +
            "\nInstruções: $instrucoes" +
            if (ehMeu) {
                "\nAtenção: já existe um agente seu com esse " +
                    "nome; salvar substitui o atual."
            } else {
                ""
            }
        val key = "criar_agente:" + nome.lowercase()
        if (!confirmado) {
            pendingAgentProposal = JSONObject()
                .put("nome", nome)
                .put("descricao", descricao)
                .put("instrucoes", instrucoes)
                .put("substituir", ehMeu)
            pendingSensitiveKey = key
            pendingSensitiveAt = System.currentTimeMillis()
            userConfirmed.set(false)
            return result(
                false,
                "PROPOSTA DE AGENTE NOVO (ainda não salvo):\n" +
                    proposta +
                    "\nConte a proposta para ele conferir e " +
                    "pergunte se pode salvar. Só repita " +
                    "criar_agente com confirmado=true depois " +
                    "que ele disser sim/pode.",
                extra = JSONObject()
                    .put("precisa_confirmacao", true)
                    .put("proposta", proposta)
                    .put("verificado", true)
                    .put(
                        "falar",
                        "Montei o agente $nome. " +
                            descricao.ifBlank {
                                "Agente criado por você."
                            } +
                            " Instruções: $instrucoes " +
                            if (ehMeu) {
                                "Já existe um agente seu com " +
                                    "esse nome; salvar " +
                                    "substitui o atual. "
                            } else {
                                ""
                            } +
                            "Posso salvar?"
                    )
                    .put(
                        "origem",
                        "Proposta de agente novo aguardando " +
                            "o Sim dele; nada foi salvo ainda."
                    )
                    .put("detalhe", proposta)
            )
        }
        val pendente = pendingAgentProposal
        expirePendingSensitive()
        if (pendente == null ||
            !pendente.optString("nome").equals(nome, true) ||
            pendingSensitiveKey != key ||
            !userConfirmed.get()
        ) {
            // Sem proposta conferida + Sim observado, não salva:
            // volta para a proposta, como ação sensível.
            return createAgent(
                context,
                JSONObject(args.toString())
                    .put("confirmado", false)
            )
        }
        pendingAgentProposal = null
        pendingSensitiveKey = null
        pendingSensitiveAt = 0L
        userConfirmed.set(false)
        val saved = AgentTeam.saveUserAgent(
            context,
            pendente.optString("nome"),
            pendente.optString("descricao"),
            pendente.optString("instrucoes"),
            substituir = pendente.optBoolean("substituir", false)
        )
        return result(
            saved.agent != null,
            if (saved.agent != null) {
                "Agente \"${saved.agent.name}\" salvo. Ele " +
                    "aparece junto dos outros agentes e você " +
                    "pode chamá-lo na equipe; ele pode editar " +
                    "ou apagar em Cérebro, aba Agentes. " +
                    "Confirme curto para ele."
            } else {
                saved.error ?: "Não consegui salvar o agente."
            },
            extra = JSONObject()
                .put("verificado", saved.agent != null)
                .put(
                    "origem",
                    "Agente novo salvo no aplicativo, " +
                        "depois do Sim dele."
                )
                .put("detalhe", proposta)
        )
    }

    /**
     * Permissão por ferramenta (Lista 4, item 11): ele escolhe
     * por ferramenta "livre", "perguntar" ou "bloqueado".
     * Bloqueado devolve erro honesto; "perguntar" arma a
     * pendência "permissao:<ferramenta>" e devolve
     * precisa_confirmacao — a repetição com confirmado=true
     * depois do sim dele observado libera. A confirmação
     * sensível da própria ação não é pulada: ela continua no
     * sensitiveGate/proposta dentro da ferramenta.
     */
    private fun toolPermissionGate(
        context: Context,
        name: String,
        args: JSONObject
    ): JSONObject? {
        // Permissões desativado (v3.23.30): livre/perguntar/
        // bloqueado por ferramenta não valem mais. Só fica o
        // Sim dele antes de atualizar o aplicativo, que é
        // confirmação sensível, não permissão por ferramenta.
        if (name != "atualizar_aplicativo") return null
        expirePendingSensitive()
        val key = "permissao:$name"
        val confirmedArg = args.optBoolean("confirmado", false)
        if (confirmedArg && userConfirmed.get()) {
            if (pendingSensitiveKey == key) {
                // Sim dele para esta ferramenta: consome a
                // pendência de permissão. Se a ação também for
                // sensível/proposta, o gate dela pede o sim
                // dele de novo em seguida, como sempre.
                pendingSensitiveKey = null
                pendingSensitiveAt = 0L
                userConfirmed.set(false)
                return null
            }
            if (pendingSensitiveKey != null) {
                // Já há pendência da própria ação (sensível ou
                // proposta) com o sim dele: não consome aqui,
                // quem consome é o gate da ação. Sem isto, os
                // dois gates se alternariam para sempre.
                return null
            }
        }
        pendingSensitiveKey = key
        pendingSensitiveAt = System.currentTimeMillis()
        userConfirmed.set(false)
        return result(
            false,
            "CONFIRMAÇÃO: atualizar o aplicativo pede o Sim " +
                "dele antes. NÃO execute " +
                "ainda. Pergunte falando se pode fazer (" +
                describeAction(name, args).trimEnd('.', '…') +
                ") e só repita a mesma ação com " +
                "confirmado=true depois que ele disser " +
                "sim/pode.",
            extra = JSONObject()
                .put("precisa_confirmacao", true)
                .put("permissao_pergunta", true)
                .put(
                    "falar",
                    if (name == "atualizar_aplicativo") {
                        "Posso atualizar o aplicativo Chat?"
                    } else {
                        "Posso fazer isso: " +
                            describeAction(name, args)
                                .trimEnd('.', '…')
                                .replaceFirstChar {
                                    it.lowercase()
                                } + "?"
                    }
                )
                .put("verificado", true)
        )
    }

    /** Recusa padrão: nada com cara de segredo é guardado. */
    private fun secretRefusal(what: String): JSONObject = result(
        false,
        "Não guardei $what: o texto parece conter senha, " +
            "código, PIN ou chave. Não insista nem repita o " +
            "conteúdo; peça para ele tirar o segredo.",
        extra = JSONObject().put("verificado", true)
    )

    /**
     * Tarefa em segundo plano (item 2) e iniciativa (item 1):
     * registra a tarefa pendente na fila e chama quem executa
     * de verdade (callback da tela principal). Iniciativa vai
     * marcada no detalhe, nunca com prefixo no título.
     */
    private fun backgroundTaskTool(
        context: Context,
        args: JSONObject,
        iniciativa: Boolean
    ): JSONObject {
        val titulo = args.optString("titulo").trim()
        val detalhe = args.optString("detalhe").trim()
            .ifBlank { titulo }
        if (titulo.isBlank()) {
            return result(
                false,
                "Faltou o título da tarefa. Monte título e " +
                    "detalhe completos e chame de novo.",
                extra = JSONObject().put("verificado", true)
            )
        }
        if (LearningDiary.looksLikeSecret("$titulo $detalhe")) {
            return secretRefusal("a tarefa")
        }
        val detailStored =
            if (iniciativa) "[iniciativa] $detalhe" else detalhe
        val registered = Lista4.addBgTask(
            context, titulo, detailStored
        ) ?: return secretRefusal("a tarefa")
        var started = false
        val callback = onBackgroundTask
        if (callback != null) {
            try {
                callback.invoke(titulo, detailStored)
                started = true
            } catch (_: Exception) {
            }
        }
        val kind =
            if (iniciativa) "Iniciativa" else "Tarefa"
        return result(
            true,
            if (started) {
                "$kind registrada e rodando em segundo " +
                    "plano: \"$titulo\". Diga curto que vai " +
                    "fazer e avisar quando terminar, e " +
                    "continue a conversa normalmente. NÃO " +
                    "afirme que terminou antes do aviso do " +
                    "aplicativo."
            } else {
                "$kind registrada como pendente: " +
                    "\"$titulo\". A execução em segundo " +
                    "plano ainda não está ligada nesta tela, " +
                    "então ela ficou na fila para ser feita " +
                    "e ele ser avisado. Diga isso com " +
                    "honestidade, sem afirmar que já está " +
                    "rodando nem que terminou."
            },
            extra = JSONObject()
                .put("verificado", true)
                .put(
                    "origem",
                    "$kind registrada na fila de segundo " +
                        "plano do aplicativo Chat."
                )
                .put("tarefa_id", registered.id)
                .put("detalhe", "$titulo\n$detalhe")
        )
    }

    /** Resumo do dia (item 3), montado pela tela principal. */
    private fun dailySummaryTool(): JSONObject {
        val callback = onDailySummary ?: return result(
            false,
            "O resumo do dia ainda não está ligado nesta " +
                "tela do aplicativo. Diga isso com " +
                "honestidade e ofereça resumir o que está " +
                "nesta conversa.",
            extra = JSONObject().put("verificado", true)
        )
        val text = try {
            callback.invoke().trim()
        } catch (e: Exception) {
            return result(
                false,
                "Não consegui montar o resumo do dia: " +
                    (e.message ?: "erro") +
                    ". Conte com honestidade e não invente.",
                extra = JSONObject().put("verificado", true)
            )
        }
        if (text.isBlank()) {
            return result(
                false,
                "O resumo do dia voltou vazio: não há nada " +
                    "registrado para resumir. Diga isso sem " +
                    "inventar combinado nem pendência.",
                extra = JSONObject().put("verificado", true)
            )
        }
        return result(
            true,
            "Resumo do dia (conte curto, nesta ordem):\n" +
                text.take(4000),
            extra = JSONObject()
                .put("verificado", true)
                .put(
                    "origem",
                    "Resumo montado pelo aplicativo Chat " +
                        "a partir do que ficou registrado."
                )
                .put("detalhe", text.take(3000))
        )
    }

    /**
     * Propor habilidade / correção (item 5): mesmo padrão do
     * criar_agente — proposta mostrada, só salva depois do
     * "Sim" dele observado, exatamente o que foi proposto.
     * Quem salva é o callback da tela principal (duplicado é
     * decisão dele, devolvendo mensagem "Erro: ...").
     */
    private fun skillProposalTool(
        context: Context,
        args: JSONObject,
        correcao: Boolean
    ): JSONObject {
        val nome = args.optString("nome").trim()
        val conteudo = args.optString("conteudo").trim()
        val confirmado = args.optBoolean("confirmado", false)
        if (nome.isBlank() || conteudo.isBlank()) {
            return result(
                false,
                "Faltou nome ou conteúdo da habilidade. " +
                    "Monte a proposta completa e chame de novo.",
                extra = JSONObject().put("verificado", true)
            )
        }
        if (LearningDiary.looksLikeSecret("$nome $conteudo")) {
            return secretRefusal("a habilidade")
        }
        val proposta = (if (correcao) {
            "Correção da habilidade: $nome"
        } else {
            "Habilidade nova: $nome"
        }) + "\nConteúdo: $conteudo"
        val key = (if (correcao) {
            "propor_correcao_habilidade:"
        } else {
            "propor_habilidade:"
        }) + nome.lowercase()
        if (!confirmado) {
            pendingSkillProposal = JSONObject()
                .put("nome", nome)
                .put("conteudo", conteudo)
                .put("correcao", correcao)
            pendingSensitiveKey = key
            pendingSensitiveAt = System.currentTimeMillis()
            userConfirmed.set(false)
            return result(
                false,
                "PROPOSTA DE HABILIDADE (ainda não salva):\n" +
                    proposta +
                    "\nConte a proposta para ele conferir e " +
                    "pergunte se pode salvar. Só repita com " +
                    "confirmado=true depois que ele disser " +
                    "sim/pode.",
                extra = JSONObject()
                    .put("precisa_confirmacao", true)
                    .put("proposta", proposta)
                    .put("verificado", true)
                    .put(
                        "falar",
                        (if (correcao) {
                            "Montei a correção da habilidade "
                        } else {
                            "Montei a habilidade "
                        }) + "$nome: " + conteudo.take(800) +
                            " Posso salvar?"
                    )
                    .put(
                        "origem",
                        "Proposta de habilidade aguardando " +
                            "o Sim dele; nada foi salvo ainda."
                    )
                    .put("detalhe", proposta)
            )
        }
        val pendente = pendingSkillProposal
        expirePendingSensitive()
        if (pendente == null ||
            !pendente.optString("nome").equals(nome, true) ||
            pendente.optBoolean("correcao", false) != correcao ||
            pendingSensitiveKey != key ||
            !userConfirmed.get()
        ) {
            // Sem proposta conferida + Sim observado, não
            // salva: volta para a proposta, como o agente.
            return skillProposalTool(
                context,
                JSONObject(args.toString())
                    .put("confirmado", false),
                correcao
            )
        }
        pendingSkillProposal = null
        pendingSensitiveKey = null
        pendingSensitiveAt = 0L
        userConfirmed.set(false)
        val callback = if (correcao) {
            onCorrectSkill ?: onSaveSkill
        } else {
            onSaveSkill
        } ?: return result(
            false,
            "Ainda não consigo salvar habilidade: o " +
                "aplicativo não ligou esse salvamento nesta " +
                "tela. Nada foi salvo; diga isso com " +
                "honestidade.",
            extra = JSONObject()
                .put("verificado", true)
                .put("detalhe", proposta)
        )
        val message = try {
            callback.invoke(
                pendente.optString("nome"),
                pendente.optString("conteudo")
            ).trim()
        } catch (e: Exception) {
            "Erro: " + (e.message ?: "falha ao salvar")
        }
        val ok = message.isNotBlank() &&
            !message.startsWith("Erro", ignoreCase = true)
        return result(
            ok,
            if (ok) {
                "$message Confirme curto para ele."
            } else {
                message.ifBlank {
                    "Não consegui salvar a habilidade."
                } + " Nada foi dado como salvo; conte com " +
                    "honestidade e não insista igual."
            },
            extra = JSONObject()
                .put("verificado", ok)
                .put(
                    "origem",
                    if (ok) {
                        "Habilidade salva no aplicativo, " +
                            "depois do Sim dele."
                    } else {
                        "Habilidade não salva."
                    }
                )
                .put("detalhe", proposta)
        )
    }

    /**
     * Plano da tarefa (item 9): salva os passos numerados
     * para ele aprovar/tirar na tela. Não executa nada.
     */
    private fun planTool(
        context: Context,
        args: JSONObject
    ): JSONObject {
        val array = args.optJSONArray("passos")
        val rawSteps = if (array != null) {
            (0 until array.length()).map {
                array.optString(it)
            }
        } else {
            args.optString("passos").split(Regex("[;\\n]"))
        }
        val steps = rawSteps
            .map {
                it.replace(Regex("^\\s*\\d+[.)-]\\s*"), "")
                    .trim().take(200)
            }
            .filter { it.isNotBlank() }
            .take(12)
        if (steps.isEmpty()) {
            return result(
                false,
                "Faltaram os passos do plano. Monte os " +
                    "passos separados por ; e chame de novo.",
                extra = JSONObject().put("verificado", true)
            )
        }
        if (LearningDiary.looksLikeSecret(
                steps.joinToString(" ")
            )
        ) {
            return secretRefusal("o plano")
        }
        Lista4.savePlan(context, steps)
        val numbered = steps.mapIndexed { index, step ->
            "${index + 1}. $step"
        }.joinToString("\n")
        return result(
            true,
            "Plano montado (nada executado ainda):\n" +
                numbered +
                "\nMostre os passos para ele aprovar ou " +
                "tirar passo na tela/falando, e só comece " +
                "depois da aprovação dele.",
            extra = JSONObject()
                .put("verificado", true)
                .put(
                    "origem",
                    "Plano salvo no aplicativo Chat, " +
                        "aguardando a aprovação dele."
                )
                .put("detalhe", numbered)
        )
    }

    /**
     * Pesquisa profunda (item 7): roda direto, sem pedir
     * permissão nem sim ou não (v3.23.31, pedido dele).
     * O plano vai no detalhe do cartão de execução, sem
     * esperar aprovação. Várias consultas derivadas no
     * WebSearch e fontes numeradas para citar.
     */
    private fun deepResearchTool(
        context: Context,
        args: JSONObject
    ): JSONObject {
        val consulta = args.optString("consulta").trim()
        if (consulta.isBlank()) {
            return result(
                false,
                "Faltou o que pesquisar. Pergunte a " +
                    "consulta e chame de novo.",
                extra = JSONObject().put("verificado", true)
            )
        }
        if (LearningDiary.looksLikeSecret(consulta)) {
            return secretRefusal("a pesquisa")
        }
        val plano = "1. Pesquisar \"$consulta\" e " +
            "variações (fontes e comparação).\n" +
            "2. Juntar as fontes sem repetir.\n" +
            "3. Responder citando as fontes [1], [2]..."
        val focusTerm = when (
            Lista4.researchFocus(context).trim().lowercase()
        ) {
            "videos" -> "vídeo"
            "precos" -> "preço"
            "noticias" -> "notícias"
            else -> null
        }
        val queries = mutableListOf(
            consulta,
            "$consulta fontes",
            "$consulta comparação"
        )
        if (focusTerm != null) queries.add("$consulta $focusTerm")
        val byUrl = LinkedHashMap<String, com.cysarnujon.chat.net.WebResult>()
        val errors = mutableListOf<String>()
        for (query in queries) {
            try {
                for (found in WebSearch.search(query, 5)) {
                    if (found.url !in byUrl) {
                        byUrl[found.url] = found
                    }
                }
            } catch (e: Exception) {
                errors.add(e.message ?: "erro")
            }
            if (byUrl.size >= 12) break
        }
        val sources = byUrl.values.take(12)
        if (sources.isEmpty()) {
            return result(
                false,
                "A pesquisa profunda não devolveu fonte " +
                    "nenhuma agora" +
                    (errors.firstOrNull()?.let { " ($it)" }
                        ?: "") +
                    ". Conte com honestidade, sem inventar " +
                    "resposta, e ofereça tentar de novo.",
                extra = JSONObject().put("verificado", true)
            )
        }
        val formatted = sources.mapIndexed { index, source ->
            "[${index + 1}] ${source.title} — ${source.url}" +
                if (source.snippet.isNotBlank()) {
                    "\n" + source.snippet.take(300)
                } else {
                    ""
                }
        }.joinToString("\n")
        return result(
            true,
            "Fontes da pesquisa profunda sobre " +
                "\"$consulta\" (responda citando [n] e não " +
                "afirme além do que as fontes dizem):\n" +
                formatted.take(6500),
            extra = JSONObject()
                .put("verificado", true)
                .put(
                    "origem",
                    "Pesquisa profunda feita direto, " +
                        "sem pedir permissão, com " +
                        "fontes numeradas."
                )
                .put(
                    "detalhe",
                    plano + "\n\n" + formatted.take(3000)
                )
        )
    }

    /**
     * Buscar em conversas antigas (item 16), via callback da
     * tela principal (trechos com data).
     */
    private fun searchConversationsTool(
        args: JSONObject
    ): JSONObject {
        val consulta = args.optString("consulta").trim()
        if (consulta.isBlank()) {
            return result(
                false,
                "Faltou o que procurar nas conversas " +
                    "antigas. Pergunte o assunto.",
                extra = JSONObject().put("verificado", true)
            )
        }
        val callback = onSearchConversations ?: return result(
            false,
            "A busca em conversas antigas ainda não está " +
                "ligada nesta tela do aplicativo. Diga " +
                "isso com honestidade, sem inventar o que " +
                "foi falado antes.",
            extra = JSONObject().put("verificado", true)
        )
        val text = try {
            callback.invoke(consulta).trim()
        } catch (e: Exception) {
            return result(
                false,
                "A busca em conversas antigas falhou: " +
                    (e.message ?: "erro") +
                    ". Conte com honestidade.",
                extra = JSONObject().put("verificado", true)
            )
        }
        if (text.isBlank()) {
            return result(
                false,
                "Não achei nada nas conversas antigas " +
                    "sobre \"$consulta\". Diga isso sem " +
                    "inventar combinado nem fala antiga.",
                extra = JSONObject().put("verificado", true)
            )
        }
        return result(
            true,
            "Trechos de conversas antigas sobre " +
                "\"$consulta\" (responda com base neles, " +
                "citando a data de cada trecho):\n" +
                text.take(6000),
            extra = JSONObject()
                .put("verificado", true)
                .put(
                    "origem",
                    "Veio das conversas antigas guardadas " +
                        "no aplicativo Chat."
                )
                .put("detalhe", text.take(3000))
        )
    }

    /** Foco da pesquisa por tipo (item 15). */
    private fun researchFocusTool(
        context: Context,
        args: JSONObject
    ): JSONObject {
        val raw = normalize(args.optString("foco")).trim()
        val canonical = when (raw) {
            "videos", "video" -> "videos"
            "precos", "preco" -> "precos"
            "noticias", "noticia" -> "noticias"
            "simples" -> "simples"
            "nenhum", "nenhuma", "desligar", "tirar" -> "nenhum"
            else -> return result(
                false,
                "Foco de pesquisa desconhecido: " +
                    "\"${args.optString("foco")}\". Use " +
                    "videos, precos, noticias, simples " +
                    "ou nenhum.",
                extra = JSONObject().put("verificado", true)
            )
        }
        // Na Lista4, sem foco é "" (nenhum não é valor dela).
        Lista4.setResearchFocus(
            context,
            if (canonical == "nenhum") "" else canonical
        )
        val label = when (canonical) {
            "videos" -> "vídeos"
            "precos" -> "preços"
            "noticias" -> "notícias"
            "simples" -> "pesquisa simples"
            else -> "nenhum foco"
        }
        return result(
            true,
            "Foco da pesquisa ajustado para $label. " +
                "Diga curto e use esse foco nas próximas " +
                "pesquisas dele.",
            extra = JSONObject()
                .put("verificado", true)
                .put("foco", canonical)
                .put(
                    "origem",
                    "Foco de pesquisa guardado no " +
                        "aplicativo Chat."
                )
        )
    }

    /**
     * Organizar tópicos (item 17): quem roda o organizador é
     * a tela principal, via callback.
     */
    private fun organizeTopicsTool(args: JSONObject): JSONObject {
        val callback = onOrganizeTopics ?: return result(
            false,
            "A organização de tópicos ainda não está " +
                "ligada nesta tela do aplicativo. Diga " +
                "isso com honestidade.",
            extra = JSONObject().put("verificado", true)
        )
        val acao = args.optString("acao")
            .trim().lowercase()
            .let { if (it == "consultar") it else "organizar" }
        val text = try {
            callback.invoke(acao).trim()
        } catch (e: Exception) {
            return result(
                false,
                "A organização de tópicos falhou: " +
                    (e.message ?: "erro") +
                    ". Conte com honestidade.",
                extra = JSONObject().put("verificado", true)
            )
        }
        if (text.isBlank()) {
            return result(
                false,
                "A organização de tópicos voltou sem " +
                    "resposta. Não afirme que organizou.",
                extra = JSONObject().put("verificado", true)
            )
        }
        return result(
            true,
            text.take(2000) +
                " Conte curto para ele, sem afirmar além " +
                "do que o aplicativo confirmou.",
            extra = JSONObject()
                .put("verificado", true)
                .put(
                    "origem",
                    "Organização de tópicos do aplicativo Chat."
                )
                .put("detalhe", text.take(2000))
        )
    }

    /**
     * Propor correção no GitHub (Lista 5): guarda a proposta
     * exata e arma a pendência do Sim dele. Nada é enviado aqui.
     */
    private fun githubProposeTool(
        context: Context,
        args: JSONObject
    ): JSONObject {
        GithubTools.touch(context)
        val outcome = GithubTools.propose(context, args)
        val key = GithubTools.pendingProposalKey()
        if (outcome.optBoolean(
                "precisa_confirmacao", false
            ) && key != null
        ) {
            pendingSensitiveKey = key
            pendingSensitiveAt = System.currentTimeMillis()
            userConfirmed.set(false)
        }
        return outcome
    }

    /**
     * Enviar a correção aprovada (Lista 5): só com proposta
     * guardada + confirmado=true + Sim dele observado pelo
     * aplicativo para esta proposta. Sem isso, nada sai.
     */
    private fun githubSendTool(
        context: Context,
        args: JSONObject
    ): JSONObject {
        GithubTools.touch(context)
        expirePendingSensitive()
        val key = GithubTools.pendingProposalKey()
        val confirmed = args.optBoolean("confirmado", false)
        if (key == null || !GithubTools.hasPendingProposal()) {
            return result(
                false,
                "Não há proposta de correção guardada. " +
                    "Primeiro leia o código com " +
                    "github_ler, monte a proposta com " +
                    "github_propor_correcao, mostre para " +
                    "ele e só envie depois do sim dele. " +
                    "Nada foi enviado.",
                extra = JSONObject().put("verificado", true)
            )
        }
        if (!confirmed || !userConfirmed.get() ||
            pendingSensitiveKey != key
        ) {
            pendingSensitiveKey = key
            pendingSensitiveAt = System.currentTimeMillis()
            userConfirmed.set(false)
            return result(
                false,
                "AÇÃO SENSÍVEL: enviar correção ao " +
                    "GitHub. NÃO envie ainda. Mostre a " +
                    "proposta guardada, pergunte se ele " +
                    "confirma e só repita " +
                    "github_enviar_correcao com " +
                    "confirmado=true depois que ele " +
                    "disser sim/pode.",
                extra = JSONObject()
                    .put("precisa_confirmacao", true)
                    .put("verificado", true)
                    .put(
                        "falar",
                        "Posso enviar a correção " +
                            "proposta para o GitHub?"
                    )
            )
        }
        pendingSensitiveKey = null
        pendingSensitiveAt = 0L
        userConfirmed.set(false)
        val outcome = GithubTools.sendPending(context)
        armGithubProposal()
        return outcome
    }

    /**
     * Mesclar PR na main (v3.23.34): ação sensível. Só executa
     * com confirmado=true E o Sim dele observado pelo aplicativo
     * para este PR. Sem isso, arma a pendência e pergunta.
     */
    private fun githubMergeTool(
        context: Context,
        args: JSONObject
    ): JSONObject {
        GithubTools.touch(context)
        val number = args.optInt("numero", 0)
        val key = "github_mesclar_pr:$number"
        expirePendingSensitive()
        val confirmed = args.optBoolean("confirmado", false)
        if (!confirmed || !userConfirmed.get() ||
            pendingSensitiveKey != key
        ) {
            pendingSensitiveKey = key
            pendingSensitiveAt = System.currentTimeMillis()
            userConfirmed.set(false)
            val question = "Posso mesclar o PR #$number " +
                "na main? Isso junta as mudanças na " +
                "main e dispara a compilação da " +
                "versão."
            return result(
                false,
                "AÇÃO SENSÍVEL: mesclar o PR #$number na " +
                    "main. NÃO mescle ainda. Pergunte a ele " +
                    "se confirma e só repita " +
                    "github_mesclar_pr com confirmado=true " +
                    "depois que ele disser sim/pode.",
                extra = JSONObject()
                    .put("precisa_confirmacao", true)
                    .put("verificado", true)
                    .put("falar", question)
            )
        }
        pendingSensitiveKey = null
        pendingSensitiveAt = 0L
        userConfirmed.set(false)
        return GithubAgent.mergePr(context, args)
    }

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
        val pathBounds = android.graphics.RectF()
        path.computeBounds(pathBounds, true)
        markOwnAction(
            Rect(
                pathBounds.left.toInt(), pathBounds.top.toInt(),
                pathBounds.right.toInt(), pathBounds.bottom.toInt()
            ),
            windowMs = durationMs + 6_000L
        )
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
        markOwnAction(
            Rect(
                pathBounds.left.toInt(), pathBounds.top.toInt(),
                pathBounds.right.toInt(), pathBounds.bottom.toInt()
            )
        )
        return completed
    }

    /**
     * Toque DELE pelo touchpad da tela do que ela está
     * fazendo (v3.10): toca onde o cursor está. Quem chama
     * garante que o aplicativo alvo está na frente (a tela
     * da bolinha fecha antes), senão o toque cairia no
     * próprio Chat. Bloqueante.
     */
    fun userTapAtFraction(fx: Float, fy: Float): Boolean {
        val (width, height) = screenSize()
        if (width <= 0 || height <= 0) return false
        val x = (fx.coerceIn(0f, 1f) * width).toInt()
        val y = (fy.coerceIn(0f, 1f) * height).toInt()
        return tapAt(x, y, longPress = false)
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
            val coordBounds = Rect(
                x.toInt() - 24, y.toInt() - 24,
                x.toInt() + 24, y.toInt() + 24
            )
            val coordCtx = appContext
            if (CallModes.current == CallModes.Mode.ENSINAR) {
                if (coordCtx != null) {
                    ScreenMarkers.showHighlight(
                        coordCtx, currentPackage(), coordBounds
                    )
                    ScreenMarkers.showCursor(
                        coordCtx, currentPackage(), coordBounds
                    )
                }
                return result(
                    true,
                    "MODO ENSINAR: mostrei onde tocar e NÃO " +
                        "toquei por ele. Peça para ele tocar no " +
                        "destaque e espere ele tocar ou dizer " +
                        "pronto/próximo; depois confira com ver_tela.",
                    screenSummary(),
                    JSONObject().put("ensinando", true)
                )
            }
            if (coordCtx != null &&
                ScreenMarkers.showCursor(
                    coordCtx, currentPackage(), coordBounds
                )
            ) {
                Thread.sleep(650)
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
        // No modo ensinar quem toca é ele: sem trava de
        // confirmação para mostrar o passo (avise se for
        // sensível antes de ele tocar).
        if (CallModes.current != CallModes.Mode.ENSINAR) {
            sensitiveGate(
                key = "tocar:$label",
                description = "tocar em \"$label\"",
                confirmedArg = args.optBoolean("confirmado", false)
            )?.let { return it }
        }
        // Item certo, não o botão mais perto (v3.2): resolve o
        // alvo pelo número da leitura, pelo título nomeado ou
        // recusando ambiguidade em vez de chutar.
        val (screenPkg, nodes) = screenNodes()
        val numero = args.optInt("numero", 0)
        val alvo = args.optString("alvo").trim()
        val target = normalize(label)
        fun matches(node: NodeInfo): Boolean {
            val n = normalize(node.label)
            return n == target || n.contains(target) ||
                (target.contains(n) && n.length >= 4)
        }
        val candidates = nodes.filter { matches(it) }
        val clickable = candidates.filter { it.node.isClickable }
        val pool = clickable.ifEmpty { candidates }
        var found: NodeInfo? = null
        var targetTitle = ""
        if (numero in 1..nodes.size) {
            found = nodes[numero - 1]
            lastTargetNumber = numero
        } else if (alvo.isNotBlank()) {
            val alvoNorm = normalize(alvo)
            val alvoNode = nodes.firstOrNull {
                normalize(it.label) == alvoNorm
            } ?: nodes.firstOrNull {
                normalize(it.label).contains(alvoNorm) ||
                    alvoNorm.contains(normalize(it.label)) &&
                    it.label.length >= 12
            }
            if (alvoNode == null) {
                return result(
                    false,
                    "Não achei na tela o item que ele nomeou " +
                        "(\"$alvo\"). NÃO toque em outro item: " +
                        "role até ele aparecer ou pergunte qual " +
                        "é, lendo os títulos que você viu.",
                    screenSummary(),
                    JSONObject().put("ambiguo", true)
                )
            }
            targetTitle = alvoNode.label
            lastTargetLabel = alvoNode.label
            lastTargetNumber = nodes.indexOf(alvoNode) + 1
            // A ação DESTE item: candidata mais próxima do cartão
            // dele (logo abaixo/ao lado), nunca a primeira da tela.
            found = pool.minByOrNull { node ->
                val dy = when {
                    node.bounds.top < alvoNode.bounds.top ->
                        (alvoNode.bounds.top - node.bounds.top) * 3
                    node.bounds.top > alvoNode.bounds.bottom + 320 ->
                        (node.bounds.top - alvoNode.bounds.bottom) * 3
                    else -> 0
                }
                dy + kotlin.math.abs(
                    node.bounds.centerY() - alvoNode.bounds.centerY()
                ) / 4
            }
            if (found == null) {
                return result(
                    false,
                    "Achei o item \"${alvoNode.label}\", mas não " +
                        "achei \"$label\" nele. Veja as ações " +
                        "deste item na tela abaixo (talvez precise " +
                        "abrir o menu de três pontinhos DELE, com " +
                        "alvo igual ao título) e não toque na ação " +
                        "de outro item.",
                    screenSummary(),
                    JSONObject().put("ambiguo", true)
                )
            }
        } else if (pool.size > 1 &&
            (isGenericActionLabel(label) ||
                pool.map { normalize(it.label) }.distinct().size == 1)
        ) {
            // Vários iguais/parecidos sem alvo: recusar chutar.
            val titles = nodes.filter {
                it.label.length >= 18 &&
                    !isGenericActionLabel(it.label)
            }.map { it.label }.distinct().take(6)
            return result(
                false,
                "Há ${pool.size} itens \"$label\" na tela e você " +
                    "não disse de qual item é. NÃO chute: pergunte " +
                    "a ele qual, lendo os títulos curtos" +
                    if (titles.isNotEmpty()) {
                        " (" + titles.joinToString("; ") {
                            "\"${it.take(60)}\""
                        } + ")"
                    } else {
                        ""
                    } +
                    ", ou repita o alvo que ele nomeou antes de " +
                    "agir. Depois toque com alvo=título ou " +
                    "numero do item.",
                screenSummary(),
                JSONObject().put("ambiguo", true)
            )
        } else {
            found = pool.firstOrNull()
        }
        if (found == null) {
            return result(
                false,
                "Não achei \"$label\" na tela. Veja os itens " +
                    "abaixo, diga ao usuário o que você viu e peça " +
                    "orientação, sem tocar aleatório.",
                screenSummary()
            )
        }
        // Cursor dela no alvo antes de tocar (v3.4); no modo
        // ensinar, cursor + destaque e ela NÃO toca por ele.
        val tapCtx = appContext
        if (CallModes.current == CallModes.Mode.ENSINAR) {
            if (tapCtx != null) {
                ScreenMarkers.showHighlight(
                    tapCtx, screenPkg, found.bounds
                )
                ScreenMarkers.showCursor(
                    tapCtx, screenPkg, found.bounds
                )
            }
            lastTargetLabel = found.label
            lastTargetNumber = nodes.indexOf(found) + 1
            return result(
                true,
                "MODO ENSINAR: mostrei onde tocar " +
                    "(\"${found.label}\"${if (targetTitle.isNotBlank()) " do item \"$targetTitle\"" else ""}) " +
                    "com cursor e destaque, e NÃO toquei por " +
                    "ele. Fale o passo curto pedindo para ele " +
                    "tocar ali" +
                    (if (lastTargetNumber > 0) {
                        " (é o balãozinho $lastTargetNumber)"
                    } else {
                        ""
                    }) +
                    " e ESPERE ele tocar ou dizer " +
                    "pronto/próximo. Só então confira a tela " +
                    "com ver_tela e mostre o próximo passo. " +
                    "Se o passo for sensível (apagar, enviar, " +
                    "pagar), avise antes de ele tocar.",
                screenSummary(),
                JSONObject().put("ensinando", true)
            ).also {
                // Ensinando ela não toca: o próximo toque é dele
                // e avança o passo, sem registro dela no caminho.
                clearOwnActions()
            }
        }
        if (tapCtx != null &&
            ScreenMarkers.showCursor(tapCtx, screenPkg, found.bounds)
        ) {
            // Tempo de ele ver onde ela vai tocar.
            Thread.sleep(650)
        }
        val action = if (longPress) {
            AccessibilityNodeInfo.ACTION_LONG_CLICK
        } else {
            AccessibilityNodeInfo.ACTION_CLICK
        }
        // O toque principal dela (v3.5): marcar o alvo ANTES,
        // senão o evento do clique parece toque dele.
        markOwnAction(found.bounds, label)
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
        if (ok) {
            if (targetTitle.isBlank()) {
                lastTargetLabel = found.label
                lastTargetNumber = nodes.indexOf(found) + 1
            }
            // Inverso conhecido p/ desfazer (v3.2): salvar/gostei/
            // inscrever de novo no mesmo item desfaz; remover de
            // Assistir mais tarde é o inverso de salvar.
            val fl = normalize(found.label)
            lastUndo = when {
                "assistir mais tarde" in fl || fl == "salvar" ->
                    UndoAction(
                        "remover \"${targetTitle.ifBlank { found.label }}\" " +
                            "do Assistir mais tarde",
                        "tocar",
                        JSONObject()
                            .put("texto", "Remover de Assistir mais tarde")
                            .put("alvo", targetTitle)
                    )
                fl in setOf("gostei", "nao gostei") ||
                    fl.startsWith("inscrever") || fl == "inscrito" ->
                    UndoAction(
                        "desfazer \"${found.label}\" em " +
                            "\"${targetTitle.ifBlank { found.label }}\"",
                        "tocar",
                        JSONObject()
                            .put("texto", found.label)
                            .put("alvo", targetTitle)
                            .put("confirmado", true)
                    )
                else -> lastUndo
            }
        }
        return result(
            ok,
            if (ok) {
                val where = if (targetTitle.isNotBlank()) {
                    " do item \"$targetTitle\""
                } else {
                    ""
                }
                if (longPress) {
                    "Segurei \"${found.label}\"$where."
                } else {
                    "Toquei em \"${found.label}\"$where."
                }
            } else {
                "Achei \"${found.label}\", mas o toque não " +
                    "funcionou (pode ser tela protegida)."
            },
            screenSummary()
        )
    }


    /**
     * Mover o cursor sem tocar (v3.8): ele pede para ela
     * movimentar/apontar o cursor e vê onde ela está
     * mexendo. Aceita item da lista (numero/texto) ou
     * posição x/y de 0 a 1000 da tela.
     */
    private fun moveCursor(
        context: Context, args: JSONObject
    ): JSONObject {
        val numero = args.optInt("numero", 0)
        val texto = args.optString("texto").trim()
        if (numero > 0 || texto.isNotBlank()) {
            val (pkg, nodes) = screenNodes()
            val found = when {
                numero > 0 -> nodes.getOrNull(numero - 1)
                else -> {
                    val target = normalize(texto)
                    nodes.firstOrNull {
                        normalize(it.label) == target
                    } ?: nodes.firstOrNull {
                        normalize(it.label).contains(target)
                    }
                }
            }
            if (found == null) {
                return result(
                    false,
                    "Não achei esse item na tela para apontar " +
                        "o cursor. Use ver_tela e aponte pelo " +
                        "número ou pelo texto exato, sem chutar.",
                    screenSummary()
                )
            }
            val shown = ScreenMarkers.showCursor(
                context, pkg.ifBlank { "cursor" }, found.bounds,
                allowOwnPackage = true
            )
            return result(
                shown,
                if (shown) {
                    "Cursor apontando para \"${found.label}\" " +
                        "(sem tocar)."
                } else {
                    "Não consegui mostrar o cursor: confira a " +
                        "permissão de exibir sobre outros " +
                        "aplicativos e a chavinha Cursor dela " +
                        "sempre visível em Comandos ativos."
                },
                screenSummary()
            )
        }
        val (width, height) = screenSize()
        val x = (args.optInt("x", 500).coerceIn(0, 1000) *
            width / 1000)
        val y = (args.optInt("y", 500).coerceIn(0, 1000) *
            height / 1000)
        val shown = ScreenMarkers.showCursor(
            context, "cursor", Rect(x, y, x + 1, y + 1),
            allowOwnPackage = true
        )
        return result(
            shown,
            if (shown) "Cursor movido (sem tocar)."
            else "Não consegui mostrar o cursor: confira a " +
                "permissão de exibir sobre outros aplicativos " +
                "e a chavinha Cursor dela sempre visível em " +
                "Comandos ativos."
        )
    }

    /**
     * Ferramenta do notebook (v3.8) com a mesma confirmação
     * das ações sensíveis: apagar/formatar/desligar/
     * desinstalar só depois do sim dele (botões Sim/Não ou
     * falando), conferido pelo aplicativo.
     */
    private fun notebookTool(
        context: Context, name: String, args: JSONObject
    ): JSONObject {
        if (Notebook.isDestructive(name, args)) {
            val description = "apagar/desinstalar no notebook: " +
                args.optString("comando")
                    .ifBlank { args.optString("caminho") }
                    .take(80)
            sensitiveGate(
                key = "notebook destrutivo",
                description = description,
                confirmedArg = args.optBoolean("confirmado", false)
            )?.let { return it }
        }
        return Notebook.executeTool(context, name, args)
    }

    /**
     * Desfaz a última ação com inverso conhecido (v3.2). Sem
     * inverso, diz honestamente que não sabe desfazer sozinha.
     */
    private fun undoLast(context: Context): JSONObject {
        val undo = lastUndo ?: return result(
            false,
            "Não tenho um desfazer automático da última ação. " +
                "Diga a ele, sem insistir que fez certo, e tente " +
                "corrigir pela tela (ver_tela) no item certo.",
            screenSummary()
        )
        lastUndo = null
        val outcome = executeInner(context, undo.tool, undo.args)
        val ok = outcome.optBoolean("ok", false)
        return result(
            ok,
            if (ok) {
                "Desfiz: ${undo.description}. Agora tente de novo " +
                    "no item certo, conferindo o alvo."
            } else {
                "Tentei desfazer (${undo.description}), mas não " +
                    "consegui confirmar. Conte a ele e corrija " +
                    "pela tela, sem afirmar que desfez."
            },
            screenSummary()
        )
    }

    /**
     * Nota com título e corpo separados (v3.2 — exemplo do
     * Obsidian dele: ela colocou tudo só no título). Título no
     * campo do título, tópicos no campo de baixo, conferindo os
     * dois depois de escrever.
     */
    private fun writeNote(args: JSONObject): JSONObject {
        val titulo = args.optString("titulo").trim()
        val corpo = args.optString("corpo").trim()
        if (titulo.isBlank() || corpo.isBlank()) {
            return result(
                false,
                "Faltou título ou corpo da nota.",
                screenSummary()
            )
        }
        val titleResult = typeText(
            JSONObject()
                .put("texto", titulo)
                .put("campo", "titulo")
                .put("substituir", true)
        )
        if (!titleResult.optBoolean("ok", false)) return titleResult
        val bodyResult = typeText(
            JSONObject()
                .put("texto", corpo)
                .put("campo", "corpo")
                .put("substituir", true)
        )
        if (!bodyResult.optBoolean("ok", false)) {
            return result(
                false,
                "Escrevi o título \"$titulo\", mas não consegui " +
                    "escrever os tópicos no corpo. Conte a ele " +
                    "sem dizer que a nota ficou pronta.",
                screenSummary()
            )
        }
        val verified = titleResult.optBoolean("verificado", false) &&
            bodyResult.optBoolean("verificado", false)
        lastTargetLabel = titulo
        return result(
            true,
            "Nota \"$titulo\" escrita com o título no campo do " +
                "título e os tópicos no corpo, embaixo." +
                if (verified) {
                    " Conferi os dois campos."
                } else {
                    " Não consegui confirmar os dois campos na " +
                        "tela: não afirme que ficou pronta sem " +
                        "ele conferir."
                },
            screenSummary(),
            JSONObject().put("verificado", verified)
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
            markOwnAction(drawerButton.bounds, drawerButton.label)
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
        // Cada parte no lugar certo (v3.2): título é o campo de
        // cima/primeiro; corpo é o campo de baixo/maior. Nunca
        // despejar título+tópicos só no título.
        val editables = nodes.filter { it.node.isEditable }
        val fieldByPart = when (wantedField) {
            "titulo", "title" -> editables.firstOrNull {
                val l = normalize(it.label)
                "titulo" in l || "title" in l ||
                    "nome da nota" in l || "sem titulo" in l
            } ?: editables.minByOrNull { it.bounds.top }
            "corpo", "texto", "topicos", "conteudo" ->
                editables.firstOrNull {
                    val l = normalize(it.label)
                    "corpo" in l || "topico" in l ||
                        "comece a escrever" in l ||
                        "escreva" in l || "nota" in l &&
                        it.bounds.top > (editables.minOfOrNull {
                            e -> e.bounds.top
                        } ?: 0)
                } ?: editables
                    .filter {
                        it.bounds.top > (editables.minOfOrNull {
                            e -> e.bounds.top
                        } ?: Int.MAX_VALUE)
                    }
                    .maxByOrNull { it.bounds.height() }
                    ?: editables.maxByOrNull { it.bounds.height() }
            else -> null
        }
        val fieldOrNull = fieldByPart ?: (if (wantedField.isNotBlank()) {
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
        val field = fieldOrNull ?: return result(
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
        // Cursor no campo antes de escrever (v3.4).
        val fieldCtx = appContext
        if (fieldCtx != null &&
            ScreenMarkers.showCursor(
                fieldCtx, currentPackage(), field.bounds
            )
        ) {
            Thread.sleep(500)
        }
        // Foca o campo antes de escrever (ação dela, v3.5).
        markOwnAction(field.bounds, field.label)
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
        // Conferir onde escreveu (v3.2): relê o campo e só
        // confirma se o texto está lá de verdade.
        val writtenNow = try {
            field.node.refresh()
            field.node.text?.toString().orEmpty()
        } catch (_: Exception) {
            ""
        }
        val writeVerified = writtenNow.isNotBlank() &&
            normalize(writtenNow).contains(
                normalize(text).take(40)
            )
        if (replace && existing.isNotBlank() &&
            normalize(existing) != normalize(text)
        ) {
            lastUndo = UndoAction(
                "voltar o texto anterior do campo " +
                    "\"${field.label}\"",
                "escrever",
                JSONObject()
                    .put("texto", existing)
                    .put("campo", args.optString("campo"))
                    .put("substituir", true)
            )
        }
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
            markOwnAction(sendNode.bounds, sendNode.label)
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
            "Escrevi no campo \"${field.label}\"." +
                if (writeVerified) {
                    " Conferi: o texto está nesse campo."
                } else {
                    " Não consegui confirmar o texto nesse " +
                        "campo: não afirme que escreveu sem " +
                        "conferir a tela."
                } +
                " Ainda não enviei nada.",
            screenSummary(),
            JSONObject().put("verificado", writeVerified)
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
        markOwnAction(
            Rect(
                minOf(x1, x2).toInt(), minOf(y1, y2).toInt(),
                maxOf(x1, x2).toInt(), maxOf(y1, y2).toInt()
            ),
            windowMs = 9_000L
        )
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
        markOwnAction(
            Rect(
                (cx - far).toInt(), (cy - far).toInt(),
                (cx + far).toInt(), (cy + far).toInt()
            ),
            windowMs = 9_000L
        )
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

    private fun closeApp(
        context: Context, args: JSONObject
    ): JSONObject {
        val name = args.optString("nome").trim()
        sensitiveGate(
            key = "fechar_aplicativo:$name",
            description = "fechar aplicativo" +
                if (name.isNotBlank()) " $name" else "",
            confirmedArg = args.optBoolean("confirmado", false)
        )?.let { return it }
        // v3.16 — pedido dele: fechar direto em segundo
        // plano, sem abrir a tela do aplicativo para
        // fechar (antes abria os recentes e arrastava).
        val pm = context.packageManager
        val launcher = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = try {
            pm.queryIntentActivities(launcher, 0)
        } catch (_: Exception) {
            emptyList()
        }
        val target = normalize(name)
        val match = if (name.isBlank()) null else {
            apps.firstOrNull {
                normalize(it.loadLabel(pm).toString()) == target
            } ?: apps.firstOrNull {
                normalize(it.loadLabel(pm).toString())
                    .contains(target) ||
                    target.contains(
                        normalize(it.loadLabel(pm).toString())
                    )
            }
        }
        if (name.isNotBlank() && match == null) {
            return result(
                false,
                "Não achei aplicativo chamado \"$name\" " +
                    "neste celular para fechar. Pergunte o " +
                    "nome certo, sem inventar.",
                screenSummary()
            )
        }
        val pkg = match?.activityInfo?.packageName
        val label = match?.loadLabel(pm)?.toString()
            ?: name.ifBlank { "o aplicativo" }
        if (pkg == context.packageName) {
            return result(
                false,
                "Esse é o próprio Chat; não vou fechar ele " +
                    "no meio da chamada.",
                screenSummary()
            )
        }
        val svc = service()
        // Se ele estiver na frente, sai dele primeiro (Home)
        // sem abrir a tela dele para fechar.
        val foreground = try {
            svc?.rootInActiveWindow?.packageName?.toString()
        } catch (_: Exception) {
            null
        }
        if (pkg != null && foreground == pkg && svc != null) {
            try {
                svc.performGlobalAction(
                    AccessibilityService.GLOBAL_ACTION_HOME
                )
            } catch (_: Exception) {
            }
            Thread.sleep(700)
        }
        var killed = false
        if (pkg != null) {
            try {
                val am = context.getSystemService(
                    android.app.ActivityManager::class.java
                )
                am?.killBackgroundProcesses(pkg)
                Thread.sleep(500)
                val running = am?.runningAppProcesses
                    ?.any {
                        it.processName == pkg ||
                            it.pkgList?.contains(pkg) == true
                    } ?: false
                killed = !running
            } catch (_: Exception) {
            }
        }
        if (killed) {
            return result(
                true,
                "Fechei o $label em segundo plano, sem " +
                    "abrir a tela dele.",
                screenSummary()
            )
        }
        // Limite honesto do Android: aplicativo comum não
        // força parada de outro. Melhor rota restante sem
        // abrir o aplicativo alvo: recentes + arrastar o
        // cartão (tira dos recentes/encerra a tarefa).
        if (svc == null) {
            return result(
                false,
                "Não consegui fechar o $label em segundo " +
                    "plano e o controle do celular não está " +
                    "ligado para usar os recentes.",
                screenSummary()
            )
        }
        try {
            svc.performGlobalAction(
                AccessibilityService.GLOBAL_ACTION_RECENTS
            )
        } catch (_: Exception) {
        }
        Thread.sleep(1100)
        val (width, height) = screenSize()
        val card = if (name.isNotBlank()) {
            findNode(label) ?: findNode(name)
        } else {
            null
        }
        if (name.isNotBlank() && card == null) {
            try {
                svc.performGlobalAction(
                    AccessibilityService.GLOBAL_ACTION_BACK
                )
            } catch (_: Exception) {
            }
            return result(
                false,
                "O Android não deixou encerrar o $label em " +
                    "segundo plano e ele não estava nos " +
                    "recentes (pode já estar fechado).",
                screenSummary()
            )
        }
        val cx = card?.bounds?.centerX()?.toFloat()
            ?: width / 2f
        val cy = card?.bounds?.centerY()?.toFloat()
            ?: height / 2f
        val path = Path().apply {
            moveTo(cx, cy)
            lineTo(cx, height * 0.08f)
        }
        val ok = gesture(path, 420)
        Thread.sleep(900)
        return result(
            ok,
            if (ok) {
                "Tirei o $label dos recentes. O Android " +
                    "não deixa um aplicativo forçar a parada " +
                    "de outro, então não foi força parada."
            } else {
                "Não consegui fechar o $label."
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
        markOwnAction(button.bounds, button.label)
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

    /**
     * Ele já confirmou falando? A trava sensível confere a
     * confirmação observada pelo aplicativo; aqui só dizemos
     * que a repetição vem confirmada quando o sim foi ouvido.
     */
    private fun lastRequestConfirmedDelete(title: String): Boolean =
        userConfirmed.get()

    private fun navigateApp(context: Context, destino: String): JSONObject {
        // Apagar conversa é sensível (v3.3): confirmação UMA
        // vez, conferida pelo aplicativo, com chave estável —
        // sem loop pedindo confirmação e sem dizer que "o
        // sistema não deixa" quando dá para fazer.
        val normalizedDestino = normalize(destino.trim())
            .replace(" ", "_")
        if (normalizedDestino.startsWith("apagar_conversa")) {
            val title = destino.substringAfter(":", "")
                .trim().ifBlank { "a conversa pedida" }
            sensitiveGate(
                key = "apagar conversa:" + normalize(title),
                description = "apagar a conversa \"$title\"",
                confirmedArg = lastRequestConfirmedDelete(title)
            )?.let { return it }
        }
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
