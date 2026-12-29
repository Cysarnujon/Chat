package com.cysarnujon.chat.control

import android.content.Context
import com.cysarnujon.chat.data.PROVIDERS
import com.cysarnujon.chat.data.Store
import com.cysarnujon.chat.update.Updater
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Registro de falhas do agente (v3.23.48), parte do aparelho.
 *
 * 1. Guarda as últimas falhas no aparelho (Configurações > Falhas e
 *    correções mostra a lista).
 * 2. Abre uma issue no repositório do app (Cysarnujon/Chat) com o
 *    rótulo falha-agente, usando o token do GitHub já salvo. A mesma
 *    falha não abre outra issue: ganha um comentário no máximo a cada
 *    12 horas. No máximo 3 issues novas por dia.
 * 3. Anota a lição que o agente lê antes das próximas tarefas.
 *
 * Nunca envia chave de provedor nem o token: tudo passa por
 * FailureCore.redact antes de sair do aparelho.
 */
object AgentFailures {
    private const val PREFS = "falhas_agente"
    private const val KEY_LOG = "registro"
    private const val KEY_STATE = "estado_issues"
    private const val KEY_LESSONS = "licoes"
    const val KEY_ENABLED = "registrar"
    const val KEY_ISSUES = "abrir_issue"
    const val KEY_INCLUDE_REQUEST = "incluir_pedido"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(context: Context) = prefs(context).getBoolean(KEY_ENABLED, true)
    fun opensIssues(context: Context) = prefs(context).getBoolean(KEY_ISSUES, true)
    fun includesRequest(context: Context) = prefs(context).getBoolean(KEY_INCLUDE_REQUEST, true)

    fun setOption(context: Context, key: String, on: Boolean) {
        prefs(context).edit().putBoolean(key, on).apply()
    }

    fun recent(context: Context): List<FailureCore.Report> =
        FailureCore.readLog(prefs(context).getString(KEY_LOG, "[]").orEmpty())

    fun lessons(context: Context): List<LessonsCore.Lesson> =
        LessonsCore.read(prefs(context).getString(KEY_LESSONS, "[]").orEmpty())

    fun clearLessons(context: Context) {
        prefs(context).edit().putString(KEY_LESSONS, "[]").apply()
    }

    fun clearLog(context: Context) {
        prefs(context).edit().putString(KEY_LOG, "[]").apply()
    }

    /** Lições fixas que vêm com o app (assets/licoes_agente.md). */
    private fun bundledLessons(context: Context): String = try {
        context.assets.open("licoes_agente.md").bufferedReader().use { it.readText() }
            .take(6_000)
    } catch (_: Exception) {
        ""
    }

    /** Bloco de lições para as instruções do agente. */
    fun promptBlock(context: Context, currentModel: String): String =
        try {
            LessonsCore.promptBlock(lessons(context), currentModel, bundledLessons(context))
        } catch (_: Exception) {
            ""
        }

    fun userHint(context: Context, model: String): String =
        try { LessonsCore.userHint(lessons(context), model) } catch (_: Exception) { "" }

    /** Todas as chaves e o token salvos, para tirar do texto. */
    private fun secrets(context: Context): List<String> {
        val out = mutableListOf<String>()
        try {
            val store = Store(context)
            store.getKey("github")?.let { out.add(it) }
            for (p in PROVIDERS) {
                store.getKey(p.id)?.let { out.add(it) }
                store.getExtra(p.id)?.let { if (it.length >= 16) out.add(it) }
            }
        } catch (_: Exception) {
        }
        return out
    }

