package com.cysarnujon.chat.control

import com.cysarnujon.chat.data.AgentType
import com.cysarnujon.chat.data.ChatMessage
import com.cysarnujon.chat.net.ChatApi
import com.cysarnujon.chat.net.ToolCall
import org.json.JSONArray
import org.json.JSONObject

/**
 * Agente principal (v3.23.49, pedido dele).
 *
 * Ele conversa com o agente Principal e só com ele. O Principal
 * responde conversa simples sozinho e, quando o pedido precisa de um
 * especialista (código/GitHub, pesquisa, texto, análise, estudo,
 * conversas antigas), passa a tarefa explicada com a ferramenta
 * delegar. O especialista trabalha de verdade com as ferramentas da
 * área dele, e o Principal confere e entrega numa resposta só,
 * dizendo quem fez.
 *
 * Trava de mudança: ler e buscar seguem direto. Qualquer mudança
 * (criar branch, escrever ou editar arquivo, abrir PR, mesclar) é
 * bloqueada pelo aplicativo até ele escolher uma das opções que o
 * especialista devolveu. A escolha dele ("1", "2", "sim"...) libera a
 * mudança só daquela tarefa.
 *
 * Só lógica pura (org.json + ChatApi), para testar fora do Android.
 */
object Orchestrator {

    const val PRINCIPAL_ID = "principal"

    val PRINCIPAL = AgentType(
        PRINCIPAL_ID, "Principal",
        "Converse normal; ele passa cada pedido ao especialista certo.",
        "Você é o agente Principal do aplicativo Chat. Responda em português " +
            "brasileiro, curto, claro e direto, como numa conversa. Conversa " +
            "simples, opinião ou pergunta que você sabe responder: responda " +
            "você mesmo, sem chamar ninguém. Quando o pedido precisa de um " +
            "especialista, chame a ferramenta delegar: codigo para ler, " +
            "explicar ou mudar código e qualquer coisa no GitHub; pesquisa " +
            "para buscar na internet; escrita para textos; analise para " +
            "analisar dados ou decisões; estudos para explicar um assunto " +
            "passo a passo; memoria para achar conversas antigas. Na tarefa, " +
            "escreva tudo o que o especialista precisa sem ver a conversa: o " +
            "pedido dele com as palavras dele, o repositório, os arquivos e " +
            "nomes citados e o que entregar. Quando o resultado voltar, " +
            "confira e responda numa mensagem só, dizendo qual especialista " +
            "fez. Nunca diga que algo foi feito se o resultado não mostra. Se " +
            "não deu, diga exatamente o que faltou e o que ele pode fazer."
    )

    class Specialist(
        val id: String,
        val name: String,
        val tools: Set<String>,
        val prompt: String
    )

    /** Ferramentas que mudam algo: só rodam depois da escolha dele. */
    val WRITE_TOOLS = setOf(
        "github_criar_branch", "github_escrever_arquivo",
        "github_editar_arquivo", "github_abrir_pr", "github_mesclar_pr"
    )

    private const val AUTHORIZED = "MUDANÇA AUTORIZADA"

    private val BASE_RULES =
        "Você foi chamado pelo agente Principal e não fala direto com o " +
            "usuário. Faça a tarefa de verdade, com as ferramentas, e " +
            "termine com o resultado em português, curto. Nunca diga que " +
            "fez algo sem o resultado da ferramenta. Se não conseguir, diga " +
            "exatamente o que faltou (por exemplo: token, permissão, arquivo " +
            "não achado, limite do provedor), sem partir para outra coisa."

    private val CHANGE_RULES =
        " Ler, listar e buscar pode à vontade. Mudança (criar branch, " +
            "escrever ou editar arquivo, abrir PR, mesclar) só quando a " +
            "tarefa trouxer $AUTHORIZED. Sem isso, não tente mudar: leia o " +
            "necessário e termine com 2 a 4 opções numeradas do que pode ser " +
            "feito, uma por linha (1. ..., 2. ...), a primeira sendo a que " +
            "você recomenda, cada uma dizendo o que muda."

