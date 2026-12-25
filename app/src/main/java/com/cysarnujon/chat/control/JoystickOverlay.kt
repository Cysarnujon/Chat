package com.cysarnujon.chat.control

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import kotlin.math.hypot
import kotlin.math.min

/**
 * Direcional flutuante (v3.16 — pedido dele: "uma
 * janelinha flutuante para eu poder controlar essa
 * mãozinha dela", "os direcionais que às vezes tem no
 * jogo, tipo uma bolinha redonda").
 *
 * Bolinha redonda discreta e meio transparente por cima
 * dos outros aplicativos durante a chamada:
 * - empurrar/arrastar dentro dela move a mãozinha dela
 *   na mesma direção (quanto mais empurra, mais anda);
 * - toque curto clica onde a mãozinha está;
 * - arrastar pela borda move a janelinha para onde ele
 *   quiser (inteira, sem cortar na tela);
 * - segurar esconde até a próxima chamada (a chavinha em
 *   Comandos ativos liga/desliga de vez).
 * Não pausa ela e não bloqueia o resto da tela: só a
 * bolinha recebe toque. Diferente da bolinha da chamada
 * (ícone do aplicativo): esta é um direcional com a
 * bolinha interna que se mexe.
 */
object JoystickOverlay {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var view: JoystickView? = null
    private var windowManager: WindowManager? = null
    @Volatile
    private var hiddenThisCall = false

    fun canShow(context: Context): Boolean =
        (Build.VERSION.SDK_INT < 23 ||
            Settings.canDrawOverlays(context)) &&
            CommandToggles.isOn(context, "direcional_flutuante")

    /** Mostra/esconde junto da chamada (como o cursor). */
    fun setForCall(context: Context, on: Boolean) {
        val appContext = context.applicationContext
        if (!on) {
            hiddenThisCall = false
            hide()
            return
        }
        if (hiddenThisCall || !canShow(appContext)) return
        mainHandler.post { showLocked(appContext) }
    }