    private fun today(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    /**
     * Registra a falha. Rode fora da thread principal (abre a issue
     * pela rede). Devolve a linha curta para mostrar ao usuário, ou
     * "" quando o registro está desligado.
     */
    fun record(context: Context, raw: FailureCore.Report): String {
        if (!isEnabled(context)) return ""
        val secrets = secrets(context)
        var report = FailureCore.sanitize(
            raw.copy(appVersion = raw.appVersion.ifBlank { Updater.installedVersion(context) }),
            secrets,
            includesRequest(context)
        )
        val p = prefs(context)
        p.edit().putString(
            KEY_LESSONS,
            LessonsCore.add(p.getString(KEY_LESSONS, "[]").orEmpty(), report)
        ).apply()

        var note = "Registrei esta falha no app."
        if (FailureCore.isCodeIssue(report) && opensIssues(context)) {
            val (issue, issueNote) = try {
                openOrUpdateIssue(context, report)
            } catch (e: Exception) {
                0 to "não consegui abrir a issue (sem internet?)."
            }
            report = report.copy(issueNumber = issue, issueNote = issueNote)
            note = if (issue > 0) {
                "Registrei esta falha na issue #$issue do GitHub. " +
                    "Uma correção automática vai ser preparada e só vira versão nova com o seu ok " +
                    "(Configurações > Falhas e correções)."
            } else {
                "Registrei esta falha no app, mas $issueNote"
            }
        } else if (!FailureCore.isCodeIssue(report)) {
            note = "Registrei esta falha no app (é do provedor ou da rede, não do código, então não abri issue)."
        }
        p.edit().putString(
            KEY_LOG,
            FailureCore.pushLog(p.getString(KEY_LOG, "[]").orEmpty(), report)
        ).apply()
        // Também entra na lista "Não consegui" que já existia.
        try {
            FailureLog.record(
                context, raw.request,
                (FailureCore.KIND_LABELS[report.kind] ?: "Falha do agente") +
                    if (report.issueNumber > 0) " (issue #${report.issueNumber})" else ""
            )
        } catch (_: Exception) {
        }
        val hint = userHint(context, report.model)
        return if (hint.isBlank()) note else "$note\n$hint"
    }

    /** Abre a issue ou comenta na que já existe. Devolve (número, nota). */
    private fun openOrUpdateIssue(context: Context, r: FailureCore.Report): Pair<Int, String> {
        val token = GithubTools.token(context)
            ?: return 0 to "não abri issue porque falta o token do GitHub (Configurações > GitHub)."
        val repo = "/repos/${GithubTools.OWNER}/${GithubTools.REPO}"
        val http: (String, String, JSONObject?) -> IssueFlow.Http = { m, path, body ->
            val r = GithubTools.request(token, m, repo + path, body)
            IssueFlow.Http(r.code, r.body)
        }
        return IssueFlow.run(
            http = http,
            report = r,
            loadState = { JSONObject(prefs(context).getString(KEY_STATE, "{}").orEmpty().ifBlank { "{}" }) },
            saveState = { prefs(context).edit().putString(KEY_STATE, it.toString()).apply() },
            today = today(),
            now = System.currentTimeMillis()
        )
    }

    // ---- Correções esperando o ok ----
    // A automação abre um PR com o rótulo correcao-automatica. Se o
    // GitHub não deixar a automação abrir PR, a correção fica numa
    // branch correcao/falha-N e o app aprova direto dela.

    data class PendingFix(
        val number: Int,
        val title: String,
        val url: String,
        val branch: String,
        val sha: String = ""
    ) {
        val isBranchOnly: Boolean get() = number == 0
        val issueNumber: Int
            get() = Regex("^correcao/falha-(\\d+)$").find(branch)
                ?.groupValues?.get(1)?.toIntOrNull() ?: 0
    }

    private val repoPath get() = "/repos/${GithubTools.OWNER}/${GithubTools.REPO}"

    /** Lista as correções esperando o ok. Rode fora da thread principal. */
    fun pendingFixes(context: Context): Pair<List<PendingFix>, String?> {
        val token = GithubTools.token(context)
            ?: return emptyList<PendingFix>() to "Falta o token do GitHub em Configurações > GitHub."
        val res = GithubTools.request(token, "GET", "$repoPath/pulls?state=open&per_page=30")
        if (res.code !in 200..299) {
            return emptyList<PendingFix>() to "O GitHub recusou a lista de correções (erro ${res.code})."
        }
        val arr = JSONArray(res.body)
        val out = mutableListOf<PendingFix>()
        val prBranches = mutableSetOf<String>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val head = o.optJSONObject("head")?.optString("ref").orEmpty()
            prBranches.add(head)
            val labels = o.optJSONArray("labels") ?: JSONArray()
            val isFix = (0 until labels.length()).any {
                labels.optJSONObject(it)?.optString("name") == FailureCore.FIX_LABEL
            }
            if (!isFix) continue
            out.add(PendingFix(o.optInt("number"), o.optString("title"), o.optString("html_url"), head))
        }
        // Branches de correção sem PR.
        val refs = GithubTools.request(token, "GET", "$repoPath/git/matching-refs/heads/correcao")
        if (refs.code in 200..299) {
            val ra = try { JSONArray(refs.body) } catch (_: Exception) { JSONArray() }
            for (i in 0 until ra.length()) {
                val r = ra.optJSONObject(i) ?: continue
                val branch = r.optString("ref").removePrefix("refs/heads/")
                if (branch in prBranches || !branch.startsWith("correcao/falha-")) continue
                val sha = r.optJSONObject("object")?.optString("sha").orEmpty()
                val commit = GithubTools.request(token, "GET", "$repoPath/commits/$sha")
                val title = if (commit.code in 200..299) {
                    try {
                        JSONObject(commit.body).optJSONObject("commit")
                            ?.optString("message").orEmpty().lineSequence().first()
                    } catch (_: Exception) { "" }
                } else ""
                out.add(
                    PendingFix(
                        0, title.ifBlank { branch },
                        "https://github.com/${GithubTools.OWNER}/${GithubTools.REPO}/compare/main...$branch",
                        branch, sha
                    )
                )
            }
        }
        return out to null
    }

