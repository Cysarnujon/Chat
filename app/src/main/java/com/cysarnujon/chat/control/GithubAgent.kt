package com.cysarnujon.chat.control

import android.content.Context
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Agente no GitHub (v3.23.34): escrita de verdade, como pediu.
 *
 * O agente lê o código (github_ler), cria uma branch, escreve ou
 * edita arquivos de verdade na branch, abre o PR, acompanha o
 * Actions até terminar e só mescla na main depois do Sim dele.
 * Sem pedir autorização a cada passo: só mesclar na main é
 * sensível e passa pelo Sim.
 *
 * Regras impostas aqui, não só na instrução:
 * - nunca escreve direto na main/master (só por PR + merge com Sim);
 * - caminho em .github/workflows é recusado sempre;
 * - texto com cara de segredo (token/chave) é recusado;
 * - nada é dito como feito sem a resposta do GitHub.
 */
object GithubAgent {

    /**
     * Branch criada pela última github_criar_branch (v3.23.40):
     * escrever/editar/abrir PR sem o campo branch vale ela, em
     * vez de cair na main e ser recusado no meio da tarefa.
     */
    @Volatile private var lastBranch: String = ""

    private fun jsonOf(http: GithubTools.HttpResult): JSONObject? =
        try {
            JSONObject(http.body)
        } catch (_: Exception) {
            null
        }

    private fun detailOf(http: GithubTools.HttpResult): String =
        jsonOf(http)?.optString("message").orEmpty()

    private fun owner(): String = GithubTools.repoSlug().substringBefore("/")

    private fun cleanBranch(raw: String): String =
        raw.trim().removePrefix("refs/heads/").trim('/')

    private fun isMain(branch: String): Boolean =
        branch == "main" || branch == "master" || branch.isBlank()

    /** Branch da chamada ou a última criada nesta tarefa. */
    private fun branchOf(args: JSONObject): String =
        cleanBranch(
            listOf("branch", "ref", "head", "ramo")
                .firstNotNullOfOrNull { key ->
                    args.optString(key).trim()
                        .takeIf { it.isNotBlank() }
                } ?: lastBranch.ifBlank { GithubTools.BRANCH }
        )

    private fun branchProblem(name: String): String? {
        if (name.isBlank()) return "Faltou o nome da branch."
        if (!Regex("[A-Za-z0-9._/-]{1,90}").matches(name) ||
            name.contains("..") || name.contains("//") ||
            name.startsWith("/") || name.endsWith("/") ||
            name.endsWith(".lock")
        ) {
            return "Nome de branch inválido: $name. Use letras, " +
                "números, hífen e barra (ex.: agente/aba-oi)."
        }
        return null
    }

    private fun slug(raw: String): String = raw.lowercase()
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-').take(28).ifBlank { "tarefa" }

    private fun fail(message: String, extra: JSONObject = JSONObject()): JSONObject =
        GithubTools.result(false, message, extra.put("verificado", true))

    /** Cabeça (último commit) de uma branch. */
    private fun headSha(
        token: String,
        branch: String
    ): Pair<String?, JSONObject?> {
        val http = GithubTools.request(
            token, "GET",
            "/repos/${GithubTools.repoSlug()}/git/ref/heads/" +
                GithubTools.encodePath(branch)
        )
        if (http.code == 404) {
            return null to fail(
                "Não achei a branch $branch no repositório " +
                    "${GithubTools.repoSlug()}."
            )
        }
        if (http.code !in 200..299) {
            return null to GithubTools.httpError(
                "ver a branch $branch", http
            )
        }
        val sha = jsonOf(http)?.optJSONObject("object")
            ?.optString("sha").orEmpty()
        if (sha.isBlank()) {
            return null to fail(
                "O GitHub não devolveu o commit da branch $branch."
            )
        }
        return sha to null
    }

    private class RemoteFile(val sha: String, val text: String)

    /** Arquivo numa branch: null/null = não existe. */
    private fun fileAt(
        token: String,
        path: String,
        branch: String
    ): Pair<RemoteFile?, JSONObject?> {
        val http = GithubTools.request(
            token, "GET",
            "/repos/${GithubTools.repoSlug()}/contents/" +
                GithubTools.encodePath(path) + "?ref=" +
                GithubTools.branchQuery(branch)
        )
        if (http.code == 404) return null to null
        if (http.code !in 200..299) {
            return null to GithubTools.httpError(
                "ler $path na branch $branch", http
            )
        }
        val obj = jsonOf(http) ?: return null to fail(
            "Resposta inesperada do GitHub ao ler $path."
        )
        if (obj.optString("type") != "file") {
            return null to fail(
                "$path não é arquivo; é pasta. Use github_ler " +
                    "acao=listar nela."
            )
        }
        var encoded = obj.optString("content").replace("\n", "")
        if (encoded.isBlank()) {
            val blob = GithubTools.request(
                token, "GET",
                "/repos/${GithubTools.repoSlug()}/git/blobs/" +
                    obj.optString("sha")
            )
            if (blob.code in 200..299) {
                encoded = jsonOf(blob)?.optString("content")
                    .orEmpty().replace("\n", "")
            }
        }
        val text = if (encoded.isBlank()) "" else String(
            Base64.decode(encoded, Base64.DEFAULT),
            Charsets.UTF_8
        )
        return RemoteFile(obj.optString("sha"), text) to null
    }

