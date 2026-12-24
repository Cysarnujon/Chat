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
import android.graphics.Bitmap as AndroidBitmap
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import com.cysarnujon.chat.net.CallSearch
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

private suspend fun loadThumbnail(id: String, isShort: Boolean = false): Bitmap? {
    thumbnailCache[id]?.let { return it }
    return withContext(Dispatchers.IO) {
        // Shorts: miniatura na proporção original (retrato); a comum
        // (hqdefault, 4:3 com barras) esticava/zoomava no bloco 9:16.
        val names = if (isShort) listOf("oardefault.jpg", "hqdefault.jpg")
        else listOf("hqdefault.jpg")
        var bitmap: Bitmap? = null
        for (name in names) {
            try {
                val conn = URL("https://i.ytimg.com/vi/$id/$name")
                    .openConnection() as HttpURLConnection
                conn.connectTimeout = 8000
                conn.readTimeout = 8000
                bitmap = conn.inputStream.use { BitmapFactory.decodeStream(it) }
                // 120x90 é o placeholder de miniatura inexistente.
                if (bitmap != null && bitmap.width > 120) break
                bitmap = null
            } catch (e: Exception) {
                bitmap = null
            }
        }
        bitmap?.also { thumbnailCache[id] = it }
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
fun YouTubeEmbed(
    video: YouTubeVideo,
    modifier: Modifier = Modifier,
    showTitle: Boolean = true
) {
    val context = LocalContext.current
    var playing by remember(video.id) { mutableStateOf(false) }
    var playerError by remember(video.id) { mutableStateOf<String?>(null) }
    var playerLoading by remember(video.id) { mutableStateOf(false) }
    var menuExpanded by remember(video.id) { mutableStateOf(false) }
    var thumbnail by remember(video.id) { mutableStateOf(thumbnailCache[video.id]) }
    var title by remember(video.id) { mutableStateOf(titleCache[video.id]) }
    // Vídeo bloqueado para incorporação (YouTube Music/direitos, erro
    // 152 da captura): mostra uma vez só, com explicação e botão de
    // abrir no YouTube, em vez da página de erro do player.
    var embeddable by remember(video.id) { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(video.id) {
        if (thumbnail == null) thumbnail = loadThumbnail(video.id, video.isShort)
        if (title == null) title = loadTitle(video)
        embeddable = withContext(Dispatchers.IO) {
            CallSearch.isEmbeddable(video.id)
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                // Mesmo tamanho do YouTube: vídeo normal largura total
                // 16:9; Shorts 9:16 com largura contida (largura total
                // virava um bloco altíssimo/esticado na conversa).
                .fillMaxWidth(if (video.isShort) 0.78f else 1f)
                .then(
                    if (video.isShort) Modifier.widthIn(max = 300.dp)
                    else Modifier
                )
                .aspectRatio(if (video.isShort) 9f / 16f else 16f / 9f)
                .then(
                    if (playing || !video.isShort) Modifier
                    else Modifier.clip(RoundedCornerShape(14.dp))
                )
                .background(Color.Black)
        ) {
            if (playing) {
                YouTubeWebPlayer(
                    videoId = video.id,
                    modifier = Modifier.fillMaxSize(),
                    onLoadingChange = { playerLoading = it },
                    onError = { playerError = it }
                )
                if (playerLoading && playerError == null) {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.align(Alignment.Center).size(36.dp)
                    )
                }
                if (playerError != null) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.85f))
                            .padding(16.dp)
                    ) {
                        Text(
                            playerError!!,
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = {
                                playerError = null
                                playing = false
                            }) { Text("Tentar de novo") }
                            Button(onClick = {
                                try {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(video.url))
                                    )
                                } catch (_: Exception) {
                                }
                            }) { Text("Abrir no YouTube") }
                        }
                    }
                }
                // Fechar volta para a miniatura e para o vídeo.
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .clickable { playing = false; playerError = null; playerLoading = false }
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
                if (embeddable == false) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.72f))
                            .padding(16.dp)
                    ) {
                        Text(
                            "Este vídeo não toca dentro do aplicativo " +
                                "(o dono bloqueou a incorporação).",
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = {
                            try {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(video.url))
                                )
                            } catch (_: Exception) {
                            }
                        }) { Text("Abrir no YouTube") }
                    }
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = if (bmp != null) 0.18f else 0f))
                        .combinedClickable(
                            onClick = {
                                if (embeddable != false) {
                                    playerError = null; playing = true
                                }
                            },
                            onLongClick = { menuExpanded = true }
                        )
                ) {
                    if (embeddable != false) Box(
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
        if (showTitle && !title.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                title!!,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.SemiBold, fontSize = 14.sp
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 14.dp)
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

/**
 * WebView com o embed oficial do YouTube, com tela cheia dentro do app.
 *
 * Correções contra a "tela preta" ao dar play (v1.7):
 * - carrega a URL do embed DIRETO (loadUrl com Referer), em vez de um
 *   iframe dentro de HTML local: o YouTube passou a exigir Referer/origem
 *   válidos no embed e, sem isso, o player abre preto (erro 153);
 * - aceita cookies de terceiros (o player precisa deles);
 * - User-Agent de Chrome Android sem o marcador "wv" do WebView, que o
 *   YouTube trata mal em alguns aparelhos;
 * - layer de hardware explícita e poster de vídeo transparente;
 * - erro de rede/HTTP no frame principal vira aviso com fallback
 *   ("Abrir no YouTube"), nunca tela preta calada.
 */
@Composable
private fun YouTubeWebPlayer(
    videoId: String,
    modifier: Modifier = Modifier,
    onLoadingChange: (Boolean) -> Unit = {},
    onError: (String) -> Unit = {}
) {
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
                setLayerType(View.LAYER_TYPE_HARDWARE, null)
                // Cookies: o player do YouTube precisa de cookies de terceiros.
                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.databaseEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                settings.javaScriptCanOpenWindowsAutomatically = true
                settings.setSupportMultipleWindows(false)
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                settings.cacheMode = WebSettings.LOAD_DEFAULT
                // UA de Chrome Android comum, sem o "; wv" que marca WebView.
                val defaultUa = WebSettings.getDefaultUserAgent(ctx)
                settings.userAgentString = defaultUa
                    .replace("; wv", "")
                    .replace("Version/4.0 ", "")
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

                    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                        onLoadingChange(true)
                    }

                    override fun onPageFinished(view: WebView, url: String) {
                        onLoadingChange(false)
                    }

                    override fun onReceivedError(
                        view: WebView,
                        request: WebResourceRequest,
                        error: WebResourceError
                    ) {
                        if (request.isForMainFrame) {
                            onLoadingChange(false)
                            onError(
                                "Não consegui carregar o vídeo aqui dentro. " +
                                    "Confira sua internet ou abra no YouTube."
                            )
                        }
                    }

                    override fun onReceivedHttpError(
                        view: WebView,
                        request: WebResourceRequest,
                        errorResponse: WebResourceResponse
                    ) {
                        if (request.isForMainFrame && errorResponse.statusCode >= 400) {
                            onLoadingChange(false)
                            onError(
                                "O YouTube recusou tocar este vídeo aqui dentro " +
                                    "(erro ${errorResponse.statusCode}). " +
                                    "Ele pode ter a incorporação desativada pelo dono."
                            )
                        }
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    // Poster padrão transparente (o padrão do Android é preto).
                    override fun getDefaultVideoPoster(): AndroidBitmap =
                        AndroidBitmap.createBitmap(1, 1, AndroidBitmap.Config.ARGB_8888)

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
                    "https://www.youtube.com/embed/$videoId" +
                        "?autoplay=1&playsinline=1&rel=0&fs=1&enablejsapi=1"
                // Embed direto, com Referer válido: sem isso o YouTube abre
                // o player preto em WebView (erro 153).
                loadUrl(embedUrl, mapOf("Referer" to "https://www.youtube.com/"))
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
