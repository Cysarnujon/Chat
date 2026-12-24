package com.cysarnujon.chat.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract

/**
 * Pastas de trabalho escolhidas no gerenciador de arquivos
 * (OpenDocumentTree com permissão persistente de leitura/escrita).
 * A IA lê o material das pastas e pode salvar arquivos gerados nelas.
 */
object Folders {

    private val TEXT_EXTENSIONS = setOf(
        "txt", "md", "markdown", "json", "csv", "log", "xml", "html", "htm",
        "kt", "kts", "java", "py", "js", "ts", "tsx", "jsx", "css", "sh",
        "yml", "yaml", "toml", "ini", "gradle", "properties", "sql", "c",
        "cpp", "h", "rs", "go", "rb", "php", "swift"
    )

    /** Guarda a permissão persistente da pasta escolhida. */
    fun takePersistable(context: Context, uri: Uri) {
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        } catch (_: Exception) {
        }
    }

    fun folderName(context: Context, uri: Uri): String {
        return try {
            val docId = DocumentsContract.getTreeDocumentId(uri)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(uri, docId)
            context.contentResolver.query(
                docUri, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            } ?: docId.substringAfterLast('/').substringAfterLast(':').ifBlank { "Pasta" }
        } catch (_: Exception) {
            "Pasta"
        }
    }

    private data class Entry(val docId: String, val name: String, val mime: String, val size: Long)

    private fun children(context: Context, treeUri: Uri, parentDocId: String): List<Entry> {
        val result = mutableListOf<Entry>()
        try {
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            context.contentResolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_SIZE
                ),
                null, null, null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    result.add(
                        Entry(
                            docId = cursor.getString(0) ?: continue,
                            name = cursor.getString(1) ?: "arquivo",
                            mime = cursor.getString(2) ?: "",
                            size = if (cursor.isNull(3)) 0L else cursor.getLong(3)
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return result
    }

    /**
     * Lê o material das pastas: lista os arquivos e inclui o conteúdo dos
     * textos legíveis, com limites (até ~60 mil caracteres no total).
     * Bloqueante: chamar fora da thread principal.
     */
    fun readFoldersContext(context: Context, folders: List<FolderRef>): String {
        if (folders.isEmpty()) return ""
        val sb = StringBuilder()
        var budget = 60_000
        for (folder in folders) {
            val treeUri = Uri.parse(folder.uri)
            sb.append("\n[Pasta: ").append(folder.name).append("]\n")
            val files = mutableListOf<Pair<String, Entry>>() // caminho relativo to entry
            fun walk(docId: String, prefix: String, depth: Int) {
                if (depth > 2 || files.size > 200) return
                for (entry in children(context, treeUri, docId)) {
                    if (entry.mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        walk(entry.docId, prefix + entry.name + "/", depth + 1)
                    } else {
                        files.add(prefix + entry.name to entry)
                    }
                }
            }
            try {
                walk(DocumentsContract.getTreeDocumentId(treeUri), "", 0)
            } catch (_: Exception) {
                sb.append("(não consegui acessar esta pasta — talvez a permissão tenha sido removida)\n")
                continue
            }
            if (files.isEmpty()) {
                sb.append("(pasta vazia)\n")
                continue
            }
            sb.append("Arquivos: ").append(files.joinToString(", ") { it.first }).append("\n")
            for ((path, entry) in files) {
                if (budget <= 0) {
                    sb.append("\n[Restante do material não incluído por limite de tamanho.]\n")
                    break
                }
                val ext = entry.name.substringAfterLast('.', "").lowercase()
                val isText = entry.mime.startsWith("text/") || ext in TEXT_EXTENSIONS
                if (!isText || entry.size > 300_000) continue
                try {
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, entry.docId)
                    val text = context.contentResolver.openInputStream(docUri)?.use {
                        String(it.readBytes(), Charsets.UTF_8)
                    } ?: continue
                    val included = text.take(minOf(20_000, budget))
                    budget -= included.length
                    sb.append("\n--- ").append(path).append(" ---\n").append(included).append("\n")
                    if (included.length < text.length) sb.append("[arquivo cortado por limite de tamanho]\n")
                } catch (_: Exception) {
                }
            }
        }
        return sb.toString()
    }

    /**
     * Salva um arquivo de texto dentro da pasta. Devolve o nome salvo.
     * Bloqueante: chamar fora da thread principal.
     */
    fun saveTextFile(context: Context, folder: FolderRef, fileName: String, content: String): String {
        val treeUri = Uri.parse(folder.uri)
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
        val safeName = fileName.trim().ifBlank { "resposta.md" }
            .replace(Regex("[/\\\\:*?\"<>|]"), "_")
        val mime = when (safeName.substringAfterLast('.', "").lowercase()) {
            "md", "markdown" -> "text/markdown"
            "json" -> "application/json"
            "csv" -> "text/csv"
            "html", "htm" -> "text/html"
            else -> "text/plain"
        }
        val newUri = DocumentsContract.createDocument(
            context.contentResolver, parentUri, mime, safeName
        ) ?: throw IllegalStateException("Não consegui criar o arquivo na pasta ${folder.name}.")
        context.contentResolver.openOutputStream(newUri)?.use { out ->
            out.write(content.toByteArray(Charsets.UTF_8))
        } ?: throw IllegalStateException("Não consegui gravar na pasta ${folder.name}.")
        return safeName
    }
}

