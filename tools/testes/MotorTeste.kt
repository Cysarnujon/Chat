package testes

import com.cysarnujon.chat.control.Orchestrator
import com.cysarnujon.chat.data.ChatMessage
import com.cysarnujon.chat.data.Provider
import com.cysarnujon.chat.net.ChatApi
import com.cysarnujon.chat.net.ChatRetry
import com.cysarnujon.chat.net.StreamEvent
import com.cysarnujon.chat.net.StreamGuard
import com.cysarnujon.chat.net.ThinkFilter
import com.cysarnujon.chat.net.ToolCall
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.json.JSONArray
import org.json.JSONObject

/**
 * Testes do motor da v3.23.50 (motor do chatcode), fora do Android:
 * resposta cortada no meio, erro dentro da resposta, raciocínio entre
 * <think>, opções em botões e chamada repetida que já falhou.
 */
var falhasM = 0
var totalM = 0
fun ok(nome: String, cond: Boolean, detalhe: String = "") {
    totalM++
    if (cond) println("ok   $nome") else { falhasM++; println("FALHOU $nome $detalhe") }
}

fun sse(vararg pieces: String): String = buildString {
    for (p in pieces) {
        append("data: ")
        append(JSONObject().put("choices", JSONArray().put(JSONObject().put("delta", JSONObject().put("content", p)))))
        append("\n\n")
    }
}

fun provedor(url: String) = Provider(
    id = "teste", name = "Teste", description = "", keyUrl = "", keyLabel = "",
    baseUrl = url.trimEnd('/'), supportsVision = false, models = listOf("m"), needsKey = false
)

fun rodar(server: MockWebServer): List<StreamEvent> = runBlocking {
    withTimeout(20_000) {
        ChatApi.streamChat(
            provedor(server.url("/v1").toString()), "", null, "m", null,
            listOf(ChatMessage(role = "user", text = "oi"))
        ).toList()
    }
}

