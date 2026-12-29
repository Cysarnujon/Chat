package testes

import com.cysarnujon.chat.control.FailureCore
import com.cysarnujon.chat.control.IssueFlow
import com.cysarnujon.chat.control.LessonsCore
import org.json.JSONArray
import org.json.JSONObject

/**
 * Testes do registro de falhas (v3.23.48), fora do Android:
 * limpeza de chaves, assinatura, decisão de issue com um GitHub
 * de mentira e lições. Roda no Actions (testes-falhas.yml).
 */
var falhas = 0
var total = 0
fun check(nome: String, ok: Boolean, detalhe: String = "") {
    total++
    if (ok) println("ok   $nome") else { falhas++; println("FALHOU $nome $detalhe") }
}

fun relatorio(
    kind: String = FailureCore.SEM_FERRAMENTA,
    model: String = "nvidia/nemotron-3.5-lightning:free",
    error: String = "O modelo respondeu só com texto",
    code: Int = 0,
    tool: String = ""
) = FailureCore.Report(
    kind = kind,
    request = "Crie a aba Oi no app. Minha chave é ghp_abcdefghijklmnopqrstuvwxyz0123456789 e email fulano@exemplo.com",
    providerId = "kilo", providerName = "Kilo (sem chave)", model = model,
    appVersion = "3.23.48", steps = 2,
    tools = listOf(FailureCore.ToolStep("github_ler", true, "Conteúdo de / token=SEGREDO123456")),
    error = error, errorCode = code, failedTool = tool, time = 1_000L
)

class GitHubFalso {
    val chamadas = mutableListOf<String>()
    val issues = JSONArray()
    var proximo = 41
    var codigoCriar = 201
    fun http(m: String, path: String, body: JSONObject?): IssueFlow.Http {
        chamadas.add("$m $path")
        return when {
            m == "GET" && path.startsWith("/issues") -> IssueFlow.Http(200, issues.toString())
            m == "POST" && path == "/labels" -> IssueFlow.Http(422, "{}")
            m == "POST" && path == "/issues" -> {
                if (codigoCriar !in 200..299) return IssueFlow.Http(codigoCriar, "{}")
                val n = proximo++
                issues.put(JSONObject().put("number", n).put("body", body!!.getString("body")))
                IssueFlow.Http(201, JSONObject().put("number", n).toString())
            }
            m == "POST" && path.endsWith("/comments") -> IssueFlow.Http(201, "{}")
            else -> IssueFlow.Http(404, "{}")
        }
    }
}

