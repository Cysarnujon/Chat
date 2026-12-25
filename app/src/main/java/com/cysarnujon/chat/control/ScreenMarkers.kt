package com.cysarnujon.chat.control

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.TextView

/**
 * Balõezinhos numerados sobre a tela (v3.3 — pedido dele:
 * "no YouTube tem como aparecer uns balãozinho do que ela
 * está vendo para mim dar o comando para ela?").
 *
 * Marcadores pequenos, meio transparentes e de cor suave,
 * sobre os itens que ela identificou na leitura da tela, com
 * o MESMO número da lista numerada que ela recebe — ele
 * comanda pelo número ("salva o 3 pra assistir mais tarde")
 * e os dois falam do mesmo item.
 *
 * Regras:
 * - toque atravessa (FLAG_NOT_TOUCHABLE): nunca bloqueia o
 *   dedo dele nem o vídeo;
 * - só com a permissão de sobreposição liberada e as
 *   chavinhas de controlar o celular e da bolinha ligadas;
 * - somem quando o controle para/a chamada termina e quando
 *   a tela muda sem dar para ressincronizar — marcador velho
 *   apontando para item errado é pior que nenhum marcador;
 * - não aparecem sobre o próprio Chat.
 */
object ScreenMarkers {

    /** Um marcador: número da lista, título e onde está. */
    data class Marker(
        val number: Int,
        val label: String,
        val bounds: Rect
    )

    /** Cor do cursor combinando com o tema (v3.13). */
    @Volatile
    var cursorColorArgb: Int = Color.rgb(45, 212, 191)

