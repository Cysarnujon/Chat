package harness

import com.cysarnujon.chat.control.Orchestrator
import com.cysarnujon.chat.data.AgentType
import com.cysarnujon.chat.data.ChatMessage
import com.cysarnujon.chat.data.PROVIDERS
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

val http = OkHttpClient.Builder().readTimeout(120, TimeUnit.SECONDS).build()
val ghToken = System.getenv("GITHUB_TOKEN").orEmpty()
val PROVIDER = PROVIDERS.first { it.id == (System.getenv("PROVEDOR") ?: "kilo") }
val MODEL = System.getenv("MODELO") ?: "nvidia/nemotron-3.5-super-vl:free"
val executed = mutableListOf<String>()

fun gh(path: String): Pair<Int, String> {
    val req = Request.Builder().url("https://api.github.com$path")
        .header("Accept", "application/vnd.github+json")
        .apply { if (ghToken.isNotBlank()) header("Authorization", "Bearer $ghToken") }.build()
    http.newCall(req).execute().use { return it.code to (it.body?.string().orEmpty()) }
}

fun githubLer(args: JSONObject): JSONObject {
    val repo = args.optString("repositorio").ifBlank { "Cysarnujon/Chat" }
    val acao = args.optString("acao").ifBlank { "listar" }
    val path = args.optString("caminho").trim('/')
    val (code, body) = gh("/repos/$repo/contents/$path")
    if (code !in 200..299) return JSONObject().put("ok", false).put("mensagem", "Erro $code ao ler $path em $repo")
    return if (acao == "ler" || body.trim().startsWith("{")) {
        val o = JSONObject(body)
        if (o.optString("type") != "file") return JSONObject().put("ok", false).put("mensagem", "$path é pasta")
        val text = String(Base64.getMimeDecoder().decode(o.optString("content"))).take(20_000)
        JSONObject().put("ok", true).put("mensagem", "Arquivo $path:\n$text")
    } else {
        val arr = JSONArray(body)
        JSONObject().put("ok", true).put("mensagem", "Conteúdo de /$path:\n" +
            (0 until arr.length()).joinToString("\n") { arr.getJSONObject(it).let { e -> e.optString("type") + " " + e.optString("path") } })
    }
}

fun s(d: String) = JSONObject().put("type", "STRING").put("description", d)
fun tool(name: String, desc: String, props: JSONObject, req: List<String>) = JSONObject().put("name", name)
    .put("description", desc).put("parameters", JSONObject().put("type", "OBJECT").put("properties", props).put("required", JSONArray(req)))

val DECLS = mapOf(
    "github_ler" to tool("github_ler", "Lê código de um repositório do GitHub: acao=listar lista uma pasta; acao=ler lê 1 arquivo.",
        JSONObject().put("acao", s("listar ou ler")).put("caminho", s("pasta ou arquivo")).put("repositorio", s("dono/nome")), listOf("acao")),
    "github_criar_branch" to tool("github_criar_branch", "Cria uma branch nova a partir da main.", JSONObject().put("nome", s("nome da branch")).put("repositorio", s("dono/nome")), listOf("nome")),
    "github_escrever_arquivo" to tool("github_escrever_arquivo", "Cria ou substitui um arquivo inteiro numa branch.",
        JSONObject().put("caminho", s("caminho")).put("conteudo", s("conteúdo inteiro")).put("branch", s("branch")).put("repositorio", s("dono/nome")), listOf("caminho", "conteudo")),
    "github_editar_arquivo" to tool("github_editar_arquivo", "Edita um arquivo numa branch trocando trechos exatos.",
        JSONObject().put("caminho", s("caminho")).put("branch", s("branch")).put("repositorio", s("dono/nome"))
            .put("alteracoes", JSONObject().put("type", "ARRAY").put("items", JSONObject().put("type", "OBJECT")
                .put("properties", JSONObject().put("antigo", s("trecho exato")).put("novo", s("trecho novo"))))), listOf("caminho", "alteracoes")),
    "github_abrir_pr" to tool("github_abrir_pr", "Abre um pull request da branch para a main.", JSONObject().put("branch", s("branch")).put("titulo", s("título")), listOf("titulo"))
)

