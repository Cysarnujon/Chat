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

/** Trecho marcado com cor de marca-texto numa mensagem. Fica até desmarcar. */
data class TextHighlight(
    /** Texto marcado, como aparece renderizado (sem a sintaxe do markdown). */
    val text: String,
    /** Chave da cor: amarelo, verde, rosa, azul, laranja ou roxo. */
    val color: String,
    /** Qual ocorrência do texto na mensagem (0 = primeira). */
    val occurrence: Int = 0
)

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: String, // "user" | "assistant" | "error"
    val text: String,
    val attachments: List<Attachment> = emptyList(),
    /** Trecho citado ao responder (citação), se houver. */
    val quotedText: String? = null,
    /** Quem escreveu o trecho citado: "Você" ou "IA". */
    val quotedAuthor: String? = null,
    /** Trechos marcados com marca-texto nesta mensagem. */
    val highlights: List<TextHighlight> = emptyList(),
    /** Quem respondeu (comparar modelos / troca automática): "Provedor · modelo". */
    val via: String? = null,
    /** Mensagem de voz (v2.0): nome do arquivo .wav em filesDir/voice_messages. */
    val audioFileName: String? = null,
    /** Duração da mensagem de voz, em milissegundos. */
    val audioDurationMs: Long = 0,
    /**
     * Transcrição OCULTA da mensagem de voz: nunca aparece na tela, na nota
     * nem na exportação; serve só para a IA entender o áudio (qualquer
     * provedor/modelo recebe esse texto como conteúdo da mensagem).
     */
    val hiddenTranscript: String? = null,
    /** Reação dele nesta mensagem (v3.6): coração/emoji, sem contagem. */
    val reaction: String = "",
    /** Ações executadas ligadas a esta resposta (v3.6), expansível. */
    val actions: List<String> = emptyList(),
    /**
     * Estado final das execuções desta resposta (v3.23.27):
     * "Terminou", "Parou por erro: ..." ou "Esperando sua
     * confirmação". Vazio quando não houve execução.
     */
    val execStatus: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

/** Pasta do gerenciador de arquivos anexada à conversa (permissão persistente). */
data class FolderRef(val uri: String, val name: String)

data class Conversation(
    val id: String = UUID.randomUUID().toString(),
    var title: String = "Nova conversa",
    val messages: MutableList<ChatMessage> = mutableListOf(),
    var updatedAt: Long = System.currentTimeMillis(),
    val folders: MutableList<FolderRef> = mutableListOf(),
    /** Nome do arquivo .md desta conversa na pasta de notas, se já criado. */
    var noteFileName: String? = null,
    /** Resumo curto da conversa para o topo da nota (gerado de vez em quando). */
    var summary: String? = null,
    /** Fixada no topo da barra lateral. */
    var pinned: Boolean = false,
    /** Modo temporário: não salva no histórico nem na pasta (não é serializada). */
    var temporary: Boolean = false,
    /** Tema só desta conversa (v3.13); vazio = tema geral. */
    var themeId: String = ""

)