/**
 * Notas das conversas numa pasta escolhida (ex.: cofre do Obsidian):
 * subpasta "Conversas IA", uma nota .md por conversa, atualizada a cada
 * mensagem e apagada junto quando a conversa é apagada no app.
 */
object ConversationNotes {

    const val SUBFOLDER = "Conversas IA"

    private fun sanitize(name: String): String =
        name.replace(Regex("[/\\\\:*?\"<>|#^\\[\\]]"), " ")
            .replace(Regex("\\s+"), " ").trim().take(60).ifBlank { "Conversa" }

    /** Nome do arquivo da nota: data da primeira mensagem + título. */
    fun fileNameFor(conv: Conversation): String {
        val firstAt = conv.messages.firstOrNull()?.createdAt ?: conv.updatedAt
        val date = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
            .format(java.util.Date(firstAt))
        return "$date - ${sanitize(conv.title)}.md"
    }

    /** Resumo local simples (sem gastar cota): assunto + última resposta. */
    fun localSummary(conv: Conversation): String {
        val firstUser = conv.messages.firstOrNull { it.role == "user" }?.text
            ?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
        val lastAssistant = conv.messages.lastOrNull { it.role == "assistant" }?.text
            ?.replace(Regex("[#>*`\\s]+"), " ")?.trim().orEmpty()
        val parts = mutableListOf<String>()
        if (firstUser.isNotBlank()) parts.add("Conversa sobre: ${firstUser.take(160)}")
        if (lastAssistant.isNotBlank()) {
            val sentence = lastAssistant.substringBefore(". ").take(200)
            parts.add("Última resposta: $sentence")
        }
        return parts.joinToString("\n")
    }