    private fun putFile(
        token: String,
        path: String,
        branch: String,
        text: String,
        sha: String?,
        message: String
    ): JSONObject {
        val body = JSONObject()
            .put("message", message.ifBlank {
                (if (sha == null) "Criar " else "Atualizar ") + path
            })
            .put(
                "content",
                Base64.encodeToString(
                    text.toByteArray(Charsets.UTF_8),
                    Base64.NO_WRAP
                )
            )
            .put("branch", branch)
        if (sha != null) body.put("sha", sha)
        val put = GithubTools.request(
            token, "PUT",
            "/repos/${GithubTools.repoSlug()}/contents/" +
                GithubTools.encodePath(path),
            body
        )
        if (put.code !in 200..299) {
            return fail(
                "Não consegui salvar $path na branch $branch " +
                    "(erro ${put.code}" +
                    (detailOf(put).takeIf { it.isNotBlank() }
                        ?.let { ": $it" }.orEmpty()) +
                    "). " + when (put.code) {
                        409 -> "O arquivo mudou no GitHub no meio " +
                            "do caminho: leia de novo e repita."
                        413 -> "O arquivo é grande demais para " +
                            "esta via (limite de 1 MB)."
                        else -> "Nada foi salvo."
                    }
            )
        }
        val commit = jsonOf(put)?.optJSONObject("commit")
            ?.optString("sha").orEmpty()
        return GithubTools.result(
            true,
            "Salvei $path na branch $branch (" +
                (if (sha == null) "arquivo novo" else "atualizado") +
                ", ${text.length} caracteres). Commit " +
                commit.take(12) + ".",
            JSONObject()
                .put("caminho", path)
                .put("branch", branch)
                .put("commit", commit)
                .put("detalhe", "$path · commit ${commit.take(12)}")
        )
    }

    // ---- Ferramentas ----

    /** Cria uma branch nova a partir de outra (padrão main). */
    fun createBranch(context: Context, args: JSONObject): JSONObject {
        GithubTools.touch(context)
        val token = GithubTools.token(context)
            ?: return GithubTools.noToken()
        val raw = listOf("nome", "branch", "nome_branch")
            .firstNotNullOfOrNull { key ->
                args.optString(key).trim().takeIf { it.isNotBlank() }
            }
        val base = listOf("de", "base", "branch_base")
            .firstNotNullOfOrNull { key ->
                args.optString(key).trim().takeIf { it.isNotBlank() }
            } ?: GithubTools.BRANCH
        val name = cleanBranch(
            raw ?: (
                "agente/" + slug(args.optString("tarefa")) +
                    "-" + SimpleDateFormat(
                        "MMdd-HHmm", Locale.US
                    ).format(Date())
                )
        )
        branchProblem(name)?.let { return fail(it) }
        val (baseSha, baseErr) = headSha(token, base)
        if (baseErr != null) return baseErr
        val http = GithubTools.request(
            token, "POST",
            "/repos/${GithubTools.repoSlug()}/git/refs",
            JSONObject()
                .put("ref", "refs/heads/$name")
                .put("sha", baseSha)
        )
        if (http.code == 422) {
            val (existing, _) = headSha(token, name)
            if (existing != null) {
                lastBranch = name
                return GithubTools.result(
                    true,
                    "A branch $name já existe (commit " +
                        existing.take(12) + "). Pode escrever " +
                        "nela com github_escrever_arquivo ou " +
                        "github_editar_arquivo com branch=$name.",
                    JSONObject()
                        .put("branch", name)
                        .put("sha", existing)
                        .put("detalhe", name)
                )
            }
            return GithubTools.httpError(
                "criar a branch $name", http
            )
        }
        if (http.code !in 200..299) {
            return GithubTools.httpError(
                "criar a branch $name", http
            )
        }
        GithubTools.clearBuildFailures(context, name)
        lastBranch = name
        return GithubTools.result(
            true,
            "Criei a branch $name a partir de $base (commit " +
                baseSha.orEmpty().take(12) + "). Agora " +
                "escreva ou edite os arquivos com branch=$name " +
                "e depois abra o PR com github_abrir_pr.",
            JSONObject()
                .put("branch", name)
                .put("sha", baseSha)
                .put("detalhe", name)
        )
    }

    /** Cria ou substitui um arquivo inteiro numa branch. */
    fun writeFile(context: Context, args: JSONObject): JSONObject {
        GithubTools.touch(context)
        val token = GithubTools.token(context)
            ?: return GithubTools.noToken()
        val path = GithubTools.cleanPath(
            args.optString("caminho").ifBlank {
                args.optString("path")
            }
        )
        GithubTools.pathProblem(path)?.let { return fail(it) }
        val branch = branchOf(args)
        if (isMain(branch)) {
            return fail(
                "Não escrevo direto na $branch por esta " +
                    "ferramenta. Crie uma branch com " +
                    "github_criar_branch, escreva nela e abra " +
                    "um PR com github_abrir_pr; na main só " +
                    "entra pelo PR, depois do Sim dele para " +
                    "mesclar. Nada foi salvo."
            )
        }
        val text = when {
            args.has("conteudo") -> args.optString("conteudo")
            args.has("content") -> args.optString("content")
            else -> return fail(
                "Faltou o conteúdo do arquivo (campo conteudo). " +
                    "Nada foi salvo."
            )
        }
        if (GithubTools.looksSecret(token, text)) {
            return GithubTools.secretRefusal()
        }
        val (remote, readErr) = fileAt(token, path, branch)
        if (readErr != null) return readErr
        val sha = args.optString("sha").trim()
            .takeIf { it.isNotBlank() } ?: remote?.sha
        // v3.23.40: a conferência de aba inteira virou aviso
        // aqui e trava na abertura do PR. Recusar arquivo a
        // arquivo impedia criar aba em vários arquivos (botão
        // num, tela noutro): cada passo sozinho parecia
        // incompleto e nada era salvo.
        val abaProblem = GithubTools.interfaceChangeProblem(
            text, remote?.text.orEmpty(), text
        )
        val out = putFile(
            token, path, branch, text, sha,
            args.optString("mensagem_commit")
        )
        if (abaProblem != null && out.optBoolean("ok", false)) {
            out.put("aviso", abaProblem)
            out.put(
                "mensagem",
                out.optString("mensagem") +
                    " AVISO de aba: " + abaProblem +
                    " Complete os pontos que faltam nesta " +
                    "mesma branch antes de abrir o PR."
            )
        }
        return out
    }

