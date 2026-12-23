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
