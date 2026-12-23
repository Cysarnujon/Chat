package com.cysarnujon.chat.net

import com.cysarnujon.chat.data.AgentType
import com.cysarnujon.chat.data.ChatMessage
import com.cysarnujon.chat.data.Provider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed class StreamEvent {
    data class Delta(val text: String) : StreamEvent()
    data class Done(val fullText: String) : StreamEvent()
    data class Error(val messagePt: String) : StreamEvent()
}

object ChatApi {
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun buildMessagesJson(
        provider: Provider,
        agent: AgentType?,
        history: List<ChatMessage>
    ): JSONArray {
        val messages = JSONArray()
        // Sem agente selecionado: nenhum prompt de sistema de agente.
        if (agent != null) {
            messages.put(JSONObject().put("role", "system").put("content", agent.systemPrompt))
        }
        for (msg in history) {
            if (msg.role == "error") continue
            val textParts = StringBuilder()
            if (!msg.quotedText.isNullOrBlank()) {
                textParts.append("Respondendo a este trecho citado")
                if (!msg.quotedAuthor.isNullOrBlank()) {
                    textParts.append(" (de ").append(msg.quotedAuthor).append(")")
                }
                textParts.append(":\n> ")
                    .append(msg.quotedText.replace("\n", "\n> "))
                    .append("\n\n")
            }
            textParts.append(msg.text)
            for (att in msg.attachments) {
                if (att.textContent != null) {
                    textParts.append("\n\n[Arquivo anexado: ").append(att.name).append("]\n")
                        .append(att.textContent.take(30_000))
                }
            }
            val images = msg.attachments.filter { it.isImage }
            if (images.isNotEmpty() && provider.supportsVision) {
                val content = JSONArray()
                if (textParts.isNotBlank()) {
                    content.put(JSONObject().put("type", "text").put("text", textParts.toString()))
                }
                for (img in images) {
                    content.put(
                        JSONObject().put("type", "image_url")
                            .put("image_url", JSONObject().put("url", img.dataUrl))
                    )
                }
                messages.put(JSONObject().put("role", msg.role).put("content", content))
            } else {
                val suffix = if (images.isNotEmpty() && !provider.supportsVision)
                    "\n\n[Imagem anexada: ${images.joinToString { it.name }} — este provedor/modelo não aceita imagem.]"
                else ""
                messages.put(
                    JSONObject().put("role", msg.role)
                        .put("content", textParts.toString() + suffix)
                )
            }
        }
        return messages
    }

    /**
     * Envia a conversa ao provedor (formato OpenAI) com streaming SSE.
     * Emite Delta conforme chega, Done no fim, ou Error em português.
     * Cancelar a coleta cancela a chamada HTTP.
     */
    fun streamChat(
        provider: Provider,
        apiKey: String,
        accountId: String?,
        model: String,
        agent: AgentType?,
        history: List<ChatMessage>
    ): Flow<StreamEvent> = callbackFlow {
        val body = JSONObject()
            .put("model", model)
            .put("messages", buildMessagesJson(provider, agent, history))
            .put("stream", true)
            .toString()

        val request = Request.Builder()
            .url(provider.chatCompletionsUrl(accountId))
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .header("Accept", "text/event-stream")
            .apply {
                if (provider.id == "openrouter") header("X-Title", "Chat")
            }
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()

        val call = client.newCall(request)
        val full = StringBuilder()

        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (!call.isCanceled()) {
                    trySend(
                        StreamEvent.Error(
                            "Não consegui conectar no ${provider.name}. Verifique sua internet e tente de novo. (${e.message ?: "erro de rede"})"
                        )
                    )
                }
                close()
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { resp ->
                    if (!resp.isSuccessful) {
                        val errBody = try { resp.body?.string().orEmpty() } catch (_: Exception) { "" }
                        trySend(StreamEvent.Error(friendlyError(provider, resp.code, errBody)))
                        close()
                        return
                    }
                    val source = resp.body?.source()
                    if (source == null) {
                        trySend(StreamEvent.Error("O ${provider.name} respondeu vazio. Tente de novo."))
                        close()
                        return
                    }
                    try {
                        while (!source.exhausted()) {
                            val line = source.readUtf8Line() ?: break
                            val trimmed = line.trim()
                            if (!trimmed.startsWith("data:")) continue
                            val data = trimmed.removePrefix("data:").trim()
                            if (data == "[DONE]") break
                            val delta = parseDelta(data)
                            if (delta.isNotEmpty()) {
                                full.append(delta)
                                trySend(StreamEvent.Delta(delta))
                            }
                        }
                        if (full.isEmpty()) {
                            trySend(
                                StreamEvent.Error(
                                    "O ${provider.name} não devolveu texto. Confira o modelo escolhido ou tente outro."
                                )
                            )
                        } else {
                            trySend(StreamEvent.Done(full.toString()))
                        }
                    } catch (e: Exception) {
                        if (!call.isCanceled()) {
                            if (full.isNotEmpty()) trySend(StreamEvent.Done(full.toString()))
                            else trySend(
                                StreamEvent.Error(
                                    "A resposta do ${provider.name} foi interrompida. Tente de novo."
                                )
                            )
                        }
                    }
                    close()
                }
            }
        })

        awaitClose { call.cancel() }
    }.flowOn(Dispatchers.IO)

    private fun parseDelta(data: String): String {
        return try {
            val obj = JSONObject(data)
            val choices = obj.optJSONArray("choices") ?: return ""
            if (choices.length() == 0) return ""
            val first = choices.getJSONObject(0)
            val delta = first.optJSONObject("delta")
            val content = delta?.optString("content").orEmpty()
            if (content.isNotEmpty()) return content
            // Alguns provedores mandam message em vez de delta.
            val message = first.optJSONObject("message")
            message?.optString("content").orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    private fun friendlyError(provider: Provider, code: Int, body: String): String {
        val detail = extractErrorMessage(body)
        val base = when (code) {
            400 -> "O ${provider.name} recusou o pedido (400). Pode ser o modelo escolhido ou um anexo não suportado."
            401, 403 -> "Chave recusada pelo ${provider.name} ($code). Confira se colou a chave certa, sem espaços, na aba Provedores."
            404 -> "Modelo não encontrado no ${provider.name} (404). Escolha outro modelo ou confira o nome do modelo personalizado."
            429 -> "Limite gratuito do ${provider.name} atingido por agora (429). Espere um pouco ou troque de provedor/modelo."
            in 500..599 -> "O ${provider.name} está com problema no servidor ($code). Tente de novo em instantes."
            else -> "Erro do ${provider.name} (código $code)."
        }
        return if (detail.isNotBlank()) "$base\n\nDetalhe: $detail" else base
    }

    private fun extractErrorMessage(body: String): String {
        if (body.isBlank()) return ""
        return try {
            val obj = JSONObject(body)
            val err = obj.optJSONObject("error")
            (err?.optString("message") ?: obj.optString("message")).take(300)
        } catch (_: Exception) {
            body.take(200)
        }
    }
}
