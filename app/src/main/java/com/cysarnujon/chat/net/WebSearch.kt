package com.cysarnujon.chat.net

import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class WebResult(val title: String, val url: String, val snippet: String)

/**
 * Busca na internet feita pelo próprio app, gratuita e sem chave, para valer
 * com qualquer provedor/modelo: DuckDuckGo HTML, depois DuckDuckGo Lite e
 * por fim Bing HTML. Se todas falharem/bloquearem, lança IOException com
 * mensagem em pt-BR (nunca falha em silêncio).
 */
object WebSearch {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; SM-S918B) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/126.0.6478.71 Mobile Safari/537.36"

    fun search(query: String, maxResults: Int = 8): List<WebResult> {
        val q = URLEncoder.encode(query, "UTF-8")
        val attempts: List<Pair<String, () -> List<WebResult>>> = listOf(
            "DuckDuckGo" to { parseDuckDuckGo(fetch("https://html.duckduckgo.com/html/?q=$q&kl=br-pt")) },
            "DuckDuckGo Lite" to { parseDuckDuckGoLite(fetch("https://lite.duckduckgo.com/lite/?q=$q&kl=br-pt")) },
            "Bing" to { parseBing(fetch("https://www.bing.com/search?q=$q&setlang=pt-BR&cc=BR")) }
        )
        var lastError: String? = null
        for ((name, attempt) in attempts) {
            try {
                val results = attempt()
                    .filter { it.url.startsWith("http") && it.title.isNotBlank() }
                    .distinctBy { it.url }
                    .take(maxResults)
                if (results.isNotEmpty()) return results
                lastError = "$name não devolveu resultados"
            } catch (e: Exception) {
                lastError = "$name: ${e.message ?: "erro"}"
            }
        }
        throw IOException(
            "Não consegui pesquisar na internet agora (os buscadores gratuitos " +
                "bloquearam ou não responderam). Detalhe: ${lastError ?: "sem resultados"}."
        )
    }

    private fun fetch(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml")
            .header("Accept-Language", "pt-BR,pt;q=0.9,en;q=0.7")
            .build()
        client.newCall(request).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IOException("respondeu ${resp.code}")
            val lower = body.lowercase()
            if ("anomaly" in lower || "captcha" in lower ||
                "bots use duckduckgo" in lower || "unusual traffic" in lower
            ) {
                throw IOException("bloqueou a busca automática (verificação anti-robô)")
            }
            return body
        }
    }

    // ---- DuckDuckGo HTML: a.result__a (título/link) + a.result__snippet ----
    private fun parseDuckDuckGo(html: String): List<WebResult> {
        val titles = Regex(
            """<a[^>]*class="[^"]*result__a[^"]*"[^>]*href="([^"]+)"[^>]*>(.*?)</a>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        ).findAll(html).toList()
        val snippets = Regex(
            """<a[^>]*class="[^"]*result__snippet[^"]*"[^>]*>(.*?)</a>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        ).findAll(html).map { cleanHtml(it.groupValues[1]) }.toList()
        return titles.mapIndexed { i, m ->
            WebResult(
                title = cleanHtml(m.groupValues[2]),
                url = unwrapUrl(m.groupValues[1]),
                snippet = snippets.getOrElse(i) { "" }
            )
        }
    }

    // ---- DuckDuckGo Lite: a.result-link + td.result-snippet ----
    private fun parseDuckDuckGoLite(html: String): List<WebResult> {
        val titles = Regex(
            """<a[^>]*href="([^"]+)"[^>]*class=['"]result-link['"][^>]*>(.*?)</a>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        ).findAll(html).toList().ifEmpty {
            Regex(
                """<a[^>]*class=['"]result-link['"][^>]*href="([^"]+)"[^>]*>(.*?)</a>""",
                setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
            ).findAll(html).toList()
        }
        val snippets = Regex(
            """<td[^>]*class=['"]result-snippet['"][^>]*>(.*?)</td>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        ).findAll(html).map { cleanHtml(it.groupValues[1]) }.toList()
        return titles.mapIndexed { i, m ->
            WebResult(
                title = cleanHtml(m.groupValues[2]),
                url = unwrapUrl(m.groupValues[1]),
                snippet = snippets.getOrElse(i) { "" }
            )
        }
    }

    // ---- Bing: li.b_algo > h2 > a + p ----
    private fun parseBing(html: String): List<WebResult> {
        val blocks = Regex(
            """<li[^>]*class="[^"]*b_algo[^"]*"[^>]*>(.*?)</li>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        ).findAll(html)
        return blocks.mapNotNull { block ->
            val inner = block.groupValues[1]
            val link = Regex(
                """<h2[^>]*>\s*<a[^>]*href="([^"]+)"[^>]*>(.*?)</a>""",
                setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
            ).find(inner) ?: return@mapNotNull null
            val snippet = Regex(
                """<p[^>]*>(.*?)</p>""",
                setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
            ).find(inner)?.groupValues?.get(1)?.let { cleanHtml(it) } ?: ""
            WebResult(
                title = cleanHtml(link.groupValues[2]),
                url = unwrapUrl(link.groupValues[1]),
                snippet = snippet
            )
        }.toList()
    }

    /** Desembrulha redirecionamentos do DuckDuckGo (//duckduckgo.com/l/?uddg=URL). */
    private fun unwrapUrl(raw: String): String {
        var url = raw.replace("&amp;", "&").trim()
        if (url.startsWith("//")) url = "https:$url"
        val uddg = Regex("""[?&]uddg=([^&]+)""").find(url)?.groupValues?.get(1)
        if (uddg != null) {
            return try {
                URLDecoder.decode(uddg, "UTF-8")
            } catch (_: Exception) {
                url
            }
        }
        return url
    }

    private fun cleanHtml(fragment: String): String {
        var text = fragment.replace(Regex("<[^>]+>"), " ")
        text = text
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#x27;", "'")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
        text = Regex("""&#(\d+);""").replace(text) { m ->
            m.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: ""
        }
        text = Regex("""&#x([0-9a-fA-F]+);""").replace(text) { m ->
            m.groupValues[1].toIntOrNull(16)?.toChar()?.toString() ?: ""
        }
        return text.replace(Regex("\\s+"), " ").trim()
    }
}
