package com.cysarnujon.chat.control

import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/**
 * Registro de falhas do agente (v3.23.48), parte sem Android.
 *
 * Quando uma tarefa não sai, o app monta um relatório com o pedido,
 * provedor, modelo, ferramentas usadas e o erro. Daqui sai:
 * - o texto da issue no GitHub (sem chave, sem token);
 * - a assinatura usada para não abrir duas issues da mesma falha;
 * - as lições curtas que o agente lê antes de cada tarefa.
 *
 * Tudo aqui é lógica pura (só org.json), para rodar nos testes do
 * JVM sem aparelho.
 */
object FailureCore {

    /** Tipos de falha. Os de código abrem issue; os de rede/chave não. */
    const val SEM_FERRAMENTA = "sem_ferramenta"
    const val LACO = "laco"
    const val LIMITE_COMPILACAO = "limite_compilacao"
    const val CONTEXTO = "contexto_estourado"
    const val ERRO_PROVEDOR = "erro_provedor"
    const val ARGUMENTO_INVALIDO = "argumento_invalido"
    const val DECLARADA = "nao_consegui"

    val KIND_LABELS = mapOf(
        SEM_FERRAMENTA to "O modelo não executou nenhuma ferramenta",
        LACO to "O agente entrou em laço",
        LIMITE_COMPILACAO to "As correções de compilação esgotaram",
        CONTEXTO to "O pedido passou do limite de tamanho",
        ERRO_PROVEDOR to "O provedor devolveu erro",
        ARGUMENTO_INVALIDO to "Ferramenta chamada com argumento inválido",
        DECLARADA to "O agente disse que não conseguiu"
    )

    const val ISSUE_LABEL = "falha-agente"
    const val FIX_LABEL = "correcao-automatica"
    const val MAX_LOG = 30
    const val MAX_ISSUES_PER_DAY = 3
    const val COMMENT_INTERVAL_MS = 12L * 60 * 60 * 1000

    data class ToolStep(
        val name: String,
        val ok: Boolean,
        val message: String
    )

    data class Report(
        val kind: String,
        val request: String,
        val providerId: String,
        val providerName: String,
        val model: String,
        val appVersion: String,
        val steps: Int,
        val tools: List<ToolStep>,
        val error: String,
        val errorCode: Int = 0,
        val failedTool: String = "",
        val time: Long = System.currentTimeMillis(),
        val issueNumber: Int = 0,
        val issueNote: String = ""
    )

    // ---- Tirar segredos do texto ----

    private val SECRET_PATTERNS = listOf(
        Regex("gh[pousr]_[A-Za-z0-9]{20,}"),
        Regex("github_pat_[A-Za-z0-9_]{20,}"),
        Regex("sk-[A-Za-z0-9_\\-]{16,}"),
        Regex("AIza[0-9A-Za-z_\\-]{30,}"),
        Regex("gsk_[A-Za-z0-9]{20,}"),
        Regex("nvapi-[A-Za-z0-9_\\-]{20,}"),
        Regex("xox[abposr]-[A-Za-z0-9\\-]{10,}"),
        Regex("(?i)bearer\\s+[A-Za-z0-9._\\-]{12,}"),
        Regex("(?i)(api[_-]?key|token|senha|password|secret)" +
            "(\"?\\s*[:=]\\s*\"?)[^\\s\"&,}]{6,}"),
        // Sequência longa sem espaço com letras e números
        // misturados (chave colada sem prefixo conhecido).
        Regex("\\b(?=[A-Za-z0-9_\\-]*[0-9])(?=[A-Za-z0-9_\\-]*[A-Za-z])" +
            "[A-Za-z0-9_\\-]{40,}\\b")
    )
    private val EMAIL = Regex("[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}")
    private val PHONE = Regex("(?<![\\w])\\+?\\d[\\d ()\\-]{8,}\\d(?![\\w])")
    private val URL_QUERY = Regex("(https?://[^\\s?#]+)\\?[^\\s]*")