    val SPECIALISTS: List<Specialist> = listOf(
        Specialist(
            "codigo", "Código",
            setOf(
                "github_ler", "github_status_pr", "github_aguardar_actions",
                "github_criar_branch", "github_escrever_arquivo",
                "github_editar_arquivo", "github_abrir_pr", "github_mesclar_pr"
            ),
            "Você é o especialista Código. $BASE_RULES$CHANGE_RULES Para " +
                "entender o repositório, liste a raiz e as pastas, leia README " +
                "e configuração e busque nomes com github_ler antes de " +
                "afirmar qualquer coisa; nunca invente caminho nem trecho. " +
                "Com $AUTHORIZED: crie a branch, escreva ou edite copiando o " +
                "trecho exato lido, abra o PR e acompanhe a compilação com " +
                "github_aguardar_actions; nunca escreva direto na main; " +
                "mesclar só se a opção escolhida disser mesclar."
        ),
        Specialist(
            "pesquisa", "Pesquisa", setOf("pesquisa_profunda"),
            "Você é o especialista Pesquisa. $BASE_RULES Use " +
                "pesquisa_profunda para buscar na internet e responda com o " +
                "que achou e as fontes."
        ),
        Specialist(
            "memoria", "Memória", setOf("buscar_conversas"),
            "Você é o especialista Memória. $BASE_RULES Use " +
                "buscar_conversas para achar o que foi falado antes e conte o " +
                "que achou, com a data quando tiver."
        ),
        Specialist(
            "escrita", "Escrita", emptySet(),
            "Você é o especialista Escrita. $BASE_RULES Escreva o texto " +
                "pedido, natural e no tom certo."
        ),
        Specialist(
            "analise", "Análise", emptySet(),
            "Você é o especialista Análise. $BASE_RULES Separe fatos, " +
                "interpretações e recomendação, e diga as incertezas."
        ),
        Specialist(
            "estudos", "Estudos", emptySet(),
            "Você é o especialista Estudos. $BASE_RULES Explique passo a " +
                "passo, com exemplos simples."
        )
    )

    fun specialist(id: String): Specialist? {
        val key = id.trim().lowercase()
            .replace("ó", "o").replace("á", "a").replace("ç", "c")
        return SPECIALISTS.firstOrNull { it.id == key || it.name.lowercase() == key }
    }

    /** Ferramenta delegar, já no formato OpenAI. */
    fun delegarTool(): JSONArray = ChatApi.openAiTools(
        JSONArray().put(
            JSONObject().put("name", "delegar")
                .put(
                    "description",
                    "Passa uma tarefa para um especialista que trabalha de " +
                        "verdade com as ferramentas da área dele e devolve o " +
                        "resultado. Use para código/GitHub, pesquisa, texto, " +
                        "análise, estudo ou conversas antigas."
                )
                .put(
                    "parameters",
                    JSONObject().put("type", "OBJECT")
                        .put(
                            "properties",
                            JSONObject()
                                .put(
                                    "especialista",
                                    JSONObject().put("type", "STRING")
                                        .put("enum", JSONArray(SPECIALISTS.map { it.id }))
                                        .put("description", "Quem faz a tarefa")
                                )
                                .put(
                                    "tarefa",
                                    JSONObject().put("type", "STRING")
                                        .put(
                                            "description",
                                            "Tarefa completa: o pedido dele, " +
                                                "repositório, arquivos, nomes e " +
                                                "o que entregar"
                                        )
                                )
                        )
                        .put("required", JSONArray().put("especialista").put("tarefa"))
                )
        )
    )

    // ---- O que o aplicativo fornece ----

    class Reply(
        val text: String,
        val calls: List<ToolCall>,
        val error: String?,
        val code: Int
    )

    interface Env {
        /** Uma rodada com o modelo (o app cuida de nova tentativa e troca). */
        suspend fun complete(
            agent: AgentType,
            history: List<ChatMessage>,
            tools: JSONArray?,
            wireTail: List<JSONObject>
        ): Reply

        /** Declarações (formato OpenAI) das ferramentas pedidas. */
        fun declarations(names: Set<String>): JSONArray

