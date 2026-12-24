package com.cysarnujon.chat.net

/**
 * Links da chamada de voz (v2.3): quando o usuário pede falando para a
 * IA pesquisar algo, o app pesquisa com o mecanismo que já existe
 * (WebSearch, DuckDuckGo/Bing sem chave), coloca os links na conversa
 * como mensagem normal — vídeo do YouTube vira player embutido e site
 * vira cartão de prévia, igual ao chat — e entrega os resultados para a
 * IA responder falando sobre eles, sem ler as URLs.
 */
object CallSearch {

    // Gatilhos de pedido de pesquisa falado (pt-BR, com e sem acento).
    private val trigger = Regex(
        "(?i)\\b(pesquis\\w*|procur\\w*|busc\\w*|ach[ae]\\b|encontr\\w*|" +
            "me mostra|mostra (pra|para) mim|me manda|manda (o|um) link|" +
            "link (de|do|da|pra|para)|v[íi]deo (de|do|da|sobre)|" +
            "no youtube|na internet|na web|no google)\\b"
    )

    // Começo da frase que é só o pedido, não o assunto da pesquisa.
    private val leadIn = Regex(
        "(?i)^(por favor[, ]*)?(voc[êe] )?(pode |consegue |queria que voc[êe] )?" +
            "(pesquis\\w*|procur\\w*|busc\\w*|ach[ae]|encontr\\w*|me mostra|mostra|" +
            "me manda|manda|me passa|passa)( pra mim| para mim)?( a[íi])?[: ]*"
    )

    /** A fala é um pedido de pesquisa? */
    fun isSearchRequest(spoken: String): Boolean = trigger.containsMatchIn(spoken)

    /** O pedido é de vídeo (YouTube)? */
    fun wantsVideo(spoken: String): Boolean =
        Regex("(?i)v[íi]deo|youtube").containsMatchIn(spoken)

    // Vídeo de verdade do YouTube: watch/shorts/youtu.be/embed/live/v
    // com ID de 11 caracteres. Página de busca, canal, playlist ou
    // qualquer outro youtube.com sem ID NÃO é vídeo — era isso que
    // vinha como "página" em vez de player na v2.3.
    private val youtubeVideo = Regex(
        "(?:https?://)?(?:www\\.|m\\.|music\\.)?" +
            "(?:youtube(?:-nocookie)?\\.com/(?:watch\\?(?:[^#\\s]*&)?v=|shorts/|embed/|live/|v/)|youtu\\.be/)" +
            "([A-Za-z0-9_-]{11})(?![A-Za-z0-9_-])",
        RegexOption.IGNORE_CASE
    )

    private fun isYouTubeHost(url: String): Boolean {
        val host = url.substringAfter("://", url).substringBefore("/")
            .substringBefore("?").lowercase()
        return host == "youtu.be" || host.endsWith("youtube.com") ||
            host.endsWith("youtube-nocookie.com")
    }

    /**
     * URL canônica do vídeo (watch ou shorts), ou null se não for vídeo
     * do YouTube. Normaliza music/m/embed/live/youtu.be para o player.
     */
    fun canonicalYouTubeUrl(url: String): String? {
        val match = youtubeVideo.find(url) ?: return null
        val id = match.groupValues[1]
        return if (match.value.contains("/shorts/", ignoreCase = true)) {
            "https://www.youtube.com/shorts/$id"
        } else {
            "https://www.youtube.com/watch?v=$id"
        }
    }

    /**
     * Prepara os resultados da pesquisa da chamada: vídeo do YouTube
     * vira URL canônica (player), página do YouTube sem vídeo sai fora
     * (não vira cartão de página), duplicados saem. Pediu vídeo: só
     * vídeo de verdade fica, vídeos primeiro.
     */
    fun prepareResults(
        results: List<WebResult>,
        wantsVideo: Boolean
    ): List<WebResult> {
        val prepared = results.mapNotNull { result ->
            val canonical = canonicalYouTubeUrl(result.url)
            when {
                canonical != null -> result.copy(url = canonical)
                isYouTubeHost(result.url) -> null
                else -> result
            }
        }.distinctBy { it.url }
        if (!wantsVideo) return prepared
        val videos = prepared.filter { canonicalYouTubeUrl(it.url) != null }
        return videos
    }