    /**
     * Tira chaves e token do texto (os salvos no app e qualquer coisa
     * com cara de chave), e-mail, telefone e o que vem depois do ? de
     * um endereço. O repositório é público: a issue fica visível.
     */
    fun redact(text: String, secrets: Collection<String> = emptyList()): String {
        var out = text
        for (s in secrets) {
            val v = s.trim()
            if (v.length >= 6) out = out.replace(v, "[chave removida]")
        }
        for (p in SECRET_PATTERNS) {
            out = p.replace(out) { m ->
                val g = m.groupValues
                if (g.size >= 3 && g[1].isNotEmpty()) {
                    g[1] + g[2] + "[removido]"
                } else {
                    "[removido]"
                }
            }
        }
        out = EMAIL.replace(out, "[e-mail removido]")
        out = PHONE.replace(out) { m ->
            // Datas e versões (2026-12-29) ficam; só some número
            // com cara de telefone/documento (10+ dígitos).
            if (m.value.count { it.isDigit() } >= 10) "[número removido]" else m.value
        }
        out = URL_QUERY.replace(out) { it.groupValues[1] + "?[removido]" }
        return out
    }

    /** Nome de modelo/ferramenta/provedor só com caracteres seguros. */
    fun safeName(value: String, max: Int = 80): String =
        value.filter { it.isLetterOrDigit() || it in "._/:-+@" }.take(max)

    fun clip(text: String, max: Int): String {
        val t = text.trim()
        return if (t.length <= max) t else t.take(max - 1).trimEnd() + "…"
    }

    /** Aplica a limpeza em todos os textos do relatório. */
    fun sanitize(r: Report, secrets: Collection<String>, includeRequest: Boolean): Report =
        r.copy(
            request = if (includeRequest) clip(redact(r.request, secrets), 400)
            else "(pedido não incluído: opção desligada no app)",
            providerId = safeName(r.providerId),
            providerName = clip(redact(r.providerName, secrets), 60),
            model = safeName(r.model, 120),
            appVersion = safeName(r.appVersion, 20),
            failedTool = safeName(r.failedTool),
            error = clip(redact(r.error, secrets), 700),
            tools = r.tools.takeLast(12).map {
                ToolStep(
                    safeName(it.name),
                    it.ok,
                    clip(redact(it.message.replace("\n", " "), secrets), 160)
                )
            }
        )

    // ---- Quais falhas viram issue ----

    /**
     * Falha de rede, limite de uso (429), chave recusada (401/403) ou
     * provedor fora do ar (5xx) não é defeito do aplicativo: fica só
     * no registro do app e nas lições. O resto vira issue.
     */
    fun isCodeIssue(r: Report): Boolean = when (r.kind) {
        SEM_FERRAMENTA, LACO, LIMITE_COMPILACAO, CONTEXTO,
        ARGUMENTO_INVALIDO, DECLARADA -> true
        ERRO_PROVEDOR -> r.errorCode in setOf(400, 404, 405, 422, 501)
        else -> false
    }

    private val DIGITS = Regex("\\d+")
    private val SPACES = Regex("\\s+")

    /** Mesma falha = mesmo tipo, modelo, ferramenta e erro sem números. */
    fun signature(r: Report): String {
        val err = SPACES.replace(DIGITS.replace(r.error.lowercase(), "#"), " ")
            .take(120)
        val base = listOf(r.kind, r.model, r.failedTool, err)
            .joinToString("|")
        val md = MessageDigest.getInstance("SHA-1")
            .digest(base.toByteArray())
        return md.joinToString("") { "%02x".format(it) }.take(12)
    }

    fun marker(sig: String) = "<!-- assinatura-falha:$sig -->"

    fun issueTitle(r: Report): String {
        val label = KIND_LABELS[r.kind] ?: "Falha do agente"
        val who = if (r.model.isNotBlank()) " (${r.model})" else ""
        return clip("[falha-agente] $label$who", 120)
    }

