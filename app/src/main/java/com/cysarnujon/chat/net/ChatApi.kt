package com.cysarnujon.chat.net

import com.cysarnujon.chat.data.AgentType
import com.cysarnujon.chat.data.ChatMessage
import com.cysarnujon.chat.data.LLAMA_AUTO_MODEL
import com.cysarnujon.chat.data.Provider
import com.cysarnujon.chat.data.llamaApiBase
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
    data class Error(val messagePt: String, val code: Int = 0) : StreamEvent()
}

object ChatApi {
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    /** Instrução de sistema sempre enviada: data atual + modelo/provedor em uso (+ agente). */
    fun systemInstruction(
        provider: Provider,
        model: String,
        agent: AgentType?,
        folderContext: String = "",
        webContext: String = "",
        memoryText: String = "",
        brainText: String = ""
    ): String {
        val hoje = java.text.SimpleDateFormat("EEEE, d 'de' MMMM 'de' yyyy", java.util.Locale("pt", "BR"))
            .format(java.util.Date())
        val sb = StringBuilder()
        sb.append("Data atual: ").append(hoje).append(". ")
        sb.append("Você está respondendo pelo provedor ").append(provider.name)
            .append(", modelo ").append(model).append(". ")
        sb.append("Seu conhecimento de treinamento pode estar desatualizado em relação a esta data; ")
        sb.append("não trate informações antigas como atuais e, se não tiver certeza de algo recente, diga isso.")
        if (webContext.isNotBlank()) sb.append("\n\n").append(webContext)
        if (memoryText.isNotBlank()) {
            sb.append("\n\nMemória que o usuário pediu para você sempre lembrar:\n")
                .append(memoryText.trim())
        }
        if (brainText.isNotBlank()) sb.append("\n\n").append(brainText.trim())
        if (agent != null) sb.append("\n\n").append(agent.systemPrompt)
        if (folderContext.isNotBlank()) {
            sb.append("\n\nPastas de trabalho anexadas pelo usuário (material lido das pastas; ")
                .append("use como referência e cite o nome do arquivo quando usar):\n")
                .append(folderContext)
        }
        return sb.toString()
    }

    /**
     * Texto que vai para o provedor: numa mensagem de voz é a transcrição
     * oculta (nunca mostrada na tela), para qualquer provedor/modelo
     * entender o áudio. Sem transcrição, avisa o modelo em vez de inventar.
     */
    fun effectiveText(msg: ChatMessage): String = when {
        msg.text.isNotBlank() -> msg.text
        !msg.hiddenTranscript.isNullOrBlank() -> msg.hiddenTranscript
        !msg.audioFileName.isNullOrBlank() ->
            "[Mensagem de voz do usuário, sem transcrição disponível.]"
        else -> msg.text
    }

