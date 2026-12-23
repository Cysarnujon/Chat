package com.cysarnujon.chat.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class Attachment(
    val name: String,
    val mimeType: String,
    /** data URL (imagem) ou texto extraído (arquivo de texto). Não é persistido se for grande. */
    val dataUrl: String? = null,
    val textContent: String? = null
) {
    val isImage: Boolean get() = mimeType.startsWith("image/") && dataUrl != null
}

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: String, // "user" | "assistant" | "error"
    val text: String,
    val attachments: List<Attachment> = emptyList(),
    /** Trecho citado ao responder (citação), se houver. */
    val quotedText: String? = null,
    /** Quem escreveu o trecho citado: "Você" ou "IA". */
    val quotedAuthor: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

/** Pasta do gerenciador de arquivos anexada à conversa (permissão persistente). */
data class FolderRef(val uri: String, val name: String)

data class Conversation(
    val id: String = UUID.randomUUID().toString(),
    var title: String = "Nova conversa",
    val messages: MutableList<ChatMessage> = mutableListOf(),
    var updatedAt: Long = System.currentTimeMillis(),
    val folders: MutableList<FolderRef> = mutableListOf()
)

fun conversationsToJson(list: List<Conversation>): String {
    val arr = JSONArray()
    for (c in list) {
        val obj = JSONObject()
        obj.put("id", c.id)
        obj.put("title", c.title)
        obj.put("updatedAt", c.updatedAt)
        val msgs = JSONArray()
        for (m in c.messages) {
            val mo = JSONObject()
            mo.put("id", m.id)
            mo.put("role", m.role)
            mo.put("text", m.text)
            mo.put("createdAt", m.createdAt)
            if (!m.quotedText.isNullOrBlank()) mo.put("quotedText", m.quotedText)
            if (!m.quotedAuthor.isNullOrBlank()) mo.put("quotedAuthor", m.quotedAuthor)
            val atts = JSONArray()
            for (a in m.attachments) {
                val ao = JSONObject()
                ao.put("name", a.name)
                ao.put("mimeType", a.mimeType)
                // Não persistir imagens grandes no histórico salvo.
                if (a.dataUrl != null && a.dataUrl.length < 60_000) ao.put("dataUrl", a.dataUrl)
                if (a.textContent != null) ao.put("textContent", a.textContent.take(20_000))
                atts.put(ao)
            }
            mo.put("attachments", atts)
            msgs.put(mo)
        }
        val foldersArr = JSONArray()
        for (f in c.folders) foldersArr.put(JSONObject().put("uri", f.uri).put("name", f.name))
        obj.put("folders", foldersArr)
        obj.put("messages", msgs)
        arr.put(obj)
    }
    return arr.toString()
}

fun conversationsFromJson(json: String?): MutableList<Conversation> {
    if (json.isNullOrBlank()) return mutableListOf()
    return try {
        val arr = JSONArray(json)
        val result = mutableListOf<Conversation>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val conv = Conversation(
                id = obj.optString("id", UUID.randomUUID().toString()),
                title = obj.optString("title", "Conversa"),
                updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
            )
            val msgs = obj.optJSONArray("messages") ?: JSONArray()
            for (j in 0 until msgs.length()) {
                val mo = msgs.getJSONObject(j)
                val atts = mutableListOf<Attachment>()
                val attArr = mo.optJSONArray("attachments") ?: JSONArray()
                for (k in 0 until attArr.length()) {
                    val ao = attArr.getJSONObject(k)
                    atts.add(
                        Attachment(
                            name = ao.optString("name", "arquivo"),
                            mimeType = ao.optString("mimeType", "application/octet-stream"),
                            dataUrl = ao.optString("dataUrl").ifBlank { null },
                            textContent = ao.optString("textContent").ifBlank { null }
                        )
                    )
                }
                conv.messages.add(
                    ChatMessage(
                        id = mo.optString("id", UUID.randomUUID().toString()),
                        role = mo.optString("role", "user"),
                        text = mo.optString("text", ""),
                        attachments = atts,
                        quotedText = mo.optString("quotedText").ifBlank { null },
                        quotedAuthor = mo.optString("quotedAuthor").ifBlank { null },
                        createdAt = mo.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
            val foldersArr = obj.optJSONArray("folders") ?: JSONArray()
            for (k in 0 until foldersArr.length()) {
                val fo = foldersArr.getJSONObject(k)
                val uri = fo.optString("uri")
                if (uri.isNotBlank()) conv.folders.add(FolderRef(uri, fo.optString("name", "Pasta")))
            }
            result.add(conv)
        }
        result
    } catch (e: Exception) {
        mutableListOf()
    }
}
