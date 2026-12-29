package com.cysarnujon.chat.control

import org.json.JSONObject

/**
 * Orçamento de contexto do modo agente (v3.23.46).
 *
 * Os provedores gratuitos têm limite de tokens por pedido e por
 * minuto. Antes, cada resultado de ferramenta ia inteiro para o
 * modelo (uma leitura de arquivo chegava a 180.000 caracteres,
 * com o texto do arquivo repetido duas vezes: em "mensagem" e em
 * "detalhe") e todos os resultados antigos eram reenviados a cada
 * rodada. Poucas leituras estouravam o limite: o provedor
 * respondia 400/413/429 e a tarefa parava ou caía no modo antigo
 * por JSON, perdendo o que já tinha sido feito.
 *
 * Aqui ficam só funções puras (sem Android), para o loop nativo:
 * resultado enxuto para o modelo, histórico compactado, leitura
 * tolerante dos argumentos e reconhecimento de estouro de contexto.
 */
object AgentContext {

    /** Máximo de caracteres de um resultado novo enviado ao modelo. */
    const val RESULT_LIMIT = 24_000

    /** Quantos resultados de ferramenta mais recentes ficam inteiros. */
    const val KEEP_RECENT_RESULTS = 3

    /** Tamanho de um resultado antigo depois de resumido. */
    const val OLD_RESULT_LIMIT = 1_500

    /** Teto do histórico de ferramentas reenviado a cada rodada. */
    const val TAIL_BUDGET = 60_000

    private const val OLD_NOTE =
        "\n…[resultado antigo resumido para caber no limite do " +
            "modelo; se precisar do conteúdo inteiro, chame a " +
            "ferramenta de novo]"

