package com.cysarnujon.chat.control

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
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
 * dos outros aplicativos durante a chamada. Gestos:
 * - empurrar dentro do círculo (inclusive nas setinhas)
 *   move a mãozinha CONTINUAMENTE enquanto o dedo ficar
 *   empurrado, sem precisar empurrar várias vezes: a
 *   velocidade cresce com a distância do centro — perto
 *   do centro anda devagar e preciso, empurrando até as
 *   setinhas atravessa a tela em ~1,7s. Soltar para;
 * - toque curto perto do centro clica onde a mãozinha
 *   está (se ela ainda não existir, nasce no centro da
 *   tela e o clique/movimento parte dali);
 * - mover a janelinha é SÓ pelo anel externo fino (os
 *   últimos ~12% do raio, a faixa com pontinhos na
 *   borda): empurrar em qualquer outro ponto, setinhas
 *   incluídas, é direcional e nunca arrasta a janela;
 * - segurar parado (sem empurrar) esconde o direcional
 *   e deixa uma alçinha discreta na borda da tela;
 *   tocar nela traz o direcional de volta na hora, na
 *   mesma chamada. A alçinha some quando a chamada
 *   termina (a chavinha em Comandos ativos e a
 *   permissão de sobreposição valem para os dois).
 * Não pausa ela e não bloqueia o resto da tela: só a
 * bolinha (ou a alçinha) recebe toque. Diferente da
 * bolinha da chamada (ícone do aplicativo): esta é um
 * direcional com a bolinha interna que se mexe.
 */
object JoystickOverlay {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var view: JoystickView? = null
    private var handleView: HandleView? = null
    private var windowManager: WindowManager? = null
    // Escondido pelo gesto de segurar, nesta chamada:
    // fica só a alçinha na borda até ele tocar nela.
    @Volatile
    private var hiddenThisCall = false
    @Volatile
    private var inCall = false
    // Última posição/tamanho da janelinha, para a alçinha
    // nascer na borda mais perto e na mesma altura.
    private var lastX = 0
    private var lastY = 0
    private var lastSize = 0
    private var lastTookControlAt = 0L

    fun canShow(context: Context): Boolean =
        (Build.VERSION.SDK_INT < 23 ||
            Settings.canDrawOverlays(context)) &&
            CommandToggles.isOn(context, "direcional_flutuante")

    /** Mostra/esconde junto da chamada (como o cursor). */
    fun setForCall(context: Context, on: Boolean) {
        val appContext = context.applicationContext
        if (!on) {
            inCall = false
            hiddenThisCall = false
            hide()
            return
        }
        inCall = true
        mainHandler.post {
            if (!inCall) return@post
            if (!canShow(appContext)) {
                // Chavinha desligada ou sem permissão:
                // nem direcional nem alçinha.
                removeLocked(view); view = null
                removeLocked(handleView); handleView = null
                return@post
            }
            if (hiddenThisCall) {
                // Ele escondeu nesta chamada: mantém só
                // a alçinha, sem reabrir o direcional.
                if (view == null) showHandleLocked(appContext)
            } else {
                showLocked(appContext)
            }
        }
    }

    fun hide() {
        mainHandler.post {
            removeLocked(view); view = null
            removeLocked(handleView); handleView = null
        }
    }

    /** Segurar parado: some o direcional, fica a alçinha. */
    private fun minimize(context: Context) {
        mainHandler.post {
            if (!inCall) return@post
            hiddenThisCall = true
            removeLocked(view); view = null
            if (canShow(context)) showHandleLocked(context)
        }
    }

    /** Toque na alçinha: o direcional volta na hora. */
    private fun restore(context: Context) {
        mainHandler.post {
            if (!inCall) return@post
            if (!canShow(context)) {
                removeLocked(handleView); handleView = null
                return@post
            }
            hiddenThisCall = false
            showLocked(context)
        }
    }

    private fun removeLocked(target: View?) {
        if (target == null) return
        try {
            windowManager?.removeView(target)
        } catch (_: Exception) {
        }
    }