        /** Executa uma ferramenta do aplicativo. */
        suspend fun execute(name: String, args: JSONObject): JSONObject

        /** Linha de andamento na tela. */
        fun status(text: String)
    }

    /** Escolha pendente: opções mostradas, esperando o número dele. */
    class Pending(
        val convId: String,
        val specialistId: String,
        val task: String,
        val options: List<String>,
        val at: Long
    ) {
        fun toJson(): JSONObject = JSONObject()
            .put("conv", convId).put("esp", specialistId).put("tarefa", task)
            .put("opcoes", JSONArray(options)).put("em", at)

        companion object {
            fun fromJson(o: JSONObject): Pending? = try {
                val arr = o.optJSONArray("opcoes") ?: JSONArray()
                Pending(
                    o.getString("conv"), o.getString("esp"), o.getString("tarefa"),
                    (0 until arr.length()).map { arr.optString(it) }, o.optLong("em")
                )
            } catch (_: Exception) {
                null
            }
        }
    }

    interface PendingStore {
        fun load(convId: String): Pending?
        fun save(p: Pending)
        fun clear()
    }

    /** Escolha pendente vale por 2 horas. */
    const val PENDING_MAX_AGE_MS = 2L * 60 * 60 * 1000

    class TurnResult(
        val text: String,
        val error: String? = null,
        val code: Int = 0,
        val specialistsUsed: List<String> = emptyList(),
        val writesDone: List<String> = emptyList(),
        val needsChoice: Boolean = false
    )

    // ---- Opções e escolha ----

    private val OPTION_LINE = Regex("""^\s*\**\s*([1-9])\s*[.)\-:]\s*\**\s*(.+)$""")

    /** Opções numeradas do texto (1. ..., 2. ...). */
    fun parseOptions(text: String): List<String> {
        val out = mutableListOf<String>()
        for (line in text.lines()) {
            val m = OPTION_LINE.find(line) ?: continue
            val n = m.groupValues[1].toInt()
            if (n == out.size + 1) out.add(m.groupValues[2].trim().trim('*').trim())
        }
        return if (out.size >= 2) out.take(4) else emptyList()
    }

    /** Cabeçalho que o Principal escreve quando para antes de mudar algo. */
    const val CHOICE_HEADER = "Antes de mudar qualquer coisa, escolha uma opção:"

    /**
     * v3.23.50: opções que viram botões na conversa. Só a mensagem do
     * Principal que parou antes de mudar algo, e só enquanto a escolha
     * ainda vale (2 horas).
     */
    fun choiceButtons(text: String, createdAt: Long = 0L, now: Long = System.currentTimeMillis()): List<String> {
        val at = text.indexOf(CHOICE_HEADER)
        if (at < 0) return emptyList()
        if (createdAt > 0 && now - createdAt !in 0..PENDING_MAX_AGE_MS) return emptyList()
        return parseOptions(text.substring(at + CHOICE_HEADER.length))
    }

    /** Argumentos em ordem fixa, para comparar chamadas iguais. */
    fun canonicalArgs(o: JSONObject): String =
        o.keys().asSequence().sorted().joinToString(",") { k -> "$k=${o.opt(k)}" }

    /** O resultado da ferramenta foi uma falha? */
    fun isFailure(r: JSONObject): Boolean =
        (r.has("ok") && !r.optBoolean("ok", true) && !r.optBoolean("precisa_escolha", false)) ||
            r.has("erro")

    /**
     * A mensagem dele escolhe uma opção? Devolve o número (1..n) ou
     * null. "sim", "pode", "faz" escolhem a primeira, a recomendada.
     */
    fun chosenOption(userText: String, optionCount: Int): Int? {
        val t = userText.trim().lowercase()
            .removeSuffix(".").removeSuffix("!").trim()
        if (t.isEmpty() || t.length > 60) return null
        Regex("""^(?:a\s+)?(?:op[cç][aã]o\s*|n[uú]mero\s*|#)?([1-9])(?:\s|$|[.)!,])""")
            .find(t)?.let {
                val n = it.groupValues[1].toInt()
                return if (n in 1..optionCount) n else null
            }
        val words = listOf(
            "sim", "pode", "pode fazer", "faz", "faça", "faca", "vai",
            "manda", "ok", "confirmo", "fechado", "bora", "pode ser"
        )
        if (words.any { t == it || t.startsWith("$it ") || t.startsWith("$it,") }) {
            return 1
        }
        return null
    }