    /**
     * Títulos das notas .md já existentes no cofre (fora da subpasta
     * "Conversas IA"), para sugerir links [[...]]. Bloqueante.
     */
    fun vaultNoteTitles(context: Context, folderUri: String): List<String> {
        val titles = mutableListOf<String>()
        try {
            val treeUri = Uri.parse(folderUri)
            fun walk(docId: String, depth: Int) {
                if (depth > 3 || titles.size > 500) return
                val childrenUri =
                    DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
                context.contentResolver.query(
                    childrenUri,
                    arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE
                    ),
                    null, null, null
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val id = cursor.getString(0) ?: continue
                        val name = cursor.getString(1) ?: continue
                        val mime = cursor.getString(2) ?: ""
                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            if (name != SUBFOLDER && name != NoteAgents.SUBFOLDER && name != NoteSkills.SUBFOLDER && !name.startsWith(".")) walk(id, depth + 1)
                        } else if (name.lowercase().endsWith(".md")) {
                            titles.add(name.dropLast(3))
                        }
                    }
                }
            }
            walk(DocumentsContract.getTreeDocumentId(treeUri), 0)
        } catch (_: Exception) {
        }
        return titles.distinct()
    }

    /** Notas do cofre cujo título aparece no assunto/texto da conversa. */
    fun relatedTitles(conv: Conversation, vaultTitles: List<String>): List<String> {
        val haystack = (conv.title + "\n" + conv.messages.joinToString("\n") { it.text })
            .lowercase()
        return vaultTitles
            .filter { it.length >= 4 && haystack.contains(it.lowercase()) }
            .sortedByDescending { it.length }
            .take(10)
    }

    /** Conteúdo markdown da nota (frontmatter, resumo, Você/IA, ==destaque==, links). */
    fun markdown(
        conv: Conversation,
        providerName: String,
        model: String,
        agentName: String = "",
        related: List<String> = emptyList()
    ): String {
        val fmt = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale("pt", "BR"))
        val firstAt = conv.messages.firstOrNull()?.createdAt ?: conv.updatedAt
        val sb = StringBuilder()
        sb.append("---\n")
        sb.append("title: \"").append(conv.title.replace("\"", "'")).append("\"\n")
        sb.append("date: ").append(
            java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US)
                .format(java.util.Date(firstAt))
        ).append("\n")
        if (providerName.isNotBlank()) sb.append("provedor: ").append(providerName).append("\n")
        if (model.isNotBlank()) sb.append("modelo: ").append(model).append("\n")
        if (agentName.isNotBlank()) sb.append("agente: ").append(agentName).append("\n")
        sb.append("tags: [conversa-ia]\n---\n\n")
        sb.append("# ").append(conv.title).append("\n\n#conversa-ia\n")
        val summary = conv.summary?.takeIf { it.isNotBlank() } ?: localSummary(conv)
        if (summary.isNotBlank()) {
            sb.append("\n> [!resumo] Resumo\n")
            for (line in summary.lines()) sb.append("> ").append(line).append("\n")
        }
        if (related.isNotEmpty()) {
            sb.append("\n**Notas relacionadas:** ")
                .append(related.joinToString(" · ") { "[[$it]]" }).append("\n")
        }
        for (msg in conv.messages) {
            val who = when (msg.role) {
                "user" -> "Você"
                "assistant" -> "IA"
                else -> "Erro"
            }
            sb.append("\n**").append(who).append("** · ")
                .append(fmt.format(java.util.Date(msg.createdAt))).append("\n\n")
            if (!msg.quotedText.isNullOrBlank()) {
                sb.append("> ").append(msg.quotedText.replace("\n", "\n> ")).append("\n\n")
            }
            var text = msg.text
            for (h in msg.highlights) {
                if (h.text.isNotBlank() && text.contains(h.text) &&
                    !text.contains("==${h.text}==")
                ) {
                    text = text.replaceFirst(h.text, "==${h.text}==")
                }
            }
            if (text.isNotBlank()) sb.append(text).append("\n")
            if (!msg.audioFileName.isNullOrBlank()) {
                val secs = (msg.audioDurationMs / 1000).coerceAtLeast(1)
                sb.append("🎤 Mensagem de voz (")
                    .append(secs / 60).append(":")
                    .append(String.format(java.util.Locale.US, "%02d", secs % 60))
                    .append(")\n")
            }
            for (att in msg.attachments) {
                sb.append("\n📎 ").append(att.name).append("\n")
            }
        }
        return sb.toString()
    }

    private fun findChildIn(
        context: Context, treeUri: Uri, parentDocId: String, name: String
    ): Pair<String, String>? { // docId to mime
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        context.contentResolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            ),
            null, null, null
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                if (cursor.getString(1) == name) {
                    return (cursor.getString(0) ?: return null) to (cursor.getString(2) ?: "")
                }
            }
        }
        return null
    }

    /** DocId de uma subpasta da pasta escolhida, criando se não existir. */
    internal fun subfolderDocId(context: Context, treeUri: Uri, name: String = SUBFOLDER): String {
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        findChildIn(context, treeUri, rootDocId, name)?.let { (id, mime) ->
            if (mime == DocumentsContract.Document.MIME_TYPE_DIR) return id
        }
        val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
        val created = DocumentsContract.createDocument(
            context.contentResolver, parentUri,
            DocumentsContract.Document.MIME_TYPE_DIR, name
        ) ?: throw IllegalStateException("Não consegui criar a subpasta $name.")
        return DocumentsContract.getDocumentId(created)
    }

    internal fun findChild(
        context: Context, treeUri: Uri, parentDocId: String, name: String
    ): Pair<String, String>? = findChildIn(context, treeUri, parentDocId, name)

    /** Cria ou sobrescreve a nota na subpasta. Bloqueante: fora da thread principal. */
    fun writeNote(context: Context, folderUri: String, fileName: String, content: String) {
        val treeUri = Uri.parse(folderUri)
        val subId = subfolderDocId(context, treeUri)
        val existing = findChildIn(context, treeUri, subId, fileName)
        val target = if (existing != null) {
            DocumentsContract.buildDocumentUriUsingTree(treeUri, existing.first)
        } else {
            val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, subId)
            DocumentsContract.createDocument(
                context.contentResolver, parentUri, "text/markdown", fileName
            ) ?: throw IllegalStateException("Não consegui criar a nota na pasta.")
        }
        // "wt" trunca o arquivo antes de gravar (atualiza a nota inteira).
        context.contentResolver.openOutputStream(target, "wt")?.use { out ->
            out.write(content.toByteArray(Charsets.UTF_8))
        } ?: throw IllegalStateException("Não consegui gravar a nota na pasta.")
        // Remove cópia antiga na raiz (versões anteriores à subpasta), se houver.
        try {
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            findChildIn(context, treeUri, rootDocId, fileName)?.let { (id, mime) ->
                if (mime != DocumentsContract.Document.MIME_TYPE_DIR) {
                    DocumentsContract.deleteDocument(
                        context.contentResolver,
                        DocumentsContract.buildDocumentUriUsingTree(treeUri, id)
                    )
                }
            }
        } catch (_: Exception) {
        }
    }

    /** Apaga a nota (subpasta e eventual cópia na raiz). Bloqueante. */
    fun deleteNote(context: Context, folderUri: String, fileName: String) {
        val treeUri = Uri.parse(folderUri)
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        var failed = false
        val sub = findChildIn(context, treeUri, rootDocId, SUBFOLDER)
        if (sub != null && sub.second == DocumentsContract.Document.MIME_TYPE_DIR) {
            findChildIn(context, treeUri, sub.first, fileName)?.let { (id, _) ->
                if (!DocumentsContract.deleteDocument(
                        context.contentResolver,
                        DocumentsContract.buildDocumentUriUsingTree(treeUri, id)
                    )
                ) failed = true
            }
        }
        findChildIn(context, treeUri, rootDocId, fileName)?.let { (id, mime) ->
            if (mime != DocumentsContract.Document.MIME_TYPE_DIR &&
                !DocumentsContract.deleteDocument(
                    context.contentResolver,
                    DocumentsContract.buildDocumentUriUsingTree(treeUri, id)
                )
            ) failed = true
        }
        if (failed) throw IllegalStateException("Não consegui apagar a nota na pasta.")
    }
}