fun main() {
    // ---- Limpeza ----
    val chaveSalva = "nvapi-ZZZZZZZZZZZZZZZZZZZZZZZZ12345"
    val sujo = "erro com $chaveSalva e Bearer abcdefghijklmnop123 e api_key=xyz987654321 " +
        "AIzaSyA1234567890abcdefghijklmnopqrstu gsk_abcdefghijklmnopqrstuvwx " +
        "sk-abcdefghijklmnopqrstu https://x.com/a?token=abc fone +55 11 98765-4321 data 2026-12-29 v3.23.48"
    val limpo = FailureCore.redact(sujo, listOf(chaveSalva))
    check("chave salva some", !limpo.contains(chaveSalva), limpo)
    check("bearer some", !limpo.contains("abcdefghijklmnop123"), limpo)
    check("api_key some", !limpo.contains("xyz987654321"), limpo)
    check("gemini some", !limpo.contains("AIzaSyA1234567890"), limpo)
    check("groq some", !limpo.contains("gsk_abcdef"), limpo)
    check("sk- some", !limpo.contains("sk-abcdef"), limpo)
    check("query some", !limpo.contains("token=abc"), limpo)
    check("telefone some", !limpo.contains("98765-4321"), limpo)
    check("data fica", limpo.contains("2026-12-29"), limpo)
    check("versão fica", limpo.contains("v3.23.48"), limpo)

    val r = FailureCore.sanitize(relatorio(), emptyList(), includeRequest = true)
    check("token do github some do pedido", !r.request.contains("ghp_"), r.request)
    check("email some do pedido", !r.request.contains("fulano@"), r.request)
    check("token some da ferramenta", !r.tools[0].message.contains("SEGREDO123456"), r.tools[0].message)
    val semPedido = FailureCore.sanitize(relatorio(), emptyList(), includeRequest = false)
    check("pedido desligado", semPedido.request.contains("não incluído"))
    check("nome perigoso limpo", FailureCore.safeName("modelo`; rm -rf <x>") == "modelorm-rfx",
        FailureCore.safeName("modelo`; rm -rf <x>"))

    // ---- Assinatura ----
    val a = FailureCore.signature(FailureCore.sanitize(relatorio(error = "erro 400 na linha 12"), emptyList(), true))
    val b = FailureCore.signature(FailureCore.sanitize(relatorio(error = "erro 400 na linha 99"), emptyList(), true))
    val c = FailureCore.signature(FailureCore.sanitize(relatorio(kind = FailureCore.LACO), emptyList(), true))
    check("mesma falha, mesma assinatura", a == b)
    check("tipo diferente, outra assinatura", a != c)

    // ---- Quais viram issue ----
    check("429 não abre issue", !FailureCore.isCodeIssue(relatorio(kind = FailureCore.ERRO_PROVEDOR, code = 429)))
    check("401 não abre issue", !FailureCore.isCodeIssue(relatorio(kind = FailureCore.ERRO_PROVEDOR, code = 401)))
    check("400 abre issue", FailureCore.isCodeIssue(relatorio(kind = FailureCore.ERRO_PROVEDOR, code = 400)))
    check("laço abre issue", FailureCore.isCodeIssue(relatorio(kind = FailureCore.LACO)))

    // ---- Corpo da issue ----
    val body = FailureCore.issueBody(r, a)
    check("corpo tem marcador", body.contains(FailureCore.marker(a)))
    check("corpo sem token", !body.contains("ghp_abcdef") && !body.contains("SEGREDO"))
    check("corpo tem json", body.contains("\"tipo\": \"sem_ferramenta\""))
    val json = body.substringAfter("```json\n").substringBefore("\n```")
    check("json da issue lê de volta", FailureCore.fromJson(JSONObject(json)).model == r.model)

    // ---- Fluxo com GitHub falso ----
    val gh = GitHubFalso()
    var estado = JSONObject()
    val dia = "2026-12-29"
    val (n1, nota1) = IssueFlow.run(gh::http, r, { estado }, { estado = it }, dia, 10_000L)
    check("primeira falha abre issue", n1 == 41, "$n1 $nota1")
    check("cria rótulo antes", gh.chamadas.contains("POST /labels"))
    val (n2, nota2) = IssueFlow.run(gh::http, r, { estado }, { estado = it }, dia, 20_000L)
    check("repetida logo depois só conta", n2 == 41 && !gh.chamadas.last().endsWith("/comments"), "$n2 $nota2 ${gh.chamadas}")
    val (n3, _) = IssueFlow.run(gh::http, r, { estado }, { estado = it }, dia, 20_000L + FailureCore.COMMENT_INTERVAL_MS)
    check("repetida 12h depois comenta", n3 == 41 && gh.chamadas.last() == "POST /issues/41/comments", gh.chamadas.toString())
    check("conta vezes", FailureCore.timesSeen(estado, FailureCore.signature(r)) == 3, estado.toString())

    // App reinstalado: estado vazio, mas a issue aberta é achada pelo marcador.
    var estadoNovo = JSONObject()
    val antes = gh.issues.length()
    val (n4, _) = IssueFlow.run(gh::http, r, { estadoNovo }, { estadoNovo = it }, dia, 30_000L)
    check("acha issue existente pelo marcador", n4 == 41 && gh.issues.length() == antes)

    // Limite de 3 issues novas por dia.
    var est = JSONObject()
    val nums = (1..4).map { i ->
        IssueFlow.run(gh::http, FailureCore.sanitize(relatorio(kind = FailureCore.LACO, tool = "ferr$i"), emptyList(), true),
            { est }, { est = it }, dia, 40_000L).first
    }
    check("limite de 3 por dia", nums.take(3).all { it > 0 } && nums[3] == 0, nums.toString())
    val (n5, _) = IssueFlow.run(gh::http, FailureCore.sanitize(relatorio(kind = FailureCore.LACO, tool = "ferr9"), emptyList(), true),
        { est }, { est = it }, "2026-12-30", 50_000L)
    check("dia seguinte volta a abrir", n5 > 0)

    // Token sem permissão.
    val gh2 = GitHubFalso().apply { codigoCriar = 403 }
    var e2 = JSONObject()
    val (n6, nota6) = IssueFlow.run(gh2::http, r, { e2 }, { e2 = it }, dia, 1L)
    check("403 explica permissão", n6 == 0 && nota6.contains("permissão de Issues"), nota6)

    // ---- Lições ----
    var lj = "[]"
    lj = LessonsCore.add(lj, r)
    lj = LessonsCore.add(lj, r)
    val lacoR = FailureCore.sanitize(relatorio(kind = FailureCore.LACO, tool = "github_ler"), emptyList(), true)
    lj = LessonsCore.add(lj, lacoR)
    val ls = LessonsCore.read(lj)
    check("lição agrupa repetida", ls.size == 2 && ls.first { it.key.startsWith("sem_ferramenta") }.count == 2, lj)
    val bloco = LessonsCore.promptBlock(ls, r.model, "# Lições\n- Leia antes de editar.\nTexto solto ignorado")
    check("bloco tem lição do modelo atual", bloco.contains("respondeu só com texto"))
    check("bloco tem lição fixa", bloco.contains("Leia antes de editar."))
    check("bloco ignora texto solto", !bloco.contains("Texto solto"))
    check("bloco não traz pedido nem erro", !bloco.contains("aba Oi") && !bloco.contains("ghp_"))
    val outro = LessonsCore.promptBlock(ls, "gpt-oss-120b", "")
    check("lição de outro modelo não entra", !outro.contains("respondeu só com texto") && outro.contains("github_ler"))
    check("dica ao usuário com 2 falhas", LessonsCore.userHint(ls, r.model).contains("2 vezes"))
    var muitas = "[]"
    for (i in 1..30) muitas = LessonsCore.add(muitas, FailureCore.sanitize(relatorio(kind = FailureCore.LACO, tool = "t$i"), emptyList(), true))
    check("teto de lições", LessonsCore.read(muitas).size == LessonsCore.MAX_LESSONS)
    check("teto do bloco", LessonsCore.promptBlock(LessonsCore.read(muitas), "x", "").length <= LessonsCore.MAX_PROMPT_CHARS)

    // ---- Registro local ----
    var log = "[]"
    for (i in 1..40) log = FailureCore.pushLog(log, r.copy(steps = i))
    val lido = FailureCore.readLog(log)
    check("teto do registro", lido.size == FailureCore.MAX_LOG)
    check("mais nova primeiro", lido.first().steps == 40)

    println("\n$total testes, $falhas falhas")
    if (falhas > 0) kotlin.system.exitProcess(1)
}
