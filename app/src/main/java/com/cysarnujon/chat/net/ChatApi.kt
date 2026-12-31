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

/** v3.23.50: erro que o provedor mandou dentro da resposta em tempo real. */
class ProviderStreamError(val code: Int, val detail: String) : java.io.IOException(detail)

sealed class StreamEvent {
    data class Delta(val text: String) : StreamEvent()
    data class Done(val fullText: String) : StreamEvent()
    data class Error(val messagePt: String, val code: Int = 0) : StreamEvent()
    /** Chamadas de ferramenta nativas (function calling) devolvidas pelo modelo. */
    data class ToolCalls(val calls: List<ToolCall>) : StreamEvent()
}

/** Uma ferramenta que o modelo pediu para executar (function calling). */
data class ToolCall(
    val id: String,
    val name: String,
    /** Argumentos em JSON, como o modelo mandou (texto). */
    val arguments: String,
    /**
     * Assinatura de raciocínio do Gemini (thought_signature), quando o
     * provedor manda junto da chamada (v3.23.35). Precisa voltar igual na
     * mensagem assistant da rodada seguinte; sem ela o Gemini recusa a
     * rodada com 400 "Function call is missing a thought_signature".
     */
    val thoughtSignature: String = "",
    /**
     * Onde a assinatura veio, para devolver no mesmo formato:
     * "extra_content" (OpenRouter e OpenAI compatível: extra_content.google.thought_signature),
     * "thoughtSignature" (formato nativo) ou "thought_signature".
     */
    val signatureField: String = ""
)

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
        brainText: String = "",
        vaultKnown: Boolean = false
    ): String {
        val hoje = java.text.SimpleDateFormat("EEEE, d 'de' MMMM 'de' yyyy", java.util.Locale("pt", "BR"))
            .format(java.util.Date())
        val sb = StringBuilder()
        sb.append("Data atual: ").append(hoje).append(". ")
        sb.append("Você está respondendo pelo provedor ").append(provider.name)
            .append(", modelo ").append(model).append(". ")
        sb.append("Seu conhecimento de treinamento pode estar desatualizado em relação a esta data; ")
        sb.append("não trate informações antigas como atuais e, se não tiver certeza de algo recente, diga isso. ")
        // Quando pesquisar e quando responder (v3.23.31,
        // pedido dele): vale no texto, na chamada comum e
        // na chamada ao vivo, porque esta instrução entra
        // nas 3. Pesquisa nenhuma pede permissão de sim
        // ou não, nem a comum nem a profunda.
        sb.append("Pesquisa: nunca peça permissão nem sim ou não para pesquisar. ")
        sb.append("Pergunta que você sabe responder, responda direto, sem pesquisar. ")
        sb.append("Só pesquise quando precisar de fato atual, preço, notícia ou link, ")
        sb.append("ou quando ele pedir para pesquisar; pesquisando, responda com o que achou e as fontes.")
        if (webContext.isNotBlank()) sb.append("\n\n").append(webContext)
        if (memoryText.isNotBlank()) {
            sb.append("\n\nMemória que o usuário pediu para você sempre lembrar:\n")
                .append(memoryText.trim())
        }
        if (brainText.isNotBlank()) sb.append("\n\n").append(brainText.trim())
        if (agent != null) sb.append("\n\n").append(agent.systemPrompt)
        if (folderContext.isNotBlank()) {
            sb.append("\n\nPASTA ESCOLHIDA / OBSIDIAN (acesso real): ")
                .append("você TEM acesso, pelo aplicativo, à pasta que o usuário escolheu ")
                .append("(incluindo Agentes, Habilidades e Conversas IA); o material ")
                .append("abaixo foi lido dela agora. NUNCA diga que não tem acesso, ")
                .append("que não tem permissão ou que só pode abrir o aplicativo do ")
                .append("Obsidian. Responda sobre notas/agentes/habilidades com o que ")
                .append("está escrito abaixo e cite o nome do arquivo; se a nota pedida ")
                .append("não estiver no material, diga que não achou no que foi lido ")
                .append("e peça o nome exato, sem inventar.\n")
                .append(folderContext)
        } else if (!vaultKnown && !webContext.contains("PASTA DO OBSIDIAN")) {
            sb.append("\n\nPASTA DO OBSIDIAN: nenhuma pasta foi escolhida ainda ")
                .append("no aplicativo (ou a conversa é temporária). Se ele perguntar ")
                .append("de acesso à pasta/notas/agentes, diga curto que falta escolher ")
                .append("a pasta em Configurações, em Salvar conversas numa pasta; ")
                .append("depois de escolhida, você lê as notas pelo aplicativo. ")
                .append("Não invente conteúdo de nota.")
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
        brainText: String = "",
        wireTail: List<JSONObject> = emptyList()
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
        // Mensagens já no formato do provedor (function calling):
        // chamadas de ferramenta do modelo e os resultados reais.
        for (extra in wireTail) messages.put(extra)
        return messages
    }

    /**
     * Converte as declarações de ferramentas do aplicativo (formato
     * do Gemini Live, tipos em MAIÚSCULA) para o formato de
     * function calling compatível com OpenAI (tools:[{type:"function"...}]),
     * que todos os provedores do app aceitam no /chat/completions.
     */
    fun openAiTools(declarations: JSONArray): JSONArray {
        val out = JSONArray()
        for (i in 0 until declarations.length()) {
            val decl = declarations.optJSONObject(i) ?: continue
            val name = strOf(decl, "name")
            if (name.isBlank()) continue
            val params = lowerSchema(
                decl.optJSONObject("parameters") ?: JSONObject()
            )
            if (!params.has("type")) params.put("type", "object")
            if (!params.has("properties")) params.put("properties", JSONObject())
            val fn = JSONObject()
                .put("name", name)
                .put("description", strOf(decl, "description"))
                .put("parameters", params)
            out.put(JSONObject().put("type", "function").put("function", fn))
        }
        return out
    }

    /** Tipos em minúscula e só os campos de esquema que os provedores aceitam. */
    private fun lowerSchema(schema: JSONObject): JSONObject {
        val out = JSONObject()
        val type = strOf(schema, "type")
        if (type.isNotBlank()) out.put("type", type.lowercase())
        val desc = strOf(schema, "description")
        if (desc.isNotBlank()) out.put("description", desc)
        schema.optJSONObject("properties")?.let { props ->
            val copy = JSONObject()
            val keys = props.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = props.optJSONObject(k)
                if (v != null) copy.put(k, lowerSchema(v))
            }
            out.put("properties", copy)
        }
        schema.optJSONArray("required")?.let { out.put("required", it) }
        schema.optJSONArray("enum")?.let { out.put("enum", it) }
        schema.optJSONObject("items")?.let {
            out.put("items", lowerSchema(it))
        }
        return out
    }

    /** Texto de um campo JSON sem confundir null com a palavra "null". */
    private fun strOf(obj: JSONObject?, key: String): String {
        if (obj == null || !obj.has(key) || obj.isNull(key)) return ""
        return obj.optString(key)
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
        history: List<ChatMessage>,
        webSearch: Boolean = false,
        folderContext: String = "",
        temperature: Float = 0.7f,
        memoryText: String = "",
        brainText: String = "",
        /** Contexto de pesquisa já feito pelo app (links da chamada, v2.3). */
        extraWebContext: String = "",
        /** Ferramentas nativas (function calling), já no formato OpenAI. */
        tools: JSONArray? = null,
        /** Mensagens extras no formato do provedor (chamadas e resultados de ferramenta). */
        wireTail: List<JSONObject> = emptyList()
    ): Flow<StreamEvent> = callbackFlow {
        // Busca na internet vale para TODOS os provedores/modelos.
        // Gemini: primeiro tenta o grounding nativo (googleSearch); se ele
        // falhar ou voltar sem fontes, cai para a busca do próprio app.
        // Qualquer outro provedor: o app pesquisa antes (DuckDuckGo/Bing,
        // sem chave) e entrega os resultados ao modelo como contexto.
        var webContext = extraWebContext
        var sourcesSuffix = "" // só aviso de falha da busca
        // Navegador ativado não é pesquisar em tudo
        // (v3.23.31): a busca automática só roda quando
        // ele pede ou a pergunta precisa de fato atual,
        // preço, notícia, link ou vídeo. Pergunta que
        // ela sabe responder vai direto ao modelo, sem
        // pesquisar e sem pedir permissão.
        val lastUserText = history.lastOrNull {
            it.role == "user"
        }?.let { effectiveText(it) }.orEmpty()
        if (webSearch && extraWebContext.isBlank() &&
            CallSearch.needsWebSearch(lastUserText)
        ) {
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
                // v3.23.40: soma ao contexto em vez de trocar —
                // trocar apagava a instrução do agente e das
                // ferramentas neste turno.
                webContext = extraWebContext +
                    "\n\n" + webResultsContext(query, results)
                // Sem lista automática de "Fontes:" no fim (pedido do usuário):
                // a IA só lista fontes se ele pedir explicitamente.
            } catch (e: Exception) {
                // Nunca ignorar em silêncio: avisa o modelo e o usuário.
                val aviso = e.message ?: "Não consegui pesquisar na internet agora."
                webContext = extraWebContext + "\n\n" +
                    "O usuário ligou a busca na internet, mas a pesquisa " +
                    "falhou agora ($aviso). Responda com o que você sabe, deixando " +
                    "claro logo no começo que a busca falhou e que a informação " +
                    "pode estar desatualizada."
                sourcesSuffix = "\n\n⚠️ Busca na internet ligada, mas a pesquisa " +
                    "falhou agora: $aviso A resposta acima pode estar desatualizada."
            }
        }
        val body = JSONObject()
            .put("model", model)
            .put("messages", buildMessagesJson(provider, model, agent, history, folderContext, webContext, memoryText, brainText, wireTail))
            .put("temperature", temperature.toDouble().coerceIn(0.0, 2.0))
            .put("stream", true)
            .apply {
                if (tools != null && tools.length() > 0) {
                    put("tools", tools)
                    put("tool_choice", "auto")
                }
            }
            .toString()

        val request = Request.Builder()
            .url(provider.chatCompletionsUrl(accountId))
            .apply {
                // Sem chave (Kilo/Pollinations/OVHcloud) não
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
                    trySend(StreamEvent.Error("Não consegui conectar no ${provider.name}. Verifique sua internet e tente de novo. (${e.message ?: "erro de rede"})"))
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
                    // Acumulador das chamadas de ferramenta que chegam
                    // em pedaços (índice -> id/nome/argumentos).
                    val toolAcc = sortedMapOf<Int, ToolAcc>()
                    // v3.23.50: raciocínio entre <think> fica fora da resposta.
                    val think = ThinkFilter()
                    try {
                        val contentType = resp.header("Content-Type").orEmpty()
                        if (!contentType.contains("event-stream")) {
                            // Alguns provedores ignoram stream=true e devolvem
                            // um JSON único: trata igual (texto e ferramentas).
                            val raw = try { source.readUtf8().orEmpty() } catch (_: Exception) { "" }
                            if (raw.isNotBlank()) {
                                StreamGuard.errorInLine(raw)?.let { throw ProviderStreamError(it.first, it.second) }
                                val text = absorbChunk(raw, full, toolAcc, think)
                                if (text.isNotEmpty()) trySend(StreamEvent.Delta(text))
                            }
                        } else {
                            while (!source.exhausted()) {
                                val line = source.readUtf8Line() ?: break
                                val trimmed = line.trim()
                                if (!trimmed.startsWith("data:")) {
                                    // v3.23.50: erro mandado como JSON puro no meio da resposta.
                                    StreamGuard.errorInLine(trimmed)?.let { throw ProviderStreamError(it.first, it.second) }
                                    continue
                                }
                                val data = trimmed.removePrefix("data:").trim()
                                if (data == "[DONE]") break
                                val text = absorbChunk(data, full, toolAcc, think)
                                if (text.isNotEmpty()) {
                                    trySend(StreamEvent.Delta(text))
                                }
                            }
                        }
                        think.finish().takeIf { it.isNotEmpty() }?.let { rest ->
                            full.append(rest)
                            trySend(StreamEvent.Delta(rest))
                        }
                        val calls = toolAcc.values.map { acc ->
                            ToolCall(
                                id = acc.id.ifBlank { "call_${acc.index}" },
                                name = acc.name,
                                arguments = acc.args.toString().ifBlank { "{}" },
                                thoughtSignature = acc.thoughtSignature,
                                signatureField = acc.signatureField
                            )
                        }.filter { it.name.isNotBlank() }
                        if (calls.isNotEmpty()) {
                            trySend(StreamEvent.ToolCalls(calls))
                            if (full.isEmpty()) {
                                trySend(StreamEvent.Done(""))
                            } else {
                                trySend(StreamEvent.Done(full.toString() + sourcesSuffix))
                            }
                        } else if (full.isEmpty()) {
                            trySend(
                                StreamEvent.Error(
                                    "O ${provider.name} não devolveu texto. Confira o modelo escolhido ou tente outro."
                                )
                            )
                        } else {
                            if (sourcesSuffix.isNotEmpty()) trySend(StreamEvent.Delta(sourcesSuffix))
                            trySend(StreamEvent.Done(full.toString() + sourcesSuffix))
                        }
                    } catch (e: ProviderStreamError) {
                        // v3.23.50: erro do provedor no meio da resposta
                        // vira erro com o código dele (429/5xx tentam de novo).
                        if (!call.isCanceled()) {
                            trySend(StreamEvent.Error(StreamGuard.errorText(provider.name, e.code, e.detail), e.code))
                        }
                    } catch (e: Exception) {
                        // v3.23.50: conexão cortada no meio (rede trocou,
                        // app em segundo plano) é erro de conexão mesmo com
                        // texto pela metade: o app tenta de novo em vez de
                        // mostrar a resposta cortada como se fosse o fim.
                        if (!call.isCanceled()) {
                            trySend(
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
    fun webResultsContext(
        query: String,
        results: List<WebResult>,
        spokenCall: Boolean = false
    ): String {
        val sb = StringBuilder()
        sb.append(
            if (spokenCall) {
                "O usuário pediu numa chamada de voz para pesquisar e o " +
                    "aplicativo acabou de pesquisar na web por \""
            } else {
                "O usuário ligou a busca na internet e o aplicativo acabou de " +
                    "pesquisar na web por \""
            }
        ).append(query).append("\". ")
            .append("Use os resultados atuais abaixo para responder. ")
            .append("NÃO diga que você não tem acesso à internet nem que seu ")
            .append("conhecimento vai só até certa data: os resultados abaixo são ")
            .append("a sua fonte atual. Você pode mencionar uma fonte no meio do ")
            .append("texto se for relevante, mas NÃO crie lista nem bloco de ")
            .append("\"Fontes:\" no fim da resposta, a não ser que o usuário ")
            .append("peça as fontes explicitamente. ")
            .append("Se os resultados não responderem à pergunta, diga isso com base neles. ")
        if (spokenCall) {
            sb.append(
                "Os links encontrados já foram colocados na conversa pelo " +
                    "aplicativo (vídeo do YouTube vira player e site vira " +
                    "cartão de prévia): responda FALANDO sobre o que achou, " +
                    "cite os títulos pelo nome e NÃO leia nem repita as URLs " +
                    "na resposta.\n\n"
            )
        } else {
            sb.append("\n\n")
        }
            .append("Resultados da busca:\n")
        results.forEachIndexed { i, r ->
            sb.append("[").append(i + 1).append("] ").append(r.title).append("\n")
                .append(r.url).append("\n")
            if (r.snippet.isNotBlank()) sb.append(r.snippet.take(400)).append("\n")
            sb.append("\n")
        }
        return sb.toString().trim()
    }

    private class ToolAcc(val index: Int) {
        var id: String = ""
        var name: String = ""
        val args = StringBuilder()
        var thoughtSignature: String = ""
        var signatureField: String = ""
    }

    /**
     * Lê a assinatura de raciocínio (thought_signature) de um pedaço de
     * tool_call, no formato que o provedor usou. Devolve (assinatura, campo)
     * ou ("", "") quando não veio nenhuma — nesse caso não inventamos nada.
     */
    private fun signatureOf(item: JSONObject): Pair<String, String> {
        val extra = item.optJSONObject("extra_content")
        if (extra != null) {
            val google = extra.optJSONObject("google") ?: extra
            val sig = strOf(google, "thought_signature")
                .ifBlank { strOf(google, "thoughtSignature") }
            if (sig.isNotBlank()) return sig to "extra_content"
        }
        val native = strOf(item, "thoughtSignature")
        if (native.isNotBlank()) return native to "thoughtSignature"
        val snake = strOf(item, "thought_signature")
        if (snake.isNotBlank()) return snake to "thought_signature"
        return "" to ""
    }

    /**
     * Lê 1 pedaço (SSE "data:" ou JSON inteiro) e acumula texto e
     * chamadas de ferramenta. Devolve o texto novo deste pedaço.
     */
    private fun absorbChunk(
        data: String,
        full: StringBuilder,
        toolAcc: MutableMap<Int, ToolAcc>,
        think: ThinkFilter? = null
    ): String {
        val obj = try { JSONObject(data) } catch (_: Exception) { return "" }
        StreamGuard.errorIn(obj)?.let { throw ProviderStreamError(it.first, it.second) }
        val choices = obj.optJSONArray("choices") ?: return ""
        if (choices.length() == 0) return ""
        val first = choices.optJSONObject(0) ?: return ""
        // Alguns provedores mandam message em vez de delta.
        val delta = first.optJSONObject("delta")
            ?: first.optJSONObject("message")
            ?: return ""
        val raw = strOf(delta, "content")
        val text = if (think != null) think.feed(raw) else raw
        if (text.isNotEmpty()) full.append(text)
        val calls = delta.optJSONArray("tool_calls")
        if (calls != null) {
            // A assinatura pode vir no próprio item ou, em alguns
            // provedores, solta no delta quando há uma única chamada.
            val deltaSig = signatureOf(delta)
            for (i in 0 until calls.length()) {
                val item = calls.optJSONObject(i) ?: continue
                val index = if (item.has("index")) item.optInt("index", i) else i
                val acc = toolAcc.getOrPut(index) { ToolAcc(index) }
                val id = strOf(item, "id")
                if (id.isNotBlank() && acc.id.isBlank()) acc.id = id
                val fn = item.optJSONObject("function")
                val name = strOf(fn, "name")
                if (name.isNotBlank() && acc.name.isBlank()) acc.name = name
                val argsPart = strOf(fn, "arguments")
                if (argsPart.isNotEmpty()) acc.args.append(argsPart)
                if (acc.thoughtSignature.isBlank()) {
                    var (sig, field) = signatureOf(item)
                    if (sig.isBlank() && calls.length() == 1 &&
                        deltaSig.first.isNotBlank()
                    ) {
                        sig = deltaSig.first
                        field = deltaSig.second
                    }
                    if (sig.isNotBlank()) {
                        acc.thoughtSignature = sig
                        acc.signatureField = field
                    }
                }
            }
        }
        return text
    }

    /**
     * Chat do Gemini com busca no Google (grounding) pelo endpoint nativo
     * generateContent + tools:[{googleSearch:{}}]. Devolve o texto e se
     * houve grounding (groundingChunks), SEM anexar lista de fontes no fim
     * (pedido do usuário: só se ele pedir). Sem streaming.
     *
     * v3.23.35: aqui só vai a busca do Google (googleSearch), sem
     * functionDeclarations e sem histórico de chamada de ferramenta; é
     * uma chamada única, então o Gemini não pede thought_signature. A
     * assinatura só é exigida quando há functionCall no histórico, que
     * é o caminho do streamChat (tools + wireTail), já tratado lá.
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


    /** Erro HTTP de uma chamada bloqueante, com o código para o 429. */
    class ChatHttpException(val code: Int, message: String) :
        Exception(message)

    /**
     * Chamada bloqueante sem streaming (Lista 3, item 5: subchamada ao
     * agente da equipe). Mesma montagem de mensagens/instrução do
     * [streamChat], sem busca na internet. Lança [ChatHttpException]
     * com erro em português; quem chama decide a troca automática.
     */
    fun completeChat(
        provider: Provider,
        apiKey: String,
        accountId: String?,
        model: String,
        agent: AgentType?,
        history: List<ChatMessage>,
        temperature: Float = 0.7f,
        memoryText: String = "",
        brainText: String = ""
    ): String {
        val body = JSONObject()
            .put("model", model)
            .put(
                "messages",
                buildMessagesJson(
                    provider, model, agent, history,
                    "", "", memoryText, brainText
                )
            )
            .put("temperature", temperature.toDouble().coerceIn(0.0, 2.0))
            .put("stream", false)
            .toString()
        val request = Request.Builder()
            .url(provider.chatCompletionsUrl(accountId))
            .apply {
                if (apiKey.isNotBlank()) {
                    header("Authorization", "Bearer $apiKey")
                }
            }
            .header("Content-Type", "application/json")
            .apply {
                if (provider.id == "openrouter") header("X-Title", "Chat")
            }
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw ChatHttpException(
                    resp.code, friendlyError(provider, resp.code, raw)
                )
            }
            val message = JSONObject(raw)
                .optJSONArray("choices")?.optJSONObject(0)
                ?.optJSONObject("message")
            val content = message?.opt("content")
            val text = when (content) {
                is String -> content
                is JSONArray -> buildString {
                    for (i in 0 until content.length()) {
                        val part = content.optJSONObject(i) ?: continue
                        append(part.optString("text"))
                    }
                }
                else -> ""
            }
            if (text.isBlank()) {
                throw ChatHttpException(
                    0,
                    "O ${provider.name} não devolveu texto para o agente."
                )
            }
            return text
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