    fun hide() {
        mainHandler.post {
            val current = view
            view = null
            if (current != null) {
                try {
                    windowManager?.removeView(current)
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun showLocked(context: Context) {
        if (view != null) return
        val wm = context.getSystemService(
            WindowManager::class.java
        ) ?: return
        windowManager = wm
        val density = context.resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density).toInt()
        val size = dp(92)
        val metrics = context.resources.displayMetrics
        val prefs = context.getSharedPreferences(
            "direcional", Context.MODE_PRIVATE
        )
        val type = if (Build.VERSION.SDK_INT >= 26) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val params = WindowManager.LayoutParams(
            size, size, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            alpha = 0.92f
            x = prefs.getInt(
                "x", metrics.widthPixels - size - dp(18)
            ).coerceIn(
                dp(8),
                (metrics.widthPixels - size - dp(8))
                    .coerceAtLeast(dp(8))
            )
            y = prefs.getInt(
                "y", metrics.heightPixels * 2 / 3
            ).coerceIn(
                dp(8),
                (metrics.heightPixels - size - dp(8))
                    .coerceAtLeast(dp(8))
            )
        }
        val joystick = JoystickView(context).apply {
            contentDescription =
                "Direcional flutuante: empurre para mover a " +
                    "mãozinha dela, toque para clicar onde " +
                    "ela está, arraste pela borda para mover " +
                    "a janelinha, segure para esconder."
            onMove = { dxFraction, dyFraction ->
                // Empurrar move a mãozinha na hora, sem
                // pausar ela (uso compartilhado, v3.14).
                PhoneControl.userTookControl()
                val current = ScreenMarkers
                    .cursorFraction(context)
                    ?: (0.75f to 0.5f)
                ScreenMarkers.moveCursorDirect(
                    context,
                    current.first + dxFraction,
                    current.second + dyFraction
                )
            }
            onTap = {
                PhoneControl.userTookControl()
                val current = ScreenMarkers
                    .cursorFraction(context)
                if (current != null) {
                    Thread {
                        PhoneControl.userTapAtFraction(
                            current.first, current.second
                        )
                    }.start()
                }
            }
            onDragWindow = { dx, dy ->
                params.x = (params.x + dx).coerceIn(
                    dp(8),
                    (metrics.widthPixels - size - dp(8))
                        .coerceAtLeast(dp(8))
                )
                params.y = (params.y + dy).coerceIn(
                    dp(8),
                    (metrics.heightPixels - size - dp(8))
                        .coerceAtLeast(dp(8))
                )
                try {
                    wm.updateViewLayout(this, params)
                } catch (_: Exception) {
                }
                prefs.edit()
                    .putInt("x", params.x)
                    .putInt("y", params.y)
                    .apply()
            }
            onHide = {
                hiddenThisCall = true
                hide()
            }
        }
        try {
            wm.addView(joystick, params)
            view = joystick
        } catch (_: Exception) {
            view = null
        }
    }

    private class JoystickView(context: Context) : View(context) {
        var onMove: (Float, Float) -> Unit = { _, _ -> }
        var onTap: () -> Unit = {}
        var onDragWindow: (Int, Int) -> Unit = { _, _ -> }
        var onHide: () -> Unit = {}

        private var knobX = 0f
        private var knobY = 0f
        private var downAt = 0L
        private var downX = 0f
        private var downY = 0f
        private var lastRawX = 0f
        private var lastRawY = 0f
        private var mode = 0 // 0 nada, 1 direcional, 2 janela
        private var moved = false
        private val handler = Handler(Looper.getMainLooper())
        private val longPress = Runnable {
            if (mode != 0 && !moved) onHide()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            val cx = w / 2
            val cy = h / 2
            val radius = min(w, h) / 2 - 2f
            // Base translúcida com anel na cor do tema.
            val base = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(105, 18, 18, 22)
                style = Paint.Style.FILL
            }
            canvas.drawCircle(cx, cy, radius, base)
            val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ScreenMarkers.cursorColorArgb
                alpha = 200
                style = Paint.Style.STROKE
                strokeWidth = w * 0.035f
            }
            canvas.drawCircle(cx, cy, radius - w * 0.02f, ring)
            // Setinhas discretas.
            val arrow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(170, 255, 255, 255)
                style = Paint.Style.FILL
            }
            val a = radius * 0.14f
            val d = radius * 0.78f
            fun triangle(
                x1: Float, y1: Float,
                x2: Float, y2: Float,
                x3: Float, y3: Float
            ) {
                val path = android.graphics.Path().apply {
                    moveTo(x1, y1); lineTo(x2, y2)
                    lineTo(x3, y3); close()
                }
                canvas.drawPath(path, arrow)
            }
            triangle(cx, cy - d - a, cx - a, cy - d + a, cx + a, cy - d + a)
            triangle(cx, cy + d + a, cx - a, cy + d - a, cx + a, cy + d - a)
            triangle(cx - d - a, cy, cx - d + a, cy - a, cx - d + a, cy + a)
            triangle(cx + d + a, cy, cx + d - a, cy - a, cx + d - a, cy + a)
            // Bolinha interna (o direcional), com sombra.
            val knobRadius = radius * 0.38f
            val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(120, 0, 0, 0)
                style = Paint.Style.FILL
            }
            canvas.drawCircle(
                cx + knobX, cy + knobY + knobRadius * 0.12f,
                knobRadius, shadow
            )
            val knob = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ScreenMarkers.cursorColorArgb
                alpha = 235
                style = Paint.Style.FILL
            }
            canvas.drawCircle(cx + knobX, cy + knobY, knobRadius, knob)
            val knobStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(220, 20, 20, 20)
                style = Paint.Style.STROKE
                strokeWidth = w * 0.025f
            }
            canvas.drawCircle(
                cx + knobX, cy + knobY, knobRadius, knobStroke
            )
            val shine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(120, 255, 255, 255)
                style = Paint.Style.FILL
            }
            canvas.drawCircle(
                cx + knobX - knobRadius * 0.32f,
                cy + knobY - knobRadius * 0.36f,
                knobRadius * 0.30f, shine
            )
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            val cx = width / 2f
            val cy = height / 2f
            val radius = min(width, height) / 2f
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downAt = System.currentTimeMillis()
                    downX = event.x
                    downY = event.y
                    lastRawX = event.rawX
                    lastRawY = event.rawY
                    moved = false
                    // Borda externa arrasta a janelinha;
                    // dentro é o direcional.
                    val dist = hypot(event.x - cx, event.y - cy)
                    mode = if (dist > radius * 0.82f) 2 else 1
                    handler.postDelayed(longPress, 650)
                    if (mode == 1) updateKnob(event.x, event.y)
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (hypot(event.x - downX, event.y - downY) >
                        radius * 0.18f
                    ) {
                        moved = true
                        handler.removeCallbacks(longPress)
                    }
                    if (mode == 2) {
                        onDragWindow(
                            (event.rawX - lastRawX).toInt(),
                            (event.rawY - lastRawY).toInt()
                        )
                    } else if (mode == 1) {
                        val beforeX = knobX
                        val beforeY = knobY
                        updateKnob(event.x, event.y)
                        // Empurrar anda proporcional: da
                        // bolinha para a fração da tela.
                        onMove(
                            (knobX - beforeX) / radius * 0.22f,
                            (knobY - beforeY) / radius * 0.22f
                        )
                    }
                    lastRawX = event.rawX
                    lastRawY = event.rawY
                    return true
                }
                MotionEvent.ACTION_UP,
                MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(longPress)
                    val quick =
                        System.currentTimeMillis() - downAt < 300
                    if (event.actionMasked ==
                        MotionEvent.ACTION_UP &&
                        mode == 1 && quick && !moved
                    ) {
                        onTap()
                    }
                    mode = 0
                    knobX = 0f
                    knobY = 0f
                    invalidate()
                    return true
                }
            }
            return super.onTouchEvent(event)
        }

        private fun updateKnob(x: Float, y: Float) {
            val cx = width / 2f
            val cy = height / 2f
            val maxDist = min(width, height) / 2f * 0.55f
            var dx = x - cx
            var dy = y - cy
            val dist = hypot(dx, dy)
            if (dist > maxDist && dist > 0) {
                dx = dx / dist * maxDist
                dy = dy / dist * maxDist
            }
            knobX = dx
            knobY = dy
            invalidate()
        }
    }
}