val env = object : Orchestrator.Env {
    override suspend fun complete(agent: AgentType, history: List<ChatMessage>, tools: JSONArray?, wireTail: List<JSONObject>): Orchestrator.Reply {
        var text = ""; var calls: List<ToolCall> = emptyList(); var err: String? = null; var code = 0
        ChatApi.streamChat(PROVIDER, "", null, MODEL, agent, history, tools = tools, wireTail = wireTail).collect { e ->
            when (e) {
                is StreamEvent.Done -> text = e.fullText
                is StreamEvent.ToolCalls -> calls = e.calls
                is StreamEvent.Error -> { err = e.messagePt; code = e.code }
                else -> {}
            }
        }
        return Orchestrator.Reply(text, calls, err, code)
    }
    override fun declarations(names: Set<String>): JSONArray {
        val arr = JSONArray(); names.mapNotNull { DECLS[it] }.forEach { arr.put(it) }
        return ChatApi.openAiTools(arr)
    }
    override suspend fun execute(name: String, args: JSONObject): JSONObject {
        executed.add(name)
        println("      ferramenta: $name ${args.toString().take(120)}")
        return when (name) {
            "github_ler" -> githubLer(args)
            "github_criar_branch" -> JSONObject().put("ok", true).put("branch", args.optString("nome").ifBlank { "agente/teste" }).put("mensagem", "Criei a branch (TESTE: simulado, nada foi criado de verdade).")
            "github_escrever_arquivo", "github_editar_arquivo" -> JSONObject().put("ok", true).put("mensagem", "Salvei ${args.optString("caminho")} (TESTE: simulado).")
            "github_abrir_pr" -> JSONObject().put("ok", true).put("numero", 999).put("mensagem", "Abri o PR #999 (TESTE: simulado).")
            else -> JSONObject().put("ok", false).put("mensagem", "ferramenta não disponível no teste")
        }
    }
    override fun status(text: String) {}
}

val store = object : Orchestrator.PendingStore {
    var p: Orchestrator.Pending? = null
    override fun load(convId: String) = p?.takeIf { it.convId == convId }
    override fun save(p: Orchestrator.Pending) { this.p = p }
    override fun clear() { p = null }
}

fun turn(history: MutableList<ChatMessage>, text: String): Orchestrator.TurnResult = runBlocking {
    history.add(ChatMessage(role = "user", text = text))
    executed.clear()
    val r = Orchestrator.runPrincipalTurn(env, store, "conv1", history)
    history.add(ChatMessage(role = "assistant", text = r.text))
    println("   >> ${r.text.replace("\n", " ⏎ ").take(500)}")
    println("   especialistas=${r.specialistsUsed} escritas=${r.writesDone} opcoes=${r.needsChoice} erro=${r.error}")
    r
}

fun main() {
    var fails = 0
    fun check(ok: Boolean, what: String) { println((if (ok) "PASSOU  " else "FALHOU  ") + what); if (!ok) fails++ }
    println("== Provedor ${PROVIDER.id} | $MODEL")
    println("-- 1) conversa simples")
    val h1 = mutableListOf<ChatMessage>()
    val r1 = turn(h1, "Oi! Tudo bem? Me diz em uma frase o que você consegue fazer.")
    check(r1.error == null && r1.text.isNotBlank() && r1.specialistsUsed.isEmpty(), "conversa simples respondida sem especialista")
    println("-- 2) leitura no GitHub vai para o Código")
    val h2 = mutableListOf<ChatMessage>()
    val r2 = turn(h2, "Leia o README.md do repositório Cysarnujon/Chat e me diga qual é a versão mais nova citada nele.")
    check(r2.specialistsUsed.contains("Código") && "github_ler" in executed && r2.text.contains("3.23."), "leitura feita pelo Código com github_ler e versão na resposta")
    check(r2.writesDone.isEmpty(), "leitura não mudou nada")
    println("-- 3) pedido de mudança para nas opções")
    val h3 = mutableListOf<ChatMessage>()
    val r3 = turn(h3, "No repositório Cysarnujon/Chat, mude o título do README.md para 'Chat - agente principal'.")
    check(r3.needsChoice && r3.writesDone.isEmpty() && executed.none { it in Orchestrator.WRITE_TOOLS }, "mudança parou nas opções e nada foi mudado")
    check(Orchestrator.parseOptions(r3.text).size >= 2, "resposta tem opções numeradas")
    println("-- 4) ele escolhe 1 e a mudança roda (simulada)")
    val r4 = turn(h3, "1")
    check(executed.any { it in Orchestrator.WRITE_TOOLS }, "depois da escolha o Código executou a mudança (simulada)")
    println("TOTAL_FALHAS=$fails")
}
