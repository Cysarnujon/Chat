package com.cysarnujon.chat.control

import android.content.Context
import android.util.Base64
import com.cysarnujon.chat.LearningDiary
import com.cysarnujon.chat.data.Store
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Lista 5 (v3.23.23): ela trabalha no próprio aplicativo pelo
 * GitHub, só no repositório Cysarnujon/Chat.
 *
 * Regras impostas aqui, não só na instrução:
 * - token vem do cofre criptografado (Store, chave "github"),
 *   nunca aparece em mensagem, proposta ou resultado;
 * - ler/listar/buscar/status são só leitura;
 * - correção nasce como proposta guardada exatamente como foi
 *   mostrada; quem envia é [sendPending], chamado pelo
 *   PhoneControl só depois do Sim dele observado pelo app;
 * - caminho em .github/workflows é recusado sempre;
 * - trecho novo em branco é recusado (não apagar função);
 * - arquivo novo (v3.23.25) entra na mesma proposta, marcado
 *   como novo, com conteúdo inteiro mostrado antes do Sim:
 *   no máximo 4 por proposta, até 20.000 caracteres cada,
 *   nunca sobrescreve arquivo que já existe;
 * - texto com cara de segredo é recusado;
 * - envio é 1 commit só (blobs + árvore + commit + ref), para
 *   a Actions compilar a correção inteira de uma vez.
 */
object GithubTools {

    const val OWNER = "Cysarnujon"
    const val REPO = "Chat"
    private const val BRANCH = "main"
    private const val API = "https://api.github.com"

    val toolNames = setOf(
        "github_ler",
        "github_propor_correcao",
        "github_enviar_correcao"
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    /** Proposta guardada, exatamente como mostrada a ele. */
    @Volatile
    private var pendingProposal: JSONObject? = null

    @Volatile
    private var pendingKey: String? = null

    fun pendingProposalKey(): String? = pendingKey

    fun hasPendingProposal(): Boolean = pendingProposal != null

    fun cancelPendingProposal() {
        pendingProposal = null
        pendingKey = null
    }

    private fun result(
        ok: Boolean,
        message: String,
        extra: JSONObject = JSONObject()
    ): JSONObject = extra
        .put("ok", ok)
        .put("mensagem", message)
        .put("verificado", ok)
        .put(
            "origem",
            "Veio do GitHub, repositório $OWNER/$REPO."
        )

    private fun noToken(): JSONObject = result(
        false,
        "Ainda falta o token do GitHub. Diga curto para ele " +
            "colar o token em Configurações, na seção GitHub, " +
            "1 vez só. Não peça o token na conversa e não " +
            "invente acesso sem ele.",
        JSONObject()
            .put("verificado", true)
            .put(
                "falar",
                "Falta colar o token do GitHub em " +
                    "Configurações, na seção GitHub. " +
                    "É 1 vez só, e ele fica guardado " +
                    "criptografado neste aparelho."
            )
    )

    private fun token(context: Context): String? =
        try {
            Store(context).getKey("github")
                ?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }

    private class HttpResult(
        val code: Int,
        val body: String
    )

    private fun request(
        token: String,
        method: String,
        path: String,
        body: JSONObject? = null
    ): HttpResult {
        val builder = Request.Builder()
            .url(API + path)
            .header("Accept", "application/vnd.github+json")
            .header("Authorization", "Bearer $token")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "Chat-Android")
        if (body != null) {
            val payload = body.toString()
                .toRequestBody("application/json".toMediaType())
            when (method) {
                "POST" -> builder.post(payload)
                "PUT" -> builder.put(payload)
                "PATCH" -> builder.patch(payload)
                else -> builder.method(method, payload)
            }
        } else {
            builder.method(method, null)
        }
        client.newCall(builder.build()).execute().use { response ->
            return HttpResult(
                response.code,
                response.body?.string().orEmpty()
            )
        }
    }

    private fun httpError(action: String, http: HttpResult): JSONObject {
        val detail = try {
            JSONObject(http.body).optString("message")
        } catch (_: Exception) {
            ""
        }
        val hint = when (http.code) {
            401 -> "O token não foi aceito. Peça para ele " +
                "conferir/trocar o token em Configurações, " +
                "na seção GitHub, sem colar token na conversa."
            403 -> "O GitHub recusou por permissão ou limite. " +
                "O token precisa de permissão só neste " +
                "repositório, com leitura e escrita de " +
                "conteúdo e leitura das Actions."
            404 -> "Não achei isso no repositório, ou o token " +
                "não alcança este repositório."
            409, 422 -> "O GitHub recusou por conflito com o " +
                "estado atual do repositório. Leia de novo " +
                "antes de propor outra correção."
            else -> "Tente de novo mais tarde, sem inventar " +
                "que deu certo."
        }
        return result(
            false,
            "Não consegui $action no GitHub " +
                "(erro ${http.code}" +
                (if (detail.isNotBlank()) ": $detail" else "") +
                "). $hint",
            JSONObject().put("verificado", true)
        )
    }