fun main() {
    // 1) ThinkFilter: raciocínio fora da resposta, mesmo com a marca quebrada.
    run {
        val f = ThinkFilter()
        val out = listOf("<thi", "nk>pensando ", "muito</th", "ink>\nOlá", ", tudo bem?").joinToString("") { f.feed(it) } + f.finish()
        ok("think: só a resposta", out == "Olá, tudo bem?", out)
        ok("think: guarda o raciocínio", f.thought.toString() == "pensando muito", f.thought.toString())
        val g = ThinkFilter()
        val semThink = listOf("Resposta ", "normal < 3 e > 1").joinToString("") { g.feed(it) } + g.finish()
        ok("think: texto sem marca passa igual", semThink == "Resposta normal < 3 e > 1", semThink)
    }

    // 2) StreamGuard: erro dentro da resposta.
    run {
        val e = StreamGuard.errorIn(JSONObject("""{"error":{"message":"Rate limit exceeded","code":429}}"""))
        ok("erro no stream: código 429", e?.first == 429, e.toString())
        ok("erro no stream: mensagem", e?.second == "Rate limit exceeded", e.toString())
        ok("erro no stream: sem erro", StreamGuard.errorIn(JSONObject("""{"choices":[],"error":null}""")) == null)
        ok("erro no stream: linha solta", StreamGuard.errorInLine("""{"error":"overloaded"}""")?.first == 500)
        ok("erro 429 tenta de novo", ChatRetry.isTransient(429, "x"))
    }

    // 3) ChatApi.streamChat com servidor de mentira.
    run {
        val server = MockWebServer()
        // a) resposta normal com <think>
        server.enqueue(
            MockResponse().setHeader("Content-Type", "text/event-stream")
                .setBody(sse("<think>hmm</think>", "Oi", "! Tudo certo.") + "data: [DONE]\n\n")
        )
        // b) erro dentro da resposta depois de um pedaço
        server.enqueue(
            MockResponse().setHeader("Content-Type", "text/event-stream")
                .setBody(sse("Começo") + "data: {\"error\":{\"message\":\"Provider overloaded\",\"code\":503}}\n\n")
        )
        // c) conexão cortada no meio com texto pela metade
        server.enqueue(
            MockResponse().setHeader("Content-Type", "text/event-stream")
                .setBody(sse("Resposta ", "pela ", "metade ") + sse("x".repeat(20000)).repeat(5))
                .setSocketPolicy(SocketPolicy.DISCONNECT_DURING_RESPONSE_BODY)
        )
        server.start()

        val a = rodar(server)
        val doneA = a.filterIsInstance<StreamEvent.Done>().firstOrNull()
        ok("stream normal termina", doneA != null, a.toString().take(300))
        ok("stream normal sem <think>", doneA?.fullText == "Oi! Tudo certo.", doneA?.fullText.orEmpty())

        val b = rodar(server)
        val errB = b.filterIsInstance<StreamEvent.Error>().firstOrNull()
        ok("erro no meio vira erro", errB != null && b.none { it is StreamEvent.Done }, b.toString().take(300))
        ok("erro no meio tem código 503", errB?.code == 503, errB.toString())
        ok("erro 503 tenta de novo", errB != null && ChatRetry.isTransient(errB.code, errB.messagePt))

        val c = rodar(server)
        val errC = c.filterIsInstance<StreamEvent.Error>().firstOrNull()
        ok("corte no meio não vira pronta", c.none { it is StreamEvent.Done }, c.map { it::class.simpleName }.toString())
        ok("corte no meio vira erro de conexão", errC != null && ChatRetry.isTransient(errC.code, errC.messagePt), errC.toString())
        server.shutdown()
    }

    // 4) Opções em botões.
    run {
        val texto = "O especialista vai mudar o README.\n\n" + Orchestrator.CHOICE_HEADER +
            "\n1. Fazer a mudança: trocar o título\n2. Só me mostrar o que mudaria, sem mudar nada\n3. Não fazer nada agora\n\n" +
            "Toque numa opção ou responda com o número. Nada foi mudado ainda."
        val b = Orchestrator.choiceButtons(texto, createdAt = 1_000L, now = 2_000L)
        ok("botões: 3 opções", b.size == 3, b.toString())
        ok("botões: texto da primeira", b.firstOrNull() == "Fazer a mudança: trocar o título", b.toString())
        ok("botões: vencida depois de 2h", Orchestrator.choiceButtons(texto, 1_000L, 1_000L + Orchestrator.PENDING_MAX_AGE_MS + 1).isEmpty())
        ok("botões: resposta comum sem botão", Orchestrator.choiceButtons("1. um\n2. dois").isEmpty())
        ok("escolha 1", Orchestrator.chosenOption("1", 3) == 1)
    }

    // 5) Especialista: chamada repetida que já falhou não roda de novo.
    run {
        var execucoes = 0
        var rodada = 0
        val env = object : Orchestrator.Env {
            override suspend fun complete(
                agent: com.cysarnujon.chat.data.AgentType,
                history: List<ChatMessage>,
                tools: JSONArray?,
                wireTail: List<JSONObject>
            ): Orchestrator.Reply {
                rodada++
                return if (rodada <= 2) Orchestrator.Reply(
                    "", listOf(ToolCall("c$rodada", "github_ler", "{\"acao\":\"ler\",\"caminho\":\"NAO_EXISTE.md\"}")), null, 0
                ) else Orchestrator.Reply("Não achei o arquivo NAO_EXISTE.md.", emptyList(), null, 0)
            }
            override fun declarations(names: Set<String>) = JSONArray()
            override suspend fun execute(name: String, args: JSONObject): JSONObject {
                execucoes++
                return JSONObject().put("ok", false).put("mensagem", "Arquivo não encontrado (404).")
            }
            override fun status(text: String) {}
        }
        val spec = Orchestrator.specialist("codigo")!!
        val r = runBlocking { Orchestrator.runSpecialist(env, spec, "Leia NAO_EXISTE.md", emptyList(), writeApproved = false) }
        ok("falha repetida roda só 1 vez", execucoes == 1, "execuções=$execucoes")
        ok("especialista termina com o motivo", r.text.contains("NAO_EXISTE"), r.text)

        // Mudança sem escolha não executa.
        var escritas = 0
        var r2 = 0
        val env2 = object : Orchestrator.Env {
            override suspend fun complete(
                agent: com.cysarnujon.chat.data.AgentType, history: List<ChatMessage>, tools: JSONArray?, wireTail: List<JSONObject>
            ): Orchestrator.Reply {
                r2++
                return if (r2 == 1) Orchestrator.Reply("", listOf(ToolCall("w1", "github_criar_branch", "{\"nome\":\"x\"}")), null, 0)
                else Orchestrator.Reply("Vou criar a branch x.", emptyList(), null, 0)
            }
            override fun declarations(names: Set<String>) = JSONArray()
            override suspend fun execute(name: String, args: JSONObject): JSONObject { escritas++; return JSONObject().put("ok", true) }
            override fun status(text: String) {}
        }
        val w = runBlocking { Orchestrator.runSpecialist(env2, spec, "Crie a branch x", emptyList(), writeApproved = false) }
        ok("mudança sem escolha não executa", escritas == 0 && w.needsChoice, "escritas=$escritas")
    }

    println("\n$totalM testes, $falhasM falhas")
    if (falhasM > 0) kotlin.system.exitProcess(1)
}