fun conversationsToJson(list: List<Conversation>): String {
    val arr = JSONArray()
    for (c in list) {
        val obj = JSONObject()
        obj.put("id", c.id)
        obj.put("title", c.title)
        obj.put("updatedAt", c.updatedAt)
        if (c.pinned) obj.put("pinned", true)
        if (c.themeId.isNotBlank()) obj.put("themeId", c.themeId)
        val msgs = JSONArray()
        for (m in c.messages) {
            val mo = JSONObject()
            mo.put("id", m.id)
            mo.put("role", m.role)
            mo.put("text", m.text)
            mo.put("createdAt", m.createdAt)
            if (!m.quotedText.isNullOrBlank()) mo.put("quotedText", m.quotedText)
            if (!m.quotedAuthor.isNullOrBlank()) mo.put("quotedAuthor", m.quotedAuthor)
            if (!m.via.isNullOrBlank()) mo.put("via", m.via)
            if (!m.audioFileName.isNullOrBlank()) {
                mo.put("audioFileName", m.audioFileName)
                mo.put("audioDurationMs", m.audioDurationMs)
            }
            if (!m.hiddenTranscript.isNullOrBlank()) {
                mo.put("hiddenTranscript", m.hiddenTranscript)
            }
            if (m.reaction.isNotBlank()) mo.put("reaction", m.reaction)
            if (m.actions.isNotEmpty()) {
                mo.put("actions", JSONArray(m.actions.take(200)))
            }
            if (m.execStatus.isNotBlank()) {
                mo.put("execStatus", m.execStatus)
            }
            if (m.highlights.isNotEmpty()) {
                val hs = JSONArray()
                for (h in m.highlights) {
                    hs.put(
                        JSONObject()
                            .put("text", h.text)
                            .put("color", h.color)
                            .put("occurrence", h.occurrence)
                    )
                }
                mo.put("highlights", hs)
            }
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
        if (!c.noteFileName.isNullOrBlank()) obj.put("noteFileName", c.noteFileName)
        if (!c.summary.isNullOrBlank()) obj.put("summary", c.summary)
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
                updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                themeId = obj.optString("themeId")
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
                        via = mo.optString("via").ifBlank { null },
                        audioFileName = mo.optString("audioFileName").ifBlank { null },
                        audioDurationMs = mo.optLong("audioDurationMs", 0),
                        hiddenTranscript = mo.optString("hiddenTranscript").ifBlank { null },
                        reaction = mo.optString("reaction"),
                        execStatus = mo.optString("execStatus"),
                        actions = run {
                            val aa = mo.optJSONArray("actions") ?: JSONArray()
                            (0 until aa.length()).map { aa.optString(it) }
                                .filter { it.isNotBlank() }
                        },
                        highlights = run {
                            val hs = mutableListOf<TextHighlight>()
                            val hArr = mo.optJSONArray("highlights") ?: JSONArray()
                            for (k in 0 until hArr.length()) {
                                val ho = hArr.getJSONObject(k)
                                val hText = ho.optString("text")
                                if (hText.isNotBlank()) {
                                    hs.add(
                                        TextHighlight(
                                            text = hText,
                                            color = ho.optString("color", "amarelo"),
                                            occurrence = ho.optInt("occurrence", 0)
                                        )
                                    )
                                }
                            }
                            hs
                        },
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
            conv.pinned = obj.optBoolean("pinned", false)
            conv.noteFileName = obj.optString("noteFileName").ifBlank { null }
            conv.summary = obj.optString("summary").ifBlank { null }
            result.add(conv)
        }
        result
    } catch (e: Exception) {
        mutableListOf()
    }
}

/** Habilidade do Cérebro: nota da pasta "Habilidades" ou criada no app. */
data class Skill(
    val id: String,
    val name: String,
    val content: String,
    val fromNote: Boolean = false
)

fun skillsToJson(list: List<Skill>): String {
    val arr = org.json.JSONArray()
    for (sk in list.filter { !it.fromNote }) {
        arr.put(
            org.json.JSONObject().put("id", sk.id).put("name", sk.name)
                .put("content", sk.content)
        )
    }
    return arr.toString()
}

fun skillsFromJson(json: String): List<Skill> = try {
    val arr = org.json.JSONArray(json.ifBlank { "[]" })
    (0 until arr.length()).map {
        val o = arr.getJSONObject(it)
        Skill(
            id = o.optString("id").ifBlank { "app:" + o.optString("name").lowercase() },
            name = o.optString("name"),
            content = o.optString("content")
        )
    }.filter { it.name.isNotBlank() && it.content.isNotBlank() }
} catch (_: Exception) {
    emptyList()
}

fun stringSetToJson(set: Set<String>): String =
    org.json.JSONArray(set.toList()).toString()

fun stringSetFromJson(json: String): Set<String> = try {
    val arr = org.json.JSONArray(json.ifBlank { "[]" })
    (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }.toSet()
} catch (_: Exception) {
    emptySet()
}