    private fun cursorWithAlpha(alpha: Int): Int = Color.argb(
        alpha, Color.red(cursorColorArgb),
        Color.green(cursorColorArgb), Color.blue(cursorColorArgb)
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private val views = mutableListOf<View>()
    private var windowManager: WindowManager? = null

    @Volatile
    var visiblePackage: String = ""
        private set

    val isVisible: Boolean get() = views.isNotEmpty()

    /** Pode mostrar? Permissão + chavinhas (v3.3). */
    fun canShow(context: Context): Boolean =
        (Build.VERSION.SDK_INT < 23 ||
            Settings.canDrawOverlays(context)) &&
            CommandToggles.isOn(context, "controlar_celular") &&
            CommandToggles.isOn(context, "bolinha")

    /**
     * Mostra os marcadores (thread principal). Lista vazia,
     * sem permissão, chavinha desligada ou tela do próprio
     * Chat: esconde em vez de mostrar errado.
     */
    fun show(context: Context, pkg: String, markers: List<Marker>) {
        val appContext = context.applicationContext
        mainHandler.post {
            hideLocked()
            if (markers.isEmpty() || pkg.isBlank() ||
                pkg == appContext.packageName ||
                !canShow(appContext)
            ) {
                visiblePackage = ""
                return@post
            }
            val wm = appContext.getSystemService(
                WindowManager::class.java
            ) ?: return@post
            windowManager = wm
            val density = appContext.resources.displayMetrics.density
            fun dp(value: Int): Int = (value * density).toInt()
            val size = dp(24)
            val type = if (Build.VERSION.SDK_INT >= 26) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }
            for (marker in markers.take(14)) {
                val view = TextView(appContext).apply {
                    text = marker.number.toString()
                    textSize = 12f
                    setTextColor(Color.WHITE)
                    gravity = Gravity.CENTER
                    // Meio transparente, cor suave (pedido dele):
                    // visível sem cobrir o vídeo nem pesar.
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(cursorWithAlpha(165))
                        setStroke(dp(1), Color.argb(200, 255, 255, 255))
                    }
                    contentDescription =
                        "Item ${marker.number}: ${marker.label}"
                }
                val params = WindowManager.LayoutParams(
                    size,
                    size,
                    type,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                    alpha = 0.92f
                    x = (marker.bounds.left + dp(6)).coerceAtLeast(0)
                    y = (marker.bounds.top + dp(6)).coerceAtLeast(0)
                }
                try {
                    wm.addView(view, params)
                    views.add(view)
                } catch (_: Exception) {
                    // Sem sobreposição de verdade: nenhum marcador
                    // pela metade.
                    hideLocked()
                    visiblePackage = ""
                    return@post
                }
            }
            visiblePackage = pkg
        }
    }

    /** Esconde marcadores/destaque (controle parou, tela mudou).
     * O cursor sempre ativo (v3.8) fica enquanto a chamada
     * estiver ativa; ele só some em setPersistentCursor(false)
     * ou hideCursor() explícito. */
    fun hide() {
        mainHandler.post {
            hideLocked()
            if (!persistentCursor) hideCursorLocked()
            hideHighlightLocked()
            visiblePackage = ""
        }
    }

    // ---- Cursor próprio dela (v3.4, igual ao Skydive) ----
    // Anel pequeno e meio transparente que se move até o alvo
    // ANTES de tocar, junto dos balõezinhos numerados, para ele
    // ver onde ela vai tocar. Toque atravessa, some sozinho e
    // nunca aparece sobre o próprio Chat.

    @Volatile
    private var persistentCursor = false

    val isPersistentCursor: Boolean get() = persistentCursor

    /** Cursor pode aparecer? Sobreposição + chavinha dele. */
    fun cursorAllowed(context: Context): Boolean =
        (Build.VERSION.SDK_INT < 23 ||
            Settings.canDrawOverlays(context)) &&
            CommandToggles.isOn(context, "cursor_sempre")

    /**
     * Cursor sempre ativo (v3.8 — pedido dele: "o cursor
     * fique sempre ativo na tela e eu veja onde ele está
     * mexendo"). Ligado no começo da chamada e desligado
     * quando ela termina: fica visível o tempo todo (sem
     * sumir sozinho), desliza até onde ela olha/age, toque
     * atravessa e nunca corta na borda. Sem permissão de
     * sobreposição ou com a chavinha desligada, não mostra
     * (e a bolinha continua como sempre).
     */
    fun setPersistentCursor(context: Context, on: Boolean) {
        val appContext = context.applicationContext
        if (!on) {
            persistentCursor = false
            hideCursor()
            return
        }
        if (!cursorAllowed(appContext)) {
            persistentCursor = false
            return
        }
        persistentCursor = true
        val metrics = appContext.resources.displayMetrics
        val x = if (cursorX >= 0) cursorX
            else (metrics.widthPixels * 3 / 4)
        val y = if (cursorY >= 0) cursorY
            else (metrics.heightPixels / 2)
        showCursor(
            appContext, "cursor-sempre",
            Rect(x, y, x + 1, y + 1), allowOwnPackage = true
        )
    }

    private var cursorView: View? = null
    @Volatile private var cursorX = -1
    @Volatile private var cursorY = -1
    @Volatile private var cursorLabel = ""

    /**
     * Onde o cursor está agora (v3.9, tela da bolinha):
     * posição em % da tela e o aplicativo/alvo, ou vazio
     * se o cursor não está na tela.
     */
    fun cursorInfo(context: Context): String {
        if (cursorX < 0 || cursorY < 0) return ""
        val metrics = context.applicationContext
            .resources.displayMetrics
        if (metrics.widthPixels <= 0 ||
            metrics.heightPixels <= 0
        ) return ""
        val px = cursorX * 100 / metrics.widthPixels
        val py = cursorY * 100 / metrics.heightPixels
        val where = when {
            px < 34 -> "à esquerda"
            px > 66 -> "à direita"
            else -> "no meio"
        } + when {
            py < 34 -> ", em cima"
            py > 66 -> ", embaixo"
            else -> ""
        }
        // v3.10: o rótulo interno (pacote do aplicativo ou
        // "cursor") não entra na frase — saía torto, tipo
        // "Cursor no meio (50% × 50%) em cursor".
        return "Cursor $where ($px% × $py%)"
    }
    /**
     * Posição do cursor como fração da tela (0..1), para
     * desenhar o cursor por cima da prévia do celular na
     * tela do que ela está fazendo (v3.10). Null se o
     * cursor ainda não tem posição conhecida.
     */
    fun cursorFraction(context: Context): Pair<Float, Float>? {
        if (cursorX < 0 || cursorY < 0) return null
        val metrics = context.applicationContext
            .resources.displayMetrics
        if (metrics.widthPixels <= 0 ||
            metrics.heightPixels <= 0
        ) return null
        return (cursorX.toFloat() / metrics.widthPixels)
            .coerceIn(0f, 1f) to
            (cursorY.toFloat() / metrics.heightPixels)
                .coerceIn(0f, 1f)
    }

    /** Move o cursor para uma fração da tela (touchpad dele). */
    fun moveCursorToFraction(
        context: Context, fx: Float, fy: Float
    ): Boolean {
        val metrics = context.applicationContext
            .resources.displayMetrics
        val x = (fx.coerceIn(0f, 1f) * metrics.widthPixels).toInt()
        val y = (fy.coerceIn(0f, 1f) * metrics.heightPixels).toInt()
        return showCursor(
            context, "cursor", Rect(x, y, x + 1, y + 1),
            allowOwnPackage = true
        )
    }

    private var highlightView: View? = null
    private var cursorHideRunnable: Runnable? = null

    /**
     * Move o cursor até o centro do alvo (thread qualquer).
     * Devolve true se deu para mostrar (permissão + chavinhas).
     */
    fun showCursor(
        context: Context,
        pkg: String,
        bounds: Rect,
        allowOwnPackage: Boolean = false
    ): Boolean {
        val appContext = context.applicationContext
        if (pkg.isBlank() ||
            (!allowOwnPackage && pkg == appContext.packageName) ||
            !cursorAllowed(appContext)
        ) {
            return false
        }
        val metrics = appContext.resources.displayMetrics
        val density0 = metrics.density
        val half = (22 * density0).toInt()
        // Nunca cortado na borda (v3.8): centro limitado para
        // o anel inteiro caber na tela.
        val targetX = bounds.centerX().coerceIn(
            half, (metrics.widthPixels - half).coerceAtLeast(half)
        )
        val targetY = bounds.centerY().coerceIn(
            half, (metrics.heightPixels - half).coerceAtLeast(half)
        )
        mainHandler.post {
            val wm = appContext.getSystemService(
                WindowManager::class.java
            ) ?: return@post
            windowManager = wm
            val density = appContext.resources.displayMetrics.density
            fun dp(value: Int): Int = (value * density).toInt()
            val size = dp(44)
            var view = cursorView
            if (view == null) {
                view = View(appContext).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(cursorWithAlpha(70))
                        setStroke(dp(3), cursorWithAlpha(230))
                    }
                    contentDescription = "Cursor dela: onde ela vai tocar"
                }
                val type = if (Build.VERSION.SDK_INT >= 26) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    @Suppress("DEPRECATION")
                    WindowManager.LayoutParams.TYPE_PHONE
                }
                val params = WindowManager.LayoutParams(
                    size,
                    size,
                    type,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                    alpha = 0.95f
                    // Nasce onde estava (ou no centro) e desliza
                    // até o alvo: ele acompanha o movimento.
                    x = (if (cursorX >= 0) cursorX else targetX) - size / 2
                    y = (if (cursorY >= 0) cursorY else targetY) - size / 2
                }
                try {
                    wm.addView(view, params)
                    cursorView = view
                } catch (_: Exception) {
                    cursorView = null
                    return@post
                }
            }
            val params = view.layoutParams as WindowManager.LayoutParams
            val fromX = params.x + size / 2
            val fromY = params.y + size / 2
            val steps = 10
            for (step in 1..steps) {
                mainHandler.postDelayed({
                    if (cursorView !== view) return@postDelayed
                    val fraction = step.toFloat() / steps
                    params.x = (fromX +
                        (targetX - fromX) * fraction).toInt() - size / 2
                    params.y = (fromY +
                        (targetY - fromY) * fraction).toInt() - size / 2
                    try {
                        wm.updateViewLayout(view, params)
                    } catch (_: Exception) {
                    }
                }, step * 32L)
            }
            cursorX = targetX
            cursorY = targetY
            cursorLabel = pkg
            cursorHideRunnable?.let {
                mainHandler.removeCallbacks(it)
            }
            if (!persistentCursor) {
                val hideLater = Runnable { hideCursorLocked() }
                cursorHideRunnable = hideLater
                mainHandler.postDelayed(hideLater, 2600)
            }
        }
        return true
    }

    /** Esconde o cursor (parou, encerrou, mudou de tela). */
    fun hideCursor() {
        mainHandler.post { hideCursorLocked() }
    }

    private fun hideCursorLocked() {
        cursorHideRunnable?.let { mainHandler.removeCallbacks(it) }
        cursorHideRunnable = null
        val view = cursorView
        cursorView = null
        if (view != null) {
            try {
                windowManager?.removeView(view)
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Destaque do modo ensinar (v3.4): moldura meio transparente
     * em volta do item onde ELE deve tocar, junto do cursor.
     * Fica até o próximo passo ou até esconder; toque atravessa.
     */
    fun showHighlight(context: Context, pkg: String, bounds: Rect): Boolean {
        val appContext = context.applicationContext
        if (pkg.isBlank() || pkg == appContext.packageName ||
            !canShow(appContext)
        ) {
            return false
        }
        mainHandler.post {
            hideHighlightLocked()
            val wm = appContext.getSystemService(
                WindowManager::class.java
            ) ?: return@post
            windowManager = wm
            val density = appContext.resources.displayMetrics.density
            fun dp(value: Int): Int = (value * density).toInt()
            val pad = dp(4)
            val view = View(appContext).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(10).toFloat()
                    setColor(cursorWithAlpha(45))
                    setStroke(dp(3), cursorWithAlpha(235))
                }
                contentDescription = "Toque aqui"
            }
            val type = if (Build.VERSION.SDK_INT >= 26) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }
            val params = WindowManager.LayoutParams(
                (bounds.width() + pad * 2).coerceAtLeast(dp(44)),
                (bounds.height() + pad * 2).coerceAtLeast(dp(44)),
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                alpha = 0.95f
                x = (bounds.left - pad).coerceAtLeast(0)
                y = (bounds.top - pad).coerceAtLeast(0)
            }
            try {
                wm.addView(view, params)
                highlightView = view
            } catch (_: Exception) {
                highlightView = null
            }
        }
        return true
    }

    fun hideHighlight() {
        mainHandler.post { hideHighlightLocked() }
    }

    private fun hideHighlightLocked() {
        val view = highlightView
        highlightView = null
        if (view != null) {
            try {
                windowManager?.removeView(view)
            } catch (_: Exception) {
            }
        }
    }

    private fun hideLocked() {
        val wm = windowManager
        for (view in views) {
            try {
                wm?.removeView(view)
            } catch (_: Exception) {
            }
        }
        views.clear()
    }
}