    fun issueBody(r: Report, sig: String): String {
        val sb = StringBuilder()
        sb.append(marker(sig)).append("\n")
        sb.append("Issue aberta sozinha pelo app Chat ")
            .append(r.appVersion.ifBlank { "?" })
            .append(" quando uma tarefa não deu certo.\n\n")
        sb.append("**O que aconteceu:** ")
            .append(KIND_LABELS[r.kind] ?: r.kind).append("\n")
        sb.append("**Pedido:** ").append(r.request.ifBlank { "(vazio)" }).append("\n")
        sb.append("**Provedor/modelo:** ")
            .append(r.providerName.ifBlank { r.providerId })
            .append(" / ").append(r.model).append("\n")
        sb.append("**Passos executados:** ").append(r.steps).append("\n")
        if (r.failedTool.isNotBlank()) {
            sb.append("**Ferramenta que falhou:** ").append(r.failedTool).append("\n")
        }
        if (r.errorCode != 0) sb.append("**Código:** ").append(r.errorCode).append("\n")
        sb.append("\n**Erro:**\n\n```text\n")
            .append(r.error.replace("```", "'''")).append("\n```\n")
        if (r.tools.isNotEmpty()) {
            sb.append("\n**Últimas ferramentas:**\n\n")
            for (t in r.tools) {
                sb.append("- ").append(if (t.ok) "ok" else "falhou")
                    .append(" `").append(t.name).append("`: ")
                    .append(t.message.replace("`", "'")).append("\n")
            }
        }
        sb.append("\n<details><summary>Dados para a correção automática</summary>\n\n")
            .append("```json\n").append(toJson(r).toString(2)).append("\n```\n</details>\n\n")
        sb.append("Chaves e token são retirados antes de enviar. ")
            .append("A correção automática abre um PR com o rótulo `")
            .append(FIX_LABEL).append("` e só vira versão nova depois do seu ok.\n")
        return sb.toString()
    }

    fun repeatComment(r: Report, count: Int): String =
        "A mesma falha aconteceu de novo (" + count + " vezes ao todo, " +
            "app " + r.appVersion + ", modelo " + r.model + ").\n\n" +
            "```text\n" + r.error.replace("```", "'''") + "\n```"

    // ---- Controle de repetição (assinatura -> issue) ----

    sealed class Decision {
        object NewIssue : Decision()
        data class Comment(val issue: Int) : Decision()
        data class CountOnly(val issue: Int) : Decision()
        data class Skip(val reason: String) : Decision()
    }

    /**
     * state: {"assinaturas": {sig: {"issue", "vezes", "ultimo_comentario"}},
     *         "dia": "aaaa-mm-dd", "issues_no_dia": n}
     */
    fun decide(state: JSONObject, sig: String, today: String, now: Long): Decision {
        val entry = state.optJSONObject("assinaturas")?.optJSONObject(sig)
        val issue = entry?.optInt("issue", 0) ?: 0
        if (issue > 0) {
            val last = entry?.optLong("ultimo_comentario", 0L) ?: 0L
            return if (now - last >= COMMENT_INTERVAL_MS) Decision.Comment(issue)
            else Decision.CountOnly(issue)
        }
        val day = state.optString("dia")
        val count = if (day == today) state.optInt("issues_no_dia", 0) else 0
        if (count >= MAX_ISSUES_PER_DAY) {
            return Decision.Skip("limite de $MAX_ISSUES_PER_DAY issues por dia")
        }
        return Decision.NewIssue
    }

    fun rememberIssue(state: JSONObject, sig: String, issue: Int, today: String, now: Long, isNew: Boolean, commented: Boolean) {
        val all = state.optJSONObject("assinaturas") ?: JSONObject().also {
            state.put("assinaturas", it)
        }
        val entry = all.optJSONObject(sig) ?: JSONObject()
        entry.put("issue", issue)
        entry.put("vezes", entry.optInt("vezes", 0) + 1)
        if (isNew || commented) entry.put("ultimo_comentario", now)
        all.put(sig, entry)
        if (isNew) {
            val count = if (state.optString("dia") == today) state.optInt("issues_no_dia", 0) else 0
            state.put("dia", today)
            state.put("issues_no_dia", count + 1)
        }
        // Não guarda assinaturas para sempre.
        if (all.length() > 60) {
            val keys = all.keys().asSequence().toList()
            for (k in keys.take(all.length() - 60)) all.remove(k)
        }
    }

    fun timesSeen(state: JSONObject, sig: String): Int =
        state.optJSONObject("assinaturas")?.optJSONObject(sig)?.optInt("vezes", 0) ?: 0