    /**
     * Pesquisa da chamada já preparada. Pediu vídeo e a busca comum só
     * trouxe página: tenta de novo mirando o YouTube (site:) antes de
     * desistir, para voltar vídeo de verdade que vira player.
     */
    fun searchForCall(query: String, wantsVideo: Boolean): List<WebResult> {
        if (wantsVideo) {
            val base = query.replace(Regex("(?i)\\byoutube\\b"), "")
                .replace(Regex("\\s+"), " ").trim()
            for (attempt in listOf(
                "$base site:youtube.com",
                "$base youtube watch"
            )) {
                try {
                    val videos = prepareResults(
                        WebSearch.search(attempt, maxResults = 8),
                        wantsVideo = true
                    )
                    if (videos.isNotEmpty()) return videos.take(5)
                } catch (_: Exception) {
                    // Tenta a próxima forma; a última falha sobe abaixo.
                }
            }
        }
        return prepareResults(
            WebSearch.search(query, maxResults = 5),
            wantsVideo = wantsVideo
        )
    }

    /** URLs citadas pela IA, normalizadas e sem página do YouTube. */
    fun prepareCitedUrls(urls: List<String>): List<String> =
        urls.mapNotNull { url ->
            val canonical = canonicalYouTubeUrl(url)
            when {
                canonical != null -> canonical
                isYouTubeHost(url) -> null
                else -> url
            }
        }.distinct()

    /**
     * Assunto da pesquisa a partir da fala ("pesquisa pra mim receita de
     * bolo" -> "receita de bolo"). Se sobrar pouco, usa a fala inteira.
     * Pedido de vídeo ganha "youtube" na consulta para voltar link de
     * vídeo (que vira player na conversa).
     */
    fun extractQuery(spoken: String): String {
        var query = spoken.trim().trimEnd('.', '!', '?')
        query = query.replace(leadIn, "").trim()
        query = query.removePrefix("sobre ").removePrefix("por ").trim()
        if (query.length < 3) query = spoken.trim().trimEnd('.', '!', '?')
        val wantsVideo = Regex("(?i)v[íi]deo|youtube").containsMatchIn(spoken)
        if (wantsVideo && !query.lowercase().contains("youtube")) {
            query = "$query youtube"
        }
        return query.replace(Regex("\\s+"), " ").take(200)
    }

    private val urlPattern = Regex("https?://[^\\s<>\\]\"')]+")

    /** URLs citadas num texto (ex.: transcrição da resposta da IA). */
    fun extractUrls(text: String): List<String> =
        urlPattern.findAll(text).map { match ->
            var url = match.value
            while (url.isNotEmpty() && url.last() in ".,;:!?") url = url.dropLast(1)
            url
        }.filter { it.length > 10 }.distinct().toList()

    /**
     * Mensagem de links para gravar na conversa: só o título como link
     * markdown (a conversa reconhece a URL dentro dele para montar o
     * player do YouTube e o cartão do site). Sem repetir a URL solta
     * embaixo — era isso que deixava o bloco grande/esticado.
     */
    fun linksMessage(query: String, results: List<WebResult>): String {
        val sb = StringBuilder("🔎 Links da pesquisa: \"$query\"")
        for (result in results) {
            val title = result.title.replace("[", "(").replace("]", ")")
                .ifBlank { result.url }
            sb.append("\n\n[").append(title).append("](").append(result.url)
                .append(")")
        }
        return sb.toString()
    }

    /** Mensagem com URLs citadas pela IA na chamada (sem duplicar). */
    fun citedLinksMessage(urls: List<String>): String =
        "🔎 Links citados na chamada:\n\n" + urls.joinToString("\n\n")
}
