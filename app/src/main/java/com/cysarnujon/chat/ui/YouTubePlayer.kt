package com.cysarnujon.chat.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

/** Um vídeo do YouTube encontrado num link da mensagem. */
data class YouTubeVideo(val id: String, val url: String, val isShort: Boolean = false)

private val YOUTUBE_REGEX = Regex(
    """(?:https?://)?(?:www\.|m\.|music\.)?(?:youtube(?:-nocookie)?\.com/(?:watch\?(?:[^#\s]*&)?v=|shorts/|embed/|live/|v/)|youtu\.be/)([A-Za-z0-9_-]{11})(?![A-Za-z0-9_-])""",
    RegexOption.IGNORE_CASE
)

/**
 * Encontra os vídeos do YouTube citados no texto (watch, youtu.be, shorts,
 * music, embed, live), sem repetir o mesmo vídeo várias vezes na mensagem.
 */
fun extractYouTubeVideos(text: String): List<YouTubeVideo> {
    if (!text.contains("youtu", ignoreCase = true)) return emptyList()
    val seen = HashSet<String>()
    val videos = mutableListOf<YouTubeVideo>()
    for (match in YOUTUBE_REGEX.findAll(text)) {
        val id = match.groupValues[1]
        if (!seen.add(id)) continue
        var url = match.value
        // Completa o link com o restante da query (ex.: &t=42s), sem pegar
        // pontuação/markdown colados no fim.
        val rest = text.substring(match.range.last + 1)
        val extra = Regex("""^[^\s<>\]\)"']*""").find(rest)?.value.orEmpty()
            .trimEnd('.', ',', ';', ':', '!', '?')
        url += extra
        if (!url.startsWith("http", ignoreCase = true)) url = "https://$url"
        videos.add(
            YouTubeVideo(id, url, isShort = match.value.contains("/shorts/", ignoreCase = true))
        )
    }
    return videos
}

private val thumbnailCache = ConcurrentHashMap<String, Bitmap>()
private val titleCache = ConcurrentHashMap<String, String>()

private suspend fun loadThumbnail(id: String): Bitmap? {
    thumbnailCache[id]?.let { return it }
    return withContext(Dispatchers.IO) {
        try {
            val conn = URL("https://i.ytimg.com/vi/$id/hqdefault.jpg")
                .openConnection() as HttpURLConnection
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            conn.inputStream.use { input ->
                BitmapFactory.decodeStream(input)?.also { thumbnailCache[id] = it }
            }
        } catch (e: Exception) {
            null
        }
    }
}

private suspend fun loadTitle(video: YouTubeVideo): String? {
    titleCache[video.id]?.let { return it }
    return withContext(Dispatchers.IO) {
        try {
            val encoded = URLEncoder.encode(video.url, "UTF-8")
            val conn = URL("https://www.youtube.com/oembed?url=$encoded&format=json")
                .openConnection() as HttpURLConnection
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            val body = conn.inputStream.bufferedReader().readText()
            JSONObject(body).optString("title").takeIf { it.isNotBlank() }
                ?.also { titleCache[video.id] = it }
        } catch (e: Exception) {
            null
        }
    }
}

private fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