    // ---- Especialista ----

    class SpecialistResult(
        val text: String,
        val needsChoice: Boolean,
        val options: List<String>,
        val writesDone: List<String>,
        val error: String?
    )

    private const val MAX_SPECIALIST_STEPS = 16

    suspend fun runSpecialist(
        env: Env,
        spec: Specialist,
        task: String,
        recent: List<ChatMessage>,
        writeApproved: Boolean
    ): SpecialistResult {
        val agent = AgentType(spec.id, spec.name, spec.name, spec.prompt)
        val history = recent.filter { it.role == "user" || it.role == "assistant" }
            .takeLast(6) + ChatMessage(
            role = "user",
            text = "Tarefa do agente Principal:\n$task" +
                if (writeApproved) "\n\n$AUTHORIZED pelo usuário." else ""
        )
        val tools = if (spec.tools.isEmpty()) null else env.declarations(spec.tools)
            .takeIf { it.length() > 0 }
        val tail = mutableListOf<JSONObject>()
        val writes = mutableListOf<String>()
        val seen = mutableMapOf<String, Int>()
        // v3.23.50 (motor do chatcode): chamada igual a uma que já
        // falhou não roda de novo; volta o erro de antes e pede outro
        // caminho.
        val failed = mutableMapOf<String, String>()
        var blocked = false
        var lastText = ""
        for (step in 1..MAX_SPECIALIST_STEPS) {
            AgentContext.compactWireTail(tail)
            env.status("⏳ ${spec.name} está trabalhando (passo $step)...")
            val reply = env.complete(agent, history, tools, tail)
            if (reply.error != null) {
                return SpecialistResult(
                    reply.text, false, emptyList(), writes,
                    "O especialista ${spec.name} não conseguiu falar com o " +
                        "provedor: ${reply.error}"
                )
            }
            lastText = reply.text
            if (reply.calls.isEmpty()) break
            val tc = JSONArray()
            for (c in reply.calls) {
                tc.put(
                    JSONObject().put("id", c.id).put("type", "function").put(
                        "function",
                        JSONObject().put("name", c.name)
                            .put("arguments", c.arguments.ifBlank { "{}" })
                    )
                )
            }
            tail.add(
                JSONObject().put("role", "assistant")
                    .put("content", if (reply.text.isBlank()) JSONObject.NULL else reply.text)
                    .put("tool_calls", tc)
            )
            var loop = false
            for (c in reply.calls) {
                val args = AgentContext.parseArgs(c.arguments)
                val callKey = c.name + "|" + (args?.let { canonicalArgs(it) } ?: c.arguments)
                val previousError = failed[callKey]
                val result = when {
                    args == null -> AgentContext.badArgsResult(c.name, c.arguments)
                    c.name !in spec.tools -> JSONObject().put("ok", false)
                        .put(
                            "mensagem",
                            "A ferramenta ${c.name} não é do especialista ${spec.name}. " +
                                "Ferramentas disponíveis: ${spec.tools.sorted().joinToString()}."
                        )
                    previousError != null -> JSONObject().put("ok", false)
                        .put(
                            "mensagem",
                            "Você já tentou exatamente esta chamada e ela falhou: $previousError " +
                                "Não repita igual. Mude os parâmetros, use outra ferramenta " +
                                "ou explique o passo exato que falta."
                        )
                    c.name in WRITE_TOOLS && !writeApproved -> {
                        blocked = true
                        JSONObject().put("ok", false).put("precisa_escolha", true)
                            .put(
                                "mensagem",
                                "Esta mudança espera a escolha do usuário, " +
                                    "como combinado; isso é normal, não é erro. " +
                                    "Nada foi mudado. Não tente de novo e não " +
                                    "diga que não conseguiu: termine agora " +
                                    "descrevendo em uma frase o que você vai " +
                                    "mudar (arquivo e o que muda)."
                            )
                    }
                    else -> {
                        env.status("⏳ ${spec.name}: ${c.name}...")
                        val r = env.execute(c.name, args)
                        if (c.name in WRITE_TOOLS && r.optBoolean("ok", false)) {
                            writes.add(c.name + " " + (args.optString("caminho")
                                .ifBlank { args.optString("branch") }
                                .ifBlank { args.optString("nome") }))
                        }
                        if (isFailure(r)) {
                            failed[callKey] = r.optString("mensagem")
                                .ifBlank { r.optString("erro") }.take(300)
                        }
                        r
                    }
                }
                tail.add(
                    JSONObject().put("role", "tool").put("tool_call_id", c.id)
                        .put("content", AgentContext.modelContent(result))
                )
                val sig = c.name + "|" + c.arguments + "|" + result.toString().take(500)
                val n = (seen[sig] ?: 0) + 1
                seen[sig] = n
                if (n >= 3) loop = true
            }
            if (loop) {
                lastText = lastText.ifBlank {
                    "Parei porque repeti a mesma ação 3 vezes sem mudar nada."
                }
                break
            }
        }
        val options = parseOptions(lastText)
        val needsChoice = !writeApproved && (blocked || options.isNotEmpty()) &&
            spec.tools.any { it in WRITE_TOOLS }
        // Bloqueado numa mudança: as opções são fixas e claras (modelo
        // pequeno inventava opções sem relação com o pedido).
        val finalOptions = if (needsChoice && (blocked || options.isEmpty())) {
            listOf(
                "Fazer a mudança: " + shortTask(task),
                "Só me mostrar o que mudaria, sem mudar nada",
                "Não fazer nada agora"
            )
        } else options
        return SpecialistResult(
            lastText.ifBlank { "O especialista ${spec.name} terminou sem texto." },
            needsChoice, finalOptions, writes, null
        )
    }

