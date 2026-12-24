package com.cysarnujon.chat.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

/** Prévia de um link de site (Open Graph), guardada em cache por URL. */
data class LinkPreviewData(
    val url: String,
    val title: String? = null,
    val description: String? = null,
    val imageUrl: String? = null,
    val domain: String = "",
    val loaded: Boolean = false
)

private val previewCache = ConcurrentHashMap<String, LinkPreviewData>()
private val previewImageCache = ConcurrentHashMap<String, Bitmap>()

private val URL_REGEX = Regex("""https?://[^\s<>\]\)"']+""", RegexOption.IGNORE_CASE)

/**
 * Links de site da mensagem para virar cartão de prévia: sem os do YouTube
 * (que já viram player), sem repetir e no máximo 3 por mensagem.
 * A lista de "Fontes:" da busca na internet fica de fora para não poluir.
 */
fun extractPreviewLinks(text: String): List<String> {
    val body = text
        .substringBefore("\nFontes:")
        .substringBefore("\n**Fontes:**")
    val seen = HashSet<String>()
    val links = mutableListOf<String>()
    for (match in URL_REGEX.findAll(body)) {
        var url = match.value.trimEnd('.', ',', ';', ':', '!', '?')
        if (url.endsWith(")") && !url.contains("(")) url = url.dropLast(1)
        if (url.isEmpty() || !seen.add(url)) continue
        // YouTube nunca vira cartão de página: vídeo vira player e
        // página de busca/canal/playlist não vira bloco grande.
        val host = domainOf(url)
        if (host == "youtu.be" || host.endsWith("youtube.com") ||
            host.endsWith("youtube-nocookie.com")
        ) continue
        if (extractYouTubeVideos(url).isNotEmpty()) continue
        links.add(url)
        if (links.size >= 3) break
    }
    return links
}

private fun domainOf(url: String): String = try {
    URI(url).host?.removePrefix("www.").orEmpty()
} catch (e: Exception) {
    ""
}

private fun isPrivateHost(host: String): Boolean {
    val h = host.lowercase()
    if (h == "localhost" || h.endsWith(".local") || h == "::1") return true
    val parts = h.split(".").mapNotNull { it.toIntOrNull() }
    if (parts.size != 4) return false
    return parts[0] == 127 || parts[0] == 10 ||
        (parts[0] == 192 && parts[1] == 168) ||
        (parts[0] == 172 && parts[1] in 16..31) ||
        (parts[0] == 169 && parts[1] == 254)
}

private fun openConnection(url: String): HttpURLConnection {
    val conn = URL(url).openConnection() as HttpURLConnection
    conn.connectTimeout = 8000
    conn.readTimeout = 8000
    conn.instanceFollowRedirects = true
    conn.setRequestProperty(
        "User-Agent",
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"
    )
    conn.setRequestProperty("Accept-Language", "pt-BR,pt;q=0.9,en;q=0.8")
    return conn
}

private fun readLimited(conn: HttpURLConnection, maxBytes: Int): ByteArray {
    val out = ByteArrayOutputStream()
    conn.inputStream.use { input ->
        val buffer = ByteArray(16 * 1024)
        while (out.size() < maxBytes) {
            val read = input.read(buffer)
            if (read <= 0) break
            out.write(buffer, 0, minOf(read, maxBytes - out.size()))
        }
    }
    return out.toByteArray()
}

private fun decodeSampled(bytes: ByteArray, maxWidth: Int = 1080): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= maxWidth) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
}

private suspend fun loadPreviewImage(imageUrl: String): Bitmap? {
    previewImageCache[imageUrl]?.let { return it }
    if (isPrivateHost(domainOf(imageUrl))) return null
    return withContext(Dispatchers.IO) {
        try {
            val bytes = readLimited(openConnection(imageUrl), 3 * 1024 * 1024)
            decodeSampled(bytes)?.also { previewImageCache[imageUrl] = it }
        } catch (e: Exception) {
            null
        }
    }
}

private fun metaContent(html: String, property: String): String? {
    val patterns = listOf(
        Regex(
            """<meta[^>]+(?:property|name)\s*=\s*["']${Regex.escape(property)}["'][^>]*content\s*=\s*["']([^"']*)["']""",
            RegexOption.IGNORE_CASE
        ),
        Regex(
            """<meta[^>]+content\s*=\s*["']([^"']*)["'][^>]*(?:property|name)\s*=\s*["']${Regex.escape(property)}["']""",
            RegexOption.IGNORE_CASE
        )
    )
    for (pattern in patterns) {
        pattern.find(html)?.groupValues?.get(1)?.let {
            val value = decodeHtmlEntities(it).trim()
            if (value.isNotEmpty()) return value
        }
    }
    return null
}

private fun decodeHtmlEntities(text: String): String = text
    .replace("&amp;", "&")
    .replace("&quot;", "\"")
    .replace("&#39;", "'")
    .replace("&apos;", "'")
    .replace("&lt;", "<")
    .replace("&gt;", ">")
    .replace("&nbsp;", " ")

