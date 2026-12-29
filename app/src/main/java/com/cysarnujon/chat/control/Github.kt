package com.cysarnujon.chat.control

import android.content.Context
import android.util.Base64
import com.cysarnujon.chat.LearningDiary
import com.cysarnujon.chat.notifyCallEvent
import com.cysarnujon.chat.data.Store
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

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
 *   sem teto de alterações/arquivos novos, até 200.000
 *   caracteres por arquivo novo de texto, nunca sobrescreve
 *   arquivo que já existe como novo; binário só de anexo dele;
 *   substituir inteiro e renomear/mover entram na proposta;
 *   propostas ficam salvas no aparelho, em fila, sem o Sim
 *   expirar; repositório escolhível em Configurações.
 * - texto com cara de segredo é recusado;
 * - envio é 1 commit só (blobs + árvore + commit + ref), para
 *   a Actions compilar a correção inteira de uma vez.
 */
object GithubTools {

    const val OWNER = "Cysarnujon"
    const val REPO = "Chat"
    const val BRANCH = "main"
    private const val API = "https://api.github.com"

    val toolNames = setOf(
        "github_ler",
        "github_propor_correcao",
        "github_enviar_correcao",
        "github_criar_branch",
        "github_escrever_arquivo",
        "github_editar_arquivo",
        "github_abrir_pr",
        "github_status_pr",
        "github_aguardar_actions",
        "github_mesclar_pr"
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()

    // Repositório escolhível (v3.23.29): padrão
    // Cysarnujon/Chat, campo em Configurações, GitHub.
    @Volatile private var currentOwner: String = OWNER
    @Volatile private var currentRepo: String = REPO
    fun repoSlug(): String = "$currentOwner/$currentRepo"

    /**
     * Repositório pedido na conversa (v3.23.46): o modelo passa
     * repositorio="dono/nome" em qualquer ferramenta github_*
     * e ele vale para as próximas chamadas da mesma tarefa.
     * Sem ele, vale o escolhido em Configurações, GitHub.
     */
    @Volatile private var repoOverride: String? = null

    private val REPO_ARG = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")

    /** Lê repositorio/repo dos argumentos; devolve erro em texto se for inválido. */
    fun applyRepoArg(args: org.json.JSONObject): String? {
        val raw = listOf("repositorio", "repo", "repository")
            .firstNotNullOfOrNull { key ->
                args.optString(key).trim().takeIf { it.isNotBlank() }
            } ?: return null
        val cleaned = raw
            .removePrefix("https://").removePrefix("http://")
            .removePrefix("github.com/").removePrefix("www.github.com/")
            .trim('/').removeSuffix(".git")
        if (!REPO_ARG.matches(cleaned)) {
            return "O repositório \"$raw\" não está no formato " +
                "dono/nome (ex.: Cysarnujon/Chat). Nada foi feito."
        }
        repoOverride = cleaned
        return null
    }

    fun clearRepoOverride() {
        repoOverride = null
    }

    fun currentRepoOverride(): String? = repoOverride

    private fun resolveRepo(context: Context) {
        val raw = repoOverride ?: try {
            Store(context).getExtra("github_repo")
                ?.trim().orEmpty()
        } catch (_: Exception) { "" }
        val parts = raw.trim('/').split("/")
            .filter { it.isNotBlank() }
        when {
            parts.size >= 2 -> {
                currentOwner = parts[parts.size - 2]
                currentRepo = parts.last()
                    .removeSuffix(".git")
            }
            parts.size == 1 -> {
                currentOwner = OWNER
                currentRepo = parts[0].removeSuffix(".git")
            }
            else -> { currentOwner = OWNER; currentRepo = REPO }
        }
    }

    /**
     * Fila de propostas (v3.23.29): salva no aparelho,
     * sobrevive a fechar e abrir. A primeira da fila é a
     * que aguarda o Sim dele; as outras esperam a vez.
     * Sem token nem segredo no arquivo.
     */
    @Volatile
    private var proposalQueue: MutableList<JSONObject> =
        mutableListOf()
    @Volatile private var queueLoaded = false
    @Volatile private var appContext: Context? = null

    @Synchronized
    fun touch(context: Context) {
        appContext = context.applicationContext
        resolveRepo(context)
        if (queueLoaded) return
        queueLoaded = true
        try {
            val file = File(
                context.filesDir, "github_propostas.json"
            )
            if (file.exists()) {
                val array = JSONArray(file.readText())
                for (i in 0 until array.length()) {
                    array.optJSONObject(i)?.let {
                        proposalQueue.add(it)
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    @Synchronized
    private fun persistQueue() {
        val ctx = appContext ?: return
        try {
            val array = JSONArray()
            proposalQueue.forEach { array.put(it) }
            File(ctx.filesDir, "github_propostas.json")
                .writeText(array.toString())
        } catch (_: Exception) {
        }
    }

    private fun pendingProposal(): JSONObject? =
        proposalQueue.firstOrNull()

    fun pendingProposalKey(): String? =
        pendingProposal()?.optString("chave")
            ?.takeIf { it.isNotBlank() }

    fun hasPendingProposal(): Boolean =
        proposalQueue.isNotEmpty()

    fun proposalQueueSize(): Int = proposalQueue.size

    /** Texto da próxima proposta da fila, para mostrar. */
    fun nextProposalText(): String? =
        pendingProposal()?.optString("proposta")
            ?.takeIf { it.isNotBlank() }

    /** Não dele: descarta só a primeira da fila. */
    @Synchronized
    fun cancelPendingProposal() {
        if (proposalQueue.isNotEmpty()) {
            proposalQueue.removeAt(0)
            persistQueue()
        }
    }

    /**
     * Anexos dele registrados pela tela (v3.23.29):
     * binário novo no GitHub só sai daqui, do que ele
     * anexou de verdade. Ela não inventa binário.
     */
    class RegisteredAttachment(
        val name: String,
        val mimeType: String,
        val base64: String,
        val sizeBytes: Long
    )

    @Volatile
    private var registeredAttachments:
        List<RegisteredAttachment> = emptyList()

    fun registerAttachments(
        items: List<RegisteredAttachment>
    ) {
        if (items.isNotEmpty()) {
            registeredAttachments =
                (items + registeredAttachments)
                    .distinctBy { it.name + it.sizeBytes }
                    .take(20)
        }
    }

    fun attachmentNames(): List<String> =
        registeredAttachments.map { it.name }

    fun result(
        ok: Boolean,
        message: String,
        extra: JSONObject = JSONObject()
    ): JSONObject = extra
        .put("ok", ok)
        .put("mensagem", message)
        .put("verificado", ok)
        .put(
            "origem",
            "Veio do GitHub, repositório ${repoSlug()}."
        )

    fun noToken(): JSONObject = result(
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

    fun token(context: Context): String? =
        try {
            Store(context).getKey("github")
                ?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }

    class HttpResult(
        val code: Int,
        val body: String
    )

    fun request(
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
        val built = builder.build()
        var lastError: IOException? = null
        // 1 nova tentativa automática em falha de rede.
        repeat(2) {
            try {
                client.newCall(built).execute().use { response ->
                    return HttpResult(
                        response.code,
                        response.body?.string().orEmpty()
                    )
                }
            } catch (e: IOException) {
                lastError = e
            }
        }
        throw lastError ?: IOException("erro de rede")
    }

    fun httpError(action: String, http: HttpResult): JSONObject {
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

    /** Nome de branch codificado para a query (?ref=...). */
    fun branchQuery(branch: String): String =
        encodePath(branch.trim().ifBlank { BRANCH })

    fun encodePath(path: String): String =
        path.trim().trim('/').split("/")
            .joinToString("/") {
                URLEncoder.encode(it, "UTF-8")
                    .replace("+", "%20")
            }

    fun cleanPath(raw: String): String =
        raw.trim().trim('/').replace("\\", "/")

    fun pathProblem(
        path: String,
        binary: Boolean = false
    ): String? {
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
        if (binary) return null
        val base = clean.substringAfterLast("/").lowercase()
        val noExtensionOk = setOf(
            "license", "licence", "notice", "authors",
            "contributors", "makefile", "dockerfile",
            "gradlew", "readme", "changelog", "copying",
            ".gitignore", ".gitattributes", ".editorconfig",
            ".dockerignore", ".npmrc", ".env.example"
        )
        if (base in noExtensionOk || base.startsWith(".")) {
            return null
        }
        val allowed = listOf(
            ".kt", ".kts", ".md", ".markdown", ".xml",
            ".json", ".json5", ".properties", ".txt",
            ".gradle", ".yml", ".yaml", ".pro", ".java",
            ".py", ".js", ".mjs", ".cjs", ".ts", ".tsx",
            ".jsx", ".html", ".htm", ".css", ".scss",
            ".sass", ".less", ".sh", ".bash", ".zsh",
            ".svg", ".toml", ".ini", ".cfg", ".conf",
            ".csv", ".tsv", ".sql", ".c", ".h", ".cpp",
            ".hpp", ".cs", ".go", ".rs", ".rb", ".php",
            ".swift", ".dart", ".lua", ".pl", ".r",
            ".scala", ".groovy", ".vue", ".svelte",
            ".lock", ".gitignore", ".gitattributes",
            ".editorconfig", ".dockerignore", ".env.example"
        )
        if (allowed.none { base.endsWith(it) }) {
            return "Este caminho não é arquivo de " +
                "texto/código conhecido; para binário, " +
                "use anexo dele: $clean"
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
            "/repos/${repoSlug()}/contents/" +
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

    fun looksSecret(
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
        touch(context)
        val token = token(context) ?: return noToken()
        val action = args.optString("acao").trim().lowercase()
            .ifBlank { "listar" }
        return try {
            when (action) {
                "listar" -> listPath(token, args)
                "ler" -> readFile(token, args)
                "buscar" -> searchCode(token, args)
                "status", "status_actions", "actions" ->
                    actionsStatus(context, token)
                "prs", "pulls", "prs_abertos" ->
                    GithubAgent.listPrs(context, args)
                "proposta", "proposta_pendente", "fila" ->
                    pendingProposalResult()
                else -> result(
                    false,
                    "Ação do GitHub desconhecida: $action. " +
                        "Use listar, ler, buscar, status ou proposta.",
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
        // Branch pedida na chamada (v3.23.40): sem ela,
        // listar a branch criada na tarefa era impossível
        // porque esta leitura ficava presa na principal.
        val ref = listOf("branch", "ref", "ramo")
            .firstNotNullOfOrNull { key ->
                args.optString(key).trim().takeIf { it.isNotBlank() }
            } ?: BRANCH
        val http = request(
            token, "GET",
            "/repos/${repoSlug()}/contents$suffix?ref=" +
                branchQuery(ref)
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
        val start = (args.optInt("inicio", 1) - 1)
            .coerceIn(0, lines.size)
        val count = args.optInt("quantidade", 120)
            .takeIf { it > 0 } ?: 120
        val shown = lines.drop(start).take(count)
        val nextStart = start + shown.size
        val continuation = if (nextStart < lines.size) {
            "\n[continua: peça acao=listar " +
                "caminho=$path inicio=${nextStart + 1} " +
                "quantidade=$count; faltam " +
                "${lines.size - nextStart} itens]"
        } else {
            ""
        }
        return result(
            true,
            "Arquivos em $where (${lines.size} no " +
                "total, mostrando ${start + 1} a " +
                "$nextStart):\n" +
                shown.joinToString("\n") + continuation,
            JSONObject().put(
                "detalhe",
                shown.joinToString("\n") + continuation
            )
        )
    }

    class FileContent(
        val path: String,
        val sha: String,
        val text: String
    )


    private class FileMeta(
        val sha: String,
        val size: Long,
        val type: String
    )

    private fun fetchMeta(
        token: String,
        path: String
    ): Pair<FileMeta?, JSONObject?> {
        val http = request(
            token, "GET",
            "/repos/${repoSlug()}/contents/" +
                encodePath(path) + "?ref=$BRANCH"
        )
        if (http.code == 404) return null to null
        if (http.code !in 200..299) {
            return null to httpError("conferir $path", http)
        }
        val obj = try {
            JSONObject(http.body)
        } catch (_: Exception) {
            return null to result(
                false, "$path não é 1 arquivo só.",
                JSONObject().put("verificado", true)
            )
        }
        return FileMeta(
            obj.optString("sha"),
            obj.optLong("size"),
            obj.optString("type")
        ) to null
    }

    /** Arquivo grande: conteúdo pelo blob (v3.23.29). */
    private fun fetchBlobBytes(
        token: String,
        sha: String
    ): ByteArray? {
        if (sha.isBlank()) return null
        val http = request(
            token, "GET",
            "/repos/${repoSlug()}/git/blobs/$sha"
        )
        if (http.code !in 200..299) return null
        val obj = JSONObject(http.body)
        val encoded = obj.optString("content")
            .replace("\n", "")
        if (encoded.isBlank()) return null
        return try {
            Base64.decode(encoded, Base64.DEFAULT)
        } catch (_: Exception) {
            null
        }
    }

    fun fetchFile(
        token: String,
        path: String,
        ref: String = BRANCH
    ): Pair<FileContent?, JSONObject?> {
        val http = request(
            token, "GET",
            "/repos/${repoSlug()}/contents/" +
                encodePath(path) + "?ref=" + branchQuery(ref)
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
        // Arquivo grande (v3.23.29): a leitura comum vem
        // sem conteúdo; busca pelo blob, caminho de
        // arquivos grandes do GitHub.
        val bytes = if (encoded.isBlank()) {
            fetchBlobBytes(token, obj.optString("sha"))
                ?: return null to result(
                    false,
                    "O GitHub não devolveu o conteúdo " +
                        "de $path nem pelo caminho de " +
                        "arquivo grande. Não invente " +
                        "o conteúdo.",
                    JSONObject().put("verificado", true)
                )
        } else {
            Base64.decode(encoded, Base64.DEFAULT)
        }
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
        val ref = listOf("branch", "ref", "ramo")
            .firstNotNullOfOrNull { key ->
                args.optString(key).trim().takeIf { it.isNotBlank() }
            } ?: BRANCH
        val (file, error) = fetchFile(token, path, ref)
        if (error != null) return error
        file ?: return result(
            false, "Não consegui ler $path.",
            JSONObject().put("verificado", true)
        )
        // Leitura sem corte escondido (v3.23.34): arquivo que
        // cabe volta inteiro; arquivo grande volta em páginas,
        // com a linha exata para continuar de onde parou.
        // v3.23.46: página padrão de 20.000 caracteres (até
        // 60.000). Páginas de 120.000 estouravam o limite dos
        // modelos gratuitos logo na primeira leitura.
        val allLines = file.text.split("\n")
        val totalLines = allLines.size
        val startLine = listOf(
            "linha_inicio", "inicio_linha", "linha",
            "comecar_na_linha"
        ).firstNotNullOfOrNull { key ->
            args.optInt(key, 0).takeIf { it > 0 }
        }
        val maxChars = listOf(
            "max_chars", "limite_caracteres", "caracteres"
        ).firstNotNullOfOrNull { key ->
            args.optInt(key, 0).takeIf { it > 0 }
        }?.coerceIn(2_000, 60_000) ?: 20_000
        val wantedLines = listOf(
            "quantidade_linhas", "linhas", "quantidade"
        ).firstNotNullOfOrNull { key ->
            args.optInt(key, 0).takeIf { it > 0 }
        } ?: Int.MAX_VALUE
        val from = ((startLine ?: 1) - 1)
            .coerceIn(0, maxOf(0, totalLines - 1))
        val numbered = startLine != null
        val sb = StringBuilder()
        var i = from
        var shownTo = from
        while (i < totalLines && (i - from) < wantedLines) {
            val line = if (numbered) {
                "${i + 1}: ${allLines[i]}"
            } else {
                allLines[i]
            }
            val extra = if (sb.isEmpty()) line.length
            else line.length + 1
            if (sb.isNotEmpty() && sb.length + extra > maxChars) break
            if (sb.isNotEmpty()) sb.append('\n')
            sb.append(line)
            i++
            shownTo = i
        }
        if (shownTo <= from && totalLines > 0) {
            // Uma linha só maior que a página: mostra o pedaço que cabe.
            val line = if (numbered) {
                "${from + 1}: ${allLines[from]}"
            } else {
                allLines[from]
            }
            sb.append(line.take(maxChars))
            shownTo = from + 1
        }
        val truncated = shownTo < totalLines
        val rest = if (truncated) {
            "\n[continua: peça acao=ler caminho=$path" +
                (if (ref != BRANCH) " branch=$ref" else "") +
                " linha_inicio=${shownTo + 1} " +
                "max_chars=$maxChars; " +
                "o arquivo tem $totalLines linhas]"
        } else {
            ""
        }
        val header = "Arquivo ${file.path}" +
            (if (ref != BRANCH) " (branch $ref)" else "") +
            " (${file.text.length} caracteres, " +
            "$totalLines linhas, mostrando " +
            "${from + 1} a $shownTo):\n"
        val body = sb.toString()
        return result(
            true,
            header + body + rest,
            JSONObject()
                .put("detalhe", body)
                .put("caminho", file.path)
                .put("sha", file.sha)
                .put("total_linhas", totalLines)
                .put("mostrando_de", from + 1)
                .put("mostrando_ate", shownTo)
                .put("cortado", truncated)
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
            "$query repo:${repoSlug()}", "UTF-8"
        )
        val page = args.optInt("pagina", 1)
            .takeIf { it > 0 } ?: 1
        val http = request(
            token, "GET",
            "/search/code?q=$q&per_page=100&page=$page"
        )
        if (http.code !in 200..299) {
            return httpError("buscar no código", http)
        }
        val searchObj = JSONObject(http.body)
        val totalFound = searchObj.optInt("total_count", 0)
        val items = searchObj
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
        var budget = 60_000
        val startFile = (args.optInt("inicio_arquivo", 1) - 1)
            .coerceIn(0, paths.size)
        val fileCount = args.optInt(
            "quantidade_arquivos", 5
        ).takeIf { it > 0 } ?: 5
        val shownPaths = paths.drop(startFile)
            .take(fileCount)
        val searchRef = listOf("branch", "ref", "ramo")
            .firstNotNullOfOrNull { key ->
                args.optString(key).trim().takeIf { it.isNotBlank() }
            } ?: BRANCH
        for (path in shownPaths) {
            if (budget <= 0) break
            val (file, _) = fetchFile(token, path, searchRef)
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
        val nextFile = startFile + shownPaths.size
        val extra = buildString {
            if (nextFile < paths.size) {
                append(
                    "\n[continua nos arquivos: peça " +
                        "acao=buscar consulta=$query " +
                        "pagina=$page " +
                        "inicio_arquivo=${nextFile + 1} " +
                        "quantidade_arquivos=$fileCount; " +
                        "faltam ${paths.size - nextFile} " +
                        "arquivos nesta página: " +
                        paths.drop(nextFile)
                            .joinToString(", ") + "]"
                )
            }
            if (totalFound > page * 100) {
                append(
                    "\n[continua na busca: " +
                        "$totalFound resultados no " +
                        "total; peça acao=buscar " +
                        "consulta=$query " +
                        "pagina=${page + 1}]"
                )
            }
        }
        val body = "Achei \"$query\" com trecho " +
            "($totalFound resultados, página $page):\n" +
            blocks.joinToString("\n\n") + extra +
            "\nCopie o trecho exato daqui ou leia o " +
            "arquivo por partes (acao=ler com " +
            "linha_inicio perto da linha achada) " +
            "antes de propor. Não invente trecho."
        return result(
            true, body,
            JSONObject().put("detalhe", body)
        )
    }


    /** Primeira proposta da fila, para mostrar e pedir o Sim. */
    private fun pendingProposalResult(): JSONObject {
        val proposal = pendingProposal()
            ?: return result(
                true,
                "Não há proposta de correção na fila " +
                    "aguardando o sim dele.",
                JSONObject().put("detalhe", "Fila vazia.")
            )
        val text = proposal.optString("proposta")
        return result(
            false,
            "PROPOSTA NA FILA (posição 1 de " +
                "${proposalQueue.size}, ainda não " +
                "enviada):\n" + text +
                "\nMostre para ele conferir e " +
                "pergunte se pode enviar. Só depois " +
                "do sim dele, github_enviar_correcao " +
                "com confirmado=true.",
            JSONObject()
                .put("precisa_confirmacao", true)
                .put("proposta", text)
                .put("verificado", true)
                .put(
                    "falar",
                    "Tem proposta guardada: " +
                        proposal.optString("resumo") +
                        ". Posso enviar para o GitHub?"
                )
                .put("detalhe", text)
        )
    }

    /** Trecho do registro onde a compilação falhou. */
    fun failureLogExcerpt(
        token: String,
        runId: Long
    ): String {
        if (runId <= 0) return ""
        return try {
            val builder = Request.Builder()
                .url(
                    API + "/repos/${repoSlug()}" +
                        "/actions/runs/$runId/logs"
                )
                .header(
                    "Accept",
                    "application/vnd.github+json"
                )
                .header("Authorization", "Bearer $token")
                .header(
                    "X-GitHub-Api-Version", "2022-11-28"
                )
                .header("User-Agent", "Chat-Android")
            client.newCall(builder.build()).execute()
                .use { response ->
                    if (!response.isSuccessful) {
                        return ""
                    }
                    val bytes = response.body?.bytes()
                        ?: return ""
                    val lines = mutableListOf<String>()
                    ZipInputStream(
                        bytes.inputStream()
                    ).use { zip ->
                        var entry = zip.nextEntry
                        while (entry != null &&
                            lines.size < 40
                        ) {
                            if (!entry.isDirectory) {
                                val text = zip.readBytes()
                                    .toString(Charsets.UTF_8)
                                text.lines().forEach { line ->
                                    val low = line.lowercase()
                                    if (("error" in low ||
                                            "failed" in low ||
                                            "exception" in low) &&
                                        lines.size < 40
                                    ) {
                                        lines.add(
                                            line.trim()
                                                .take(300)
                                        )
                                    }
                                }
                            }
                            entry = zip.nextEntry
                        }
                    }
                    lines.distinct().takeLast(20)
                        .joinToString("\n")
                }
        } catch (_: Exception) {
            ""
        }
    }

    // ---- Correção automática pelo registro da compilação (v3.23.38) ----
    // Lê o registro do trabalho que falhou, tira o erro de
    // compilação com arquivo e linha e guarda quantas tentativas
    // já foram feitas na branch, com limite de 5.

    const val BUILD_FIX_LIMIT = 5

    /** Registro completo (texto puro) de um trabalho da Actions. */
    fun jobLog(token: String, jobId: Long): String {
        if (jobId <= 0) return ""
        return try {
            val http = request(
                token, "GET",
                "/repos/${repoSlug()}/actions/jobs/$jobId/logs"
            )
            if (http.code !in 200..299) "" else http.body
        } catch (_: Exception) {
            ""
        }
    }

    /** Trabalhos que falharam numa execução (id + nome). */
    fun failedJobs(
        token: String,
        runId: Long
    ): List<Pair<Long, String>> {
        if (runId <= 0) return emptyList()
        return try {
            val http = request(
                token, "GET",
                "/repos/${repoSlug()}/actions/runs/" +
                    "$runId/jobs?per_page=20"
            )
            if (http.code !in 200..299) return emptyList()
            val jobs = JSONObject(http.body)
                .optJSONArray("jobs") ?: JSONArray()
            val out = mutableListOf<Pair<Long, String>>()
            for (i in 0 until jobs.length()) {
                val job = jobs.optJSONObject(i) ?: continue
                if (job.optString("conclusion") ==
                    "failure"
                ) {
                    out.add(
                        job.optLong("id") to
                            job.optString("name")
                    )
                }
            }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** Tira data/hora e códigos de cor do começo da linha. */
    private fun cleanLogLine(line: String): String {
        var s = line.replace(
            Regex("\u001B\\[[0-9;]*[A-Za-z]"), ""
        )
        s = s.replace(
            Regex(
                "^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:" +
                    "\\d{2}(\\.\\d+)?Z\\s?"
            ),
            ""
        )
        return s.trim()
    }

    /** Erros do compilador com arquivo e linha, sem repetição. */
    fun compileErrors(log: String): List<String> {
        val pattern = Regex(
            "e: (file://)?(\\S+?\\.(?:kt|java)):(\\d+):" +
                "(\\d+)\\s+(.+)"
        )
        val out = LinkedHashSet<String>()
        for (raw in log.lineSequence()) {
            val line = cleanLogLine(raw)
            val m = pattern.find(line) ?: continue
            val full = m.groupValues[2]
            val path = if ("/app/" in full) {
                "app/" + full.substringAfter("/app/")
            } else {
                full
            }
            val msg = m.groupValues[5].trim().take(220)
            out.add(
                "$path:${m.groupValues[3]}:" +
                    "${m.groupValues[4]}: $msg"
            )
            if (out.size >= 15) break
        }
        return out.toList()
    }

    /** Linhas em volta do primeiro erro de compilação. */
    private fun errorContext(log: String): String {
        val lines = log.lineSequence()
            .map { cleanLogLine(it) }
            .filter { it.isNotEmpty() }
            .toList()
        val idx = lines.indexOfFirst {
            it.startsWith("e: ") &&
                Regex("\\S+\\.(?:kt|java):\\d+:").containsMatchIn(it)
        }
        if (idx < 0) return ""
        val from = (idx - 3).coerceAtLeast(0)
        val to = (idx + 6).coerceAtMost(lines.size - 1)
        return lines.subList(from, to + 1)
            .joinToString("\n") { it.take(260) }
            .take(1600)
    }

    data class BuildReport(
        val failedSteps: String,
        val errors: List<String>,
        val excerpt: String
    )

    /** Junta trabalho que falhou, erros com arquivo:linha e trecho. */
    fun buildFailureReport(
        token: String,
        runId: Long
    ): BuildReport {
        if (runId <= 0) {
            return BuildReport("", emptyList(), "")
        }
        val failed = failedSteps(token, runId)
        val logs = failedJobs(token, runId)
            .map { jobLog(token, it.first) }
            .filter { it.isNotBlank() }
        val errors = logs.flatMap { compileErrors(it) }
            .distinct().take(15)
        var excerpt = logs.asSequence()
            .map { errorContext(it) }
            .firstOrNull { it.isNotBlank() } ?: ""
        if (excerpt.isBlank()) {
            excerpt = failureLogExcerpt(token, runId)
        }
        return BuildReport(failed, errors, excerpt)
    }

    private fun buildPrefs(context: Context) =
        context.applicationContext
            .getSharedPreferences(
                "github_compilacao", Context.MODE_PRIVATE
            )

    /**
     * Conta uma tentativa de correção para este commit.
     * O mesmo commit visto de novo não conta outra vez;
     * cada commit novo que falha soma uma.
     */
    fun registerBuildFailure(
        context: Context,
        branch: String,
        sha: String
    ): Int {
        val b = branch.ifBlank { BRANCH }
        val prefs = buildPrefs(context)
        val old = try {
            JSONObject(
                prefs.getString("b_$b", "{}") ?: "{}"
            )
        } catch (_: Exception) {
            JSONObject()
        }
        val lastSha = old.optString("sha")
        val oldCount = old.optInt("count", 0)
        val count = when {
            sha.isBlank() -> oldCount.coerceAtLeast(1)
            lastSha == sha -> oldCount.coerceAtLeast(1)
            else -> oldCount + 1
        }
        prefs.edit().putString(
            "b_$b",
            JSONObject()
                .put("sha", sha)
                .put("count", count)
                .toString()
        ).apply()
        return count
    }

    /** Tentativas já feitas e último commit que falhou. */
    fun buildFailures(
        context: Context,
        branch: String
    ): Pair<Int, String> {
        val b = branch.ifBlank { BRANCH }
        val raw = buildPrefs(context)
            .getString("b_$b", "{}") ?: "{}"
        return try {
            val o = JSONObject(raw)
            o.optInt("count", 0) to o.optString("sha")
        } catch (_: Exception) {
            0 to ""
        }
    }

    fun clearBuildFailures(
        context: Context,
        branch: String
    ) {
        val b = branch.ifBlank { BRANCH }
        buildPrefs(context).edit()
            .remove("b_$b").apply()
    }

    /**
     * Acompanha a compilação sozinha (v3.23.29): depois
     * do envio, consulta até terminar e avisa por
     * notificação, com a versão ou o trecho do erro.
     */
    private fun watchBuild(
        context: Context,
        token: String,
        commitSha: String,
        summary: String
    ) {
        val ctx = context.applicationContext
        Thread {
            try {
                var runId = 0L
                var conclusion = ""
                var title = summary
                val deadline =
                    System.currentTimeMillis() +
                        30 * 60_000L
                while (System.currentTimeMillis() <
                    deadline
                ) {
                    Thread.sleep(15_000L)
                    val http = request(
                        token, "GET",
                        "/repos/${repoSlug()}" +
                            "/actions/runs?branch=" +
                            "$BRANCH&per_page=5"
                    )
                    if (http.code !in 200..299) continue
                    val runs = JSONObject(http.body)
                        .optJSONArray("workflow_runs")
                        ?: continue
                    for (i in 0 until runs.length()) {
                        val run = runs.optJSONObject(i)
                            ?: continue
                        if (run.optString("head_sha") ==
                            commitSha
                        ) {
                            runId = run.optLong("id")
                            title = run.optString(
                                "display_title", summary
                            )
                            if (run.optString("status") ==
                                "completed"
                            ) {
                                conclusion = run.optString(
                                    "conclusion"
                                )
                            }
                            break
                        }
                    }
                    if (conclusion.isNotBlank()) break
                }
                when {
                    conclusion == "success" -> {
                        val release = latestRelease(token)
                        notifyCallEvent(
                            ctx,
                            "Compilação deu certo",
                            title + if (release
                                    .isNotBlank()
                            ) {
                                ". Versão publicada: " +
                                    "$release. Pode " +
                                    "atualizar e testar."
                            } else {
                                ". Pode atualizar " +
                                    "e testar."
                            }
                        )
                    }
                    conclusion.isNotBlank() -> {
                        val failed = failedSteps(
                            token, runId
                        )
                        val excerpt = failureLogExcerpt(
                            token, runId
                        )
                        notifyCallEvent(
                            ctx,
                            "Compilação falhou",
                            title +
                                if (failed.isNotBlank()) {
                                    ". Onde falhou: " +
                                        failed + "."
                                } else {
                                    "."
                                } +
                                if (excerpt.isNotBlank()) {
                                    "\n" + excerpt
                                        .take(800)
                                } else {
                                    ""
                                }
                        )
                    }
                    else -> notifyCallEvent(
                        ctx,
                        "Compilação demorando",
                        "Ainda não terminou: $title. " +
                            "Confira com github_ler " +
                            "acao=status."
                    )
                }
            } catch (_: Exception) {
            }
        }.apply { isDaemon = true }.start()
    }

    private fun actionsStatus(
        context: Context,
        token: String
    ): JSONObject {
        val http = request(
            token, "GET",
            "/repos/${repoSlug()}/actions/runs" +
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
        val sha = run.optString("head_sha")
        val detail = StringBuilder()
            .append("Compilação: ").append(title)
            .append("\nEstado: ").append(status)
            .append("\nResultado: ")
            .append(conclusion.ifBlank { "ainda rodando" })
            .append("\n").append(url)
        val extra = JSONObject()
            .put("detalhe", "")
            .put("branch", BRANCH)
            .put("sha", sha)
            .put("aguardando", status != "completed")
        val message = when {
            status != "completed" ->
                "A compilação ainda está rodando " +
                    "($status): $title. Diga que está " +
                    "compilando; o aplicativo acompanha " +
                    "sozinho e avisa o resultado. " +
                    "Não afirme que publicou ainda. " +
                    "O campo aguardando é true: espere " +
                    "com github_aguardar_actions em vez " +
                    "de repetir a consulta."
            conclusion == "success" -> {
                clearBuildFailures(context, BRANCH)
                extra.put("compilacao_ok", true)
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
                val report = buildFailureReport(
                    token, runId
                )
                val failed = report.failedSteps
                if (failed.isNotBlank()) {
                    detail.append("\nOnde falhou: ")
                        .append(failed)
                }
                if (report.errors.isNotEmpty()) {
                    detail.append(
                        "\nErros de compilação:\n"
                    ).append(
                        report.errors.joinToString("\n")
                    )
                }
                val excerpt = report.excerpt
                if (excerpt.isNotBlank()) {
                    detail.append(
                        "\nTrecho do registro:\n"
                    ).append(excerpt)
                }
                val attempt = registerBuildFailure(
                    context, BRANCH, sha
                )
                val remaining =
                    (BUILD_FIX_LIMIT - attempt).coerceAtLeast(0)
                val limitHit = attempt >= BUILD_FIX_LIMIT
                extra.put("compilacao_falhou", true)
                    .put("pode_corrigir", !limitHit)
                    .put("limite_atingido", limitHit)
                    .put("tentativa", attempt)
                    .put("tentativas_restantes", remaining)
                    .put(
                        "erros_compilacao",
                        JSONArray(report.errors)
                    )
                val errorsText = if (report.errors
                        .isNotEmpty()
                ) {
                    "\nErros com arquivo e linha:\n" +
                        report.errors.joinToString("\n")
                } else {
                    ""
                }
                "A compilação falhou ($conclusion): " +
                    "$title." +
                    if (failed.isNotBlank()) {
                        " Onde falhou: $failed."
                    } else {
                        ""
                    } + errorsText +
                    if (excerpt.isNotBlank()) {
                        "\nTrecho do registro " +
                            "onde falhou:\n" + excerpt
                    } else {
                        ""
                    } +
                    if (limitHit) {
                        " AVISO: já foram $attempt " +
                            "tentativas automáticas de " +
                            "correção nesta branch e o " +
                            "limite é $BUILD_FIX_LIMIT. Pare " +
                            "de corrigir sozinho e avise " +
                            "claramente o usuário do erro."
                    } else {
                        " Tentativa $attempt de " +
                            "$BUILD_FIX_LIMIT. Corrija " +
                            "agora o erro mostrado acima: " +
                            "leia o arquivo na linha " +
                            "indicada, corrija e envie na " +
                            "mesma branch; depois chame " +
                            "github_aguardar_actions."
                    }
            }
        }
        extra.put("detalhe", detail.toString())
        return result(
            true, message,
            extra.put("falar", message.take(500))
        )
    }

    fun latestRelease(token: String): String {
        return try {
            val http = request(
                token, "GET",
                "/repos/${repoSlug()}/releases/latest"
            )
            if (http.code !in 200..299) ""
            else JSONObject(http.body).optString("tag_name")
        } catch (_: Exception) {
            ""
        }
    }

    fun failedSteps(token: String, runId: Long): String {
        if (runId <= 0) return ""
        return try {
            val http = request(
                token, "GET",
                "/repos/${repoSlug()}/actions/runs/" +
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

    // ---- Conferência de aba/tela/botão (v3.23.37) ----
    // Pedido em linguagem natural não pode virar só uma linha
    // de título ("id" -> "Nome"): isso não cria botão nem
    // tela. A conferência olha o código novo e o resultado
    // final da proposta, sem depender de o pedido ter vindo
    // com detalhe técnico.
    private fun tabTitleIds(code: String): List<String> =
        Regex("\"([A-Za-z0-9_]+)\"\\s*->\\s*\"[^\"]+\"")
            .findAll(code).map { it.groupValues[1] }
            .distinct().toList()

    private fun tabOpenerIds(code: String): List<String> =
        Regex("[A-Za-z]*TabChange\\(\\s*\"([A-Za-z0-9_]+)\"")
            .findAll(code).map { it.groupValues[1] }
            .distinct().toList()

    private fun hasTabTitle(code: String, id: String): Boolean =
        Regex("\"" + Regex.escape(id) + "\"\\s*->\\s*\"")
            .containsMatchIn(code)

    private fun hasTabOpener(code: String, id: String): Boolean =
        Regex("[A-Za-z]*TabChange\\(\\s*\"" +
            Regex.escape(id) + "\"")
            .containsMatchIn(code)

    private fun hasTabBranch(code: String, id: String): Boolean =
        Regex("\"" + Regex.escape(id) + "\"\\s*->(?!\\s*\")")
            .containsMatchIn(code)

    /**
     * Devolve o motivo (com o padrão que ensina) quando a
     * mudança nova deixa uma aba incompleta: só título, botão
     * sem tela, tela sem botão ou sem título. Null quando a
     * mudança está completa ou não mexe em aba.
     */
    fun interfaceChangeProblem(
        addedCode: String,
        oldCode: String,
        finalContents: String
    ): String? {
        if (addedCode.isBlank()) return null
        // Só confere em arquivo de abas (quem tem TabChange ou
        // when (tab)); em outro tipo de tela não se aplica.
        val tabsFile = finalContents.contains("TabChange(") ||
            finalContents.contains("when (tab)") ||
            finalContents.contains("when(tab)")
        if (!tabsFile) return null
        val pattern =
            "Aba no Chat precisa dos 4 pontos juntos: 1) botão na " +
                "lista, no ramo \"conversas\" ou \"configuracoes\" " +
                "de ui/Sidebar.kt: SidebarTab(label = \"Nome\", " +
                "icon = Icons.Filled....) { onTabChange(\"id\") }; " +
                "2) título no when (tab) do cabeçalho (\"id\" -> " +
                "\"Nome\"); 3) ramo \"id\" -> { SuaSecao() } no " +
                "when (tab) do corpo, com a tela em ui/ ou a lógica " +
                "em control/ (o else do corpo é a Personalização); " +
                "4) versão e registro na mesma proposta " +
                "(versionCode/versionName, Avisos.kt, README.md, " +
                "MARCOS.md). Copie o padrão inteiro de uma aba que " +
                "já funciona (onTabChange(\"equipe\") e o ramo " +
                "\"equipe\" -> { EquipeSection(...) }) e refaça."
        for (id in tabTitleIds(addedCode)) {
            if (hasTabTitle(oldCode, id)) continue
            val opener = hasTabOpener(finalContents, id)
            val branch = hasTabBranch(finalContents, id)
            if (!opener && !branch) {
                return "A proposta só acrescenta o título da aba " +
                    "\"$id\" (uma linha \"id\" -> \"Nome\") e não " +
                    "cria o botão nem a tela: quem usa não vê a aba. " +
                    pattern
            }
            if (!opener) {
                return "A proposta tem o título e a tela da aba " +
                    "\"$id\", mas falta o botão que abre: sem " +
                    "SidebarTab(...) { onTabChange(\"$id\") } a aba " +
                    "não aparece na lista. " + pattern
            }
            if (!branch) {
                return "A proposta cria o botão e o título da aba " +
                    "\"$id\", mas não cria o ramo que abre a tela " +
                    "(\"$id\" -> { SuaSecao() } no when (tab) do " +
                    "corpo): o botão apareceria e não abriria nada. " +
                    pattern
            }
        }
        for (id in tabOpenerIds(addedCode)) {
            if (hasTabOpener(oldCode, id)) continue
            if (!hasTabBranch(finalContents, id)) {
                return "A proposta cria o botão da aba \"$id\" " +
                    "(onTabChange(\"$id\")), mas não cria o ramo que " +
                    "abre a tela (\"$id\" -> { SuaSecao() } no " +
                    "when (tab) do corpo): o botão apareceria e não " +
                    "abriria nada. " + pattern
            }
            if (!hasTabTitle(finalContents, id)) {
                return "A proposta cria o botão e a tela da aba " +
                    "\"$id\", mas falta o título no when (tab) do " +
                    "cabeçalho (\"$id\" -> \"Nome\"): dentro da aba " +
                    "o cabeçalho mostraria Configurações. " + pattern
            }
        }
        return null
    }

    /**
     * Monta e guarda a proposta. Não envia nada: devolve a
     * proposta para ela mostrar e pedir o Sim dele.
     */
    fun propose(context: Context, args: JSONObject): JSONObject {
        touch(context)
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
                "\"conteudo\":\"...\"}]; substituir " +
                "inteiro [{\"caminho\":\"...\"," +
                "\"substituir_inteiro\":true," +
                "\"conteudo\":\"...\"}]; renomear " +
                "[{\"caminho\":\"...\"," +
                "\"renomear_para\":\"...\"}]; binário " +
                "de anexo [{\"caminho\":\"...\"," +
                "\"anexo\":\"nome-do-anexo\"}]. " +
                "Nada foi enviado.",
            JSONObject().put("verificado", true)
        )
        if (edits.isEmpty()) {
            return result(
                false,
                "A correção precisa de pelo menos " +
                    "1 alteração. Sem teto de " +
                    "alterações por proposta. " +
                    "Nada foi enviado.",
                JSONObject().put("verificado", true)
            )
        }
        return try {
            val files = JSONArray()
            val shownParts = mutableListOf<String>()
            val byPath = linkedMapOf<String, String>()
            val shaByPath = linkedMapOf<String, String>()
            val newByPath = linkedMapOf<String, String>()
            val binaryByPath =
                linkedMapOf<String, RegisteredAttachment>()
            val renameByPath =
                linkedMapOf<String, String>()
            val wholePaths = mutableSetOf<String>()
            // v3.23.37: código novo e antigo dos arquivos
            // tocados, para conferir a aba inteira antes de
            // mostrar a proposta.
            val addedCode = StringBuilder()
            val oldCode = StringBuilder()
            for (edit in edits) {
                val path = cleanPath(
                    edit.optString("caminho")
                )
                val renameTarget = cleanPath(
                    edit.optString("renomear_para")
                        .ifBlank {
                            edit.optString("mover_para")
                        }
                        .ifBlank {
                            edit.optString("destino")
                        }
                )
                val isRename = renameTarget.isNotBlank()
                val isWhole =
                    edit.optBoolean("substituir_inteiro") ||
                        edit.optBoolean("arquivo_inteiro") ||
                        edit.optBoolean("substituir")
                val attachmentName =
                    edit.optString("anexo")
                        .ifBlank {
                            edit.optString("anexo_nome")
                        }
                        .ifBlank {
                            if (edit.optBoolean("binario")) {
                                path.substringAfterLast("/")
                            } else {
                                ""
                            }
                        }
                val isAttachment =
                    attachmentName.isNotBlank()
                pathProblem(
                    path,
                    binary = isRename || isAttachment
                )?.let {
                    return result(
                        false, it + " Nada foi enviado.",
                        JSONObject().put("verificado", true)
                    )
                }
                if (path in wholePaths ||
                    path in renameByPath ||
                    path in binaryByPath ||
                    renameByPath.values.contains(path)
                ) {
                    return result(
                        false,
                        "$path aparece em mais de 1 " +
                            "tipo de alteração na " +
                            "proposta. Junte em 1 só. " +
                            "Nada foi enviado.",
                        JSONObject().put("verificado", true)
                    )
                }
                if (isRename) {
                    pathProblem(
                        renameTarget, binary = true
                    )?.let {
                        return result(
                            false,
                            it + " Nada foi enviado.",
                            JSONObject()
                                .put("verificado", true)
                        )
                    }
                    if (renameTarget == path ||
                        renameTarget in byPath ||
                        renameTarget in newByPath ||
                        renameTarget in binaryByPath ||
                        renameByPath.values
                            .contains(renameTarget)
                    ) {
                        return result(
                            false,
                            "Renomear $path para " +
                                "$renameTarget não " +
                                "funciona: destino igual " +
                                "ou repetido na " +
                                "proposta. Nada foi " +
                                "enviado.",
                            JSONObject()
                                .put("verificado", true)
                        )
                    }
                    val (meta, metaError) =
                        fetchMeta(token, path)
                    if (metaError != null) {
                        return metaError
                    }
                    if (meta == null ||
                        meta.type != "file"
                    ) {
                        return result(
                            false,
                            "$path não existe como " +
                                "arquivo para renomear. " +
                                "Nada foi enviado.",
                            JSONObject()
                                .put("verificado", true)
                        )
                    }
                    val (destExists, destError) =
                        pathExists(token, renameTarget)
                    if (destError != null) {
                        return destError
                    }
                    if (destExists == true) {
                        return result(
                            false,
                            "$renameTarget já existe; " +
                                "não sobrescrevo ao " +
                                "renomear. Nada foi " +
                                "enviado.",
                            JSONObject()
                                .put("verificado", true)
                        )
                    }
                    renameByPath[path] = renameTarget
                    shaByPath[path] = meta.sha
                    shownParts.add(
                        "Renomear/mover: $path " +
                            "(${meta.size} bytes) " +
                            "para $renameTarget. " +
                            "O conteúdo continua o " +
                            "mesmo; só muda o caminho."
                    )
                    continue
                }
                if (isWhole) {
                    if (path in byPath ||
                        path in newByPath
                    ) {
                        return result(
                            false,
                            "$path já tem outra " +
                                "alteração na proposta; " +
                                "substituir inteiro vai " +
                                "sozinho nesse arquivo. " +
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
                            "Substituir $path inteiro " +
                                "sem conteúdo novo. " +
                                "Não apago arquivo nem " +
                                "função: passe o " +
                                "conteúdo inteiro novo. " +
                                "Nada foi enviado.",
                            JSONObject()
                                .put("verificado", true)
                        )
                    }
                    if (looksSecret(token, content)) {
                        return secretRefusal()
                    }
                    val (file, error) =
                        fetchFile(token, path)
                    if (error != null) return error
                    file ?: return result(
                        false,
                        "Não consegui ler $path. " +
                            "Nada foi enviado.",
                        JSONObject().put("verificado", true)
                    )
                    if (file.text == content) {
                        return result(
                            false,
                            "Substituir $path inteiro " +
                                "não muda nada. " +
                                "Nada foi enviado.",
                            JSONObject()
                                .put("verificado", true)
                        )
                    }
                    wholePaths.add(path)
                    byPath[path] = content
                    shaByPath[path] = file.sha
                    addedCode.append('\n').append(content)
                    oldCode.append('\n').append(file.text)
                    shownParts.add(
                        "Arquivo substituído INTEIRO: " +
                            "$path\nSai inteiro:\n" +
                            file.text +
                            "\nEntra inteiro:\n" +
                            content
                    )
                    continue
                }
                if (isAttachment) {
                    if (path in byPath ||
                        path in newByPath
                    ) {
                        return result(
                            false,
                            "$path aparece 2 vezes " +
                                "na proposta. Junte em " +
                                "1 alteração só. " +
                                "Nada foi enviado.",
                            JSONObject()
                                .put("verificado", true)
                        )
                    }
                    val attachment =
                        registeredAttachments
                            .firstOrNull {
                                it.name == attachmentName
                            }
                            ?: registeredAttachments
                                .firstOrNull {
                                    it.name.equals(
                                        attachmentName,
                                        ignoreCase = true
                                    )
                                }
                    if (attachment == null) {
                        return result(
                            false,
                            "Anexo \"$attachmentName\" " +
                                "não está entre os " +
                                "anexos que ele mandou " +
                                "nesta conversa" +
                                if (registeredAttachments
                                        .isEmpty()
                                ) {
                                    ". Peça para ele " +
                                        "anexar o arquivo " +
                                        "na conversa; " +
                                        "binário só sai " +
                                        "de anexo dele, " +
                                        "nunca inventado."
                                } else {
                                    ": " +
                                        attachmentNames()
                                            .joinToString(
                                                ", "
                                            ) + "."
                                } +
                                " Nada foi enviado.",
                            JSONObject()
                                .put("verificado", true)
                        )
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
                                "sobrescrevo com anexo. " +
                                "Nada foi enviado.",
                            JSONObject()
                                .put("verificado", true)
                        )
                    }
                    binaryByPath[path] = attachment
                    shownParts.add(
                        "Arquivo binário NOVO de " +
                            "anexo dele: $path\n" +
                            "Anexo: ${attachment.name}, " +
                            "${attachment.sizeBytes} " +
                            "bytes, tipo " +
                            "${attachment.mimeType}. " +
                            "Conteúdo é exatamente o " +
                            "anexo que ele mandou."
                    )
                    continue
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
                    if (content.length > 200_000) {
                        return result(
                            false,
                            "Arquivo novo $path tem " +
                                "${content.length} " +
                                "caracteres; o teto é " +
                                "200.000 por arquivo novo, " +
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
                    addedCode.append('\n').append(content)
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
                addedCode.append('\n').append(newPart)
                oldCode.append('\n').append(current)
                shownParts.add(
                    "Arquivo: $path\n" +
                        "Sai:\n" + oldPart +
                        "\nEntra:\n" + newPart
                )
            }
            // Conferência antes de mostrar (v3.23.37): pedido de
            // aba/tela/botão em linguagem natural não pode virar
            // só uma linha de título. Se faltar botão ou tela, a
            // recusa ensina o padrão inteiro e nada é enviado.
            val finalContents = (byPath.values +
                newByPath.values).joinToString("\n")
            GithubTools.interfaceChangeProblem(
                addedCode.toString(),
                oldCode.toString(),
                finalContents
            )?.let { problem ->
                return result(
                    false,
                    problem + " Nada foi enviado.",
                    JSONObject()
                        .put("verificado", true)
                        .put(
                            "detalhe",
                            "Proposta recusada: aba " +
                                "incompleta (só título, ou " +
                                "faltando botão ou tela)."
                        )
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
            for ((path, attachment) in binaryByPath) {
                files.put(
                    JSONObject()
                        .put("caminho", path)
                        .put(
                            "conteudo_base64",
                            attachment.base64
                        )
                        .put("sha", "")
                        .put("novo", true)
                        .put("binario", true)
                        .put("anexo", attachment.name)
                        .put(
                            "tamanho",
                            attachment.sizeBytes
                        )
                )
            }
            for ((path, target) in renameByPath) {
                files.put(
                    JSONObject()
                        .put("caminho", path)
                        .put("destino", target)
                        .put("sha", shaByPath[path].orEmpty())
                        .put("renomear", true)
                )
            }
            val allPaths = byPath.keys + newByPath.keys +
                binaryByPath.keys +
                renameByPath.entries.map {
                    "${it.key} -> ${it.value}"
                }
            val proposalText =
                "Correção proposta: $summary\n" +
                    "Mensagem do commit: $commitMessage\n" +
                    "Arquivos (${allPaths.size}): " +
                    allPaths.joinToString(", ") +
                    "\n\n" + shownParts.joinToString("\n\n")
            val key = "github_enviar_correcao:" +
                sha256(
                    proposalText +
                        System.currentTimeMillis()
                ).take(16)
            val proposal = JSONObject()
                .put("resumo", summary)
                .put("mensagem_commit", commitMessage)
                .put("arquivos", files)
                .put("proposta", proposalText)
                .put("chave", key)
                .put("repositorio", repoSlug())
            synchronized(this) {
                proposalQueue.add(proposal)
                persistQueue()
            }
            val position = proposalQueue.size
            if (position > 1) {
                return result(
                    true,
                    "Proposta guardada na fila, " +
                        "posição $position, salva " +
                        "neste aparelho. Ela só é " +
                        "mostrada para o sim dele " +
                        "quando chegar a vez dela; " +
                        "não peça sim para esta " +
                        "agora. Resumo: $summary.",
                    JSONObject()
                        .put("verificado", true)
                        .put("proposta", proposalText)
                        .put("posicao_fila", position)
                        .put("detalhe", proposalText)
                )
            }
            result(
                false,
                "PROPOSTA DE CORREÇÃO (ainda não " +
                    "enviada, guardada neste " +
                    "aparelho, sem o sim expirar):\n" +
                    proposalText +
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

    fun secretRefusal(): JSONObject = result(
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
        touch(context)
        val token = token(context) ?: return noToken()
        val proposal = pendingProposal() ?: return result(
            false,
            "Não há proposta de correção guardada. " +
                "Primeiro leia o código, monte a " +
                "proposta com github_propor_correcao, " +
                "mostre para ele e só envie depois " +
                "do sim dele.",
            JSONObject().put("verificado", true)
        )
        // Sai da fila antes da rede: a mesma proposta
        // nunca sai 2 vezes. A próxima da fila fica
        // guardada aguardando a vez dela.
        synchronized(this) {
            if (proposalQueue.firstOrNull() == proposal) {
                proposalQueue.removeAt(0)
                persistQueue()
            }
        }
        // Repositório da proposta, mesmo se o campo
        // mudou depois que ela foi mostrada.
        proposal.optString("repositorio")
            .split("/").filter { it.isNotBlank() }
            .takeIf { it.size >= 2 }?.let {
                currentOwner = it[it.size - 2]
                currentRepo = it.last()
            }
        val summary = proposal.optString("resumo")
        val message = proposal.optString("mensagem_commit")
        val files = proposal.optJSONArray("arquivos")
            ?: JSONArray()
        // O resultado fica numa variável (v3.23.40) para a
        // proposta voltar à fila quando o envio falha: antes
        // ela saía da fila no começo e qualquer erro no meio
        // (rede, arquivo mudado) perdia a proposta sem enviar.
        val outcome = try {
            // Confere se a branch não mudou nos arquivos da
            // proposta desde que ela foi mostrada.
            for (i in 0 until files.length()) {
                val file = files.optJSONObject(i) ?: continue
                val path = file.optString("caminho")
                pathProblem(
                    path,
                    binary = file.optBoolean("novo") ||
                        file.optBoolean("renomear")
                )?.let {
                    return result(
                        false, it + " Nada foi enviado.",
                        JSONObject().put("verificado", true)
                    )
                }
                if (file.optBoolean("renomear")) {
                    val target = file.optString("destino")
                    pathProblem(target, binary = true)
                        ?.let {
                            return result(
                                false,
                                it + " Nada foi enviado.",
                                JSONObject()
                                    .put("verificado", true)
                            )
                        }
                    val (meta, metaError) =
                        fetchMeta(token, path)
                    if (metaError != null) {
                        return metaError
                    }
                    if (meta == null ||
                        meta.sha != file.optString("sha")
                    ) {
                        return result(
                            false,
                            "O arquivo $path mudou ou " +
                                "sumiu no GitHub depois " +
                                "da proposta. Não " +
                                "enviei: leia de novo e " +
                                "monte outra proposta.",
                            JSONObject()
                                .put("verificado", true)
                        )
                    }
                    val (destExists, destError) =
                        pathExists(token, target)
                    if (destError != null) {
                        return destError
                    }
                    if (destExists == true) {
                        return result(
                            false,
                            "$target apareceu no " +
                                "GitHub depois da " +
                                "proposta. Não enviei " +
                                "e não sobrescrevo.",
                            JSONObject()
                                .put("verificado", true)
                        )
                    }
                    continue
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
                "/repos/${repoSlug()}/git/ref/heads/$BRANCH"
            )
            if (refHttp.code !in 200..299) {
                return httpError("ver a branch", refHttp)
            }
            val headSha = JSONObject(refHttp.body)
                .optJSONObject("object")
                ?.optString("sha").orEmpty()
            val commitHttp = request(
                token, "GET",
                "/repos/${repoSlug()}/git/commits/$headSha"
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
                if (file.optBoolean("renomear")) {
                    // Mesmo blob, caminho novo; o
                    // caminho antigo sai da árvore.
                    // Conteúdo continua existindo.
                    treeItems.put(
                        JSONObject()
                            .put(
                                "path",
                                file.optString("destino")
                            )
                            .put("mode", "100644")
                            .put("type", "blob")
                            .put(
                                "sha",
                                file.optString("sha")
                            )
                    )
                    treeItems.put(
                        JSONObject()
                            .put(
                                "path",
                                file.optString("caminho")
                            )
                            .put("mode", "100644")
                            .put("type", "blob")
                            .put("sha", JSONObject.NULL)
                    )
                    continue
                }
                val contentBase64 =
                    file.optString("conteudo_base64")
                        .ifBlank {
                            Base64.encodeToString(
                                file.optString("conteudo")
                                    .toByteArray(
                                        Charsets.UTF_8
                                    ),
                                Base64.NO_WRAP
                            )
                        }
                val blobHttp = request(
                    token, "POST",
                    "/repos/${repoSlug()}/git/blobs",
                    JSONObject()
                        .put("content", contentBase64)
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
                "/repos/${repoSlug()}/git/trees",
                JSONObject()
                    .put("base_tree", baseTree)
                    .put("tree", treeItems)
            )
            if (treeHttp.code !in 200..299) {
                return httpError("montar a correção", treeHttp)
            }
            val newCommitHttp = request(
                token, "POST",
                "/repos/${repoSlug()}/git/commits",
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
                "/repos/${repoSlug()}/git/refs/heads/$BRANCH",
                JSONObject()
                    .put("sha", newSha)
                    .put("force", false)
            )
            if (updateHttp.code !in 200..299) {
                return httpError(
                    "enviar a correção", updateHttp
                )
            }
            watchBuild(context, token, newSha, summary)
            val nextInQueue = pendingProposal()
            result(
                true,
                "Correção enviada para o GitHub: " +
                    "$summary. Commit " +
                    newSha.take(12) +
                    ". A Actions vai compilar e " +
                    "publicar a versão assinada. O " +
                    "aplicativo acompanha a " +
                    "compilação sozinho até " +
                    "terminar e avisa o resultado " +
                    "por notificação, com a versão " +
                    "ou o trecho do erro. Não " +
                    "afirme que publicou antes do " +
                    "status." +
                    if (nextInQueue != null) {
                        " Há outra proposta na fila " +
                            "aguardando o sim dele: " +
                            "busque com github_ler " +
                            "acao=proposta, mostre " +
                            "para ele conferir e só " +
                            "envie depois do sim dele " +
                            "para ela."
                    } else {
                        ""
                    },
                JSONObject()
                    .put("commit", newSha)
                    .put(
                        "detalhe",
                        proposal.optString("proposta") +
                            "\nCommit: $newSha"
                    )
                    .put(
                        "falar",
                        "Enviei a correção. O " +
                            "aplicativo acompanha a " +
                            "compilação sozinho e " +
                            "avisa o resultado."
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
        if (!outcome.optBoolean("ok", false)) {
            synchronized(this) {
                if (proposalQueue.none { it === proposal }) {
                    proposalQueue.add(0, proposal)
                    persistQueue()
                }
            }
        }
        return outcome
    }
}