    private fun occurrences(text: String, find: String): Int {
        if (find.isEmpty()) return 0
        var count = 0
        var from = 0
        while (true) {
            val at = text.indexOf(find, from)
            if (at < 0) break
            count++
            from = at + find.length
        }
        return count
    }

    /** Tira "123: " do começo das linhas, caso o modelo copie numerado. */
    private fun stripLineNumbers(text: String): String =
        text.split("\n").joinToString("\n") { line ->
            line.replaceFirst(Regex("^\\s*\\d+: ?"), "")
        }

    /**
     * Troca tolerante a espaços (v3.23.42): quando o trecho
     * exato não casa por causa de indentação ou linhas em
     * branco, compara as linhas sem espaços das pontas. Só
     * aplica se houver exatamente um lugar igual; senão
     * devolve null e a chamada falha ensinando as linhas.
     */
    private fun fuzzyLineReplace(
        text: String,
        find: String,
        replace: String
    ): String? {
        val fileLines = text.split("\n")
        val wanted = find.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (wanted.isEmpty()) return null
        val nonBlank = fileLines.indices
            .filter { fileLines[it].isNotBlank() }
        val trimmed = nonBlank.map { fileLines[it].trim() }
        val starts = trimmed.indices.filter { s ->
            trimmed.drop(s).take(wanted.size) == wanted
        }
        if (starts.size != 1) return null
        val start = nonBlank[starts[0]]
        val end = nonBlank[starts[0] + wanted.size - 1]
        val newSegment = if (replace.isBlank()) {
            emptyList()
        } else {
            stripLineNumbers(replace).lines()
        }
        val out = fileLines.subList(0, start) +
            newSegment +
            fileLines.subList(end + 1, fileLines.size)
        return out.joinToString("\n")
    }

    /** Linhas mais parecidas com o trecho, numeradas, p/ copiar. */
    private fun nearestTeaching(text: String, find: String): String {
        val fileLines = text.split("\n")
        val wanted = find.lines()
            .map { it.trim() }
            .filter { it.length >= 4 }
        if (wanted.isEmpty()) return ""
        val scored = fileLines.indices
            .map { i ->
                val line = fileLines[i].trim()
                val score = wanted.count { w ->
                    line.isNotBlank() &&
                        (line.contains(w) || w.contains(line))
                }
                i to score
            }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .take(5)
        if (scored.isEmpty()) {
            return "Nenhuma linha parecida apareceu. Busque " +
                "com acao=buscar ou leia por partes com " +
                "linha_inicio; não invente trecho que não viu."
        }
        return "Linhas mais parecidas (copie o trecho exato " +
            "daqui, com as linhas ao redor):\n" +
            scored.joinToString("\n") { (i, _) ->
                val from = (i - 1).coerceAtLeast(0)
                val to = (i + 1).coerceAtMost(fileLines.lastIndex)
                (from..to).joinToString("\n") { j ->
                    "${j + 1}: " + fileLines[j]
                }
            }
    }

    private fun tryParseEdits(text: String): List<JSONObject>? {
        val array = try {
            JSONArray(text)
        } catch (_: Exception) {
            return null
        }
        val edits = mutableListOf<JSONObject>()
        for (i in 0 until array.length()) {
            edits.add(array.optJSONObject(i) ?: return null)
        }
        return edits
    }

    /** Lê uma string JSON com escapes tolerantes (volta par valor+fim). */
    private fun readLooseString(
        text: String,
        from: Int
    ): Pair<String, Int>? {
        var i = from
        while (i < text.length && text[i].isWhitespace()) i++
        if (i >= text.length || text[i] != '"') return null
        i++
        val sb = StringBuilder()
        while (i < text.length) {
            val c = text[i]
            if (c == '"') return sb.toString() to (i + 1)
            if (c == '\\' && i + 1 < text.length) {
                when (val n = text[i + 1]) {
                    'n' -> sb.append('\n')
                    't' -> sb.append('\t')
                    'r' -> sb.append('\r')
                    else -> sb.append(n)
                }
                i += 2
            } else {
                sb.append(c)
                i++
            }
        }
        return null
    }

    /**
     * Recuperação quando o modelo manda alteracoes como texto
     * com escape errado (v3.23.43): extrai os pares
     * antigo/novo na marra, sem exigir JSON perfeito.
     */
    private fun looseEdits(raw: String): List<JSONObject>? {
        fun valuesOf(key: String): List<String> {
            val out = mutableListOf<String>()
            var idx = raw.indexOf("\"$key\"")
            while (idx >= 0) {
                var colon = raw.indexOf(':', idx + key.length + 2)
                if (colon < 0) break
                val parsed = readLooseString(raw, colon + 1)
                if (parsed != null) {
                    out.add(parsed.first)
                    idx = raw.indexOf("\"$key\"", parsed.second)
                } else {
                    idx = raw.indexOf("\"$key\"", idx + 1)
                }
            }
            return out
        }
        val antigos = valuesOf("antigo")
        val novos = valuesOf("novo")
        if (antigos.isEmpty() || antigos.size != novos.size) {
            return null
        }
        return antigos.indices.map { i ->
            JSONObject()
                .put("antigo", antigos[i])
                .put("novo", novos[i])
        }
    }