/**
 * Agentes criados pelo usuário como notas na pasta escolhida
 * (ex.: cofre do Obsidian): subpasta "Agentes", cada nota .md vira um
 * agente no seletor — o nome do arquivo é o nome do agente e o conteúdo
 * da nota é a instrução de sistema. Editou a nota, o agente muda junto.
 */
object NoteAgents {

    const val SUBFOLDER = "Agentes"

    fun read(context: Context, folderUri: String): List<AgentType> =
        readNotes(context, folderUri, SUBFOLDER).map { (name, prompt) ->
            AgentType(
                id = "nota:" + name.lowercase(),
                name = name,
                description = "Agente da nota \"$name\" na pasta Agentes.",
                systemPrompt = prompt
            )
        }
}

/**
 * Habilidades do Cérebro como notas na pasta escolhida: subpasta
 * "Habilidades", cada nota .md é uma habilidade (nome do arquivo =
 * nome, conteúdo = passo a passo que a IA segue quando ativa).
 */
object NoteSkills {

    const val SUBFOLDER = "Habilidades"

    fun read(context: Context, folderUri: String): List<Skill> =
        readNotes(context, folderUri, SUBFOLDER).map { (name, content) ->
            Skill(
                id = "nota:" + name.lowercase(),
                name = name,
                content = content,
                fromNote = true
            )
        }
}