    private fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density)
            .toInt()

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= 26) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun showLocked(context: Context) {
        if (view != null) return
        val wm = context.getSystemService(
            WindowManager::class.java
        ) ?: return
        windowManager = wm
        // Voltando da alçinha: ela sai antes.
        removeLocked(handleView); handleView = null
        val size = dp(context, 104)
        val metrics = context.resources.displayMetrics
        val prefs = context.getSharedPreferences(
            "direcional", Context.MODE_PRIVATE
        )
        val params = WindowManager.LayoutParams(
            size, size, overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            alpha = 0.92f
            x = prefs.getInt(
                "x", metrics.widthPixels - size - dp(context, 18)
            ).coerceIn(
                dp(context, 8),
                (metrics.widthPixels - size - dp(context, 8))
                    .coerceAtLeast(dp(context, 8))
            )
            y = prefs.getInt(
                "y", metrics.heightPixels * 2 / 3
            ).coerceIn(
                dp(context, 8),
                (metrics.heightPixels - size - dp(context, 8))
                    .coerceAtLeast(dp(context, 8))
            )
        }
        lastX = params.x
        lastY = params.y
        lastSize = size
        val joystick = JoystickView(context).apply {
            contentDescription =
                "Direcional flutuante: empurre e segure " +
                    "para mover a mãozinha dela sem parar, " +
                    "toque curto no centro para clicar onde " +
                    "ela está, arraste pelo anel da borda " +
                    "para mover a janelinha, segure parado " +
                    "para esconder."
            onMove = { dxFraction, dyFraction ->
                // Empurrar move a mãozinha na hora, sem
                // pausar ela (uso compartilhado, v3.14).
                // O aviso de "ele assumiu" não precisa
                // repetir a cada quadro do movimento.
                val now = SystemClock.uptimeMillis()
                if (now - lastTookControlAt > 400) {
                    lastTookControlAt = now
                    PhoneControl.userTookControl()
                }
                // Sem mãozinha ainda: nasce no centro e
                // anda a partir dali, em vez de nada.
                val current = ScreenMarkers
                    .cursorFraction(context)
                    ?: (0.5f to 0.5f)
                ScreenMarkers.moveCursorDirect(
                    context,
                    current.first + dxFraction,
                    current.second + dyFraction
                )
            }
            onTap = {
                PhoneControl.userTookControl()
                // Sem mãozinha ainda: mostra no centro e
                // clica ali mesmo.
                val current = ScreenMarkers
                    .cursorFraction(context)
                    ?: (0.5f to 0.5f).also { center ->
                        ScreenMarkers.moveCursorDirect(
                            context, center.first, center.second
                        )
                    }
                Thread {
                    PhoneControl.userTapAtFraction(
                        current.first, current.second
                    )
                }.start()
            }
            onDragWindow = { dx, dy ->
                params.x = (params.x + dx).coerceIn(
                    dp(context, 8),
                    (metrics.widthPixels - size - dp(context, 8))
                        .coerceAtLeast(dp(context, 8))
                )
                params.y = (params.y + dy).coerceIn(
                    dp(context, 8),
                    (metrics.heightPixels - size - dp(context, 8))
                        .coerceAtLeast(dp(context, 8))
                )
                lastX = params.x
                lastY = params.y
                try {
                    wm.updateViewLayout(this, params)
                } catch (_: Exception) {
                }
                prefs.edit()
                    .putInt("x", params.x)
                    .putInt("y", params.y)
                    .apply()
            }
            onHide = { minimize(context) }
        }
        try {
            wm.addView(joystick, params)
            view = joystick
        } catch (_: Exception) {
            view = null
            // Se o direcional não entrou, deixa pelo
            // menos a alçinha para ele tentar de novo.
            if (inCall) {
                hiddenThisCall = true
                showHandleLocked(context)
            }
        }
    }

    /** Alçinha mínima na borda, para trazer de volta. */
    private fun showHandleLocked(context: Context) {
        if (handleView != null || view != null) return
        val wm = context.getSystemService(
            WindowManager::class.java
        ) ?: return
        windowManager = wm
        val metrics = context.resources.displayMetrics
        val width = dp(context, 30)
        val height = dp(context, 64)
        // Borda mais perto de onde a janelinha estava,
        // na mesma altura dela.
        val onLeft = lastSize <= 0 ||
            lastX + lastSize / 2 < metrics.widthPixels / 2
        val params = WindowManager.LayoutParams(
            width, height, overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            alpha = 0.92f
            x = if (onLeft) 0 else metrics.widthPixels - width
            val centerY = if (lastSize > 0) {
                lastY + lastSize / 2
            } else {
                metrics.heightPixels * 2 / 3
            }
            y = (centerY - height / 2).coerceIn(
                dp(context, 8),
                (metrics.heightPixels - height - dp(context, 8))
                    .coerceAtLeast(dp(context, 8))
            )
        }
        val handle = HandleView(context, pointsRight = onLeft)
            .apply {
                contentDescription =
                    "Mostrar o direcional flutuante de novo."
                onTap = { restore(context) }
            }
        try {
            wm.addView(handle, params)
            handleView = handle
        } catch (_: Exception) {
            handleView = null
        }
    }

    /**
     * Alçinha discreta encostada na borda da tela, com
     * uma setinha apontando para dentro. Toque nela e o
     * direcional volta; ela some com o fim da chamada.
     */
    private class HandleView(
        context: Context,
        private val pointsRight: Boolean
    ) : View(context) {
        var onTap: () -> Unit = {}

        private var downAt = 0L
        private var downRawX = 0f
        private var downRawY = 0f

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            val corner = w * 0.55f
            val body = RectF(1f, 1f, w - 1f, h - 1f)
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(130, 18, 18, 22)
                style = Paint.Style.FILL
            }
            canvas.drawRoundRect(body, corner, corner, fill)
            val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ScreenMarkers.cursorColorArgb
                alpha = 210
                style = Paint.Style.STROKE
                strokeWidth = w * 0.09f
            }
            canvas.drawRoundRect(body, corner, corner, ring)
            // Setinha apontando para dentro da tela.
            val cx = w / 2
            val cy = h / 2
            val a = w * 0.22f
            val dir = if (pointsRight) 1f else -1f
            val chevron = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(230, 255, 255, 255)
                style = Paint.Style.STROKE
                strokeWidth = w * 0.11f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val path = Path().apply {
                moveTo(cx - dir * a, cy - a * 1.4f)
                lineTo(cx + dir * a, cy)
                lineTo(cx - dir * a, cy + a * 1.4f)
            }
            canvas.drawPath(path, chevron)
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downAt = System.currentTimeMillis()
                    downRawX = event.rawX
                    downRawY = event.rawY
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    val quick =
                        System.currentTimeMillis() - downAt < 600
                    val still = hypot(
                        event.rawX - downRawX,
                        event.rawY - downRawY
                    ) < resources.displayMetrics.density * 24
                    if (quick && still) onTap()
                    return true
                }
                MotionEvent.ACTION_CANCEL -> return true
            }
            return super.onTouchEvent(event)
        }
    }

    private class JoystickView(context: Context) : View(context) {
        var onMove: (Float, Float) -> Unit = { _, _ -> }
        var onTap: () -> Unit = {}
        var onDragWindow: (Int, Int) -> Unit = { _, _ -> }
        var onHide: () -> Unit = {}

        private var knobX = 0f
        private var knobY = 0f
        // Empurrão atual, normalizado (-1..1 em cada
        // eixo; 1 = dedo nas setinhas/borda interna).
        private var pushX = 0f
        private var pushY = 0f
        // Velocidade atual da mãozinha (fração da tela
        // por segundo), suavizada a cada quadro.
        private var velX = 0f
        private var velY = 0f
        private var lastTickAt = 0L
        // Quanto a mãozinha já andou neste toque: se
        // andou, soltar não vira clique.
        private var cursorTravel = 0f
        private var downAt = 0L
        private var downX = 0f
        private var downY = 0f
        private var downDist = 0f
        private var lastRawX = 0f
        private var lastRawY = 0f
        private var mode = 0 // 0 nada, 1 direcional, 2 janela
        private var moved = false
        private val handler = Handler(Looper.getMainLooper())
        private val longPress = Runnable {
            // Segurar parado esconde; empurrando, não.
            if (mode != 0 && !moved &&
                hypot(pushX, pushY) <= DEAD_ZONE
            ) {
                stopGesture()
                onHide()
            }
        }
        // Laço do movimento contínuo: enquanto o dedo
        // estiver empurrado, a mãozinha anda sozinha na
        // direção do empurrão, quadro a quadro.
        private val moveLoop = object : Runnable {
            override fun run() {
                if (mode != 1) return
                val now = SystemClock.uptimeMillis()
                val dt = (now - lastTickAt)
                    .coerceIn(0L, 50L) / 1000f
                lastTickAt = now
                if (dt > 0f) stepMovement(dt)
                handler.postDelayed(this, TICK_MS)
            }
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
            // Faixa do anel externo fino: é só ela que
            // arrasta a janelinha (últimos ~12% do raio).
            // Acende um pouco quando está arrastando.
            val dragBand = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ScreenMarkers.cursorColorArgb
                alpha = if (mode == 2) 165 else 70
                style = Paint.Style.STROKE
                strokeWidth = radius * (1f - RING_FRACTION)
            }
            canvas.drawCircle(
                cx, cy,
                radius * (1f + RING_FRACTION) / 2, dragBand
            )
            // Pontinhos na faixa, como pegada do anel.
            val grip = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(110, 255, 255, 255)
                style = Paint.Style.FILL
            }
            val gripDist = radius * (1f + RING_FRACTION) / 2
            val gripOffset = gripDist * 0.7071f
            for (sx in intArrayOf(-1, 1)) {
                for (sy in intArrayOf(-1, 1)) {
                    canvas.drawCircle(
                        cx + sx * gripOffset,
                        cy + sy * gripOffset,
                        radius * 0.028f, grip
                    )
                }
            }
            // Anel que separa o direcional do anel de
            // arrastar: dentro dele tudo é empurrão.
            val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ScreenMarkers.cursorColorArgb
                alpha = 200
                style = Paint.Style.STROKE
                strokeWidth = w * 0.03f
            }
            canvas.drawCircle(cx, cy, radius * RING_FRACTION, ring)
            // Setinhas discretas, dentro da área do
            // direcional: tocar nelas empurra, não arrasta.
            val arrow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(175, 255, 255, 255)
                style = Paint.Style.FILL
            }
            val a = radius * 0.13f
            val d = radius * 0.70f
            fun triangle(
                x1: Float, y1: Float,
                x2: Float, y2: Float,
                x3: Float, y3: Float
            ) {
                val path = Path().apply {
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
            val knobRadius = radius * 0.34f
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
                    downDist = hypot(event.x - cx, event.y - cy)
                    lastRawX = event.rawX
                    lastRawY = event.rawY
                    moved = false
                    cursorTravel = 0f
                    velX = 0f
                    velY = 0f
                    // Só o anel externo fino arrasta a
                    // janelinha; todo o resto (setinhas
                    // incluídas) é direcional.
                    mode = if (downDist > radius * RING_FRACTION) {
                        2
                    } else {
                        1
                    }
                    handler.removeCallbacks(longPress)
                    handler.postDelayed(longPress, 650)
                    if (mode == 1) {
                        updateKnob(event.x, event.y)
                        // Começa o laço: segurar empurrado
                        // anda sem parar, até soltar.
                        lastTickAt = SystemClock.uptimeMillis()
                        handler.removeCallbacks(moveLoop)
                        handler.postDelayed(moveLoop, TICK_MS)
                    } else {
                        invalidate()
                    }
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
                        // Só atualiza a direção/força do
                        // empurrão; quem anda é o laço.
                        updateKnob(event.x, event.y)
                    }
                    lastRawX = event.rawX
                    lastRawY = event.rawY
                    return true
                }
                MotionEvent.ACTION_POINTER_DOWN -> {
                    // Segundo dedo: cancela o gesto para a
                    // mãozinha não pular.
                    handler.removeCallbacks(longPress)
                    stopGesture()
                    return true
                }
                MotionEvent.ACTION_UP,
                MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(longPress)
                    val quick =
                        System.currentTimeMillis() - downAt < 300
                    // Toque curto perto do centro, sem a
                    // mãozinha ter andado, clica onde ela
                    // está. Empurrão não vira clique.
                    val tap = event.actionMasked ==
                        MotionEvent.ACTION_UP &&
                        mode == 1 && quick && !moved &&
                        cursorTravel < 0.004f &&
                        downDist <= radius * 0.60f
                    stopGesture()
                    if (tap) onTap()
                    return true
                }
            }
            return super.onTouchEvent(event)
        }

        override fun onDetachedFromWindow() {
            // Janela removida (escondeu/chamada acabou):
            // nenhum laço fica rodando atrás.
            handler.removeCallbacks(moveLoop)
            handler.removeCallbacks(longPress)
            mode = 0
            super.onDetachedFromWindow()
        }

        /** Para o laço e volta a bolinha para o centro. */
        private fun stopGesture() {
            handler.removeCallbacks(moveLoop)
            mode = 0
            pushX = 0f
            pushY = 0f
            velX = 0f
            velY = 0f
            knobX = 0f
            knobY = 0f
            invalidate()
        }

        private fun updateKnob(x: Float, y: Float) {
            val cx = width / 2f
            val cy = height / 2f
            val radius = min(width, height) / 2f
            // Força do empurrão: 0 no centro, 1 com o
            // dedo nas setinhas/borda interna do anel.
            val maxPushDist = radius * RING_FRACTION
            val dx = x - cx
            val dy = y - cy
            val dist = hypot(dx, dy)
            if (dist > 0f) {
                val strength = min(dist, maxPushDist) /
                    maxPushDist
                pushX = dx / dist * strength
                pushY = dy / dist * strength
            } else {
                pushX = 0f
                pushY = 0f
            }
            // A bolinha acompanha o dedo (proporcional,
            // sem sair do círculo).
            val maxKnobDist = radius * 0.60f
            knobX = pushX * maxKnobDist
            knobY = pushY * maxKnobDist
            if (hypot(pushX, pushY) > DEAD_ZONE) {
                // Empurrando não esconde, mesmo parado.
                handler.removeCallbacks(longPress)
            } else if (!moved && cursorTravel < 0.004f) {
                // Voltou ao centro sem ter andado: o
                // segurar-para-esconder volta a valer,
                // contando do zero.
                handler.removeCallbacks(longPress)
                handler.postDelayed(longPress, 650)
            }
            invalidate()
        }

        /**
         * Um quadro do movimento contínuo: velocidade
         * alvo proporcional ao empurrão (curva suave —
         * começo preciso, fim rápido), velocidade atual
         * perseguindo o alvo sem saltos.
         */
        private fun stepMovement(dt: Float) {
            val magnitude = hypot(pushX, pushY)
            var targetX = 0f
            var targetY = 0f
            if (magnitude > DEAD_ZONE) {
                val scaled = ((magnitude - DEAD_ZONE) /
                    (1f - DEAD_ZONE)).coerceIn(0f, 1f)
                val factor = scaled * scaled * 0.65f +
                    scaled * 0.35f
                val speed = MAX_SPEED * factor
                targetX = pushX / magnitude * speed
                targetY = pushY / magnitude * speed
            }
            // Acelera suave e freia um pouco mais rápido,
            // para parar perto de onde ele soltou o
            // empurrão, sem deslizar demais.
            val braking = hypot(targetX, targetY) <
                hypot(velX, velY)
            val blend = min(1f, dt * if (braking) 30f else 20f)
            velX += (targetX - velX) * blend
            velY += (targetY - velY) * blend
            if (targetX == 0f && targetY == 0f &&
                hypot(velX, velY) < 0.002f
            ) {
                velX = 0f
                velY = 0f
                return
            }
            val dx = velX * dt
            val dy = velY * dt
            if (dx != 0f || dy != 0f) {
                cursorTravel += hypot(dx, dy)
                onMove(dx, dy)
            }
        }

        private companion object {
            // Dentro desta fração do raio é direcional;
            // fora (anel fino) arrasta a janelinha.
            const val RING_FRACTION = 0.88f
            // Zona morta pequena no centro: dedo
            // descansando ali não anda nem esconde.
            const val DEAD_ZONE = 0.14f
            // Empurrão máximo: fração da tela por
            // segundo (atravessa em ~1,7s).
            const val MAX_SPEED = 0.58f
            const val TICK_MS = 16L
        }
    }
}