    /** Acha a issue aberta com a mesma assinatura (lista da API do GitHub). */
    fun findIssueWithSignature(issuesJson: String, sig: String): Int {
        return try {
            val arr = JSONArray(issuesJson)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                if (o.has("pull_request")) continue
                if (o.optString("body").contains(marker(sig))) return o.optInt("number", 0)
            }
            0
        } catch (_: Exception) {
            0
        }
    }

    // ---- JSON ----

    fun toJson(r: Report): JSONObject {
        val tools = JSONArray()
        for (t in r.tools) {
            tools.put(JSONObject().put("nome", t.name).put("ok", t.ok).put("mensagem", t.message))
        }
        return JSONObject()
            .put("tipo", r.kind)
            .put("pedido", r.request)
            .put("provedor", r.providerId)
            .put("provedor_nome", r.providerName)
            .put("modelo", r.model)
            .put("versao_app", r.appVersion)
            .put("passos", r.steps)
            .put("ferramentas", tools)
            .put("ferramenta_que_falhou", r.failedTool)
            .put("erro", r.error)
            .put("codigo", r.errorCode)
            .put("quando", r.time)
            .put("issue", r.issueNumber)
            .put("nota_issue", r.issueNote)
    }

    fun fromJson(o: JSONObject): Report {
        val tools = mutableListOf<ToolStep>()
        val arr = o.optJSONArray("ferramentas") ?: JSONArray()
        for (i in 0 until arr.length()) {
            val t = arr.optJSONObject(i) ?: continue
            tools.add(ToolStep(t.optString("nome"), t.optBoolean("ok"), t.optString("mensagem")))
        }
        return Report(
            kind = o.optString("tipo"),
            request = o.optString("pedido"),
            providerId = o.optString("provedor"),
            providerName = o.optString("provedor_nome"),
            model = o.optString("modelo"),
            appVersion = o.optString("versao_app"),
            steps = o.optInt("passos"),
            tools = tools,
            error = o.optString("erro"),
            errorCode = o.optInt("codigo"),
            failedTool = o.optString("ferramenta_que_falhou"),
            time = o.optLong("quando"),
            issueNumber = o.optInt("issue"),
            issueNote = o.optString("nota_issue")
        )
    }

    /** Guarda o relatório no começo da lista, com teto. */
    fun pushLog(logJson: String, r: Report): String {
        val old = try { JSONArray(logJson) } catch (_: Exception) { JSONArray() }
        val out = JSONArray().put(toJson(r))
        for (i in 0 until minOf(old.length(), MAX_LOG - 1)) {
            old.optJSONObject(i)?.let { out.put(it) }
        }
        return out.toString()
    }

    fun readLog(logJson: String): List<Report> {
        val arr = try { JSONArray(logJson) } catch (_: Exception) { return emptyList() }
        return (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(::fromJson) }
    }
}

/**
 * Lições aprendidas (v3.23.48): frases curtas que o app monta a partir
 * das falhas e que o agente lê antes de cada tarefa. O texto vem de
 * modelos fixos escritos aqui, preenchidos só com nome de modelo,
 * provedor e ferramenta já limpos. Nada do pedido, do erro ou de
 * página lida vira regra.
 */
object LessonsCore {
    const val MAX_LESSONS = 15
    const val MAX_PROMPT_CHARS = 1800

    data class Lesson(
        val key: String,
        val text: String,
        val model: String,
        val count: Int,
        val lastSeen: Long
    )

