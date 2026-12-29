package harness

import com.cysarnujon.chat.control.AgentContext
import com.cysarnujon.chat.data.AGENTS
import com.cysarnujon.chat.data.ChatMessage
import com.cysarnujon.chat.data.PROVIDERS
import com.cysarnujon.chat.data.Provider
import com.cysarnujon.chat.net.ChatApi
import com.cysarnujon.chat.net.StreamEvent
import com.cysarnujon.chat.net.ToolCall
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.Base64
import java.util.concurrent.TimeUnit

/**
 * Teste de ponta a ponta do motor do agente, fora do Android:
 * usa o ChatApi de verdade (streaming, tool calls, wireTail) e uma
 * ferramenta github_ler que lê o repositório público pela API.
 */
val http = OkHttpClient.Builder().readTimeout(120, TimeUnit.SECONDS).build()
val ghToken = System.getenv("GITHUB_TOKEN").orEmpty()

fun gh(path: String): Pair<Int, String> {
    val req = Request.Builder().url("https://api.github.com$path")
        .header("Accept", "application/vnd.github+json")
        .apply { if (ghToken.isNotBlank()) header("Authorization", "Bearer $ghToken") }
        .build()
    http.newCall(req).execute().use { return it.code to (it.body?.string().orEmpty()) }
}

fun githubLer(args: JSONObject): JSONObject {
    val repo = args.optString("repositorio").ifBlank { "Cysarnujon/Chat" }
    val acao = args.optString("acao").ifBlank { "listar" }
    val path = args.optString("caminho").trim('/')
    val (code, body) = gh("/repos/$repo/contents/$path")
    if (code !in 200..299) return JSONObject().put("ok", false)
        .put("mensagem", "Erro $code ao ler $path em $repo")
    return if (acao == "ler" || body.trim().startsWith("{")) {
        val o = JSONObject(body)
        if (o.optString("type") != "file") return JSONObject().put("ok", false).put("mensagem", "$path é pasta")
        val text = String(Base64.getMimeDecoder().decode(o.optString("content")))
        val page = text.take(20_000)
        JSONObject().put("ok", true).put("mensagem", "Arquivo $path:\n$page").put("detalhe", page)
            .put("origem", "Veio do GitHub, repositório $repo.")
    } else {
        val arr = JSONArray(body)
        val names = (0 until arr.length()).joinToString("\n") {
            val e = arr.getJSONObject(it); e.optString("type") + " " + e.optString("path")
        }
        JSONObject().put("ok", true).put("mensagem", "Conteúdo de /$path:\n$names")
    }
}

fun decls(): JSONArray = JSONArray().put(
    JSONObject().put("name", "github_ler")
        .put("description", "Lê código de um repositório do GitHub (padrão Cysarnujon/Chat), só leitura: acao=listar lista arquivos de uma pasta; acao=ler lê 1 arquivo.")
        .put("parameters", JSONObject().put("type", "OBJECT")
            .put("properties", JSONObject()
                .put("acao", JSONObject().put("type", "STRING").put("description", "listar ou ler"))
                .put("caminho", JSONObject().put("type", "STRING").put("description", "Pasta ou arquivo"))
                .put("repositorio", JSONObject().put("type", "STRING").put("description", "dono/nome")))
            .put("required", JSONArray().put("acao")))
)

data class Outcome(val ok: Boolean, val toolCalls: Int, val note: String)

val TASK = System.getenv("TAREFA") ?: "Leia o arquivo app/build.gradle.kts do repositório Cysarnujon/Chat e me diga qual é o versionName."
val EXPECT = System.getenv("ESPERADO") ?: "3.23."