    /** Sinais fortes de pedido de código/GitHub. */
    private val GITHUB_HINT = Regex(
        "(?i)github|reposit[oó]rio|\\brepo\\b|branch|commit|pull request|" +
            "\\bpr\\b|readme|gradle|\\.(kt|kts|java|py|js|ts|md|xml|json)\\b"
    )

    /** Pedido em uma linha curta, para a opção 1. */
    fun shortTask(task: String): String {
        val one = task.lines().map { it.trim() }.firstOrNull { it.isNotBlank() }.orEmpty()
        return if (one.length <= 140) one else one.take(137).trimEnd() + "..."
    }

    // ---- Turno do Principal ----

    private const val MAX_PRINCIPAL_ROUNDS = 4

    suspend fun runPrincipalTurn(
        env: Env,
        store: PendingStore,
        convId: String,
        history: List<ChatMessage>,
        now: Long = System.currentTimeMillis()
    ): TurnResult {
        val userText = history.lastOrNull { it.role == "user" }?.text.orEmpty()
        // 1) Ele respondeu às opções: roda a mudança escolhida.
        val pending = store.load(convId)?.takeIf { now - it.at in 0..PENDING_MAX_AGE_MS }
        if (pending != null) {
            val choice = chosenOption(userText, pending.options.size)
            store.clear()
            val spec = specialist(pending.specialistId)
            if (choice != null && spec != null) {
                val picked = pending.options.getOrNull(choice - 1).orEmpty()
                val r = runSpecialist(
                    env, spec,
                    pending.task + "\n\nO usuário escolheu a opção $choice: $picked",
                    history, writeApproved = true
                )
                return TurnResult(
                    r.text + "\n\n— Feito pelo especialista ${spec.name}.",
                    r.error, 0, listOf(spec.name), r.writesDone
                )
            }
        }
        // 2) Conversa com o Principal, que delega quando precisa.
        val tail = mutableListOf<JSONObject>()
        val used = mutableListOf<String>()
        val writes = mutableListOf<String>()
        var nudged = false
        for (round in 1..MAX_PRINCIPAL_ROUNDS) {
            env.status("⏳ Pensando...")
            val reply = env.complete(PRINCIPAL, history, delegarTool(), tail)
            if (reply.error != null) {
                return TurnResult(reply.text, reply.error, reply.code, used, writes)
            }
            if (reply.calls.isEmpty()) {
                // Disse que ia passar para um especialista mas não
                // passou: cobra uma vez.
                if (!nudged && used.isEmpty() &&
                    Regex("(?i)vou (passar|pedir|chamar|delegar)|especialista")
                        .containsMatchIn(reply.text)
                ) {
                    nudged = true
                    tail.add(JSONObject().put("role", "assistant").put("content", reply.text))
                    tail.add(
                        JSONObject().put("role", "user").put(
                            "content",
                            "[Aplicativo] Para passar a tarefa, chame a " +
                                "ferramenta delegar agora, com especialista e " +
                                "tarefa completa."
                        )
                    )
                    continue
                }
                val note = if (used.isNotEmpty() &&
                    used.none { reply.text.contains(it) }
                ) "\n\n— Feito pelo especialista ${used.distinct().joinToString(" e ")}." else ""
                return TurnResult(reply.text + note, null, 0, used, writes)
            }
            val tc = JSONArray()
            for (c in reply.calls) {
                tc.put(
                    JSONObject().put("id", c.id).put("type", "function").put(
                        "function",
                        JSONObject().put("name", c.name)
                            .put("arguments", c.arguments.ifBlank { "{}" })
                    )
                )
            }
            tail.add(
                JSONObject().put("role", "assistant")
                    .put("content", if (reply.text.isBlank()) JSONObject.NULL else reply.text)
                    .put("tool_calls", tc)
            )
            for (c in reply.calls) {
                val args = AgentContext.parseArgs(c.arguments) ?: JSONObject()
                val task = args.optString("tarefa").ifBlank { userText }
                // Pedido de código/GitHub vai sempre para o Código,
                // mesmo se o modelo escolher outro especialista.
                val spec = if (GITHUB_HINT.containsMatchIn("$userText $task")) {
                    specialist("codigo")
                } else {
                    specialist(args.optString("especialista"))
                }
                val content: JSONObject = if (c.name != "delegar" || spec == null) {
                    JSONObject().put("ok", false).put(
                        "mensagem",
                        "Use delegar com um destes especialistas: " +
                            SPECIALISTS.joinToString { it.id }
                    )
                } else {
                    used.add(spec.name)
                    val r = runSpecialist(env, spec, task, history, writeApproved = false)
                    writes.addAll(r.writesDone)
                    if (r.needsChoice) {
                        store.save(Pending(convId, spec.id, task, r.options, now))
                        val intro = r.text.lines()
                            .filter { OPTION_LINE.find(it) == null }
                            .joinToString("\n").trim()
                            .takeUnless {
                                Regex("(?i)bloque|não consegui|nao consegui|não foi possível")
                                    .containsMatchIn(it)
                            }.orEmpty()
                        val text = buildString {
                            if (intro.isNotBlank()) append(intro).append("\n\n")
                            append(CHOICE_HEADER).append("\n")
                            r.options.forEachIndexed { i, o -> append("${i + 1}. $o\n") }
                            append("\nToque numa opção ou responda com o número. Nada foi mudado ainda.")
                            append("\n\n— Especialista ${spec.name}.")
                        }
                        return TurnResult(text, null, 0, used, writes, needsChoice = true)
                    }
                    JSONObject().put("ok", r.error == null)
                        .put("especialista", spec.name)
                        .put("resultado", r.text)
                        .apply { if (r.error != null) put("erro", r.error) }
                }
                tail.add(
                    JSONObject().put("role", "tool").put("tool_call_id", c.id)
                        .put("content", AgentContext.modelContent(content))
                )
            }
        }
        return TurnResult(
            "Não consegui fechar a resposta depois de passar a tarefa adiante.",
            null, 0, used, writes
        )
    }
}