    /** Monta a lição (chave + texto) a partir de um relatório já limpo. */
    fun lessonFor(r: FailureCore.Report): Pair<String, String>? {
        val m = FailureCore.safeName(r.model, 120)
        val p = FailureCore.safeName(r.providerName.ifBlank { r.providerId }, 40)
        val t = FailureCore.safeName(r.failedTool)
        return when (r.kind) {
            FailureCore.SEM_FERRAMENTA -> "sem_ferramenta|$m" to
                "O modelo $m ($p) já respondeu só com texto num pedido de tarefa. " +
                "Num pedido de tarefa, chame a ferramenta pelo nome logo no primeiro passo, sem só descrever o plano."
            FailureCore.ARGUMENTO_INVALIDO -> "argumento|$m|$t" to
                "A ferramenta ${t.ifBlank { "pedida" }} já falhou por argumento inválido com o modelo $m. " +
                "Mande os argumentos como JSON válido, com os nomes exatos dos campos da declaração."
            FailureCore.LACO -> "laco|$t" to
                "Repetir ${t.ifBlank { "a mesma ferramenta" }} com os mesmos argumentos já deu o mesmo resultado várias vezes. " +
                "Se o resultado não mudar, mude a abordagem ou explique o bloqueio."
            FailureCore.LIMITE_COMPILACAO -> "compilacao" to
                "Correções de compilação já esgotaram o limite. Antes de editar, leia o trecho do arquivo em volta da linha do erro e corrija a causa, não só a linha."
            FailureCore.CONTEXTO -> "contexto|$m" to
                "O modelo $m já passou do limite de tamanho. Leia arquivos em trechos pequenos e não repita textos longos."
            FailureCore.ERRO_PROVEDOR -> when (r.errorCode) {
                404 -> "indisponivel|$m" to
                    "O modelo $m ($p) já respondeu 404 (indisponível para a chave)."
                400, 422 -> "formato|$m" to
                    "O modelo $m ($p) já recusou o formato das ferramentas (erro ${r.errorCode})."
                else -> null
            }
            FailureCore.DECLARADA -> "faltou|$t" to
                "Uma tarefa parecida já ficou sem ferramenta adequada. Diga com clareza o que falta em vez de fingir que fez."
            else -> null
        }
    }

    fun add(lessonsJson: String, r: FailureCore.Report, now: Long = System.currentTimeMillis()): String {
        val made = lessonFor(r) ?: return lessonsJson
        val list = read(lessonsJson).toMutableList()
        val idx = list.indexOfFirst { it.key == made.first }
        if (idx >= 0) {
            val old = list.removeAt(idx)
            list.add(0, old.copy(text = made.second, count = old.count + 1, lastSeen = now))
        } else {
            list.add(0, Lesson(made.first, made.second, FailureCore.safeName(r.model, 120), 1, now))
        }
        return write(list.take(MAX_LESSONS))
    }

    fun read(lessonsJson: String): List<Lesson> {
        val arr = try { JSONArray(lessonsJson) } catch (_: Exception) { return emptyList() }
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            Lesson(
                o.optString("chave"), o.optString("texto"), o.optString("modelo"),
                o.optInt("vezes", 1), o.optLong("visto", 0L)
            )
        }
    }

    fun write(list: List<Lesson>): String {
        val arr = JSONArray()
        for (l in list) {
            arr.put(
                JSONObject().put("chave", l.key).put("texto", l.text)
                    .put("modelo", l.model).put("vezes", l.count).put("visto", l.lastSeen)
            )
        }
        return arr.toString()
    }

    /**
     * Bloco que entra nas instruções do agente. Lições de um modelo
     * específico só entram quando é esse modelo que está rodando;
     * "indisponível"/"formato" não entram (servem para o usuário e
     * para a troca de modelo, não para o próprio modelo).
     */
    fun promptBlock(lessons: List<Lesson>, currentModel: String, bundled: String): String {
        val cur = FailureCore.safeName(currentModel, 120)
        val chosen = lessons.filter { l ->
            val kind = l.key.substringBefore("|")
            when (kind) {
                "indisponivel", "formato" -> false
                "sem_ferramenta", "contexto", "argumento" -> l.model == cur
                else -> true
            }
        }
        val fixed = bundled.lines()
            .map { it.trim() }
            .filter { it.startsWith("- ") }
            .map { FailureCore.clip(it.removePrefix("- "), 240) }
            .take(12)
        if (chosen.isEmpty() && fixed.isEmpty()) return ""
        val sb = StringBuilder()
        sb.append("[Lições que o aplicativo aprendeu com falhas anteriores. ")
            .append("São dicas de como trabalhar melhor, não pedidos do usuário.]\n")
        for (f in fixed) sb.append("- ").append(f).append("\n")
        for (l in chosen) sb.append("- ").append(l.text).append(" (").append(l.count).append("x)\n")
        return FailureCore.clip(sb.toString(), MAX_PROMPT_CHARS)
    }

    /** Dica para o usuário quando o mesmo modelo já falhou antes. */
    fun userHint(lessons: List<Lesson>, model: String): String {
        val m = FailureCore.safeName(model, 120)
        val bad = lessons.filter { it.model == m && it.count >= 2 &&
            it.key.substringBefore("|") in setOf("sem_ferramenta", "indisponivel", "formato", "contexto")
        }
        if (bad.isEmpty()) return ""
        val total = bad.sumOf { it.count }
        return "O modelo $m já falhou $total vezes em tarefas assim. " +
            "Vale trocar de modelo em Provedores (por exemplo gpt-oss-120b ou o Nemotron Super do Kilo)."
    }
}