    /**
     * Texto do resultado que vai para o modelo: sem o campo
     * "detalhe" quando ele só repete a mensagem (é para a tela),
     * e cortado com aviso claro quando passa do limite.
     */
    fun modelContent(result: JSONObject, limit: Int = RESULT_LIMIT): String {
        val copy = try {
            JSONObject(result.toString())
        } catch (_: Exception) {
            return result.toString().take(limit)
        }
        val message = copy.optString("mensagem")
        val detail = copy.optString("detalhe")
        if (detail.isNotEmpty() &&
            (message.contains(detail) || detail.length > 2_000)
        ) {
            copy.remove("detalhe")
        }
        val full = copy.toString()
        if (full.length <= limit) return full
        // Grande demais: mantém os campos curtos e corta a
        // mensagem, dizendo ao modelo como pegar o resto.
        val small = JSONObject()
        val keys = copy.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (k == "mensagem") continue
            val v = copy.opt(k)
            val asText = v?.toString().orEmpty()
            if (asText.length <= 300) small.put(k, v)
        }
        val room = (limit - small.toString().length - 400)
            .coerceAtLeast(1_000)
        small.put(
            "mensagem",
            message.take(room) + "\n…[cortado pelo aplicativo: " +
                "o resultado tinha ${message.length} caracteres. " +
                "Para ler o resto de um arquivo, use github_ler " +
                "acao=ler com linha_inicio e quantidade_linhas; " +
                "para buscar, use uma consulta mais específica]"
        )
        small.put("cortado_para_o_modelo", true)
        return small.toString()
    }

    /** Total de caracteres do histórico de ferramentas. */
    fun totalChars(tail: List<JSONObject>): Int =
        tail.sumOf { it.toString().length }

    /**
     * Resume os resultados de ferramenta antigos: os
     * [keepRecent] mais recentes ficam como estão; os outros
     * viram um começo curto com aviso. Se ainda passar de
     * [budget], resume também os recentes. As chamadas
     * (tool_calls) e os ids ficam intactos, porque o provedor
     * exige cada resposta ligada à sua chamada.
     */
    fun compactWireTail(
        tail: MutableList<JSONObject>,
        keepRecent: Int = KEEP_RECENT_RESULTS,
        oldLimit: Int = OLD_RESULT_LIMIT,
        budget: Int = TAIL_BUDGET
    ) {
        val toolIdx = tail.indices.filter {
            tail[it].optString("role") == "tool"
        }
        val oldOnes = toolIdx.dropLast(keepRecent.coerceAtLeast(0))
        for (i in oldOnes) shrink(tail, i, oldLimit)
        if (totalChars(tail) > budget) {
            for (i in toolIdx) {
                shrink(tail, i, oldLimit)
                if (totalChars(tail) <= budget) break
            }
        }
    }

    private fun shrink(tail: MutableList<JSONObject>, i: Int, limit: Int) {
        val obj = tail[i]
        val content = obj.optString("content")
        if (content.length <= limit + OLD_NOTE.length) return
        tail[i] = JSONObject()
            .put("role", "tool")
            .put("tool_call_id", obj.optString("tool_call_id"))
            .put("content", content.take(limit) + OLD_NOTE)
    }

    /**
     * Argumentos da chamada, tolerante aos erros comuns de modelo
     * pequeno: cerca de código (```json), texto antes/depois do
     * objeto e o mesmo objeto repetido duas vezes no streaming.
     * Devolve null quando não dá para ler sem inventar.
     */
    fun parseArgs(raw: String): JSONObject? {
        val t = raw.trim()
        if (t.isEmpty() || t == "null") return JSONObject()
        tryObject(t)?.let { return it }
        val unfenced = t.removePrefix("```json").removePrefix("```")
            .removeSuffix("```").trim()
        tryObject(unfenced)?.let { return it }
        firstBalancedObject(unfenced)?.let { tryObject(it) }
            ?.let { return it }
        return null
    }

    private fun tryObject(text: String): JSONObject? = try {
        val v = org.json.JSONTokener(text).nextValue()
        when (v) {
            is JSONObject -> v
            // Alguns modelos mandam os argumentos como texto JSON
            // dentro de aspas: "{\"acao\":\"ler\"}".
            is String -> try { JSONObject(v) } catch (_: Exception) { null }
            else -> null
        }
    } catch (_: Exception) {
        null
    }

    /** Primeiro objeto {...} completo do texto, respeitando aspas. */
    fun firstBalancedObject(text: String): String? {
        val start = text.indexOf('{')
        if (start < 0) return null
        var depth = 0
        var inString = false
        var escaped = false
        for (i in start until text.length) {
            val c = text[i]
            if (inString) {
                when {
                    escaped -> escaped = false
                    c == '\\' -> escaped = true
                    c == '"' -> inString = false
                }
                continue
            }
            when (c) {
                '"' -> inString = true
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return text.substring(start, i + 1)
                }
            }
        }
        return null
    }

    /** Resultado de erro devolvido ao modelo quando os argumentos não são JSON. */
    fun badArgsResult(name: String, raw: String): JSONObject =
        JSONObject()
            .put("ok", false)
            .put("verificado", true)
            .put(
                "mensagem",
                "Os argumentos de $name não vieram como JSON válido, " +
                    "então nada foi executado. Chame $name de novo " +
                    "com um objeto JSON simples, por exemplo " +
                    "{\"acao\":\"ler\",\"caminho\":\"README.md\"}. " +
                    "Recebido: " + raw.take(300)
            )

    /**
     * O erro do provedor é estouro de contexto/tamanho (pedido
     * grande demais, tokens demais)? Esses erros se resolvem
     * resumindo o histórico, não trocando para o modo antigo.
     */
    fun isContextOverflow(code: Int, message: String?): Boolean {
        if (code == 413) return true
        val m = message?.lowercase().orEmpty()
        if (code != 400 && code != 429 && code != 422) return false
        val hints = listOf(
            "context", "contexto", "too large", "too long",
            "request too large", "maximum", "max_tokens",
            "token limit", "tokens per minute", "tpm",
            "reduce the length", "prompt is too long",
            "input length", "exceeds"
        )
        return hints.any { it in m }
    }

    /**
     * O pedido é sobre código/GitHub? Nesse caso o loop oferece
     * só as ferramentas do GitHub (e o plano), para modelo
     * pequeno não se perder entre ferramentas que não servem.
     */
    fun looksLikeCodeTask(text: String): Boolean {
        val t = text.lowercase()
        if (t.isBlank()) return false
        val hints = listOf(
            "github", "repositório", "repositorio", "repo ",
            "branch", "commit", "pull request", " pr ", "pr#",
            "código", "codigo", "arquivo", ".kt", ".java",
            ".py", ".js", ".ts", ".md", "readme", "gradle",
            "compila", "build", "actions", "função", "funcao",
            "classe", "bug", "erro de compilação"
        )
        return hints.any { it in " $t " }
    }

}