fun runTask(p: Provider, model: String, key: String): Outcome = runBlocking {
    val tools = ChatApi.openAiTools(decls())
    val agent = AGENTS.first { it.id == "codigo" }
    val history = listOf(ChatMessage(role = "user",
        text = TASK))
    val tail = mutableListOf<JSONObject>()
    var toolCalls = 0
    for (step in 1..8) {
        AgentContext.compactWireTail(tail)
        var text = ""; var calls: List<ToolCall> = emptyList(); var err: String? = null; var code = 0
        ChatApi.streamChat(p, key, null, model, agent, history, tools = tools, wireTail = tail,
            extraWebContext = "FERRAMENTAS: você tem ferramentas pelo nome (function calling). Execute já.")
            .collect { e ->
                when (e) {
                    is StreamEvent.Done -> text = e.fullText
                    is StreamEvent.ToolCalls -> calls = e.calls
                    is StreamEvent.Error -> { err = e.messagePt; code = e.code }
                    else -> {}
                }
            }
        if (err != null) return@runBlocking Outcome(false, toolCalls, "erro $code: ${err!!.replace("\n", " ").take(200)}")
        if (calls.isEmpty()) {
            val ok = toolCalls > 1 && text.contains(EXPECT) || (toolCalls > 0 && EXPECT == "3.23." && text.contains(EXPECT))
            return@runBlocking Outcome(ok, toolCalls, "resposta: " + text.replace("\n", " ").take(160))
        }
        val tc = JSONArray()
        calls.forEach { c ->
            tc.put(JSONObject().put("id", c.id).put("type", "function")
                .put("function", JSONObject().put("name", c.name).put("arguments", c.arguments.ifBlank { "{}" })))
        }
        tail.add(JSONObject().put("role", "assistant").put("content", if (text.isBlank()) JSONObject.NULL else text).put("tool_calls", tc))
        for (c in calls) {
            toolCalls++
            val args = AgentContext.parseArgs(c.arguments)
            val res = if (args == null) AgentContext.badArgsResult(c.name, c.arguments)
                else if (c.name == "github_ler") githubLer(args)
                else JSONObject().put("ok", false).put("mensagem", "ferramenta desconhecida")
            println("    passo $step: ${c.name} ${c.arguments.take(120)} -> ok=${res.optBoolean("ok")}")
            tail.add(JSONObject().put("role", "tool").put("tool_call_id", c.id).put("content", AgentContext.modelContent(res)))
        }
    }
    Outcome(false, toolCalls, "não terminou em 8 passos")
}

fun listModels(p: Provider, key: String): Set<String>? {
    val url = p.chatCompletionsUrl(null).removeSuffix("/chat/completions") + "/models"
    return try {
        val req = Request.Builder().url(url).apply { if (key.isNotBlank()) header("Authorization", "Bearer $key") }.build()
        http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) return null
            val body = r.body?.string().orEmpty()
            val arr = try { JSONObject(body).optJSONArray("data") } catch (_: Exception) { JSONArray(body) } ?: return null
            (0 until arr.length()).mapNotNull { i ->
                arr.optJSONObject(i)?.let { it.optString("id").ifBlank { it.optString("name") } } ?: arr.optString(i)
            }.toSet()
        }
    } catch (e: Exception) { null }
}

fun main(argv: Array<String>) {
    val only = argv.toSet()
    println("== Catálogo do app x lista de modelos dos provedores")
    if (System.getenv("PULAR_CATALOGO") == null) for (p in PROVIDERS) {
        val key = System.getenv("KEY_" + p.id.uppercase()).orEmpty()
        val live = listModels(p, key)
        if (live == null) { println("${p.id}: lista de modelos indisponível sem chave"); continue }
        for (m in p.models) println("${p.id} | $m | " + if (m in live) "existe" else "NÃO LISTADO")
    }
    println("== Tarefa com ferramenta (ler versionName do repositório)")
    for (p in PROVIDERS) {
        val key = System.getenv("KEY_" + p.id.uppercase()).orEmpty()
        if (p.needsKey && key.isBlank()) continue
        if (only.isNotEmpty() && p.id !in only) continue
        val wantedModels = System.getenv("MODELOS")?.split(",")?.map { it.trim() }
        for (m in p.models) {
            if (wantedModels != null && m !in wantedModels) continue
            println("-- ${p.id} | $m")
            val o = try { runTask(p, m, key) } catch (e: Exception) { Outcome(false, 0, "exceção: ${e.message}") }
            println("RESULTADO | ${p.id} | $m | ${if (o.ok) "FUNCIONOU" else "FALHOU"} | ferramentas=${o.toolCalls} | ${o.note}")
            Thread.sleep(3_000)
        }
    }
}
