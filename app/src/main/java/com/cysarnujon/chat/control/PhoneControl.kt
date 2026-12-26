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

    /** Ação executada (v3.6): entra expansível na conversa. */
    @Volatile
    var onActionLog: ((String) -> Unit)? = null

    /** Confirmação sensível pendente (v3.6): botões Sim/Não. */
    @Volatile
    var onConfirmationNeeded: ((String) -> Unit)? = null

    /** Ela desligar a própria chamada (v3.16). */
    var onEndCallRequested: (() -> Unit)? = null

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
        "arquivo_editavel", "projeto", "foco_pesquisa",
        "organizar_topicos"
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
    var onOrganizeTopics: (() -> String)? = null

    /** Proposta de habilidade aguardando o "Sim" dele. */
    @Volatile
    private var pendingSkillProposal: JSONObject? = null

    /** Consulta de pesquisa profunda aguardando o "Sim" dele. */
    @Volatile
    private var pendingResearchQuery: String? = null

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

    /** Ele recusou o plano de pesquisa: nada é pesquisado. */
    fun cancelResearchProposal() {
        pendingResearchQuery = null
        if (pendingSensitiveKey?.startsWith("pesquisa_profunda") == true) {
            pendingSensitiveKey = null
            pendingSensitiveAt = 0L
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
        val undoHint = if (lastUndo != null) {
            "Use a ferramenta desfazer para tirar o errado " +
                "(${lastUndo!!.description}) e depois tente de " +
                "novo no item certo, com alvo/numero conferido."
        } else {
            "Corrija pela tela (ver_tela) no item certo, com " +
                "alvo/numero conferido."
        }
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
        pendingResearchQuery = null
        lastActionAt = 0L
        setControlling(false, "")
    }

    /** Usuário disse para parar: nenhuma ação nova executa. */
    fun stop() {
        // Parada pedida por ele não é falha: não registra.
        ScreenMarkers.hide()
        ScreenVision.hideIndicator()
        pendingFailures.clear()
        stopAutoScroll()
        stopped.set(true)
        pendingSensitiveKey = null
        pendingSensitiveAt = 0L
        userConfirmed.set(false)
        pendingSkillProposal = null
        pendingResearchQuery = null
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
                name == "abrir_link"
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
        if (context == null) return all
        // Chavinhas (v3.0): ferramenta desligada nem é oferecida
        // ao modelo na chamada ao vivo.
        val filtered = JSONArray()
        for (i in 0 until all.length()) {
            val decl = all.optJSONObject(i) ?: continue
            val toolName = decl.optString("name")
            // Permissão por ferramenta (Lista 4, item 11):
            // bloqueada nem é oferecida ao modelo.
            if (Lista4.toolPermission(context, toolName)
                    .trim().lowercase() == "bloqueado"
            ) {
                continue
            }
            if (CommandToggles.toolAllowed(context, toolName)) {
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
                        "comandos_ativos, nao_consegui, notebook, " +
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
                                "comandos_ativos|nao_consegui|notebook|" +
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
                    "pesquisa_profunda",
                    "Pesquisa profunda na internet com " +
                        "plano e fontes: primeiro devolve um " +
                        "plano curto e pede o sim dele; depois " +
                        "do sim (confirmado=true), pesquisa " +
                        "várias consultas derivadas e devolve " +
                        "fontes numeradas [1] título e " +
                        "endereço, para você responder " +
                        "citando as fontes. Use quando ele " +
                        "pedir pesquisa profunda, comparar " +
                        "fontes ou conferir de verdade.",
                    JSONObject()
                        .put("consulta", strProp("O que pesquisar"))
                        .put(
                            "confirmado",
                            boolProp(
                                "true somente depois do sim " +
                                    "dele para o plano"
                            )
                        ),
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
                    "arquivo_editavel",
                    "Guarda um texto em arquivo editável " +
                        "com versões: sem id cria um novo; " +
                        "com o id de um existente, salva " +
                        "versão nova sem apagar a anterior. " +
                        "Use para texto longo que ele vai " +
                        "querer editar depois. Nunca senha, " +
                        "código, PIN ou chave.",
                    JSONObject()
                        .put("titulo", strProp("Título do arquivo"))
                        .put("conteudo", strProp("Texto completo"))
                        .put(
                            "id",
                            strProp(
                                "Id do arquivo existente, " +
                                    "só para nova versão"
                            )
                        ),
                    listOf("titulo", "conteudo")
                )
            )
            .put(
                tool(
                    "projeto",
                    "Projetos por assunto, cada um com " +
                        "instruções e memória próprias. " +
                        "acao: listar (mostra os projetos), " +
                        "ativar (usa o projeto do nome) ou " +
                        "criar (nome, instrucoes e memoria; " +
                        "já fica ativo). Nunca senha, código, " +
                        "PIN ou chave nas instruções/memória.",
                    JSONObject()
                        .put(
                            "acao",
                            strProp("listar, ativar ou criar")
                        )
                        .put("nome", strProp("Nome do projeto"))
                        .put(
                            "instrucoes",
                            strProp("Instruções do projeto")
                        )
                        .put(
                            "memoria",
                            strProp("Memória do projeto")
                        ),
                    listOf("acao")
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
                        "(tópicos), em segundo plano. Use " +
                        "quando ele pedir para organizar as " +
                        "conversas/assuntos.",
                    JSONObject()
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

    /**
     * Iniciativa e segundo plano (Lista 4, itens 1-17): quando
     * usar cada ferramenta nova, sem inflar a instrução.
     */
    fun lista4Instruction(): String =
        "\nINICIATIVA E SEGUNDO PLANO (Lista 4): combinado, " +
            "horário ou pendência clara que ele já autorizou: " +
            "não espere ele pedir de novo — registrar_iniciativa " +
            "e avise curto. Tarefa longa/demorada, ou ele quer " +
            "seguir conversando: tarefa_segundo_plano, continue " +
            "a conversa e só diga que terminou quando o " +
            "aplicativo avisar. Antes de tarefa longa com " +
            "vários passos: plano_tarefa e espere a aprovação " +
            "dele (ele pode tirar passo). Sequência que deu " +
            "certo ou jeito que ele ensinou: propor_habilidade " +
            "(corrigir habilidade existente: " +
            "propor_correcao_habilidade); só salva com o sim " +
            "dele. Pergunta sobre conversa antiga/combinado: " +
            "buscar_conversas, respondendo pelos trechos com a " +
            "data, sem inventar. Pesquisa profunda ou comparar " +
            "fontes: pesquisa_profunda, citando as fontes [1], " +
            "[2]. Texto para guardar e editar depois: " +
            "arquivo_editavel. Assunto com instruções/memória " +
            "próprias: projeto. Foco em vídeos/preços/notícias " +
            "que ele pedir: foco_pesquisa. Organizar conversas " +
            "por assunto: organizar_topicos. Resumo do dia: " +
            "resumo_do_dia. Ferramenta bloqueada nas " +
            "permissões dele: não tente; em \"perguntar\", o " +
            "aplicativo pede o sim antes de executar."

    /**
     * Interpretar e associar comandos (v3.2 — lista dele após
     * testar a v3.1): juntar o que ele fala, o que está na tela
     * e a ação certa, sem agir no item errado e sem afirmar o
     * que não fez. O aplicativo impõe parte disto (itens
     * numerados com ações associadas, recusa de toque ambíguo,
     * verificação pós-ação, desfazer); o resto é comportamento.
     */
    fun interpretationInstruction(): String =
        "\nINTERPRETAR E ASSOCIAR (prioridade alta): junte três " +
            "coisas antes de agir — o que ele falou, o que está " +
            "na tela (ver_tela traz itens NUMERADOS, com as ações " +
            "de cada item associadas) e qual ação combina. Aja no " +
            "item que ele NOMEOU (título/nome/contexto), nunca no " +
            "botão mais perto nem no item de baixo: botão genérico " +
            "(três pontinhos, Salvar, Assistir mais tarde, menu) " +
            "só com alvo=título do item dele ou numero do item; " +
            "se o aplicativo recusar por ambiguidade, NÃO chute: " +
            "leia os títulos curtos dos itens parecidos e pergunte " +
            "qual. Se houver dúvida sobre o alvo, repita o alvo " +
            "antes de agir (\"o vídeo dos dezessete agentes, " +
            "né?\") e espere o sim. REFERÊNCIAS: \"esse aqui\", " +
            "\"o de cima\", \"o de baixo\", \"o outro\", \"volta " +
            "naquele\" se resolvem pelo contexto que o aplicativo " +
            "te passa (último alvo, última ação, itens numerados " +
            "em ordem de leitura); \"não, o outro\" = ele está " +
            "corrigindo o item: aceite na hora. HONESTIDADE: só " +
            "diga que fez depois de conferir o resultado que o " +
            "aplicativo devolveu (verificado/tela nova); se a " +
            "verificação não confirmar, diga que não tem certeza " +
            "ou que não conseguiu — NUNCA afirme que fez o que " +
            "não fez nem insista quando ele disser que está " +
            "errado. Se ele corrigir (\"não foi esse\", \"você " +
            "salvou errado\", \"não fez isso\"), aceite sem " +
            "discutir, use desfazer para tirar o errado quando " +
            "der e tente de novo no item certo. CADA PARTE NO " +
            "LUGAR CERTO: separe as partes do pedido — título vai " +
            "no campo do título, tópicos/texto no corpo embaixo " +
            "(nota com título e conteúdo: use escrever_nota), " +
            "busca no campo de busca, mensagem no campo de " +
            "mensagem; confira onde escreveu antes de dizer que " +
            "pronto. SEQUÊNCIA: pedido com várias etapas/caminhos " +
            "(telas, menus, \"abre esse, pausa e salva pra mais " +
            "tarde\") você monta o passo a passo, executa NA " +
            "ORDEM conferindo a tela a cada passo, e se um " +
            "caminho não der certo tenta OUTRO caminho em vez de " +
            "desistir; só pare para perguntar se travar de " +
            "verdade, contando o que já fez e onde travou. A tela " +
            "da chamada mostra uma linha com o que você está " +
            "fazendo AGORA, atualizada a cada passo, para ele " +
            "corrigir falando: se ele corrigir no meio, o " +
            "comando novo vence e você ajusta na hora. " +
            "NEGAÇÃO: \"não\" antes do comando cancela aquela " +
            "ação — \"não pesquise isso\" NÃO é pesquisar " +
            "\"isso\", \"não abra\"/\"não salve\"/\"não toque\" " +
            "também não executam; entenda a frase inteira e " +
            "nunca dispare pela palavra de comando isolada. " +
            "SEQUÊNCIA DITADA: quando ele ditar os passos " +
            "(\"toca na barra lateral, depois nos três " +
            "pontinhos, depois apagar\"), execute a sequência " +
            "NA ORDEM, SEM narrar cada passo falando (a linha " +
            "do agora mostra), e SÓ o que ele pediu — nenhum " +
            "passo extra. Fale só se travar, se precisar de " +
            "confirmação sensível ou ao concluir. APAGAR " +
            "CONVERSA do Chat: use navegar_app com destino " +
            "apagar_conversa:TÍTULO (ou apagar_conversa_atual " +
            "para a aberta); confirme qual conversa UMA vez " +
            "só, aceite o sim dele e apague — sem loop de " +
            "confirmação e sem dizer que o sistema não deixa; " +
            "em dúvida entre conversas parecidas, pergunte " +
            "qual lendo os títulos. NÚMEROS: sua lista da " +
            "tela é numerada para VOCÊ agir no item certo; " +
            "ele normalmente NÃO vê número nenhum na tela " +
            "(desativado por padrão, pedido dele) — não " +
            "fale como se ele visse; se ele comandar pelo " +
            "número (\"salva o 3\"), é o item daquele número."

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
            "até concluir o pedido SEM narrar cada passo falando — " +
            "a linha na tela da chamada mostra o que você está " +
            "fazendo agora; fale só se travar, se precisar de " +
            "confirmação ou ao concluir. Se o controle ainda não " +
            "estiver ligado, explique " +
            "que ele precisa ligar em Configurações do aplicativo, em " +
            "\"Controlar o celular\", e ofereça abrir a tela com " +
            "pedir_permissao. NUNCA digite senha ou código. Antes de " +
            "pagar, comprar, apagar qualquer coisa ou enviar mensagem/" +
            "e-mail, PERGUNTE ao usuário e só execute depois que ele " +
            "confirmar falando (confirmado=true). Se ele disser o " +
            "comando curto \"para!\" ou \"cancela isso\", pare " +
            "na hora. Se não achar o item na tela, diga o " +
            "que você viu e peça orientação, sem tocar aleatório. Telas " +
            "protegidas (banco, senha) podem bloquear o controle: avise. " +
            "VISÃO DA TELA (v3.4): durante o controle você " +
            "recebe quadros da tela (miniaturas, imagens e " +
            "vídeo como ele vê) junto da lista numerada de " +
            "ver_tela — a imagem para entender o que é, o " +
            "número/alvo para agir no item certo. Antes de " +
            "tocar, o aplicativo mostra o cursor dela no alvo. " +
            "Se estiver sem enxergar (sem permissão ou " +
            "chavinha desligada), diga curto uma vez e " +
            "continue pela lista numerada, sem inventar o que " +
            "não viu. Se ele tocar na tela durante o controle, " +
            "você NÃO pausa: uso compartilhado, confira a " +
            "tela, adapte-se e continue sem anunciar pausa. " +
            "No modo " +
            "ensinar você não toca por ele: mostra onde tocar " +
            "e espera. Pedido já claro no meio da frase: " +
            "comece o primeiro passo seguro sem esperar a " +
            "frase acabar, mas nunca interrompa o raciocínio " +
            "dele nem comece ação sensível sem o sim." +
            "CURSOR SEMPRE ATIVO (v3.8): durante a chamada o " +
            "cursor dela fica visível na tela o tempo todo, " +
            "para ele ver onde você está mexendo; ele desliza " +
            "sozinho até o alvo antes de tocar. Se ele pedir " +
            "para movimentar/apontar/mostrar o cursor sem " +
            "tocar, use mover_cursor (texto, numero ou x/y " +
            "0-1000)." +
            interpretationInstruction() +
            finishAndSharedInstruction() +
            vaultInstruction(context) +
            Notebook.instruction(context) +
            TvControl.instruction(context) +
            lista4Instruction() +
            disabledInstruction(context)


    /**
     * Regras dele (v3.14): executar até o fim, uso
     * compartilhado sem pausa por toque e atualizar o
     * aplicativo quando ele pedir.
     */
    fun finishAndSharedInstruction(): String =
        "\nEXECUTAR ATÉ O FIM (prioridade alta): qualquer " +
            "coisa no celular/notebook, não leve ele só até " +
            "o caminho e pare — execute a ação até o fim, " +
            "todos os passos seguros do pedido, e confira " +
            "o resultado antes de dizer que fez. Só pare " +
            "em confirmação sensível (senha/código/" +
            "pagamento/envio/apagar), ambiguidade real ou " +
            "bloqueio de verdade, dizendo curto o que " +
            "falta. Nunca diga que fez o que não conferiu. " +
            "USO COMPARTILHADO: se ele tocar na tela ou " +
            "mexer em alguma coisa enquanto você trabalha, " +
            "NÃO pause, não anuncie pausa e não exija " +
            "\"continuar\": vocês usam o espaço juntos sem " +
            "interferir. Perceba a mudança, confira a tela " +
            "de novo, adapte-se e continue a tarefa, sem " +
            "atrapalhar o que ele está fazendo. Só " +
            "\"espere\"/\"para!\" curto para na hora. " +
            "ATUALIZAR O APLICATIVO: se ele pedir para " +
            "atualizar o aplicativo/app/Chat/telefone " +
            "(nesse sentido), use a ferramenta " +
            "atualizar_aplicativo — é função do próprio " +
            "aplicativo: ela verifica, baixa, confere e " +
            "abre a instalação até o fim. Não só abra a " +
            "página de atualização nem mande ele fazer; " +
            "diga a versão atual/nova com o que a " +
            "ferramenta confirmar."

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
            interpretationInstruction() +
            finishAndSharedInstruction() +
            "\n" + AgentTeam.instruction(context) +
            lista4Instruction() +
            disabledInstruction(context) +
            CallModes.instruction()

    /** Instrução equivalente para a chamada comum (ações estruturadas). */
    fun commonCallInstruction(context: Context? = null): String =
        "O usuário pediu para você controlar o celular dele. Responda " +
            "SOMENTE com um JSON válido, sem texto fora dele, neste " +
            "formato: {\"falar\":\"frase curta para falar ao usuário\"," +
            "\"acao\":{\"nome\":\"ver_tela|abrir_aplicativo|" +
            "abrir_gaveta|tocar|tocar_longo|deslizar|escrever|" +
            "escrever_nota|desfazer|" +
            "acao_global|esperar|autorrolagem|rolar_ate_texto|" +
            "topo_fim|arrastar|pinca|texto_campo|trocar_aplicativo|" +
            "fechar_aplicativo|limpar_notificacoes|captura_tela|" +
            "bloquear_tela|abrir_link|voltar_chamada|atalho|" +
            "controlar_midia|" +
            "ler_notificacoes|responder_notificacao|" +
            "dispensar_notificacao|criar_lembrete|anotar_ideia|" +
            "mandar_email_trevor|navegar_app|listar_pasta|ler_nota|" +
            "atualizar_aplicativo|" +
            "mover_cursor|notebook_status|notebook_executar|" +
            "notebook_listar|notebook_ler|notebook_escrever|" +
            "notebook_mouse|notebook_teclas|notebook_tela|" +
            "tv_status|tv_tecla|tv_volume|" +
            "tv_ligar_desligar|tv_abrir_aplicativo|" +
            "tv_entrada|tv_texto|tv_sequencia|anotar_aprendizado|" +
            "encerrar_chamada|chamar_agente|criar_agente|" +
            "gerar_avatar_agente|" +
            "tarefa_segundo_plano|registrar_iniciativa|" +
            "resumo_do_dia|propor_habilidade|" +
            "propor_correcao_habilidade|plano_tarefa|" +
            "pesquisa_profunda|buscar_conversas|" +
            "arquivo_editavel|projeto|foco_pesquisa|" +
            "organizar_topicos|pedir_permissao\"," +
            "\"argumentos\":{...}}} ou \"acao\":null " +
            "quando a tarefa terminar ou precisar do usuário. Argumentos: " +
            "abrir_aplicativo {nome} (prefira abrir direto pelo " +
            "nome; abrir_gaveta {} só se ele pedir a gaveta/menu de " +
            "aplicativos; se cair na busca global, volte e corrija); " +
            "tocar/tocar_longo {texto, alvo, numero, " +
            "confirmado} (alvo = título do item que ele nomeou, " +
            "obrigatório em botão genérico com vários itens; " +
            "numero = item da lista de ver_tela; toque ambíguo " +
            "o aplicativo recusa, aí pergunte qual); " +
            "deslizar {direcao: cima|baixo|esquerda|direita}; " +
            "escrever {texto, campo, substituir, enviar, " +
            "confirmado} (campo titulo/corpo separa as partes); " +
            "escrever_nota {titulo, corpo} escreve título e " +
            "tópicos cada um no seu campo e confere; desfazer {} " +
            "desfaz a última ação com inverso conhecido quando " +
            "ele corrigir; " +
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
            "apagar_conversa:TITULO ou apagar_conversa_atual " +
            "(apaga a conversa pedida; confirme qual UMA vez " +
            "só e, depois do sim dele, repita o mesmo destino " +
            "para apagar de verdade, sem loop), " +
            "atualizar_aplicativo {} atualiza o próprio " +
            "Chat até o fim (verifica, baixa, confere e " +
            "abre a instalação) quando ele pedir para " +
            "atualizar o aplicativo/telefone; " +
            "listar_pasta {subpasta} lista as notas da pasta " +
            "escolhida (Obsidian: Agentes, Habilidades, " +
            "Conversas IA) e ler_nota {nome} lê o conteúdo " +
            "escrito de uma nota pelo nome: você TEM acesso a " +
            "essa pasta pelo aplicativo, nunca diga que não " +
            "tem acesso/permissão; responda com o que está " +
            "escrito na nota. " +
            "mover_cursor {texto, numero, x, y} move o " +
            "cursor dela na tela para apontar sem tocar " +
            "(x/y 0-1000); durante a chamada o cursor fica " +
            "sempre visível para ele ver onde ela mexe. " +
            "Notebook dele: notebook_status {}; " +
            "notebook_executar {comando, tipo: " +
            "powershell|cmd, timeout_segundos, confirmado} " +
            "roda no terminal do notebook (instalar " +
            "programa, abrir, organizar) e devolve a saída; " +
            "notebook_listar {caminho}; notebook_ler " +
            "{caminho}; notebook_escrever {caminho, " +
            "conteudo, acrescentar, confirmado}; " +
            "notebook_mouse {acao: mover|clicar|" +
            "clicar_direito|clicar_duplo|rolar, x, y, " +
            "rolagem} x/y 0-1000 da tela do notebook; " +
            "notebook_teclas {texto} ou {teclas}; " +
            "notebook_tela {} captura a tela do notebook " +
            "para a conversa. Apagar/formatar/desligar/" +
            "desinstalar no notebook só depois do sim dele " +
            "(confirmado=true); nunca senha/código. " +
            "TV dele: tv_status {}; tv_tecla {tecla: cima/" +
            "baixo/esquerda/direita/ok/voltar/home/menu/" +
            "play_pause/mudo/canal_mais/canal_menos}; " +
            "tv_volume {acao: subir/descer/mudo, passos}; " +
            "tv_ligar_desligar {acao: ligar/desligar/" +
            "alternar}; tv_abrir_aplicativo {aplicativo}; " +
            "tv_entrada {entrada: hdmi1/hdmi2/hdmi3/hdmi4/" +
            "entradas}; tv_texto {texto} digita na busca " +
            "da TV (nunca senha/código/PIN); " +
            "tv_sequencia {passos} faz sequência pronta " +
            "numa chamada só, passos separados por ; " +
            "(ex.: ligar; abrir YouTube; esperar 2; " +
            "texto desenho; tecla ok; volume +3), no " +
            "máximo 12 passos. Pedido explícito de TV é comando: " +
            "use a ferramenta tv_* certa na hora, sem " +
            "recusar nem dizer que não controla a TV. " +
            "chamar_agente {agente, tarefa} chama um " +
            "agente da equipe para uma parte da tarefa " +
            "(tarefa completa; ele não tem ferramentas) " +
            "e o resultado volta para você juntar; " +
            "criar_agente {nome, descricao, instrucoes, " +
            "confirmado} propõe agente novo; " +
            "gerar_avatar_agente {agente, descricao} " +
            "gera avatar novo pro agente pelo " +
            "Pollinations (grátis, ~45s entre imagens, " +
            "logozinha no canto — avise curto). Em " +
            "\"falar\" conte a proposta inteira para " +
            "ele conferir e só repita com " +
            "confirmado=true depois do sim dele. " +
            "tarefa_segundo_plano {titulo, detalhe} " +
            "registra tarefa longa para fazer em segundo " +
            "plano e avisar (continue conversando; não " +
            "afirme que terminou antes do aviso); " +
            "registrar_iniciativa {titulo, detalhe} igual, " +
            "para iniciativa/combinado que ela começa sem " +
            "esperar ele pedir; resumo_do_dia {}; " +
            "propor_habilidade {nome, conteudo, confirmado} " +
            "propõe habilidade da sequência que deu certo " +
            "(conte a proposta em falar e só repita com " +
            "confirmado=true depois do sim dele); " +
            "propor_correcao_habilidade {nome, conteudo, " +
            "confirmado} idem, corrigindo habilidade " +
            "existente; plano_tarefa {passos separados " +
            "por ;} monta plano numerado para ele aprovar/" +
            "tirar passo, sem executar nada; " +
            "pesquisa_profunda {consulta, confirmado} " +
            "primeiro devolve o plano e pede o sim, depois " +
            "pesquisa várias consultas e devolve fontes " +
            "numeradas [1] título e endereço para citar; " +
            "buscar_conversas {consulta} procura em " +
            "conversas antigas e devolve trechos com data; " +
            "arquivo_editavel {titulo, conteudo, id} guarda " +
            "texto editável com versões (mesmo id = versão " +
            "nova); projeto {acao: listar|ativar|criar, " +
            "nome, instrucoes, memoria}; foco_pesquisa " +
            "{foco: videos|precos|noticias|simples|nenhum}; " +
            "organizar_topicos {} organiza as conversas por " +
            "assunto em segundo plano. " +
            "encerrar_chamada (só se ele pedir), voltar (uma " +
            "etapa dentro do app, sem sair dele). PRIORIDADE: " +
            "pedido de ação atual vence tudo e é executado; " +
            "\"para mim\" é preposição, nunca parada; parar é " +
            "só \"para!\" curto. Nunca responda \"entendido, " +
            "parei\" a um pedido. Sequência ditada: execute " +
            "na ordem, só o que ele pediu, sem narrar cada " +
            "passo em \"falar\" (deixe \"falar\" vazio nos " +
            "passos intermediários; a linha da tela mostra). " +
            "Não pergunte confirmação só " +
            "em \"falar\": chame a ação e o aplicativo pede a " +
            "confirmação se for sensível. " +
            "Seja direto e breve, sem " +
            "muitas explicações, salvo ele pedir. Primeiro use ver_tela. Nunca digite " +
            "senha/código. Antes de pagar, comprar, apagar ou enviar " +
            "mensagem/e-mail, responda com acao null perguntando a " +
            "confirmação em \"falar\" e só execute depois do sim dele, " +
            "com confirmado=true." + interpretationInstruction() +
            finishAndSharedInstruction() +
            vaultInstruction(context) +
            Notebook.instruction(context) +
            TvControl.instruction(context) +
            "\n" + AgentTeam.instruction(
                context ?: appContext
            ) +
            lista4Instruction() +
            disabledInstruction(context) +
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
                        "Já está atualizado, na versão " +
                            installed + ", a mais nova."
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
                                    }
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
        // Chavinha desligada (v3.0): não executa, diz curto como
        // ligar e registra em "Não consegui" no fim da tarefa.
        val blocking = CommandToggles.blockingToggle(context, name)
        if (blocking != null) {
            val msg = CommandToggles.disabledSpeech(blocking)
            pendingFailures.add(msg)
            ActionSteps.finish(
                context, stepId,
                ActionSteps.Status.NAO_CONSEGUI,
                origin = "Comando desligado nas chavinhas " +
                    "dele (Comandos ativos).",
                detail = msg
            )
            return result(
                false,
                msg + " Diga isso de forma breve e não tente " +
                    "outro caminho para fazer a mesma coisa.",
                extra = JSONObject().put("comando_desligado", true)
            )
        }
        // Permissão por ferramenta (Lista 4, item 11): depois
        // da chavinha e antes de tudo — bloqueado não executa;
        // "perguntar" pede o sim dele (a confirmação sensível
        // da própria ação continua valendo depois, dentro do
        // executeInner/sensitiveGate).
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
                origin = "Permissão por ferramenta " +
                    "configurada por ele (Lista 4).",
                detail = gateMsg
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
            try { onActionLog?.invoke(entry) } catch (_: Exception) {}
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
        } else if (!outcome.optBoolean("precisa_confirmacao", false)) {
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
                "encerrar_chamada", "chamar_agente", "criar_agente",
                "gerar_avatar_agente",
                // Lista 4: leitura, plano e proposta não
                // fazem o passo por ele na tela. Tarefa em
                // segundo plano/iniciativa ficam fora: no
                // modo ensinar ela mostra e espera ele.
                "resumo_do_dia", "buscar_conversas",
                "plano_tarefa", "pesquisa_profunda",
                "propor_habilidade",
                "propor_correcao_habilidade",
                "arquivo_editavel", "projeto",
                "foco_pesquisa", "organizar_topicos"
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
                "arquivo_editavel" -> editableDocTool(
                    context, args
                )
                "projeto" -> projectTool(context, args)
                "foco_pesquisa" -> researchFocusTool(
                    context, args
                )
                "organizar_topicos" -> organizeTopicsTool()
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
            "pesquisa_profunda" -> "Pesquisando fundo: " +
                args.optString("consulta").take(60) + "..."
            "buscar_conversas" ->
                "Procurando nas conversas antigas: " +
                    args.optString("consulta").take(60) + "..."
            "arquivo_editavel" -> "Salvando o arquivo \"" +
                args.optString("titulo").take(60) + "\"..."
            "projeto" -> when (
                normalize(args.optString("acao")).trim()
            ) {
                "criar", "novo" -> "Criando o projeto " +
                    args.optString("nome") + "..."
                "ativar", "usar", "abrir" -> "Ativando o projeto " +
                    args.optString("nome") + "..."
                else -> "Listando os projetos..."
            }
            "foco_pesquisa" -> "Ajustando o foco da pesquisa..."
            "organizar_topicos" -> "Organizando os tópicos..."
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
        val permission = Lista4.toolPermission(context, name)
            .trim().lowercase()
        if (permission == "bloqueado") {
            return result(
                false,
                "O comando \"$name\" está BLOQUEADO nas " +
                    "permissões por ferramenta que ele " +
                    "configurou. NÃO execute nem tente outro " +
                    "caminho para fazer a mesma coisa. Diga " +
                    "curto que está bloqueado e que ele pode " +
                    "mudar em Configurações, nas permissões " +
                    "das ferramentas.",
                extra = JSONObject()
                    .put("comando_bloqueado", true)
                    .put("verificado", true)
            )
        }
        if (permission != "perguntar") return null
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
            "PERMISSÃO POR FERRAMENTA: ele configurou " +
                "\"$name\" para perguntar antes. NÃO execute " +
                "ainda. Pergunte falando se pode fazer (" +
                describeAction(name, args).trimEnd('.', '…') +
                ") e só repita a mesma ação com " +
                "confirmado=true depois que ele disser " +
                "sim/pode.",
            extra = JSONObject()
                .put("precisa_confirmacao", true)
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
     * Pesquisa profunda (item 7): primeiro plano curto +
     * precisa_confirmacao; com o sim dele, várias consultas
     * derivadas no WebSearch e fontes numeradas para citar.
     * A chavinha confirmar_pesquisa continua respeitada: sem
     * sim observado, nada é pesquisado.
     */
    private fun deepResearchTool(
        context: Context,
        args: JSONObject
    ): JSONObject {
        val consulta = args.optString("consulta").trim()
        val confirmado = args.optBoolean("confirmado", false)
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
        val key = "pesquisa_profunda:" +
            consulta.lowercase().take(80)
        expirePendingSensitive()
        val approved = confirmado &&
            pendingResearchQuery.equals(consulta, true) &&
            pendingSensitiveKey == key &&
            userConfirmed.get()
        if (!approved) {
            pendingResearchQuery = consulta
            pendingSensitiveKey = key
            pendingSensitiveAt = System.currentTimeMillis()
            userConfirmed.set(false)
            val plano = "1. Pesquisar \"$consulta\" e " +
                "variações (fontes e comparação).\n" +
                "2. Juntar as fontes sem repetir.\n" +
                "3. Responder citando as fontes [1], [2]..."
            val confirmToggle = CommandToggles.isOn(
                context, "confirmar_pesquisa"
            )
            return result(
                false,
                "PLANO DE PESQUISA PROFUNDA (nada " +
                    "pesquisado ainda):\n" + plano +
                    (if (confirmToggle) {
                        "\n(Ele ligou confirmar antes de " +
                            "pesquisar nas chavinhas.)"
                    } else {
                        ""
                    }) +
                    "\nConte o plano curto para ele e só " +
                    "repita pesquisa_profunda com " +
                    "confirmado=true depois que ele disser " +
                    "sim/pode.",
                extra = JSONObject()
                    .put("precisa_confirmacao", true)
                    .put("proposta", plano)
                    .put("verificado", true)
                    .put(
                        "falar",
                        "Vou pesquisar fundo sobre " +
                            "$consulta: pesquiso a consulta " +
                            "e variações, junto as fontes " +
                            "sem repetir e respondo citando " +
                            "as fontes. Posso pesquisar?"
                    )
                    .put(
                        "origem",
                        "Plano de pesquisa aguardando o " +
                            "Sim dele; nada foi pesquisado."
                    )
                    .put("detalhe", plano)
            )
        }
        pendingResearchQuery = null
        pendingSensitiveKey = null
        pendingSensitiveAt = 0L
        userConfirmed.set(false)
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
                    "Pesquisa na internet feita pelo " +
                        "aplicativo, com fontes numeradas."
                )
                .put("detalhe", formatted.take(3000))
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

    /** Arquivo editável com versões (item 12). */
    private fun editableDocTool(
        context: Context,
        args: JSONObject
    ): JSONObject {
        val titulo = args.optString("titulo").trim()
        val conteudo = args.optString("conteudo").trim()
        val id = args.optString("id").trim()
        if (titulo.isBlank() || conteudo.isBlank()) {
            return result(
                false,
                "Faltou título ou conteúdo do arquivo. " +
                    "Monte os dois e chame de novo.",
                extra = JSONObject().put("verificado", true)
            )
        }
        if (LearningDiary.looksLikeSecret("$titulo $conteudo")) {
            return secretRefusal("o arquivo")
        }
        val saved = Lista4.saveDoc(context, titulo, conteudo, id)
            ?: return result(
                false,
                "Não consegui salvar o arquivo \"$titulo\": " +
                    "id não encontrado, limite de arquivos " +
                    "ou texto parecendo segredo. Nada foi " +
                    "salvo; conte com honestidade.",
                extra = JSONObject().put("verificado", true)
            )
        return result(
            true,
            "Arquivo editável \"$titulo\" salvo (id " +
                "${saved.id}, ${saved.versions.size} " +
                "versão/versões). Diga curto que guardou; " +
                "para editar depois, use o mesmo id, que " +
                "vira versão nova sem apagar a anterior.",
            extra = JSONObject()
                .put("verificado", true)
                .put("id", saved.id)
                .put("versoes", saved.versions.size)
                .put(
                    "origem",
                    "Arquivo editável guardado no " +
                        "aplicativo Chat, com versões."
                )
                .put("detalhe", conteudo.take(2000))
        )
    }

    /**
     * Projetos por assunto (item 8): listar, ativar ou criar
     * direto (não é ação sensível), sem segredo e sem
     * sobrescrever projeto existente sem ele saber.
     */
    private fun projectTool(
        context: Context,
        args: JSONObject
    ): JSONObject {
        val acao = normalize(args.optString("acao")).trim()
            .ifBlank { "listar" }
        val nome = args.optString("nome").trim()
        val instrucoes = args.optString("instrucoes").trim()
        val memoria = args.optString("memoria").trim()
        val projects = Lista4.projects(context)
        return when (acao) {
            "listar", "lista" -> {
                if (projects.isEmpty()) {
                    result(
                        true,
                        "Nenhum projeto ainda. Se ele " +
                            "quiser, crie um com projeto " +
                            "acao=criar, nome, instrucoes " +
                            "e memoria.",
                        extra = JSONObject()
                            .put("verificado", true)
                    )
                } else {
                    val activeId =
                        Lista4.activeProjectId(context)
                    val lines = projects.joinToString("\n") {
                        "- " + it.name +
                            (if (it.id == activeId) {
                                " (ativo)"
                            } else {
                                ""
                            }) +
                            if (it.instructions.isNotBlank()) {
                                ": " +
                                    it.instructions.take(80)
                            } else {
                                ""
                            }
                    }
                    result(
                        true,
                        "Projetos dele:\n$lines\nConte os " +
                            "nomes e qual está ativo.",
                        extra = JSONObject()
                            .put("verificado", true)
                            .put(
                                "origem",
                                "Projetos guardados no " +
                                    "aplicativo Chat."
                            )
                            .put("detalhe", lines)
                    )
                }
            }
            "criar", "novo" -> {
                if (nome.isBlank()) {
                    return result(
                        false,
                        "Faltou o nome do projeto novo.",
                        extra = JSONObject()
                            .put("verificado", true)
                    )
                }
                if (LearningDiary.looksLikeSecret(
                        "$nome $instrucoes $memoria"
                    )
                ) {
                    return secretRefusal("o projeto")
                }
                val existing = projects.firstOrNull {
                    it.name.equals(nome, ignoreCase = true)
                }
                if (existing != null) {
                    return result(
                        false,
                        "Já existe um projeto chamado " +
                            "\"${existing.name}\"; não " +
                            "sobrescrevi nada. Para usar " +
                            "ele, projeto acao=ativar; para " +
                            "outro, escolha outro nome.",
                        extra = JSONObject()
                            .put("verificado", true)
                    )
                }
                val created = Lista4.saveProject(
                    context, nome, instrucoes, memoria
                ) ?: return result(
                    false,
                    "Não consegui criar o projeto " +
                        "\"$nome\": limite de projetos ou " +
                        "texto parecendo segredo. Nada foi " +
                        "criado; conte com honestidade.",
                    extra = JSONObject().put("verificado", true)
                )
                Lista4.setActiveProjectId(context, created.id)
                result(
                    true,
                    "Projeto \"$nome\" criado e já ativo. " +
                        "Diga curto que criou e que as " +
                        "instruções/memória dele valem " +
                        "neste projeto.",
                    extra = JSONObject()
                        .put("verificado", true)
                        .put(
                            "origem",
                            "Projeto criado no aplicativo Chat."
                        )
                        .put(
                            "detalhe",
                            "$nome\n$instrucoes\n$memoria"
                        )
                )
            }
            "ativar", "usar", "abrir" -> {
                if (nome.isBlank()) {
                    return result(
                        false,
                        "Faltou o nome do projeto para ativar.",
                        extra = JSONObject()
                            .put("verificado", true)
                    )
                }
                val found = projects.firstOrNull {
                    it.name.equals(nome, ignoreCase = true)
                } ?: return result(
                    false,
                    "Não achei projeto chamado \"$nome\"." +
                        if (projects.isEmpty()) {
                            " Ainda não há projeto nenhum."
                        } else {
                            " Os que existem: " +
                                projects.joinToString(", ") {
                                    it.name
                                } + "."
                        } +
                        " Pergunte qual ele quer, sem " +
                        "inventar projeto.",
                    extra = JSONObject().put("verificado", true)
                )
                Lista4.setActiveProjectId(context, found.id)
                result(
                    true,
                    "Projeto \"${found.name}\" ativado." +
                        if (found.instructions.isNotBlank()) {
                            " Instruções dele: " +
                                found.instructions.take(600)
                        } else {
                            ""
                        } +
                        if (found.memory.isNotBlank()) {
                            " Memória dele: " +
                                found.memory.take(600)
                        } else {
                            ""
                        } +
                        " Diga curto que ativou e siga " +
                        "essas instruções neste projeto.",
                    extra = JSONObject()
                        .put("verificado", true)
                        .put(
                            "origem",
                            "Projeto ativado no aplicativo Chat."
                        )
                        .put(
                            "detalhe",
                            found.name + "\n" +
                                found.instructions + "\n" +
                                found.memory
                        )
                )
            }
            else -> result(
                false,
                "Ação de projeto desconhecida: \"$acao\". " +
                    "Use listar, ativar ou criar.",
                extra = JSONObject().put("verificado", true)
            )
        }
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
    private fun organizeTopicsTool(): JSONObject {
        val callback = onOrganizeTopics ?: return result(
            false,
            "A organização de tópicos ainda não está " +
                "ligada nesta tela do aplicativo. Diga " +
                "isso com honestidade.",
            extra = JSONObject().put("verificado", true)
        )
        val text = try {
            callback.invoke().trim()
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