    private fun buildMessagesJson(
        provider: Provider,
        model: String,
        agent: AgentType?,
        history: List<ChatMessage>,
        folderContext: String = "",
        webContext: String = "",
        memoryText: String = "",
        brainText: String = ""
    ): JSONArray {
        val messages = JSONArray()
        messages.put(
            JSONObject().put("role", "system")
                .put("content", systemInstruction(provider, model, agent, folderContext, webContext, memoryText, brainText))
        )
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
            textParts.append(effectiveText(msg))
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
     * Busca o primeiro modelo do servidor llama.cpp (GET /v1/models).
     * Devolve o id do modelo ou lança IOException com mensagem clara.
     */
    fun fetchLlamaModel(baseRaw: String?): String {
        val base = llamaApiBase(baseRaw)
        if (base.isBlank()) {
            throw IOException(
                "Falta o endereço base do llama.cpp. Abra Configurações → " +
                    "Provedores, no cartão do llama.cpp, e coloque o IP e a " +
                    "porta do servidor (ex.: 192.168.0.10:8080)."
            )
        }
        val request = Request.Builder().url("$base/models").get().build()
        try {
            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IOException(
                        "O servidor llama.cpp em $base respondeu com erro " +
                            "(${resp.code}). Confira se é o llama-server rodando " +
                            "nesse endereço."
                    )
                }
                val data = JSONObject(body).optJSONArray("data")
                val id = data?.optJSONObject(0)?.optString("id").orEmpty()
                if (id.isBlank()) {
                    throw IOException(
                        "O servidor llama.cpp em $base respondeu, mas não " +
                            "listou nenhum modelo carregado."
                    )
                }
                return id
            }
        } catch (e: IOException) {
            if (e.message?.contains("llama.cpp") == true) throw e
            throw IOException(
                "Não consegui falar com o servidor llama.cpp em $base. " +
                    "Confira se o llama-server está rodando no notebook, se o " +
                    "IP e a porta estão certos e se o celular está na mesma " +
                    "rede Wi-Fi. (${e.message ?: "erro de rede"})"
            )
        }
    }

    /** Teste de conexão do cartão do llama.cpp: devolve o modelo ou o erro. */
    fun testLlamaServer(baseRaw: String?): Result<String> =
        try { Result.success(fetchLlamaModel(baseRaw)) }
        catch (e: Exception) { Result.failure(e) }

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
        history: List<ChatMessage>,
        webSearch: Boolean = false,
        folderContext: String = "",
        temperature: Float = 0.7f,
        memoryText: String = "",
        brainText: String = ""
    ): Flow<StreamEvent> = callbackFlow {
        // Busca na internet vale para TODOS os provedores/modelos.
        // Gemini: primeiro tenta o grounding nativo (googleSearch); se ele
        // falhar ou voltar sem fontes, cai para a busca do próprio app.
        // Qualquer outro provedor: o app pesquisa antes (DuckDuckGo/Bing,
        // sem chave) e entrega os resultados ao modelo como contexto.
        var webContext = ""
        var sourcesSuffix = "" // só aviso de falha da busca
        if (webSearch) {
            if (provider.id == "gemini") {
                val grounded = try {
                    geminiSearchChat(apiKey, model, agent, history, folderContext, temperature, memoryText, brainText)
                } catch (_: Exception) {
                    null
                }
                if (grounded != null && grounded.second) {
                    trySend(StreamEvent.Delta(grounded.first))
                    trySend(StreamEvent.Done(grounded.first))
                    close()
                    return@callbackFlow
                }
                // Sem fontes/falhou: segue para a busca do app abaixo.
            }
            val query = buildSearchQuery(history)
            try {
                val results = WebSearch.search(query)
                webContext = webResultsContext(query, results)
                // Sem lista automática de "Fontes:" no fim (pedido do usuário):
                // a IA só lista fontes se ele pedir explicitamente.
            } catch (e: Exception) {
                // Nunca ignorar em silêncio: avisa o modelo e o usuário.
                val aviso = e.message ?: "Não consegui pesquisar na internet agora."
                webContext = "O usuário ligou a busca na internet, mas a pesquisa " +
                    "falhou agora ($aviso). Responda com o que você sabe, deixando " +
                    "claro logo no começo que a busca falhou e que a informação " +
                    "pode estar desatualizada."
                sourcesSuffix = "\n\n⚠️ Busca na internet ligada, mas a pesquisa " +
                    "falhou agora: $aviso A resposta acima pode estar desatualizada."
            }
        }
        // llama.cpp: "modelo do servidor" (ou vazio) busca o modelo real
        // carregado no llama-server em /v1/models antes de enviar.
        var effectiveModel = model
        if (provider.baseUrlField &&
            (model.isBlank() || model == LLAMA_AUTO_MODEL)
        ) {
            try {
                effectiveModel = fetchLlamaModel(accountId)
            } catch (e: Exception) {
                trySend(StreamEvent.Error(e.message ?: "Não consegui falar com o servidor llama.cpp."))
                close()
                return@callbackFlow
            }
        }
        val body = JSONObject()
            .put("model", effectiveModel)
            .put("messages", buildMessagesJson(provider, effectiveModel, agent, history, folderContext, webContext, memoryText, brainText))
            .put("temperature", temperature.toDouble().coerceIn(0.0, 2.0))
            .put("stream", true)
            .toString()

        val request = Request.Builder()
            .url(provider.chatCompletionsUrl(accountId))
            .apply {
                // Sem chave (Kilo/Pollinations/OVHcloud/llama.cpp) não
                // manda Authorization: o Kilo recusa pedido com chave.
                if (apiKey.isNotBlank()) header("Authorization", "Bearer $apiKey")
            }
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
                            if (provider.baseUrlField) {
                                "Não consegui falar com o servidor llama.cpp em " +
                                    "${llamaApiBase(accountId)}. Confira se o " +
                                    "llama-server está rodando no notebook, se o " +
                                    "IP e a porta estão certos e se o celular " +
                                    "está na mesma rede Wi-Fi. " +
                                    "(${e.message ?: "erro de rede"})"
                            } else {
                                "Não consegui conectar no ${provider.name}. Verifique sua internet e tente de novo. (${e.message ?: "erro de rede"})"
                            }
                        )
                    )
                }
                close()
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { resp ->
                    if (!resp.isSuccessful) {
                        val errBody = try { resp.body?.string().orEmpty() } catch (_: Exception) { "" }
                        trySend(StreamEvent.Error(friendlyError(provider, resp.code, errBody), resp.code))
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
                            if (sourcesSuffix.isNotEmpty()) trySend(StreamEvent.Delta(sourcesSuffix))
                            trySend(StreamEvent.Done(full.toString() + sourcesSuffix))
                        }
                    } catch (e: Exception) {
                        if (!call.isCanceled()) {
                            if (full.isNotEmpty()) {
                                if (sourcesSuffix.isNotEmpty()) trySend(StreamEvent.Delta(sourcesSuffix))
                                trySend(StreamEvent.Done(full.toString() + sourcesSuffix))
                            }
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

    /** Consulta de busca a partir da última mensagem do usuário. */
    private fun buildSearchQuery(history: List<ChatMessage>): String {
        val userMsgs = history.filter {
            it.role == "user" && effectiveText(it).isNotBlank() &&
                it.audioFileName.isNullOrBlank()
        }
        var query = userMsgs.lastOrNull()?.let { effectiveText(it) }?.trim().orEmpty()
        if (query.isBlank()) {
            // Última mensagem foi de voz: usa a transcrição oculta na busca.
            query = history.lastOrNull { it.role == "user" }
                ?.hiddenTranscript?.trim().orEmpty()
        }
        // Pergunta curta/genérica ("e ele?", "quais são?"): junta contexto mínimo.
        if (query.length < 20 && userMsgs.size >= 2) {
            val prev = effectiveText(userMsgs[userMsgs.size - 2]).trim().take(120)
            if (prev.isNotBlank()) query = "$prev $query"
        }
        query = query.replace(Regex("\\s+"), " ").take(200)
        // Pedido de coisa recente sem ano: ancora no ano atual.
        val recent = Regex(
            "(?i)últim|ultim|recente|hoje|atual|agora|novo|nova|lançamento|lancamento"
        ).containsMatchIn(query)
        val hasYear = Regex("(19|20)\\d{2}").containsMatchIn(query)
        if (recent && !hasYear) {
            query += " " + java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        }
        return query.ifBlank { "notícias de hoje" }
    }

    /** Resultados da busca como contexto + instrução explícita para o modelo. */
    private fun webResultsContext(query: String, results: List<WebResult>): String {
        val sb = StringBuilder()
        sb.append("O usuário ligou a busca na internet e o aplicativo acabou de ")
            .append("pesquisar na web por \"").append(query).append("\". ")
            .append("Use os resultados atuais abaixo para responder. ")
            .append("NÃO diga que você não tem acesso à internet nem que seu ")
            .append("conhecimento vai só até certa data: os resultados abaixo são ")
            .append("a sua fonte atual. Você pode mencionar uma fonte no meio do ")
            .append("texto se for relevante, mas NÃO crie lista nem bloco de ")
            .append("\"Fontes:\" no fim da resposta, a não ser que o usuário ")
            .append("peça as fontes explicitamente. ")
            .append("Se os resultados não responderem à pergunta, diga isso com base neles.\n\n")
            .append("Resultados da busca:\n")
        results.forEachIndexed { i, r ->
            sb.append("[").append(i + 1).append("] ").append(r.title).append("\n")
                .append(r.url).append("\n")
            if (r.snippet.isNotBlank()) sb.append(r.snippet.take(400)).append("\n")
            sb.append("\n")
        }
        return sb.toString().trim()
    }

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

    /**
     * Chat do Gemini com busca no Google (grounding) pelo endpoint nativo
     * generateContent + tools:[{googleSearch:{}}]. Devolve o texto e se
     * houve grounding (groundingChunks), SEM anexar lista de fontes no fim
     * (pedido do usuário: só se ele pedir). Sem streaming.
     */
    private fun geminiSearchChat(
        apiKey: String,
        model: String,
        agent: AgentType?,
        history: List<ChatMessage>,
        folderContext: String,
        temperature: Float = 0.7f,
        memoryText: String = "",
        brainText: String = ""
    ): Pair<String, Boolean> {
        val contents = JSONArray()
        for (msg in history) {
            if (msg.role == "error") continue
            val parts = JSONArray()
            val text = StringBuilder()
            if (!msg.quotedText.isNullOrBlank()) {
                text.append("Respondendo a este trecho citado")
                if (!msg.quotedAuthor.isNullOrBlank()) text.append(" (de ").append(msg.quotedAuthor).append(")")
                text.append(":\n> ").append(msg.quotedText.replace("\n", "\n> ")).append("\n\n")
            }
            text.append(effectiveText(msg))
            for (att in msg.attachments) {
                if (att.textContent != null) {
                    text.append("\n\n[Arquivo anexado: ").append(att.name).append("]\n")
                        .append(att.textContent.take(30_000))
                }
            }
            if (text.isNotBlank()) parts.put(JSONObject().put("text", text.toString()))
            for (img in msg.attachments.filter { it.isImage }) {
                val b64 = img.dataUrl!!.substringAfter("base64,", "")
                if (b64.isNotBlank()) {
                    parts.put(
                        JSONObject().put(
                            "inlineData",
                            JSONObject().put("mimeType", img.mimeType).put("data", b64)
                        )
                    )
                }
            }
            if (parts.length() == 0) continue
            contents.put(
                JSONObject()
                    .put("role", if (msg.role == "assistant") "model" else "user")
                    .put("parts", parts)
            )
        }
        val provider = com.cysarnujon.chat.data.PROVIDERS.first { it.id == "gemini" }
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put(
                "parts", JSONArray().put(JSONObject().put(
                    "text", systemInstruction(provider, model, agent, folderContext, memoryText = memoryText, brainText = brainText) +
                        "\nPesquise na internet quando a pergunta envolver fatos atuais ou recentes. " +
                        "Não crie lista nem bloco de \"Fontes:\" no fim da resposta, " +
                        "a não ser que o usuário peça as fontes explicitamente."
                ))
            ))
            .put("contents", contents)
            .put("generationConfig", JSONObject().put(
                "temperature", temperature.toDouble().coerceIn(0.0, 2.0)
            ))
            .put("tools", JSONArray().put(JSONObject().put("googleSearch", JSONObject())))
            .toString()
        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
            .header("x-goog-api-key", apiKey)
            .header("Content-Type", "application/json")
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(request).execute().use { resp ->
            val respBody = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IOException(friendlyError(provider, resp.code, respBody))
            }
            val obj = JSONObject(respBody)
            val candidate = obj.optJSONArray("candidates")?.optJSONObject(0)
                ?: throw IOException("O Gemini não devolveu resposta na busca. Tente de novo.")
            val parts = candidate.optJSONObject("content")?.optJSONArray("parts")
            val sb = StringBuilder()
            if (parts != null) {
                for (i in 0 until parts.length()) {
                    sb.append(parts.getJSONObject(i).optString("text"))
                }
            }
            if (sb.isBlank()) throw IOException("O Gemini não devolveu texto na busca. Tente outro modelo.")
            // Houve grounding? (sem anexar a lista de fontes à resposta)
            val chunks = candidate.optJSONObject("groundingMetadata")
                ?.optJSONArray("groundingChunks")
            val grounded = chunks != null && chunks.length() > 0
            return sb.toString() to grounded
        }
    }

    private fun friendlyError(provider: Provider, code: Int, body: String): String {
        val detail = extractErrorMessage(body)
        val base = when (code) {
            400 -> "O ${provider.name} recusou o pedido (400). Pode ser o modelo escolhido ou um anexo não suportado."
            401, 403 -> if (provider.needsKey) {
                "Chave recusada pelo ${provider.name} ($code). Confira se colou a chave certa, sem espaços, na aba Provedores."
            } else {
                "O ${provider.name} recusou o pedido ($code). Pode ser o limite gratuito do momento; espere um pouco ou troque de modelo/provedor."
            }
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