/**
 * Player do YouTube dentro da conversa: mostra a miniatura com botão de play
 * e só cria o WebView (embed oficial) quando o usuário toca — assim vários
 * vídeos na conversa não pesam na rolagem.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun YouTubeEmbed(video: YouTubeVideo, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var playing by remember(video.id) { mutableStateOf(false) }
    var menuExpanded by remember(video.id) { mutableStateOf(false) }
    var thumbnail by remember(video.id) { mutableStateOf(thumbnailCache[video.id]) }
    var title by remember(video.id) { mutableStateOf(titleCache[video.id]) }

    LaunchedEffect(video.id) {
        if (thumbnail == null) thumbnail = loadThumbnail(video.id)
        if (title == null) title = loadTitle(video)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(if (video.isShort) 9f / 16f else 16f / 9f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black)
        ) {
            if (playing) {
                YouTubeWebPlayer(
                    videoId = video.id,
                    modifier = Modifier.fillMaxSize()
                )
                // Fechar volta para a miniatura e para o vídeo.
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .clickable { playing = false }
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Fechar vídeo",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                val bmp = thumbnail
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = title ?: "Vídeo do YouTube",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = if (bmp != null) 0.18f else 0f))
                        .combinedClickable(
                            onClick = { playing = true },
                            onLongClick = { menuExpanded = true }
                        )
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .width(68.dp)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFFF0000))
                    ) {
                        Icon(
                            Icons.Filled.PlayArrow,
                            contentDescription = "Assistir vídeo do YouTube",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
                Text(
                    "YouTube",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Bold, fontSize = 12.sp
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
        }
        if (!title.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                title!!,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.SemiBold, fontSize = 14.sp
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .combinedClickable(
                    onClick = {
                        try {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(video.url))
                            )
                        } catch (e: Exception) {
                            // Sem app para abrir: o player embutido continua valendo.
                        }
                    },
                    onLongClick = { menuExpanded = true }
                )
                .padding(vertical = 3.dp, horizontal = 2.dp)
        ) {
            Icon(
                Icons.Filled.OpenInNew,
                contentDescription = null,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                video.url,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        // Segurar o dedo na miniatura ou no link: copiar/compartilhar/abrir.
        Box {
            LinkActionsMenu(
                expanded = menuExpanded,
                url = video.url,
                onDismiss = { menuExpanded = false }
            )
        }
    }
}

/** WebView com o embed oficial do YouTube, com tela cheia dentro do app. */
@Composable
private fun YouTubeWebPlayer(videoId: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var fullscreenView by remember { mutableStateOf<View?>(null) }
    var fullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    fun hideFullscreen() {
        val activity = context.findActivity() ?: return
        val decor = activity.window.decorView as? ViewGroup ?: return
        fullscreenView?.let { decor.removeView(it) }
        fullscreenView = null
        fullscreenCallback?.onCustomViewHidden()
        fullscreenCallback = null
    }

    BackHandler(enabled = fullscreenView != null) { hideFullscreen() }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                setBackgroundColor(android.graphics.Color.BLACK)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView,
                        request: WebResourceRequest
                    ): Boolean {
                        val url = request.url.toString()
                        val isEmbed = url.contains("youtube-nocookie.com/embed") ||
                            url.contains("youtube.com/embed")
                        if (isEmbed) return false
                        // Tocar no logo/link dentro do player abre fora, como o
                        // usuário pediu ao tocar; a reprodução fica no app.
                        if (request.isForMainFrame) {
                            try {
                                ctx.startActivity(
                                    Intent(Intent.ACTION_VIEW, request.url)
                                )
                            } catch (e: Exception) {
                                // Ignora: continua no player embutido.
                            }
                            return true
                        }
                        return false
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onShowCustomView(
                        view: View,
                        callback: CustomViewCallback
                    ) {
                        val activity = ctx.findActivity()
                        val decor = activity?.window?.decorView as? ViewGroup
                        if (decor == null) {
                            callback.onCustomViewHidden()
                            return
                        }
                        (view.parent as? ViewGroup)?.removeView(view)
                        decor.addView(
                            view,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                        fullscreenView = view
                        fullscreenCallback = callback
                    }

                    override fun onHideCustomView() {
                        hideFullscreen()
                    }
                }
                val embedUrl =
                    "https://www.youtube-nocookie.com/embed/$videoId" +
                        "?autoplay=1&playsinline=1&rel=0&fs=1"
                val html = """
                    <!DOCTYPE html><html><head>
                    <meta name="viewport" content="width=device-width, initial-scale=1">
                    <style>html,body{margin:0;padding:0;background:#000;height:100%}
                    iframe{border:0;width:100%;height:100%;display:block}</style>
                    </head><body>
                    <iframe src="$embedUrl"
                      allow="autoplay; encrypted-media; picture-in-picture; fullscreen"
                      allowfullscreen></iframe>
                    </body></html>
                """.trimIndent()
                loadDataWithBaseURL(
                    "https://www.youtube-nocookie.com",
                    html,
                    "text/html",
                    "UTF-8",
                    null
                )
            }
        },
        onRelease = { webView ->
            if (fullscreenView != null) hideFullscreen()
            webView.stopLoading()
            webView.loadUrl("about:blank")
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.destroy()
        }
    )
}
