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
                        setColor(Color.argb(165, 13, 148, 136))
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

    /** Esconde todos (controle parou, chamada acabou, tela mudou). */
    fun hide() {
        mainHandler.post {
            hideLocked()
            visiblePackage = ""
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