private const val MAX_NOTE_CHARS = 8_000

/** Remove o frontmatter YAML (--- ... ---) do começo da nota, se houver. */
private fun stripNoteFrontmatter(text: String): String {
    val trimmed = text.trimStart('\uFEFF', ' ', '\n', '\r', '\t')
    if (!trimmed.startsWith("---")) return text.trim()
    val end = trimmed.indexOf("\n---", startIndex = 3)
    if (end < 0) return text.trim()
    val after = trimmed.substring(end + 4)
    return after.trimStart('-', ' ', '\n', '\r', '\t').trim()
}

/**
 * Lê as notas .md de uma subpasta da pasta escolhida (criando a subpasta
 * se ainda não existir, para o usuário achar onde criar as notas).
 * Devolve pares (nome sem extensão, conteúdo sem frontmatter).
 * Notas vazias são ignoradas. Bloqueante: chamar fora da thread principal.
 */
private fun readNotes(
    context: Context,
    folderUri: String,
    subfolder: String
): List<Pair<String, String>> {
    if (folderUri.isBlank()) return emptyList()
    val notes = mutableListOf<Pair<String, String>>()
    try {
        val treeUri = Uri.parse(folderUri)
        val subId = ConversationNotes.subfolderDocId(context, treeUri, subfolder)
        val childrenUri =
            DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, subId)
        val entries = mutableListOf<Pair<String, String>>() // docId to nome
        context.contentResolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            ),
            null, null, null
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getString(0) ?: continue
                val name = cursor.getString(1) ?: continue
                val mime = cursor.getString(2) ?: ""
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) continue
                val lower = name.lowercase()
                if (lower.endsWith(".md") || lower.endsWith(".markdown")) {
                    entries.add(id to name)
                }
            }
        }
        for ((docId, fileName) in entries) {
            val noteName = fileName
                .removeSuffix(".md").removeSuffix(".markdown")
                .removeSuffix(".MD").removeSuffix(".MARKDOWN")
                .trim()
            if (noteName.isBlank()) continue
            val content = try {
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                context.contentResolver.openInputStream(docUri)?.use {
                    String(it.readBytes(), Charsets.UTF_8)
                }.orEmpty()
            } catch (_: Exception) {
                ""
            }
            val prompt = stripNoteFrontmatter(content).take(MAX_NOTE_CHARS)
            if (prompt.isBlank()) continue
            notes.add(noteName to prompt)
        }
    } catch (_: Exception) {
        // Pasta inacessível/sem permissão: só os itens do app aparecem.
        return emptyList()
    }
    return notes.distinctBy { it.first.lowercase() }
        .sortedBy { it.first.lowercase() }
}

/**
 * Acesso real à pasta escolhida (ex.: cofre do Obsidian) para a
 * conversa e para a chamada (v3.7): listar e ler notas pelo
 * aplicativo, com a permissão persistente que ele deu ao escolher
 * a pasta. Só lê dentro da pasta escolhida; nunca chaves/senhas
 * (elas nem ficam na pasta). Bloqueante: fora da thread principal.
 */
object VaultAccess {

    data class NoteRef(val path: String, val docId: String)