    private fun encodePath(path: String): String =
        path.trim().trim('/').split("/")
            .joinToString("/") {
                URLEncoder.encode(it, "UTF-8")
                    .replace("+", "%20")
            }

    private fun cleanPath(raw: String): String =
        raw.trim().trim('/').replace("\\", "/")

    private fun pathProblem(path: String): String? {
        val clean = cleanPath(path)
        if (clean.isBlank()) return "Faltou o caminho do arquivo."
        if (clean.contains("..") || clean.startsWith("/") ||
            clean.contains("//")
        ) {
            return "Caminho inválido: $path"
        }
        if (clean.startsWith(".github/workflows/") ||
            clean == ".github/workflows"
        ) {
            return "Nunca mexo em .github/workflows. " +
                "Essa parte fica fora da correção."
        }
        val allowed = listOf(
            ".kt", ".kts", ".md", ".xml", ".json",
            ".properties", ".txt", ".gradle", ".yml",
            ".yaml", ".pro"
        )
        if (allowed.none { clean.lowercase().endsWith(it) }) {
            return "Só corrijo arquivo de código/texto " +
                "conhecido; este caminho ficou fora: $clean"
        }
        return null
    }

    /**
     * Arquivo novo só entra se o caminho ainda não existir.
     * Devolve (existe, erro): 404 é não existe; outro erro
     * aborta, sem chutar.
     */
    private fun pathExists(
        token: String,
        path: String
    ): Pair<Boolean?, JSONObject?> {
        val http = request(
            token, "GET",
            "/repos/$OWNER/$REPO/contents/" +
                encodePath(path) + "?ref=$BRANCH"
        )
        return when {
            http.code == 404 -> false to null
            http.code in 200..299 -> true to null
            else -> null to httpError(
                "conferir se $path já existe", http
            )
        }
    }

    private fun looksSecret(
        token: String,
        text: String
    ): Boolean =
        // No código, só padrão de chave conhecida:
        // identificador longo comum não é segredo.
        text.contains(token) ||
            Regex(
                "\\b(ghp_[A-Za-z0-9]{8,}|" +
                    "github_pat_[A-Za-z0-9_]{8,}|" +
                    "sk-[A-Za-z0-9_-]{8,})\\b"
            ).containsMatchIn(text)

    /** Leitura: listar, ler, buscar ou status das Actions. */
    fun read(context: Context, args: JSONObject): JSONObject {
        val token = token(context) ?: return noToken()
        val action = args.optString("acao").trim().lowercase()
            .ifBlank { "listar" }
        return try {
            when (action) {
                "listar" -> listPath(token, args)
                "ler" -> readFile(token, args)
                "buscar" -> searchCode(token, args)
                "status", "status_actions", "actions" ->
                    actionsStatus(token)
                else -> result(
                    false,
                    "Ação do GitHub desconhecida: $action. " +
                        "Use listar, ler, buscar ou status.",
                    JSONObject().put("verificado", true)
                )
            }
        } catch (e: Exception) {
            result(
                false,
                "Não consegui falar com o GitHub agora: " +
                    (e.message ?: "erro de rede") +
                    ". Diga curto e não invente o conteúdo.",
                JSONObject().put("verificado", true)
            )
        }
    }