    /** Aprova a correção: entra na main, que publica a versão nova sozinha. */
    fun approveFix(context: Context, fix: PendingFix): String {
        val token = GithubTools.token(context) ?: return "Falta o token do GitHub."
        if (!fix.isBranchOnly) {
            val res = GithubTools.request(
                token, "PUT", "$repoPath/pulls/${fix.number}/merge",
                JSONObject().put("merge_method", "squash")
            )
            return when (res.code) {
                200 -> "Correção aprovada. A versão nova sai em alguns minutos e aparece em Configurações > Atualização."
                405 -> "O GitHub não deixou aprovar ainda (compilação rodando ou conflito). Tente de novo daqui a pouco."
                409 -> "A correção ficou em conflito com a main. Recuse e peça uma correção nova."
                403, 404 -> "O token não tem permissão para aprovar. Ele precisa de leitura e escrita em Pull requests."
                else -> "Não consegui aprovar (erro ${res.code})."
            }
        }
        val res = GithubTools.request(
            token, "POST", "$repoPath/merges",
            JSONObject().put("base", GithubTools.BRANCH).put("head", fix.branch)
                .put("commit_message", fix.title + "\n\nCorreção automática aprovada pelo app.")
        )
        return when (res.code) {
            201, 204 -> {
                try { GithubTools.request(token, "DELETE", "$repoPath/git/refs/heads/${fix.branch}") } catch (_: Exception) {}
                if (fix.issueNumber > 0) {
                    try {
                        GithubTools.request(
                            token, "POST", "$repoPath/issues/${fix.issueNumber}/comments",
                            JSONObject().put("body", "Correção aprovada pelo app e enviada para a main.")
                        )
                        GithubTools.request(
                            token, "PATCH", "$repoPath/issues/${fix.issueNumber}",
                            JSONObject().put("state", "closed")
                        )
                    } catch (_: Exception) {}
                }
                "Correção aprovada. A versão nova sai em alguns minutos e aparece em Configurações > Atualização."
            }
            409 -> "A correção ficou em conflito com a main. Recuse e peça uma correção nova."
            403, 404 -> "O token não tem permissão para aprovar. Ele precisa de leitura e escrita em Contents."
            else -> "Não consegui aprovar (erro ${res.code})."
        }
    }

    /** Recusa a correção: fecha o PR (se houver) e apaga a branch. */
    fun rejectFix(context: Context, fix: PendingFix): String {
        val token = GithubTools.token(context) ?: return "Falta o token do GitHub."
        if (!fix.isBranchOnly) {
            val res = GithubTools.request(
                token, "PATCH", "$repoPath/pulls/${fix.number}",
                JSONObject().put("state", "closed")
            )
            if (res.code !in 200..299) return "Não consegui recusar (erro ${res.code})."
        }
        if (fix.branch.startsWith("correcao/")) {
            try { GithubTools.request(token, "DELETE", "$repoPath/git/refs/heads/${fix.branch}") } catch (_: Exception) {}
        }
        if (fix.issueNumber > 0) {
            try {
                GithubTools.request(
                    token, "POST", "$repoPath/issues/${fix.issueNumber}/comments",
                    JSONObject().put("body", "Correção recusada pelo app. Para tentar de novo, marque esta issue com `corrigir-de-novo`.")
                )
            } catch (_: Exception) {}
        }
        return "Correção recusada. Nada mudou no app."
    }
}
