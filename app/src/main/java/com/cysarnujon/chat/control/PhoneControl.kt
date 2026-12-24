package com.cysarnujon.chat.control

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import org.json.JSONArray
import org.json.JSONObject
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
 * - "para/cancela" falado pelo usuário interrompe na hora ([stop]);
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

    /** O aplicativo ouviu o usuário confirmar depois do pedido. */
    private val userConfirmed = AtomicBoolean(false)

    /** Indicador visível: (controlando, última ação) para a tela da chamada. */
    @Volatile
    var onStateChange: ((Boolean, String) -> Unit)? = null

    @Volatile
    var controlling: Boolean = false
        private set

    private fun setControlling(active: Boolean, action: String) {
        controlling = active
        try {
            onStateChange?.invoke(active, action)
        } catch (_: Exception) {
        }
    }

    /** Começo de uma chamada: zera contadores e confirmações. */
    fun resetForCall() {
        steps.set(0)
        stopped.set(false)
        pendingSensitiveKey = null
        userConfirmed.set(false)
        lastActionAt = 0L
        setControlling(false, "")
    }

    /** Usuário disse para parar: nenhuma ação nova executa. */
    fun stop() {
        stopped.set(true)
        pendingSensitiveKey = null
        userConfirmed.set(false)
        setControlling(false, "")
    }

    private fun normalize(text: String): String =
        Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")

    private val stopPattern = Regex(
        "\\b(para|pare|parar|cancela|cancelar|chega|desiste|nao faz|não faz)\\b"
    )
    private val confirmPattern = Regex(
        "\\b(sim|pode|confirmo|confirmado|isso|manda|envia|apaga|compra|paga)\\b"
    )

    /**
     * Fala do usuário observada pelo aplicativo (transcrição da
     * chamada): "para/cancela" interrompe; um "sim/pode" depois de um
     * pedido de confirmação libera UMA ação sensível.
     * Devolve true se foi um pedido de parar.
     */
    fun noteUserSpeech(spoken: String): Boolean {
        val text = normalize(spoken)
        if (controlling && stopPattern.containsMatchIn(text)) {
            stop()
            return true
        }
        if (pendingSensitiveKey != null && confirmPattern.containsMatchIn(text) &&
            !Regex("\\bnao\\b").containsMatchIn(text)
        ) {
            userConfirmed.set(true)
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
                "\\b(volta|vai) (para|pra) (o inicio|a tela inicial)\\b"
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
    fun toolDeclarations(): JSONArray {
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
                    JSONObject().put(
                        "direcao",
                        strProp("cima, baixo, esquerda ou direita")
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
                    "Ação do sistema: voltar, inicio, recentes ou notificacoes.",
                    JSONObject().put(
                        "acao",
                        strProp("voltar, inicio, recentes ou notificacoes")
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
                    "pedir_permissao",
                    "Abre a tela de acessibilidade do Android para o " +
                        "usuário ligar o controle do celular, quando ele " +
                        "ainda não estiver ligado.",
                    JSONObject()
                )
            )
    }

    /** Instrução para a IA da chamada usar o controle com segurança. */
    fun systemInstruction(): String =
        "\nVocê PODE controlar o celular do usuário quando ele pedir " +
            "falando (abrir aplicativo, tocar em botão, rolar, escrever, " +
            "voltar/início), dentro de outros aplicativos também, usando " +
            "as ferramentas ver_tela, abrir_aplicativo, abrir_gaveta, " +
            "tocar, tocar_longo, deslizar, escrever, acao_global, " +
            "esperar e pedir_permissao. Para abrir um aplicativo pelo " +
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
            "confirmar falando (confirmado=true). Se ele disser para " +
            "parar, pare na hora. Se não achar o item na tela, diga o " +
            "que você viu e peça orientação, sem tocar aleatório. Telas " +
            "protegidas (banco, senha) podem bloquear o controle: avise."

    /** Instrução equivalente para a chamada comum (ações estruturadas). */
    fun commonCallInstruction(): String =
        "O usuário pediu para você controlar o celular dele. Responda " +
            "SOMENTE com um JSON válido, sem texto fora dele, neste " +
            "formato: {\"falar\":\"frase curta para falar ao usuário\"," +
            "\"acao\":{\"nome\":\"ver_tela|abrir_aplicativo|" +
            "abrir_gaveta|tocar|tocar_longo|deslizar|escrever|" +
            "acao_global|esperar|" +
            "pedir_permissao\",\"argumentos\":{...}}} ou \"acao\":null " +
            "quando a tarefa terminar ou precisar do usuário. Argumentos: " +
            "abrir_aplicativo {nome} (prefira abrir direto pelo " +
            "nome; abrir_gaveta {} só se ele pedir a gaveta/menu de " +
            "aplicativos; se cair na busca global, volte e corrija); " +
            "tocar/tocar_longo {texto, " +
            "confirmado}; deslizar {direcao: cima|baixo|esquerda|direita}; " +
            "escrever {texto, substituir, enviar, confirmado}; " +
            "acao_global {acao: voltar|inicio|recentes|notificacoes}; " +
            "esperar {segundos}. Primeiro use ver_tela. Nunca digite " +
            "senha/código. Antes de pagar, comprar, apagar ou enviar " +
            "mensagem/e-mail, responda com acao null perguntando a " +
            "confirmação em \"falar\" e só execute depois do sim dele, " +
            "com confirmado=true."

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
        if (stopped.get()) {
            return result(
                false,
                "O usuário mandou parar. Não execute mais nada e " +
                    "confirme falando que parou."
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
                "deslizar" -> swipe(args.optString("direcao"))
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
            if (name == "ver_tela") setControlling(controlling, "")
        }
    }

    /** Encerra o indicador de controle (fim da tarefa/chamada). */
    fun finishTask() {
        setControlling(false, "")
    }

    private fun describeAction(name: String, args: JSONObject): String =
        when (name) {
            "abrir_aplicativo" -> "Abrindo ${args.optString("nome")}..."
            "abrir_gaveta" -> "Abrindo a gaveta de aplicativos..."
            "tocar" -> "Tocando em \"${args.optString("texto")}\"..."
            "tocar_longo" -> "Segurando \"${args.optString("texto")}\"..."
            "deslizar" -> "Rolando a tela..."
            "escrever" -> "Escrevendo na tela..."
            "acao_global" -> "Controlando o celular..."
            "ver_tela" -> "Olhando a tela..."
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
            "enviar|mandar|assinar|confirmar pedido|fazer pedido)\\b"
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
        if (!sensitivePattern.containsMatchIn(normalize(description))) {
            return null
        }
        if (confirmedArg && userConfirmed.get() &&
            pendingSensitiveKey == key
        ) {
            userConfirmed.set(false)
            pendingSensitiveKey = null
            return null
        }
        pendingSensitiveKey = key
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

    private fun swipe(direction: String): JSONObject {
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
        val path = Path()
        when (dir) {
            "baixo", "para baixo", "descer" -> {
                path.moveTo(cx, cy + height * 0.28f)
                path.lineTo(cx, cy - height * 0.28f)
            }
            "cima", "para cima", "subir" -> {
                path.moveTo(cx, cy - height * 0.28f)
                path.lineTo(cx, cy + height * 0.28f)
            }
            "esquerda", "para esquerda" -> {
                path.moveTo(cx + width * 0.32f, cy)
                path.lineTo(cx - width * 0.32f, cy)
            }
            "direita", "para direita" -> {
                path.moveTo(cx - width * 0.32f, cy)
                path.lineTo(cx + width * 0.32f, cy)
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
        val field = nodes.firstOrNull { it.node.isEditable && it.node.isFocused }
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
            else -> return result(
                false,
                "Ação \"$action\" não entendida. Use voltar, inicio, " +
                    "recentes ou notificacoes.",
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
}
