package com.cysarnujon.chat.net

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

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

    /**
     * Pesquisa negada (v3.3 — exemplo dele: "não pesquise
     * isso" e ela pesquisava "isso"). O "não" antes do verbo
     * de pesquisar cancela a pesquisa; a frase inteira manda,
     * não a palavra isolada.
     */
    fun isNegatedSearch(spoken: String): Boolean {
        val text = java.text.Normalizer.normalize(
            spoken.lowercase(), java.text.Normalizer.Form.NFD
        ).replace(Regex("\\p{Mn}+"), "")
        val negated = Regex(
            "\\bnao (quero que (voce )?|precisa |vai |pode )?" +
                "(pesquis\\w*|procur\\w*|busc\\w*|encontr\\w*)\\b"
        ).find(text) ?: Regex(
            "\\bsem (pesquisar|procurar|buscar)\\b"
        ).find(text) ?: return false
        // "não pesquise isso, pesquisa aquilo": o pedido
        // positivo depois vale.
        val after = text.substring(negated.range.last + 1)
        return !Regex(
            "\\b(mas|agora|entao)\\b.*\\b(pesquis\\w*|" +
                "procur\\w*|busc\\w*)\\b"
        ).containsMatchIn(after)
    }

    private fun plain(text: String): String =
        java.text.Normalizer.normalize(
            text.lowercase(), java.text.Normalizer.Form.NFD
        ).replace(Regex("\\p{Mn}+"), "")

    /**
     * Conversa x comando (v3.16 — relato dele: conversando,
     * falar a palavra "pesquisa" fazia ela executar; não
     * havia diferenciação). Só é pedido de pesquisa quando
     * a frase é ORDEM de verdade:
     * - começa com o verbo no imperativo ("pesquisa X",
     *   "procura pra mim X", "me mostra um vídeo de X");
     * - ou pede explicitamente ("quero que pesquise X",
     *   "pode pesquisar X?", "faz uma pesquisa sobre X");
     * - ou pergunta que só se responde pesquisando com
     *   marcador claro ("pesquisa na internet quanto...").
     * Menção no papo NÃO executa: "eu falei pesquisa",
     * "a palavra pesquisa", "sobre pesquisa", "ela
     * pesquisou", "quando eu peço pra pesquisar..." são
     * conversa. Pedido claro continua executando.
     */
    fun isSearchRequest(spoken: String): Boolean {
        if (isNegatedSearch(spoken)) return false
        val text = plain(spoken).trim()
            .trimStart('"', '\'', '“')
        if (text.isBlank()) return false
        // Menções/metaconversa: falando SOBRE pesquisar.
        val mention = Regex(
            "^(eu )?(falei|disse|falo|estava falando|to falando|" +
                "estou falando|quando eu|se eu|a palavra|" +
                "essa palavra|o comando|nas regras|na regra|" +
                "voce pesquisou|ela pesquisou|ele pesquisou|" +
                "pesquisou|pesquisando|pesquisa e|pesquisar e)\\b"
        )
        if (mention.containsMatchIn(text)) return false
        if (Regex(
                "\\b(a palavra|o comando|nas regras|na regra|" +
                    "falei|estava falando)\\b.*\\b" +
                    "(pesquis\\w*|procur\\w*|busc\\w*)\\b"
            ).containsMatchIn(text)
        ) {
            return false
        }
        // Imperativo no começo (com educação antes).
        val imperative = Regex(
            "^(por favor[, ]*)?(ei[, ]*|o[, ]*)?" +
                "(pesquisa|pesquise|procura|procurar|busca|" +
                "buscar|acha|encontra|me mostra|mostra|" +
                "me manda|manda|me passa|passa)\\b"
        )
        if (imperative.containsMatchIn(text)) return true
        // Pedido explícito em qualquer ponto da frase curta.
        val explicit = Regex(
            "\\b(quero que (voce )?|preciso que (voce )?|" +
                "pode|consegue|faz|faca|faz uma|fazer uma) " +
                "(pesquis\\w*|procur\\w*|busc\\w*|ach[ae]|" +
                "encontr\\w*)\\b|" +
                "\\b(pesquisa|procura|busca) " +
                "(na internet|no google|na web|no youtube|" +
                "pra mim|para mim)\\b|" +
                "\\b(me )?(mostra|manda|passa) " +
                "(um |o )?(video|link)\\b"
        )
        if (explicit.containsMatchIn(text)) return true
        // "vídeo de X" / "no youtube" soltos no começo são
        // pedido; no meio do papo, não.
        if (Regex(
                "^(um |o )?video (de|do|da|sobre)\\b"
            ).containsMatchIn(text)
        ) {
            return true
        }
        return false
    }

    /**
     * Quando pesquisar e quando responder direto
     * (v3.23.31, pedido dele): com o navegador ativado,
     * pesquisa nenhuma pede permissão de sim ou não.
     * A busca automática do texto só roda quando ele
     * pede para pesquisar ou a pergunta precisa de
     * fato atual, preço, notícia, link ou vídeo.
     * Pergunta que ela sabe responder não pesquisa.
     */
    fun needsWebSearch(spoken: String): Boolean {
        if (isNegatedSearch(spoken)) return false
        val text = plain(spoken).trim()
        if (text.isBlank()) return false
        if (text.startsWith("[resultado") ||
            text.startsWith("[aviso") ||
            text.startsWith("[resumo") ||
            text.startsWith("[mensagem do aplicativo")
        ) {
            return false
        }
        if (isSearchRequest(spoken)) return true
        return Regex(
            "\\b(hoje|agora|atualmente|atual|recente|recentes|" +
                "noticia|noticias|preco|precos|quanto custa|" +
                "cotacao|dolar|euro|bitcoin|clima|previsao do tempo|" +
                "vai chover|placar|resultado do jogo|quem ganhou|" +
                "lancamento|quando sai|onde comprar|link|video|" +
                "youtube|endereco|horario de funcionamento|" +
                "ultima versao|versao mais recente|quem e o presidente|" +
                "quem e a presidente)\\b"
        ).containsMatchIn(text)
    }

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

    /** ID do vídeo de uma URL do YouTube, ou null. */
    fun youtubeVideoId(url: String): String? =
        youtubeVideo.find(url)?.groupValues?.get(1)

    private fun isYouTubeMusic(url: String): Boolean {
        val host = url.substringAfter("://", url).substringBefore("/")
            .substringBefore("?").lowercase()
        return host == "music.youtube.com"
    }

    // Vídeo que pode tocar no player incorporado? O oEmbed público
    // responde 401/403/404 quando o dono bloqueou a incorporação
    // (comum em YouTube Music; era o erro 152 da captura do usuário).
    private val embeddableCache = ConcurrentHashMap<String, Boolean>()

    fun isEmbeddable(videoId: String): Boolean {
        embeddableCache[videoId]?.let { return it }
        val ok = try {
            val encoded = URLEncoder.encode(
                "https://www.youtube.com/watch?v=$videoId", "UTF-8"
            )
            val conn = URL(
                "https://www.youtube.com/oembed?url=$encoded&format=json"
            ).openConnection() as HttpURLConnection
            conn.connectTimeout = 6000
            conn.readTimeout = 6000
            conn.setRequestProperty(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 " +
                    "(KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"
            )
            val code = conn.responseCode
            try { conn.disconnect() } catch (_: Exception) {}
            code in 200..299
        } catch (_: Exception) {
            // Sem rede para conferir: não bloqueia o player por isso.
            true
        }
        embeddableCache[videoId] = ok
        return ok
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
            // YouTube Music quase sempre bloqueia incorporação (erro
            // 152): fora da lista, outro resultado toca no player.
            if (isYouTubeMusic(result.url)) return@mapNotNull null
            val canonical = canonicalYouTubeUrl(result.url)
            when {
                canonical != null -> result.copy(url = canonical)
                isYouTubeHost(result.url) -> null
                else -> result
            }
        }.distinctBy { youtubeVideoId(it.url) ?: it.url }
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
                    ).filter { result ->
                        val id = youtubeVideoId(result.url)
                        id == null || isEmbeddable(id)
                    }
                    if (videos.isNotEmpty()) return videos.take(5)
                } catch (_: Exception) {
                    // Tenta a próxima forma; a última falha sobe abaixo.
                }
            }
        }
        val prepared = prepareResults(
            WebSearch.search(query, maxResults = 8),
            wantsVideo = wantsVideo
        )
        // Vídeo bloqueado para incorporação sai fora se houver outro
        // que toque; se só houver bloqueado, fica um só (o player
        // mostra a explicação e o botão de abrir no YouTube).
        val playable = prepared.filter { result ->
            val id = youtubeVideoId(result.url) ?: return@filter true
            isEmbeddable(id)
        }
        val chosen = if (playable.isNotEmpty()) playable else prepared.take(1)
        return chosen.take(5)
    }

    /** URLs citadas pela IA, normalizadas e sem página do YouTube. */
    fun prepareCitedUrls(urls: List<String>): List<String> =
        urls.mapNotNull { url ->
            if (isYouTubeMusic(url)) return@mapNotNull null
            val canonical = canonicalYouTubeUrl(url)
            when {
                canonical != null -> canonical
                isYouTubeHost(url) -> null
                else -> url
            }
        }.distinctBy { youtubeVideoId(it) ?: it }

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