    private fun parseEdits(args: JSONObject): List<JSONObject>? {
        args.optJSONArray("alteracoes")?.let { array ->
            val edits = mutableListOf<JSONObject>()
            for (i in 0 until array.length()) {
                edits.add(array.optJSONObject(i) ?: return null)
            }
            return edits
        }
        val raw = args.optString("alteracoes").trim()
        if (raw.isBlank()) return null
        tryParseEdits(raw)?.let { return it }
        if (raw.startsWith("{")) {
            tryParseEdits("[$raw]")?.let { return it }
        }
        looseEdits(raw)?.let { return it }
        // Última tentativa: desfaz escape em dobro e tenta de novo.
        val decoded = StringBuilder()
        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            if (c == '\\' && i + 1 < raw.length) {
                when (raw[i + 1]) {
                    'n' -> decoded.append('\n')
                    't' -> decoded.append('\t')
                    'r' -> decoded.append('\r')
                    else -> decoded.append(raw[i + 1])
                }
                i += 2
            } else {
                decoded.append(c)
                i++
            }
        }
        val dec = decoded.toString()
        tryParseEdits(dec)?.let { return it }
        if (dec.trim().startsWith("{")) {
            tryParseEdits("[$dec]")?.let { return it }
        }
        return looseEdits(dec)
    }

    private fun pick(obj: JSONObject, keys: List<String>): String? =
        keys.firstOrNull { obj.has(it) && !obj.isNull(it) }
            ?.let { obj.optString(it) }

    /**
     * Edita um arquivo numa branch trocando trechos exatos
     * (alteracoes:[{antigo, novo, todas?}]). Cada trecho antigo
     * precisa existir e ser único (ou todas=true). Nada é salvo
     * se alguma alteração não casar.
     */
    fun editFile(context: Context, args: JSONObject): JSONObject {
        GithubTools.touch(context)
        val token = GithubTools.token(context)
            ?: return GithubTools.noToken()
        val path = GithubTools.cleanPath(
            args.optString("caminho").ifBlank {
                args.optString("path")
            }
        )
        GithubTools.pathProblem(path)?.let { return fail(it) }
        val branch = branchOf(args)
        if (isMain(branch)) {
            return fail(
                "Não edito direto na $branch por esta ferramenta. " +
                    "Crie uma branch com github_criar_branch, " +
                    "edite nela e abra um PR com github_abrir_pr; " +
                    "na main só entra pelo PR, depois do Sim " +
                    "dele para mesclar. Nada foi salvo."
            )
        }
        val edits = parseEdits(args) ?: return fail(
            "Faltou a lista alteracoes: " +
                "[{\"antigo\":\"trecho exato de agora\"," +
                "\"novo\":\"trecho novo\"}]. Nada foi salvo."
        )
        if (edits.isEmpty()) return fail(
            "A lista alteracoes veio vazia. Nada foi salvo."
        )
        val (remote, readErr) = fileAt(token, path, branch)
        if (readErr != null) return readErr
        if (remote == null) {
            return fail(
                "$path não existe na branch $branch. Para " +
                    "criar arquivo novo use github_escrever_arquivo " +
                    "com o conteúdo inteiro. Nada foi salvo."
            )
        }
        var text = remote.text
        val applied = mutableListOf<String>()
        // v3.23.37: junta o que entrou para conferir a aba
        // inteira (botão, título e tela) antes de salvar.
        val addedParts = StringBuilder()
        edits.forEachIndexed { index, edit ->
            val number = index + 1
            val rawFind = pick(
                edit, listOf("antigo", "buscar", "de", "old")
            ) ?: return fail(
                "A alteração $number não tem o trecho antigo " +
                    "(campo antigo). Nada foi salvo."
            )
            val replace = pick(
                edit, listOf("novo", "substituir", "para", "new")
            ) ?: ""
            if (rawFind.isBlank()) {
                return fail(
                    "O trecho antigo da alteração $number está " +
                        "vazio. Nada foi salvo."
                )
            }
            val todas = edit.optBoolean("todas", false)
            var find = rawFind
            var count = occurrences(text, find)
            if (count == 0) {
                val stripped = stripLineNumbers(rawFind)
                if (stripped != rawFind) {
                    val c2 = occurrences(text, stripped)
                    if (c2 > 0) {
                        find = stripped
                        count = c2
                    }
                }
            }
            var fuzzyApplied = false
            if (count == 0) {
                // v3.23.42: tolerância a espaços/indentação —
                // o erro mais comum do modelo é copiar o
                // trecho com a indentação errada. Se as
                // linhas sem espaços casarem num lugar só,
                // aplica ali mesmo em vez de desistir.
                val fuzzy = fuzzyLineReplace(text, find, replace)
                if (fuzzy != null && fuzzy != text) {
                    text = fuzzy
                    fuzzyApplied = true
                }
            }
            if (count == 0 && !fuzzyApplied) {
                return fail(
                    "O trecho antigo da alteração $number não " +
                        "existe em $path (branch $branch) na " +
                        "versão de agora. " +
                        nearestTeaching(text, find) +
                        " Nada foi salvo."
                )
            }
            if (count > 1 && !todas) {
                return fail(
                    "O trecho antigo da alteração $number " +
                        "aparece $count vezes em $path. Inclua " +
                        "mais linhas em volta para ficar único " +
                        "ou marque todas=true. Nada foi salvo."
                )
            }
            if (!fuzzyApplied) {
                text = if (todas) text.replace(find, replace)
                else text.replaceFirst(find, replace)
            }
            addedParts.append('\n').append(replace)
            applied.add(
                if (fuzzyApplied) {
                    "alteração $number: 1 troca (espaços ajustados)"
                } else {
                    "alteração $number: $count troca" +
                        (if (count > 1) "s" else "")
                }
            )
        }
        if (text == remote.text) {
            return fail(
                "As alterações não mudaram nada em $path. " +
                    "Nada foi salvo."
            )
        }
        if (GithubTools.looksSecret(token, text)) {
            return GithubTools.secretRefusal()
        }
        // v3.23.40: conferência de aba vira aviso aqui e
        // trava na abertura do PR (ver writeFile).
        val abaProblem = GithubTools.interfaceChangeProblem(
            addedParts.toString(), remote.text, text
        )
        val out = putFile(
            token, path, branch, text, remote.sha,
            args.optString("mensagem_commit")
        )
        if (out.optBoolean("ok", false)) {
            val abaSuffix = if (abaProblem != null) {
                " AVISO de aba: " + abaProblem +
                    " Complete os pontos que faltam " +
                    "nesta mesma branch antes de abrir o PR."
            } else {
                ""
            }
            out.put(
                "mensagem",
                "Editei $path na branch $branch (" +
                    applied.joinToString("; ") + "). Commit " +
                    out.optString("commit").take(12) + "." +
                    abaSuffix
            )
            if (abaProblem != null) out.put("aviso", abaProblem)
        }
        return out
    }

    /**
     * Conferência de aba inteira sobre a branch toda
     * (v3.23.40): junta os arquivos .kt mudados da branch
     * e da base e roda o mesmo validador da proposta.
     * É aqui que a aba incompleta trava — não mais arquivo
     * a arquivo durante a escrita.
     */
    private fun tabProblemForBranch(
        token: String,
        base: String,
        branch: String
    ): String? {
        val http = GithubTools.request(
            token, "GET",
            "/repos/${GithubTools.repoSlug()}/compare/" +
                "$base...$branch"
        )
        if (http.code !in 200..299) return null
        val files = jsonOf(http)?.optJSONArray("files")
            ?: return null
        val finals = StringBuilder()
        val olds = StringBuilder()
        var count = 0
        for (i in 0 until files.length()) {
            if (count >= 30) break
            val file = files.optJSONObject(i) ?: continue
            val path = file.optString("filename")
            if (!path.endsWith(".kt")) continue
            val (headFile, _) = fileAt(token, path, branch)
            if (headFile != null) {
                finals.append('\n').append(headFile.text)
                count++
            }
            val (baseFile, _) = fileAt(token, path, base)
            if (baseFile != null) {
                olds.append('\n').append(baseFile.text)
            }
        }
        if (finals.isBlank()) return null
        return GithubTools.interfaceChangeProblem(
            finals.toString(), olds.toString(), finals.toString()
        )
    }

    /** Abre um PR da branch para a main (ou devolve o que já existe). */
    fun openPr(context: Context, args: JSONObject): JSONObject {
        GithubTools.touch(context)
        val token = GithubTools.token(context)
            ?: return GithubTools.noToken()
        val branch = branchOf(args)
        if (branch.isBlank()) {
            return fail("Faltou a branch do PR (campo branch).")
        }
        if (isMain(branch)) {
            return fail(
                "O PR precisa sair de uma branch diferente da " +
                    "main. Crie uma branch com github_criar_branch."
            )
        }
        val base = cleanBranch(
            args.optString("base").ifBlank { GithubTools.BRANCH }
        )
        val existing = GithubTools.request(
            token, "GET",
            "/repos/${GithubTools.repoSlug()}/pulls?state=open&head=" +
                GithubTools.encodePath(owner()) + ":" +
                GithubTools.encodePath(branch)
        )
        if (existing.code in 200..299) {
            val list = try {
                JSONArray(existing.body)
            } catch (_: Exception) {
                JSONArray()
            }
            val first = list.optJSONObject(0)
            if (first != null) {
                tabProblemForBranch(token, base, branch)?.let {
                        problem ->
                    return fail(
                        problem + " O PR #" +
                            first.optInt("number") +
                            " já existe para a branch " +
                            branch + ", mas não deve ser " +
                            "mesclado assim: complete os " +
                            "pontos que faltam na mesma " +
                            "branch e chame github_abrir_pr " +
                            "de novo para conferir."
                    )
                }
                return GithubTools.result(
                    true,
                    "Já existe PR aberto para a branch $branch: " +
                        "#" + first.optInt("number") + " " +
                        first.optString("title") + ". " +
                        first.optString("html_url"),
                    JSONObject()
                        .put("numero", first.optInt("number"))
                        .put("url", first.optString("html_url"))
                        .put("branch", branch)
                        .put("detalhe", first.optString("html_url"))
                )
            }
        }
        val title = args.optString("titulo").trim()
            .ifBlank { "Mudanças da branch $branch" }
        val create = GithubTools.request(
            token, "POST",
            "/repos/${GithubTools.repoSlug()}/pulls",
            JSONObject()
                .put("title", title)
                .put("head", branch)
                .put("base", base)
                .put("body", args.optString("corpo"))
        )
        if (create.code !in 200..299) {
            val detail = detailOf(create)
            if (create.code == 422 &&
                detail.contains("No commits between", true)
            ) {
                return fail(
                    "A branch $branch ainda não tem nenhuma " +
                        "mudança em relação à $base, então não " +
                        "há PR para abrir. Escreva ou edite os " +
                        "arquivos na branch primeiro."
                )
            }
            return GithubTools.httpError("abrir o PR", create)
        }
        val obj = jsonOf(create) ?: JSONObject()
        val number = obj.optInt("number")
        tabProblemForBranch(token, base, branch)?.let { problem ->
            return fail(
                problem + " O PR #$number foi aberto, mas " +
                    "não deve ser mesclado assim: complete " +
                    "os pontos que faltam na branch $branch " +
                    "e chame github_abrir_pr de novo para " +
                    "conferir antes de mesclar."
            )
        }
        return GithubTools.result(
            true,
            "Abri o PR #$number na main: $title. " +
                obj.optString("html_url") + ". A Actions " +
                "compila o PR; acompanhe com " +
                "github_aguardar_actions branch=$branch (ou " +
                "github_status_pr numero=$number).",
            JSONObject()
                .put("numero", number)
                .put("url", obj.optString("html_url"))
                .put("branch", branch)
                .put("detalhe", "PR #$number · " +
                    obj.optString("html_url"))
        )
    }

    /** Lista PRs abertos do repositório. */
    fun listPrs(context: Context, args: JSONObject): JSONObject {
        GithubTools.touch(context)
        val token = GithubTools.token(context)
            ?: return GithubTools.noToken()
        val state = args.optString("estado").trim()
            .ifBlank { "open" }
        val http = GithubTools.request(
            token, "GET",
            "/repos/${GithubTools.repoSlug()}/pulls" +
                "?state=$state&per_page=20"
        )
        if (http.code !in 200..299) {
            return GithubTools.httpError("listar os PRs", http)
        }
        val list = try {
            JSONArray(http.body)
        } catch (_: Exception) {
            JSONArray()
        }
        if (list.length() == 0) {
            return GithubTools.result(
                true,
                "Não há PR ${if (state == "open") "aberto" else state} " +
                    "no repositório agora.",
                JSONObject().put("detalhe", "Sem PR.")
            )
        }
        val lines = mutableListOf<String>()
        for (i in 0 until list.length()) {
            val pr = list.optJSONObject(i) ?: continue
            lines.add(
                "#" + pr.optInt("number") + " " +
                    pr.optString("title") + " (branch " +
                    pr.optJSONObject("head")?.optString("ref") +
                    ", estado " + pr.optString("state") + ")"
            )
        }
        return GithubTools.result(
            true,
            "PRs do repositório:\n" + lines.joinToString("\n"),
            JSONObject().put("detalhe", lines.joinToString("\n"))
        )
    }

    /** Estado de um PR: checks, compilação e onde falhou. */
    fun prStatus(context: Context, args: JSONObject): JSONObject {
        GithubTools.touch(context)
        val token = GithubTools.token(context)
            ?: return GithubTools.noToken()
        val number = args.optInt("numero", 0)
        val branch = cleanBranch(
            args.optString("branch").ifBlank {
                args.optString("head")
            }
        )
        var pr: JSONObject? = null
        if (number > 0) {
            val http = GithubTools.request(
                token, "GET",
                "/repos/${GithubTools.repoSlug()}/pulls/$number"
            )
            if (http.code !in 200..299) {
                return GithubTools.httpError("ver o PR #$number", http)
            }
            pr = jsonOf(http)
        } else if (branch.isNotBlank()) {
            val http = GithubTools.request(
                token, "GET",
                "/repos/${GithubTools.repoSlug()}/pulls" +
                    "?state=all&head=" +
                    GithubTools.encodePath(owner()) + ":" +
                    GithubTools.encodePath(branch)
            )
            if (http.code in 200..299) {
                pr = try {
                    JSONArray(http.body).optJSONObject(0)
                } catch (_: Exception) {
                    null
                }
            }
        }
        if (number <= 0 && branch.isBlank()) {
            // Sem número nem branch: lista os abertos,
            // como a declaração da ferramenta promete.
            return listPrs(context, args)
        }
        if (pr == null) {
            return fail(
                "Não achei PR " + (if (number > 0) "#$number" else
                    "para a branch $branch") + ". Use " +
                    "github_abrir_pr para abrir um, ou " +
                    "github_status_pr sem argumentos para ver os " +
                    "abertos."
            )
        }
        val sha = pr.optJSONObject("head")
            ?.optString("sha").orEmpty()
        val sb = StringBuilder()
        sb.append("PR #").append(pr.optInt("number")).append(": ")
            .append(pr.optString("title"))
            .append("\nEstado: ").append(pr.optString("state"))
            .append(if (pr.optBoolean("merged", false)) " (mesclado)" else "")
            .append("\nBranch: ")
            .append(pr.optJSONObject("head")?.optString("ref"))
            .append(" → ")
            .append(pr.optJSONObject("base")?.optString("ref"))
            .append("\nPode mesclar: ")
            .append(pr.optString("mergeable_state"))
            .append("\n").append(pr.optString("html_url"))
        val runInfo = runForSha(token, sha)
        val extra = JSONObject()
            .put("numero", pr.optInt("number"))
            .put("sha", sha)
            .put(
                "branch",
                pr.optJSONObject("head")?.optString("ref")
                    .orEmpty()
            )
        if (runInfo != null) {
            sb.append("\n\nCompilação: ")
                .append(runInfo.optString("name"))
                .append("\nEstado: ")
                .append(runInfo.optString("status"))
                .append("\nResultado: ")
                .append(
                    runInfo.optString("conclusion")
                        .ifBlank { "ainda rodando" }
                )
                .append("\n").append(runInfo.optString("html_url"))
            if (runInfo.optString("status") != "completed") {
                extra.put("aguardando", true)
            } else if (runInfo.optString("conclusion") ==
                "success"
            ) {
                extra.put("compilacao_ok", true)
            } else if (runInfo.optString("status") ==
                "completed"
            ) {
                val report = GithubTools.buildFailureReport(
                    token, runInfo.optLong("id")
                )
                val failed = report.failedSteps
                if (failed.isNotBlank()) {
                    sb.append("\nOnde falhou: ").append(failed)
                }
                if (report.errors.isNotEmpty()) {
                    sb.append("\nErros com arquivo e linha:\n")
                        .append(
                            report.errors.joinToString("\n")
                        )
                }
                val excerpt = report.excerpt
                if (excerpt.isNotBlank()) {
                    sb.append("\nTrecho do registro:\n")
                        .append(excerpt.take(2000))
                }
                val headRef = pr.optJSONObject("head")
                    ?.optString("ref").orEmpty()
                val attempt = GithubTools.registerBuildFailure(
                    context,
                    headRef.ifBlank { GithubTools.BRANCH },
                    sha
                )
                val limit = GithubTools.BUILD_FIX_LIMIT
                val limitHit = attempt >= limit
                extra.put("compilacao_falhou", true)
                    .put("pode_corrigir", !limitHit)
                    .put("limite_atingido", limitHit)
                    .put("tentativa", attempt)
                    .put(
                        "tentativas_restantes",
                        (limit - attempt).coerceAtLeast(0)
                    )
                    .put(
                        "erros_compilacao",
                        JSONArray(report.errors)
                    )
                sb.append(
                    if (limitHit) {
                        "\nAVISO: limite de $limit tentativas " +
                            "automáticas atingido. Pare de " +
                            "corrigir e avise o usuário."
                    } else {
                        "\nTentativa $attempt de $limit: " +
                            "corrija o erro na mesma branch."
                    }
                )
            }
        } else {
            sb.append("\n\nAinda não achei execução do Actions " +
                "para o commit ${sha.take(12)}.")
        }
        return GithubTools.result(
            true,
            sb.toString(),
            extra.put("detalhe", sb.toString())
        )
    }

    private fun runForSha(
        token: String,
        sha: String
    ): JSONObject? {
        if (sha.isBlank()) return null
        val http = GithubTools.request(
            token, "GET",
            "/repos/${GithubTools.repoSlug()}/actions/runs" +
                "?head_sha=$sha&per_page=5"
        )
        if (http.code !in 200..299) return null
        val runs = jsonOf(http)?.optJSONArray("workflow_runs")
            ?: return null
        if (runs.length() == 0) return null
        // Prefere uma já concluída com falha/sucesso; senão a primeira.
        for (i in 0 until runs.length()) {
            val r = runs.optJSONObject(i) ?: continue
            if (r.optString("status") == "completed") return r
        }
        return runs.optJSONObject(0)
    }

    /**
     * Espera a compilação do commit terminar (até segundos,
     * padrão 240, máximo 300) e devolve o resultado com o erro
     * quando falha. Sem sha nem branch, usa a main.
     */
    fun waitActions(context: Context, args: JSONObject): JSONObject {
        GithubTools.touch(context)
        val token = GithubTools.token(context)
            ?: return GithubTools.noToken()
        var sha = args.optString("sha").trim()
        val branch = cleanBranch(
            args.optString("branch").ifBlank {
                args.optString("ref")
            }
        )
        if (sha.isBlank() && branch.isNotBlank()) {
            val (head, err) = headSha(token, branch)
            if (err != null) return err
            sha = head.orEmpty()
        }
        if (sha.isBlank()) {
            val (head, err) = headSha(token, GithubTools.BRANCH)
            if (err != null) return err
            sha = head.orEmpty()
        }
        val seconds = args.optInt("segundos", 240)
            .coerceIn(20, 300)
        val deadline = System.currentTimeMillis() +
            seconds * 1000L
        var run: JSONObject? = null
        while (true) {
            val http = GithubTools.request(
                token, "GET",
                "/repos/${GithubTools.repoSlug()}/actions/runs" +
                    "?head_sha=$sha&per_page=5"
            )
            if (http.code in 200..299) {
                val runs = jsonOf(http)
                    ?.optJSONArray("workflow_runs")
                if (runs != null && runs.length() > 0) {
                    var chosen: JSONObject? = null
                    for (i in 0 until runs.length()) {
                        val r = runs.optJSONObject(i) ?: continue
                        if (r.optString("status") == "completed") {
                            chosen = r
                            break
                        }
                        if (chosen == null) chosen = r
                    }
                    run = chosen
                    if (chosen?.optString("status") == "completed") {
                        break
                    }
                }
            }
            if (System.currentTimeMillis() >= deadline) break
            try {
                Thread.sleep(10_000L)
            } catch (_: InterruptedException) {
                break
            }
        }
        val r = run ?: return fail(
            "Ainda não apareceu execução do Actions para o " +
                "commit ${sha.take(12)}" +
                (if (branch.isNotBlank()) " (branch $branch)" else "") +
                ". Confira se houve push de verdade e tente de " +
                "novo com github_aguardar_actions."
        )
        val status = r.optString("status")
        val conclusion = r.optString("conclusion")
        val url = r.optString("html_url")
        val runId = r.optLong("id")
        if (status != "completed") {
            return GithubTools.result(
                true,
                "A compilação do commit ${sha.take(12)} ainda " +
                    "está rodando ($status). $url — chame " +
                    "github_aguardar_actions de novo para " +
                    "continuar esperando.",
                JSONObject()
                    .put("status", status)
                    .put("sha", sha)
                    .put("branch", branch)
                    .put("aguardando", true)
                    .put("detalhe", url)
            )
        }
        if (conclusion == "success") {
            GithubTools.clearBuildFailures(
                context, branch.ifBlank { GithubTools.BRANCH }
            )
            val release = GithubTools.latestRelease(token)
            return GithubTools.result(
                true,
                "Compilação deu certo (commit ${sha.take(12)}). " +
                    (if (release.isNotBlank())
                        "Última versão publicada: $release."
                    else "") + " $url",
                JSONObject()
                    .put("status", status)
                    .put("conclusao", conclusion)
                    .put("sha", sha)
                    .put("branch", branch)
                    .put("compilacao_ok", true)
                    .put("detalhe", url)
            )
        }
        val report = GithubTools.buildFailureReport(token, runId)
        val failed = report.failedSteps
        val excerpt = report.excerpt
        val fixBranch = branch.ifBlank { GithubTools.BRANCH }
        val attempt = GithubTools.registerBuildFailure(
            context, fixBranch, sha
        )
        val limit = GithubTools.BUILD_FIX_LIMIT
        val limitHit = attempt >= limit
        val remaining = (limit - attempt).coerceAtLeast(0)
        val sb = StringBuilder()
            .append("A compilação do commit ${sha.take(12)} ")
            .append("falhou ($conclusion). ")
            .append(url)
        if (failed.isNotBlank()) {
            sb.append("\nOnde falhou: ").append(failed)
        }
        if (report.errors.isNotEmpty()) {
            sb.append("\nErros com arquivo e linha:\n")
                .append(report.errors.joinToString("\n"))
        }
        if (excerpt.isNotBlank()) {
            sb.append("\nTrecho do registro:\n")
                .append(excerpt.take(2500))
        }
        if (limitHit) {
            sb.append("\nAVISO: já foram $attempt tentativas " +
                "automáticas de correção nesta branch e o limite " +
                "é $limit. Pare de corrigir sozinho e avise " +
                "claramente o usuário do erro que sobrou.")
        } else {
            sb.append("\nTentativa $attempt de $limit. Corrija " +
                "agora o erro mostrado acima: leia o arquivo na " +
                "linha indicada, corrija e envie na mesma branch " +
                "($fixBranch); depois chame " +
                "github_aguardar_actions.")
        }
        return fail(
            sb.toString(),
            JSONObject()
                .put("status", status)
                .put("conclusao", conclusion)
                .put("sha", sha)
                .put("branch", fixBranch)
                .put("compilacao_falhou", true)
                .put("pode_corrigir", !limitHit)
                .put("limite_atingido", limitHit)
                .put("tentativa", attempt)
                .put("tentativas_restantes", remaining)
                .put(
                    "erros_compilacao",
                    JSONArray(report.errors)
                )
                .put("detalhe", sb.toString())
        )
    }

    /** Mescla o PR na main (chamado só depois do Sim dele). */
    fun mergePr(context: Context, args: JSONObject): JSONObject {
        GithubTools.touch(context)
        val token = GithubTools.token(context)
            ?: return GithubTools.noToken()
        val number = args.optInt("numero", 0)
        if (number <= 0) {
            return fail("Faltou o número do PR (campo numero).")
        }
        val method = args.optString("metodo").trim().lowercase()
            .let {
                if (it in setOf("merge", "squash", "rebase")) it
                else "merge"
            }
        val http = GithubTools.request(
            token, "PUT",
            "/repos/${GithubTools.repoSlug()}/pulls/$number/merge",
            JSONObject().put("merge_method", method)
        )
        if (http.code == 405) {
            return fail(
                "O GitHub não deixou mesclar o PR #$number agora: " +
                    (detailOf(http).ifBlank {
                        "conflito ou checks pendentes"
                    }) + ". Confira com github_status_pr " +
                    "numero=$number. Nada foi mesclado."
            )
        }
        if (http.code == 409) {
            return fail(
                "O PR #$number não está pronto para mesclar " +
                    "(ainda em rascunho ou sem commits). " +
                    "Nada foi mesclado."
            )
        }
        if (http.code !in 200..299) {
            return GithubTools.httpError(
                "mesclar o PR #$number", http
            )
        }
        val sha = jsonOf(http)?.optString("sha").orEmpty()
        try {
            val prHttp = GithubTools.request(
                token, "GET",
                "/repos/${GithubTools.repoSlug()}/pulls/$number"
            )
            val headRef = if (prHttp.code in 200..299) {
                jsonOf(prHttp)?.optJSONObject("head")
                    ?.optString("ref").orEmpty()
            } else {
                ""
            }
            if (headRef.isNotBlank()) {
                GithubTools.clearBuildFailures(context, headRef)
            }
        } catch (_: Exception) {
        }
        return GithubTools.result(
            true,
            "Mesclei o PR #$number na main (commit " +
                sha.take(12) + "). A Actions compila a main; " +
                "acompanhe com github_aguardar_actions (sem " +
                "branch, usa a main).",
            JSONObject()
                .put("commit", sha)
                .put("numero", number)
                .put("detalhe", "PR #$number mesclado · commit " +
                    sha.take(12))
        )
    }
}