private suspend fun loadPreview(url: String): LinkPreviewData {
    previewCache[url]?.let { return it }
    val domain = domainOf(url)
    val fallback = LinkPreviewData(url = url, domain = domain, loaded = true)
    if (isPrivateHost(domain)) return fallback.also { previewCache[url] = it }

    val data = withContext(Dispatchers.IO) {
        try {
            val path = URI(url).path?.lowercase().orEmpty()
            when {
                // Link de imagem direta: a própria imagem é a prévia.
                path.endsWith(".jpg") || path.endsWith(".jpeg") ||
                    path.endsWith(".png") || path.endsWith(".gif") ||
                    path.endsWith(".webp") ->
                    LinkPreviewData(url, imageUrl = url, domain = domain, loaded = true)

                // Spotify: o oEmbed entrega título e capa de forma confiável.
                domain.contains("spotify.com") -> {
                    val encoded = URLEncoder.encode(url, "UTF-8")
                    val body = readLimited(
                        openConnection("https://open.spotify.com/oembed?url=$encoded"),
                        256 * 1024
                    ).toString(Charsets.UTF_8)
                    val json = JSONObject(body)
                    LinkPreviewData(
                        url = url,
                        title = json.optString("title").takeIf { it.isNotBlank() },
                        description = json.optString("author_name")
                            .takeIf { it.isNotBlank() },
                        imageUrl = json.optString("thumbnail_url")
                            .takeIf { it.isNotBlank() },
                        domain = domain,
                        loaded = true
                    )
                }

                else -> {
                    val conn = openConnection(url)
                    val contentType = conn.contentType?.lowercase().orEmpty()
                    if (contentType.startsWith("image/")) {
                        LinkPreviewData(url, imageUrl = url, domain = domain, loaded = true)
                    } else {
                        val html = readLimited(conn, 512 * 1024)
                            .toString(Charsets.UTF_8)
                        val title = metaContent(html, "og:title")
                            ?: metaContent(html, "twitter:title")
                            ?: Regex(
                                "<title[^>]*>(.*?)</title>",
                                setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
                            ).find(html)?.groupValues?.get(1)
                                ?.let { decodeHtmlEntities(it).trim() }
                                ?.takeIf { it.isNotEmpty() }
                        val description = metaContent(html, "og:description")
                            ?: metaContent(html, "twitter:description")
                            ?: metaContent(html, "description")
                        var image = metaContent(html, "og:image")
                            ?: metaContent(html, "twitter:image")
                        if (!image.isNullOrBlank() && !image.startsWith("http")) {
                            image = try {
                                URI(url).resolve(image).toString()
                            } catch (e: Exception) {
                                null
                            }
                        }
                        LinkPreviewData(
                            url = url,
                            title = title,
                            description = description,
                            imageUrl = image?.takeIf { it.startsWith("http") },
                            domain = domain,
                            loaded = true
                        )
                    }
                }
            }
        } catch (e: Exception) {
            fallback
        }
    }
    previewCache[url] = data
    return data
}

/** Menu de segurar o dedo num link/cartão/player: copiar, compartilhar, abrir. */
@Composable
fun LinkActionsMenu(expanded: Boolean, url: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text("Copiar link") },
            onClick = {
                clipboard.setText(AnnotatedString(url))
                Toast.makeText(context, "Link copiado", Toast.LENGTH_SHORT).show()
                onDismiss()
            }
        )
        DropdownMenuItem(
            text = { Text("Compartilhar") },
            onClick = {
                try {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, url)
                    }
                    context.startActivity(Intent.createChooser(send, "Compartilhar link"))
                } catch (e: Exception) {
                    // Sem app para compartilhar: nada a fazer.
                }
                onDismiss()
            }
        )
        DropdownMenuItem(
            text = { Text("Abrir") },
            onClick = {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                } catch (e: Exception) {
                    // Sem app para abrir o link.
                }
                onDismiss()
            }
        )
    }
}

/**
 * Cartão de prévia de um link de site: imagem grande no topo (og:image),
 * título, descrição curta e domínio. Tocar abre o site; segurar oferece
 * copiar/compartilhar. Enquanto carrega (ou se o site não tiver prévia),
 * mostra um cartão simples com o domínio — o link na mensagem continua lá.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LinkPreviewCard(url: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var data by remember(url) {
        mutableStateOf(previewCache[url] ?: LinkPreviewData(url, domain = domainOf(url)))
    }
    var image by remember(url) {
        mutableStateOf(data.imageUrl?.let { previewImageCache[it] })
    }
    var menuExpanded by remember(url) { mutableStateOf(false) }

    LaunchedEffect(url) {
        if (!data.loaded) data = loadPreview(url)
        val imageUrl = data.imageUrl
        if (image == null && imageUrl != null) image = loadPreviewImage(imageUrl)
    }

    Box(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                .combinedClickable(
                    onClick = {
                        try {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                            )
                        } catch (e: Exception) {
                            // Sem app para abrir o link.
                        }
                    },
                    onLongClick = { menuExpanded = true }
                )
        ) {
            val bmp = image
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = data.title ?: "Imagem do link",
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                        .heightIn(max = 220.dp)
                        .aspectRatio(1.91f),
                    contentScale = ContentScale.Crop
                )
            }
            Column(Modifier.padding(horizontal = 13.dp, vertical = 10.dp)) {
                Text(
                    data.title ?: data.domain.ifBlank { url },
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Bold, fontSize = 15.5.sp
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!data.description.isNullOrBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        data.description!!,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.Language,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        data.domain.ifBlank { url },
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        LinkActionsMenu(
            expanded = menuExpanded,
            url = url,
            onDismiss = { menuExpanded = false }
        )
    }
}