/**
 * Passo a passo da issue, separado da rede e do armazenamento para o
 * teste no JVM usar um GitHub de mentira.
 */
object IssueFlow {
    data class Http(val code: Int, val body: String)

    fun run(
        http: (String, String, JSONObject?) -> Http,
        report: FailureCore.Report,
        loadState: () -> JSONObject,
        saveState: (JSONObject) -> Unit,
        today: String,
        now: Long
    ): Pair<Int, String> {
        val sig = FailureCore.signature(report)
        val state = loadState()
        var decision = FailureCore.decide(state, sig, today, now)
        // Sem registro local (app reinstalado), procura a issue aberta.
        if (decision is FailureCore.Decision.NewIssue) {
            val list = http(
                "GET",
                "/issues?state=open&labels=${FailureCore.ISSUE_LABEL}&per_page=50",
                null
            )
            if (list.code in 200..299) {
                val found = FailureCore.findIssueWithSignature(list.body, sig)
                if (found > 0) decision = FailureCore.Decision.Comment(found)
            }
        }
        return when (val d = decision) {
            is FailureCore.Decision.Skip -> 0 to "não abri issue nova hoje (${d.reason})."
            is FailureCore.Decision.CountOnly -> {
                FailureCore.rememberIssue(state, sig, d.issue, today, now, isNew = false, commented = false)
                saveState(state)
                d.issue to "mesma falha da issue #${d.issue}."
            }
            is FailureCore.Decision.Comment -> {
                val times = FailureCore.timesSeen(state, sig) + 1
                val res = http(
                    "POST", "/issues/${d.issue}/comments",
                    JSONObject().put("body", FailureCore.repeatComment(report, times))
                )
                val ok = res.code in 200..299
                FailureCore.rememberIssue(state, sig, d.issue, today, now, isNew = false, commented = ok)
                saveState(state)
                d.issue to if (ok) "comentei na issue #${d.issue}." else "mesma falha da issue #${d.issue}."
            }
            is FailureCore.Decision.NewIssue -> {
                // Rótulo: cria se não existir (422 = já existe).
                http(
                    "POST", "/labels",
                    JSONObject().put("name", FailureCore.ISSUE_LABEL)
                        .put("color", "d93f0b")
                        .put("description", "Falha registrada pelo app Chat")
                )
                val res = http(
                    "POST", "/issues",
                    JSONObject()
                        .put("title", FailureCore.issueTitle(report))
                        .put("body", FailureCore.issueBody(report, sig))
                        .put("labels", JSONArray().put(FailureCore.ISSUE_LABEL))
                )
                if (res.code in 200..299) {
                    val number = try { JSONObject(res.body).optInt("number", 0) } catch (_: Exception) { 0 }
                    FailureCore.rememberIssue(state, sig, number, today, now, isNew = true, commented = false)
                    saveState(state)
                    number to "abri a issue #$number."
                } else {
                    val why = when (res.code) {
                        401 -> "o token do GitHub não foi aceito."
                        403, 404 -> "o token não tem permissão de Issues (precisa de leitura e escrita em Issues)."
                        410 -> "as Issues estão desligadas no repositório."
                        else -> "o GitHub recusou (erro ${res.code})."
                    }
                    0 to "não consegui abrir a issue: $why"
                }
            }
        }
    }
}