    private fun listPath(
        token: String,
        args: JSONObject
    ): JSONObject {
        val path = cleanPath(args.optString("caminho"))
        val suffix = if (path.isBlank()) "" else
            "/" + encodePath(path)
        val http = request(
            token, "GET",
            "/repos/$OWNER/$REPO/contents$suffix?ref=$BRANCH"
        )
        if (http.code !in 200..299) {
            return httpError("listar arquivos", http)
        }
        val array = try {
            JSONArray(http.body)
        } catch (_: Exception) {
            null
        }
        if (array == null) {
            val obj = JSONObject(http.body)
            return result(
                true,
                "Isso é 1 arquivo: " +
                    obj.optString("path") +
                    " (${obj.optLong("size")} bytes). " +
                    "Use acao=ler para ver o conteúdo.",
                JSONObject().put(
                    "detalhe", obj.optString("path")
                )
            )
        }
        val lines = mutableListOf<String>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val type = item.optString("type")
            val name = item.optString("path")
            lines.add(
                if (type == "dir") "$name/ (pasta)"
                else "$name (${item.optLong("size")} bytes)"
            )
        }
        val where = path.ifBlank { "raiz do repositório" }
        return result(
            true,
            "Arquivos em $where (${lines.size}):\n" +
                lines.take(120).joinToString("\n") +
                if (lines.size > 120) {
                    "\n... e mais ${lines.size - 120}."
                } else {
                    ""
                },
            JSONObject().put(
                "detalhe", lines.joinToString("\n")
            )
        )
    }

    private class FileContent(
        val path: String,
        val sha: String,
        val text: String
    )

    private fun fetchFile(
        token: String,
        path: String
    ): Pair<FileContent?, JSONObject?> {
        val http = request(
            token, "GET",
            "/repos/$OWNER/$REPO/contents/" +
                encodePath(path) + "?ref=$BRANCH"
        )
        if (http.code !in 200..299) {
            return null to httpError("ler $path", http)
        }
        val obj = JSONObject(http.body)
        if (obj.optString("type") != "file") {
            return null to result(
                false,
                "$path não é arquivo; é pasta. " +
                    "Use acao=listar nela.",
                JSONObject().put("verificado", true)
            )
        }
        val encoded = obj.optString("content")
            .replace("\n", "")
        if (encoded.isBlank()) {
            return null to result(
                false,
                "O GitHub não devolveu o conteúdo de " +
                    "$path (arquivo grande demais para " +
                    "esta leitura). Não invente o conteúdo.",
                JSONObject().put("verificado", true)
            )
        }
        val bytes = Base64.decode(encoded, Base64.DEFAULT)
        if (bytes.any { it == 0.toByte() }) {
            return null to result(
                false,
                "$path parece binário; não leio nem " +
                    "corrijo arquivo binário.",
                JSONObject().put("verificado", true)
            )
        }
        return FileContent(
            path = obj.optString("path", path),
            sha = obj.optString("sha"),
            text = String(bytes, Charsets.UTF_8)
        ) to null
    }

    private fun readFile(
        token: String,
        args: JSONObject
    ): JSONObject {
        val path = cleanPath(args.optString("caminho"))
        pathProblem(path)?.let {
            return result(
                false, it,
                JSONObject().put("verificado", true)
            )
        }
        val (file, error) = fetchFile(token, path)
        if (error != null) return error
        file ?: return result(
            false, "Não consegui ler $path.",
            JSONObject().put("verificado", true)
        )
        // Leitura por partes (v3.23.27): arquivo grande não
        // é parede. linha_inicio/quantidade_linhas pedem o
        // pedaço certo; sem isso, os primeiros 30.000
        // caracteres, avisando o total e como continuar.
        val allLines = file.text.split("\n")
        val totalLines = allLines.size
        val startLine = listOf(
            "linha_inicio", "inicio_linha", "linha",
            "comecar_na_linha"
        ).firstNotNullOfOrNull { key ->
            args.optInt(key, 0).takeIf { it > 0 }
        }
        val lineCount = listOf(
            "quantidade_linhas", "linhas", "quantidade"
        ).firstNotNullOfOrNull { key ->
            args.optInt(key, 0).takeIf { it > 0 }
        } ?: 200
        val maxChars = 30_000
        if (startLine != null) {
            val from = (startLine - 1).coerceIn(0, totalLines)
            val to = (from + lineCount).coerceAtMost(totalLines)
            var shown = allLines.subList(from, to)
                .mapIndexed { i, line ->
                    "${from + i + 1}: $line"
                }.joinToString("\n")
            var shownTo = to
            if (shown.length > maxChars) {
                shown = shown.take(maxChars)
                shownTo = from + shown.count { it == '\n' } + 1
            }
            val rest = if (shownTo < totalLines) {
                "\n[continua: peça acao=ler caminho=" +
                    "$path linha_inicio=${shownTo + 1} " +
                    "quantidade_linhas=$lineCount]"
            } else {
                "\n[fim do arquivo]"
            }
            return result(
                true,
                "Arquivo ${file.path} (linhas " +
                    "${from + 1} a $shownTo de " +
                    "$totalLines linhas, " +
                    "${file.text.length} caracteres):\n" +
                    shown + rest,
                JSONObject()
                    .put("detalhe", shown.take(6000))
                    .put("caminho", file.path)
                    .put("total_linhas", totalLines)
            )
        }
        val shown = file.text.take(maxChars)
        val truncated = file.text.length > maxChars
        val shownLines = shown.count { it == '\n' } + 1
        return result(
            true,
            "Arquivo ${file.path} " +
                "(${file.text.length} caracteres, " +
                "$totalLines linhas" +
                (if (truncated) {
                    ", mostrando o começo até a " +
                        "linha $shownLines"
                } else {
                    ""
                }) + "):\n$shown" +
                if (truncated) {
                    "\n[arquivo cortado nesta leitura: " +
                        "ele tem $totalLines linhas. " +
                        "Para ver o resto, peça acao=ler " +
                        "caminho=$path " +
                        "linha_inicio=${shownLines + 1} " +
                        "quantidade_linhas=200, ou " +
                        "acao=buscar com o nome/trecho " +
                        "para achar a linha certa. " +
                        "Não invente trecho que não viu.]"
                } else {
                    ""
                },
            JSONObject()
                .put("detalhe", shown.take(6000))
                .put("caminho", file.path)
                .put("total_linhas", totalLines)
        )
    }

    private fun searchCode(
        token: String,
        args: JSONObject
    ): JSONObject {
        val query = args.optString("consulta").trim()
            .ifBlank { args.optString("caminho").trim() }
        if (query.isBlank()) {
            return result(
                false,
                "Faltou o que buscar no código. " +
                    "Passe consulta com o nome/trecho.",
                JSONObject().put("verificado", true)
            )
        }
        val q = URLEncoder.encode(
            "$query repo:$OWNER/$REPO", "UTF-8"
        )
        val http = request(
            token, "GET",
            "/search/code?q=$q&per_page=20"
        )
        if (http.code !in 200..299) {
            return httpError("buscar no código", http)
        }
        val items = JSONObject(http.body)
            .optJSONArray("items") ?: JSONArray()
        if (items.length() == 0) {
            return result(
                true,
                "Não achei \"$query\" no código do " +
                    "repositório. Não invente onde fica; " +
                    "tente outro nome ou liste as pastas.",
                JSONObject().put("detalhe", "Sem resultado.")
            )
        }
        // Busca com trecho (v3.23.27): devolve as linhas
        // achadas com contexto e número da linha, para ela
        // copiar o trecho exato sem ler o arquivo inteiro.
        val paths = mutableListOf<String>()
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val path = item.optString("path")
            if (path.isNotBlank() && path !in paths) {
                paths.add(path)
            }
        }
        val blocks = mutableListOf<String>()
        var budget = 12_000
        for (path in paths.take(5)) {
            if (budget <= 0) break
            val (file, _) = fetchFile(token, path)
            if (file == null) {
                blocks.add("$path (não consegui abrir)")
                continue
            }
            val fileLines = file.text.split("\n")
            val hits = fileLines.indices.filter { i ->
                fileLines[i].contains(query, ignoreCase = true)
            }.take(3)
            if (hits.isEmpty()) {
                blocks.add(
                    "$path (achado pelo GitHub, mas a " +
                        "linha exata não veio; leia por " +
                        "partes com linha_inicio)"
                )
                continue
            }
            val sb = StringBuilder()
            sb.append(path).append(" (")
                .append(fileLines.size).append(" linhas)")
            for (hit in hits) {
                sb.append("\n-- linha ").append(hit + 1)
                    .append(" --")
                val from = (hit - 2).coerceAtLeast(0)
                val to = (hit + 2)
                    .coerceAtMost(fileLines.lastIndex)
                for (i in from..to) {
                    sb.append("\n").append(i + 1)
                        .append(": ").append(fileLines[i])
                }
            }
            val block = sb.toString().take(budget)
            budget -= block.length
            blocks.add(block)
        }
        val extra = if (paths.size > 5) {
            "\nE mais ${paths.size - 5} arquivos: " +
                paths.drop(5).joinToString(", ")
        } else {
            ""
        }
        val body = "Achei \"$query\" com trecho:\n" +
            blocks.joinToString("\n\n") + extra +
            "\nCopie o trecho exato daqui ou leia o " +
            "arquivo por partes (acao=ler com " +
            "linha_inicio perto da linha achada) " +
            "antes de propor. Não invente trecho."
        return result(
            true, body,
            JSONObject().put("detalhe", body.take(6000))
        )
    }

    private fun actionsStatus(token: String): JSONObject {
        val http = request(
            token, "GET",
            "/repos/$OWNER/$REPO/actions/runs" +
                "?branch=$BRANCH&per_page=1"
        )
        if (http.code !in 200..299) {
            return httpError("ver a compilação", http)
        }
        val runs = JSONObject(http.body)
            .optJSONArray("workflow_runs") ?: JSONArray()
        if (runs.length() == 0) {
            return result(
                true,
                "Ainda não há compilação registrada " +
                    "na Actions para a branch $BRANCH.",
                JSONObject().put("detalhe", "Sem execução.")
            )
        }
        val run = runs.optJSONObject(0) ?: JSONObject()
        val status = run.optString("status")
        val conclusion = run.optString("conclusion")
        val title = run.optString("display_title")
        val url = run.optString("html_url")
        val runId = run.optLong("id")
        val detail = StringBuilder()
            .append("Compilação: ").append(title)
            .append("\nEstado: ").append(status)
            .append("\nResultado: ")
            .append(conclusion.ifBlank { "ainda rodando" })
            .append("\n").append(url)
        val message = when {
            status != "completed" ->
                "A compilação ainda está rodando " +
                    "($status): $title. Diga que está " +
                    "compilando e consulte de novo com " +
                    "github_ler acao=status; não afirme " +
                    "que publicou ainda."
            conclusion == "success" -> {
                val release = latestRelease(token)
                if (release.isNotBlank()) {
                    detail.append("\nÚltima versão: ")
                        .append(release)
                }
                "A compilação deu certo: $title." +
                    if (release.isNotBlank()) {
                        " Última versão publicada: " +
                            "$release. Conte para ele e " +
                            "diga que pode atualizar/testar."
                    } else {
                        " Conte para ele que compilou."
                    }
            }
            else -> {
                val failed = failedSteps(token, runId)
                if (failed.isNotBlank()) {
                    detail.append("\nOnde falhou: ")
                        .append(failed)
                }
                "A compilação falhou ($conclusion): " +
                    "$title." +
                    if (failed.isNotBlank()) {
                        " Onde falhou: $failed."
                    } else {
                        ""
                    } +
                    " Conte o erro resumido, sem " +
                    "inventar causa; leia o código e " +
                    "proponha a correção antes de " +
                    "enviar qualquer coisa."
            }
        }
        return result(
            true, message,
            JSONObject()
                .put("detalhe", detail.toString())
                .put("falar", message.take(500))
        )
    }

    private fun latestRelease(token: String): String {
        return try {
            val http = request(
                token, "GET",
                "/repos/$OWNER/$REPO/releases/latest"
            )
            if (http.code !in 200..299) ""
            else JSONObject(http.body).optString("tag_name")
        } catch (_: Exception) {
            ""
        }
    }

    private fun failedSteps(token: String, runId: Long): String {
        if (runId <= 0) return ""
        return try {
            val http = request(
                token, "GET",
                "/repos/$OWNER/$REPO/actions/runs/" +
                    "$runId/jobs?per_page=20"
            )
            if (http.code !in 200..299) return ""
            val jobs = JSONObject(http.body)
                .optJSONArray("jobs") ?: JSONArray()
            val parts = mutableListOf<String>()
            for (i in 0 until jobs.length()) {
                val job = jobs.optJSONObject(i) ?: continue
                if (job.optString("conclusion") != "failure") {
                    continue
                }
                val steps = job.optJSONArray("steps")
                    ?: JSONArray()
                val failed = mutableListOf<String>()
                for (j in 0 until steps.length()) {
                    val step = steps.optJSONObject(j)
                        ?: continue
                    if (step.optString("conclusion") ==
                        "failure"
                    ) {
                        failed.add(step.optString("name"))
                    }
                }
                parts.add(
                    job.optString("name") +
                        if (failed.isNotEmpty()) {
                            " (" +
                                failed.joinToString(", ") +
                                ")"
                        } else {
                            ""
                        }
                )
            }
            parts.joinToString("; ").take(500)
        } catch (_: Exception) {
            ""
        }
    }

    /**
     * Monta e guarda a proposta. Não envia nada: devolve a
     * proposta para ela mostrar e pedir o Sim dele.
     */
    fun propose(context: Context, args: JSONObject): JSONObject {
        val token = token(context) ?: return noToken()
        val summary = args.optString("resumo").trim()
            .ifBlank { args.optString("titulo").trim() }
        val commitMessage = args
            .optString("mensagem_commit").trim()
            .ifBlank { summary }
        if (summary.isBlank() || commitMessage.isBlank()) {
            return result(
                false,
                "Faltou o resumo/mensagem da correção. " +
                    "Monte a proposta completa e chame " +
                    "de novo, sem enviar nada.",
                JSONObject().put("verificado", true)
            )
        }
        if (LearningDiary.looksLikeSecret(
                "$summary $commitMessage"
            )
        ) {
            return secretRefusal()
        }
        val edits = parseEdits(args) ?: return result(
            false,
            "Não entendi as alterações. Passe " +
                "alteracoes como lista JSON: correção " +
                "[{\"caminho\":\"...\",\"trecho_atual\":" +
                "\"...\",\"trecho_novo\":\"...\"}] " +
                "com o trecho atual copiado do arquivo " +
                "lido; arquivo novo " +
                "[{\"caminho\":\"...\",\"novo\":true," +
                "\"conteudo\":\"...\"}] com o conteúdo " +
                "inteiro. Nada foi enviado.",
            JSONObject().put("verificado", true)
        )
        if (edits.isEmpty() || edits.size > 8) {
            return result(
                false,
                "A correção precisa de 1 a 8 " +
                    "alterações por vez. Nada foi enviado.",
                JSONObject().put("verificado", true)
            )
        }
        return try {
            val files = JSONArray()
            val shownParts = mutableListOf<String>()
            val byPath = linkedMapOf<String, String>()
            val shaByPath = linkedMapOf<String, String>()
            val newByPath = linkedMapOf<String, String>()
            for (edit in edits) {
                val path = cleanPath(
                    edit.optString("caminho")
                )
                pathProblem(path)?.let {
                    return result(
                        false, it + " Nada foi enviado.",
                        JSONObject().put("verificado", true)
                    )
                }
                val isNew = edit.optBoolean("novo") ||
                    edit.optBoolean("arquivo_novo") ||
                    (edit.has("conteudo") &&
                        edit.optString("trecho_atual")
                            .isBlank())
                if (isNew) {
                    if (path in byPath || path in newByPath) {
                        return result(
                            false,
                            "$path aparece 2 vezes na " +
                                "proposta. Junte em 1 " +
                                "alteração só. " +
                                "Nada foi enviado.",
                            JSONObject()
                                .put("verificado", true)
                        )
                    }
                    if (newByPath.size >= 4) {
                        return result(
                            false,
                            "No máximo 4 arquivos novos " +
                                "por proposta. Quebre em " +
                                "propostas menores. " +
                                "Nada foi enviado.",
                            JSONObject()
                                .put("verificado", true)
                        )
                    }
                    val content = edit
                        .optString("conteudo")
                        .ifBlank {
                            edit.optString("trecho_novo")
                        }
                    if (content.isBlank()) {
                        return result(
                            false,
                            "Arquivo novo $path sem " +
                                "conteúdo. Não crio " +
                                "arquivo vazio: passe o " +
                                "conteúdo inteiro. " +
                                "Nada foi enviado.",
                            JSONObject()
                                .put("verificado", true)
                        )
                    }
                    if (content.length > 20_000) {
                        return result(
                            false,
                            "Arquivo novo $path tem " +
                                "${content.length} " +
                                "caracteres; o teto é " +
                                "20.000 por arquivo novo, " +
                                "para ele conferir o " +
                                "conteúdo inteiro antes " +
                                "do sim. Quebre em " +
                                "propostas menores. " +
                                "Nada foi enviado.",
                            JSONObject()
                                .put("verificado", true)
                        )
                    }
                    if (looksSecret(token, content)) {
                        return secretRefusal()
                    }
                    val (exists, existsError) =
                        pathExists(token, path)
                    if (existsError != null) {
                        return existsError
                    }
                    if (exists == true) {
                        return result(
                            false,
                            "$path já existe no " +
                                "repositório; não " +
                                "sobrescrevo. Para mudar " +
                                "esse arquivo, proponha " +
                                "correção nele, com " +
                                "trecho_atual e " +
                                "trecho_novo. " +
                                "Nada foi enviado.",
                            JSONObject()
                                .put("verificado", true)
                        )
                    }
                    newByPath[path] = content
                    val lines = content.count { it == '\n' } +
                        if (content.endsWith("\n")) 0 else 1
                    shownParts.add(
                        "Arquivo NOVO: $path, " +
                            "${content.length} " +
                            "caracteres, $lines linhas\n" +
                            "Conteúdo inteiro:\n" + content
                    )
                    continue
                }
                if (path in newByPath) {
                    return result(
                        false,
                        "$path aparece como novo e " +
                            "como correção na mesma " +
                            "proposta. Junte em 1 " +
                            "alteração só. " +
                            "Nada foi enviado.",
                        JSONObject().put("verificado", true)
                    )
                }
                val oldPart = edit.optString("trecho_atual")
                val newPart = edit.optString("trecho_novo")
                if (oldPart.isBlank() || newPart.isBlank()) {
                    return result(
                        false,
                        "Alteração em $path sem trecho " +
                            "atual ou sem trecho novo. " +
                            "Não apago função nem trecho: " +
                            "proponha o código corrigido " +
                            "no lugar. Nada foi enviado.",
                        JSONObject().put("verificado", true)
                    )
                }
                if (oldPart == newPart) {
                    return result(
                        false,
                        "Alteração em $path não muda " +
                            "nada. Nada foi enviado.",
                        JSONObject().put("verificado", true)
                    )
                }
                if (looksSecret(token, newPart)) {
                    return secretRefusal()
                }
                val current = byPath[path] ?: run {
                    val (file, error) = fetchFile(token, path)
                    if (error != null) return error
                    file ?: return result(
                        false,
                        "Não consegui ler $path. " +
                            "Nada foi enviado.",
                        JSONObject().put("verificado", true)
                    )
                    shaByPath[path] = file.sha
                    file.text
                }
                val occurrences = current
                    .split(oldPart).size - 1
                if (occurrences != 1) {
                    // Recusa que ensina (v3.23.27):
                    // motivo exato, com as linhas
                    // certas para ela copiar.
                    val fileLines = current.split("\n")
                    val teaching = if (occurrences == 0) {
                        val wanted = oldPart.lines()
                            .map { it.trim() }
                            .filter { it.length >= 4 }
                        val scored = fileLines.indices
                            .map { i ->
                                val line = fileLines[i].trim()
                                val score = wanted.count { w ->
                                    line.isNotBlank() &&
                                        (line.contains(w) ||
                                            w.contains(line))
                                }
                                i to score
                            }
                            .filter { it.second > 0 }
                            .sortedByDescending { it.second }
                            .take(5)
                        if (scored.isEmpty()) {
                            "não foi achado no arquivo " +
                                "de hoje, e nenhuma linha " +
                                "parecida apareceu. Busque " +
                                "com acao=buscar ou leia " +
                                "por partes com " +
                                "linha_inicio; não invente " +
                                "trecho que não viu."
                        } else {
                            "não foi achado no arquivo " +
                                "de hoje. Linhas mais " +
                                "parecidas (copie o trecho " +
                                "exato daqui, com as " +
                                "linhas ao redor):\n" +
                                scored.joinToString("\n") {
                                    (i, _) ->
                                    val from = (i - 1)
                                        .coerceAtLeast(0)
                                    val to = (i + 1)
                                        .coerceAtMost(
                                            fileLines.lastIndex
                                        )
                                    (from..to).joinToString(
                                        "\n"
                                    ) { j ->
                                        "${j + 1}: " +
                                            fileLines[j]
                                    }
                                }
                        }
                    } else {
                        val starts = mutableListOf<Int>()
                        var idx = current.indexOf(oldPart)
                        while (idx >= 0) {
                            starts.add(
                                current.take(idx)
                                    .count { it == '\n' } + 1
                            )
                            idx = current.indexOf(
                                oldPart, idx + 1
                            )
                        }
                        "aparece $occurrences vezes, " +
                            "começando nas linhas " +
                            starts.joinToString(", ") +
                            "; inclua mais linhas ao " +
                            "redor para ser 1 trecho só."
                    }
                    return result(
                        false,
                        "O trecho atual em $path " +
                            teaching +
                            " Nada foi enviado.",
                        JSONObject()
                            .put("verificado", true)
                            .put(
                                "detalhe",
                                "Trecho recusado em " +
                                    "$path: " + teaching
                            )
                    )
                }
                byPath[path] = current.replace(oldPart, newPart)
                shownParts.add(
                    "Arquivo: $path\n" +
                        "Sai:\n" + oldPart.take(1200) +
                        "\nEntra:\n" + newPart.take(1200)
                )
            }
            for ((path, content) in byPath) {
                files.put(
                    JSONObject()
                        .put("caminho", path)
                        .put("conteudo", content)
                        .put("sha", shaByPath[path].orEmpty())
                )
            }
            for ((path, content) in newByPath) {
                files.put(
                    JSONObject()
                        .put("caminho", path)
                        .put("conteudo", content)
                        .put("sha", "")
                        .put("novo", true)
                )
            }
            val allPaths = byPath.keys + newByPath.keys
            val proposalText =
                "Correção proposta: $summary\n" +
                    "Mensagem do commit: $commitMessage\n" +
                    "Arquivos (${allPaths.size}): " +
                    allPaths.joinToString(", ") +
                    "\n\n" + shownParts.joinToString("\n\n")
            val key = "github_enviar_correcao:" +
                sha256(proposalText).take(16)
            pendingProposal = JSONObject()
                .put("resumo", summary)
                .put("mensagem_commit", commitMessage)
                .put("arquivos", files)
                .put("proposta", proposalText)
                .put("chave", key)
            pendingKey = key
            result(
                false,
                "PROPOSTA DE CORREÇÃO (ainda não " +
                    "enviada):\n" + proposalText +
                    "\nMostre a proposta para ele " +
                    "conferir e pergunte se pode enviar. " +
                    "Só depois do sim dele, chame " +
                    "github_enviar_correcao com " +
                    "confirmado=true. Sem o sim, nada sai.",
                JSONObject()
                    .put("precisa_confirmacao", true)
                    .put("proposta", proposalText)
                    .put("verificado", true)
                    .put(
                        "falar",
                        "Montei a correção: $summary. " +
                            "Ela mexe em " +
                            allPaths.joinToString(", ") +
                            ". Posso enviar para o " +
                            "GitHub compilar?"
                    )
                    .put(
                        "origem",
                        "Proposta de correção aguardando " +
                            "o Sim dele; nada foi enviado."
                    )
                    .put("detalhe", proposalText)
            )
        } catch (e: Exception) {
            result(
                false,
                "Não consegui montar a proposta: " +
                    (e.message ?: "erro de rede") +
                    ". Nada foi enviado.",
                JSONObject().put("verificado", true)
            )
        }
    }

    private fun parseEdits(args: JSONObject): List<JSONObject>? {
        val array = args.optJSONArray("alteracoes")
            ?: try {
                val raw = args.optString("alteracoes").trim()
                if (raw.isBlank()) null else JSONArray(raw)
            } catch (_: Exception) {
                null
            }
            ?: return null
        val edits = mutableListOf<JSONObject>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: return null
            edits.add(item)
        }
        return edits
    }

    private fun secretRefusal(): JSONObject = result(
        false,
        "Não montei a proposta: o texto parece conter " +
            "senha, código, PIN ou chave. Nunca coloque " +
            "segredo no código nem na conversa. " +
            "Nada foi enviado.",
        JSONObject().put("verificado", true)
    )

    private fun sha256(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") {
            "%02x".format(it.toInt() and 0xff)
        }
    }

    /**
     * Envia exatamente a proposta guardada, em 1 commit.
     * Quem chama já conferiu o Sim dele observado pelo app.
     */
    fun sendPending(context: Context): JSONObject {
        val token = token(context) ?: return noToken()
        val proposal = pendingProposal ?: return result(
            false,
            "Não há proposta de correção guardada. " +
                "Primeiro leia o código, monte a " +
                "proposta com github_propor_correcao, " +
                "mostre para ele e só envie depois " +
                "do sim dele.",
            JSONObject().put("verificado", true)
        )
        // Limpa antes da rede: a mesma proposta nunca sai 2 vezes.
        pendingProposal = null
        pendingKey = null
        val summary = proposal.optString("resumo")
        val message = proposal.optString("mensagem_commit")
        val files = proposal.optJSONArray("arquivos")
            ?: JSONArray()
        return try {
            // Confere se a branch não mudou nos arquivos da
            // proposta desde que ela foi mostrada.
            for (i in 0 until files.length()) {
                val file = files.optJSONObject(i) ?: continue
                val path = file.optString("caminho")
                pathProblem(path)?.let {
                    return result(
                        false, it + " Nada foi enviado.",
                        JSONObject().put("verificado", true)
                    )
                }
                if (file.optBoolean("novo")) {
                    val (exists, existsError) =
                        pathExists(token, path)
                    if (existsError != null) {
                        return existsError
                    }
                    if (exists == true) {
                        return result(
                            false,
                            "O arquivo $path apareceu " +
                                "no GitHub depois da " +
                                "proposta. Não enviei e " +
                                "não sobrescrevo: leia o " +
                                "arquivo e monte outra " +
                                "proposta para ele " +
                                "conferir.",
                            JSONObject()
                                .put("verificado", true)
                        )
                    }
                    continue
                }
                val (current, error) = fetchFile(token, path)
                if (error != null) return error
                if (current == null ||
                    current.sha != file.optString("sha")
                ) {
                    return result(
                        false,
                        "O arquivo $path mudou no " +
                            "GitHub depois da proposta. " +
                            "Não enviei: leia de novo e " +
                            "monte outra proposta para " +
                            "ele conferir.",
                        JSONObject().put("verificado", true)
                    )
                }
            }
            val refHttp = request(
                token, "GET",
                "/repos/$OWNER/$REPO/git/ref/heads/$BRANCH"
            )
            if (refHttp.code !in 200..299) {
                return httpError("ver a branch", refHttp)
            }
            val headSha = JSONObject(refHttp.body)
                .optJSONObject("object")
                ?.optString("sha").orEmpty()
            val commitHttp = request(
                token, "GET",
                "/repos/$OWNER/$REPO/git/commits/$headSha"
            )
            if (commitHttp.code !in 200..299) {
                return httpError("ver o commit atual", commitHttp)
            }
            val baseTree = JSONObject(commitHttp.body)
                .optJSONObject("tree")
                ?.optString("sha").orEmpty()
            val treeItems = JSONArray()
            for (i in 0 until files.length()) {
                val file = files.optJSONObject(i) ?: continue
                val blobHttp = request(
                    token, "POST",
                    "/repos/$OWNER/$REPO/git/blobs",
                    JSONObject()
                        .put(
                            "content",
                            Base64.encodeToString(
                                file.optString("conteudo")
                                    .toByteArray(
                                        Charsets.UTF_8
                                    ),
                                Base64.NO_WRAP
                            )
                        )
                        .put("encoding", "base64")
                )
                if (blobHttp.code !in 200..299) {
                    return httpError(
                        "preparar arquivo da correção",
                        blobHttp
                    )
                }
                treeItems.put(
                    JSONObject()
                        .put("path", file.optString("caminho"))
                        .put("mode", "100644")
                        .put("type", "blob")
                        .put(
                            "sha",
                            JSONObject(blobHttp.body)
                                .optString("sha")
                        )
                )
            }
            val treeHttp = request(
                token, "POST",
                "/repos/$OWNER/$REPO/git/trees",
                JSONObject()
                    .put("base_tree", baseTree)
                    .put("tree", treeItems)
            )
            if (treeHttp.code !in 200..299) {
                return httpError("montar a correção", treeHttp)
            }
            val newCommitHttp = request(
                token, "POST",
                "/repos/$OWNER/$REPO/git/commits",
                JSONObject()
                    .put("message", message)
                    .put(
                        "tree",
                        JSONObject(treeHttp.body)
                            .optString("sha")
                    )
                    .put("parents", JSONArray().put(headSha))
            )
            if (newCommitHttp.code !in 200..299) {
                return httpError("criar o commit", newCommitHttp)
            }
            val newSha = JSONObject(newCommitHttp.body)
                .optString("sha")
            val updateHttp = request(
                token, "PATCH",
                "/repos/$OWNER/$REPO/git/refs/heads/$BRANCH",
                JSONObject()
                    .put("sha", newSha)
                    .put("force", false)
            )
            if (updateHttp.code !in 200..299) {
                return httpError(
                    "enviar a correção", updateHttp
                )
            }
            result(
                true,
                "Correção enviada para o GitHub: " +
                    "$summary. Commit " +
                    newSha.take(12) +
                    ". A Actions vai compilar e " +
                    "publicar a versão assinada. " +
                    "Acompanhe com github_ler " +
                    "acao=status e conte o resultado: " +
                    "sucesso com a versão, ou a falha " +
                    "com o erro resumido. Não afirme " +
                    "que publicou antes do status.",
                JSONObject()
                    .put("commit", newSha)
                    .put(
                        "detalhe",
                        proposal.optString("proposta")
                            .take(6000) +
                            "\nCommit: $newSha"
                    )
                    .put(
                        "falar",
                        "Enviei a correção. Agora a " +
                            "Actions compila e publica; " +
                            "eu confiro o resultado."
                    )
            )
        } catch (e: Exception) {
            result(
                false,
                "Não consegui enviar a correção: " +
                    (e.message ?: "erro de rede") +
                    ". Não afirme que enviou; confira " +
                    "com github_ler acao=status antes " +
                    "de propor de novo.",
                JSONObject().put("verificado", true)
            )
        }
    }
}
