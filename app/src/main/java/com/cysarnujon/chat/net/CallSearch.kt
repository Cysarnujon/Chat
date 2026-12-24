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
     * Mensagem de links para gravar na conversa. O título vira link
     * markdown e a URL também aparece solta embaixo: é a URL solta que a
     * conversa reconhece para montar o player do YouTube e o cartão de
     * prévia do site, igual a uma resposta normal do chat.
     */
    fun linksMessage(query: String, results: List<WebResult>): String {
        val sb = StringBuilder("🔎 Links da pesquisa: \"$query\"")
        for (result in results) {
            val title = result.title.replace("[", "(").replace("]", ")")
                .ifBlank { result.url }
            sb.append("\n\n[").append(title).append("](").append(result.url)
                .append(")\n").append(result.url)
        }
        return sb.toString()
    }

    /** Mensagem com URLs citadas pela IA na chamada (sem duplicar). */
    fun citedLinksMessage(urls: List<String>): String =
        "🔎 Links citados na chamada:\n\n" + urls.joinToString("\n\n")
}