    /** A pasta responde de verdade? (permissão ainda valendo) */
    fun isAccessible(context: Context, folderUri: String): Boolean {
        if (folderUri.isBlank()) return false
        return try {
            val treeUri = Uri.parse(folderUri)
            val rootId = DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri =
                DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, rootId)
            context.contentResolver.query(
                childrenUri,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID),
                null, null, null
            )?.use { true } ?: false
        } catch (_: Exception) {
            false
        }
    }

    /** Todas as notas/textos da pasta (caminho relativo), até 300. */
    fun listNotes(
        context: Context,
        folderUri: String,
        subfolder: String = ""
    ): List<NoteRef> {
        if (folderUri.isBlank()) return emptyList()
        val out = mutableListOf<NoteRef>()
        try {
            val treeUri = Uri.parse(folderUri)
            fun walk(docId: String, prefix: String, depth: Int) {
                if (depth > 4 || out.size >= 300) return
                val childrenUri =
                    DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
                val entries = mutableListOf<Triple<String, String, String>>()
                context.contentResolver.query(
                    childrenUri,
                    arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE
                    ),
                    null, null, null
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val id = cursor.getString(0) ?: continue
                        val name = cursor.getString(1) ?: continue
                        entries.add(Triple(id, name, cursor.getString(2) ?: ""))
                    }
                }
                for ((id, name, mime) in entries) {
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        if (!name.startsWith(".")) {
                            walk(id, prefix + name + "/", depth + 1)
                        }
                    } else {
                        val lower = name.lowercase()
                        if (lower.endsWith(".md") || lower.endsWith(".markdown") ||
                            lower.endsWith(".txt")
                        ) {
                            out.add(NoteRef(prefix + name, id))
                        }
                    }
                }
            }
            walk(DocumentsContract.getTreeDocumentId(treeUri), "", 0)
        } catch (_: Exception) {
            return emptyList()
        }
        val wanted = subfolder.trim().trim('/').lowercase()
        val filtered = if (wanted.isBlank()) out else out.filter {
            it.path.lowercase().startsWith("$wanted/")
        }
        return filtered.sortedBy { it.path.lowercase() }
    }

    private fun normalizeName(name: String): String =
        name.lowercase()
            .removeSuffix(".md").removeSuffix(".markdown")
            .removeSuffix(".txt")
            .replace(Regex("[^a-z0-9à-ÿ ]"), " ")
            .replace(Regex("\\s+"), " ").trim()

    /**
     * Lê uma nota pelo nome (aceita nome parcial e caminho com
     * subpasta, ex.: "Agentes/Pesquisador"). Devolve
     * (caminho, conteúdo) ou null se não achar. Se houver várias
     * parecidas, devolve a de nome mais próximo; a lista de
     * candidatas vai em [candidates] quando ambíguo.
     */
    fun readNote(
        context: Context,
        folderUri: String,
        name: String,
        candidates: MutableList<String>? = null
    ): Pair<String, String>? {
        val notes = listNotes(context, folderUri)
        if (notes.isEmpty()) return null
        val wantedPath = name.trim().trim('/').lowercase()
        val wanted = normalizeName(name.substringAfterLast('/'))
        if (wanted.isBlank()) return null
        fun base(path: String) = normalizeName(path.substringAfterLast('/'))
        val exact = notes.filter {
            it.path.lowercase().removeSuffix(".md") == wantedPath.removeSuffix(".md") ||
                base(it.path) == wanted
        }
        val partial = if (exact.isNotEmpty()) exact else notes.filter {
            base(it.path).contains(wanted) || wanted.contains(base(it.path))
        }
        if (partial.isEmpty()) return null
        if (partial.size > 1 && exact.isEmpty()) {
            candidates?.addAll(partial.take(8).map { it.path })
        }
        val chosen = partial.minByOrNull { base(it.path).length } ?: return null
        val content = try {
            val treeUri = Uri.parse(folderUri)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(
                treeUri, chosen.docId
            )
            context.contentResolver.openInputStream(docUri)?.use {
                String(it.readBytes(), Charsets.UTF_8)
            }.orEmpty()
        } catch (_: Exception) {
            ""
        }
        if (content.isBlank()) return chosen.path to ""
        return chosen.path to stripNoteFrontmatter(content).take(8_000)
    }
}
