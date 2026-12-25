package com.cysarnujon.chat.voice

import android.app.Service
import android.content.Context
import android.content.res.Configuration
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.Base64
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import com.cysarnujon.chat.MainActivity
import com.cysarnujon.chat.R
import com.cysarnujon.chat.control.PhoneControl
import com.cysarnujon.chat.control.ScreenVision
import kotlin.math.abs

/**
 * Bolinha flutuante da chamada (v2.7 — pedido do usuário: a
 * janelinha era um quadrado; ele quer uma bolinha pequena com o
 * ícone do aplicativo).
 *
 * Bolinha redonda com o balãozinho do ícone, arrastável para os
 * cantos, por cima dos outros aplicativos durante a chamada:
 * - tocar volta para a chamada no Chat;
 * - arrastar até embaixo (aparece o X vermelho) e soltar encerra;
 * - segurar mostra um X ao lado para encerrar sem abrir tudo;
 * - o anel em volta indica ouvindo (verde), falando (azul) ou
 *   controlando o celular (laranja), sem texto grande.
 *
 * Exige a permissão de sobreposição do Android ("exibir sobre
 * outros aplicativos"), liberada pelo usuário em Configurações →
 * Controlar o celular. Sem ela, a chamada usa a janelinha PiP de
 * antes, como reserva.
 */
class CallBubbleService : Service() {

    private var windowManager: WindowManager? = null
    private var bubbleView: FrameLayout? = null
    private var ringView: View? = null
    private var closeTarget: TextView? = null
    private var params: WindowManager.LayoutParams? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        showBubble()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {
        if (bubbleView == null) showBubble()
        updateRing()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        hideBubble()
        if (instance === this) instance = null
        super.onDestroy()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    /** Tamanho real da tela (janela atual), para nunca cortar. */
    private fun screenSize(): Pair<Int, Int> {
        val wm = windowManager
        if (Build.VERSION.SDK_INT >= 30 && wm != null) {
            // Tamanho máximo real da tela (v3.9): a janela
            // atual do serviço podia vir maior que a área
            // visível e a bolinha ficava cortada na borda.
            val bounds = wm.maximumWindowMetrics.bounds
            val metrics = resources.displayMetrics
            if (bounds.width() > 0 && bounds.height() > 0) {
                // v3.10: nunca maior que a tela de verdade do
                // aparelho — em alguns aparelhos a janela
                // máxima passa da área visível e a bolinha
                // ficava cortada na borda direita.
                return minOf(bounds.width(), metrics.widthPixels) to
                    minOf(bounds.height(), metrics.heightPixels)
            }
        }
        val metrics = resources.displayMetrics
        return metrics.widthPixels to metrics.heightPixels
    }

    /** Posição sempre inteira dentro da tela (v3.7). */
    private fun clampToScreen() {
        val layoutParams = params ?: return
        val (screenW, screenH) = screenSize()
        val size = dp(BUBBLE_DP)
        // Margem de 16dp (v3.10): inteira e longe da borda
        // curva do aparelho, nunca cortada.
        layoutParams.x = layoutParams.x.coerceIn(
            dp(16), (screenW - size - dp(16)).coerceAtLeast(dp(16))
        )
        layoutParams.y = layoutParams.y.coerceIn(
            dp(16), (screenH - size - dp(16)).coerceAtLeast(dp(16))
        )
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // Girar/redimensionar: bolinha volta inteira para a tela.
        clampToScreen()
        val view = bubbleView ?: return
        val layoutParams = params ?: return
        try {
            windowManager?.updateViewLayout(view, layoutParams)
        } catch (_: Exception) {
        }
    }

    private fun showBubble() {
        if (!canShow(this)) {
            stopSelf()
            return
        }
        val wm = getSystemService(WindowManager::class.java) ?: return
        windowManager = wm
        val size = dp(BUBBLE_DP)

        val root = FrameLayout(this)
        val ring = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.TRANSPARENT)
                setStroke(dp(3), Color.parseColor("#4ADE80"))
            }
        }
        ringView = ring
        root.addView(
            ring,
            FrameLayout.LayoutParams(size, size)
        )
        val icon = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            val bitmap = loadIconBitmap(this@CallBubbleService)
            if (bitmap != null) setImageBitmap(bitmap)
            else setImageResource(R.mipmap.ic_launcher)
            // Recorta a imagem em círculo (a bolinha).
            outlineProvider = object : android.view.ViewOutlineProvider() {
                override fun getOutline(
                    view: View,
                    outline: android.graphics.Outline
                ) {
                    outline.setOval(0, 0, view.width, view.height)
                }
            }
            clipToOutline = true
        }
        val inset = dp(3)
        root.addView(
            icon,
            FrameLayout.LayoutParams(size - inset * 2, size - inset * 2)
                .apply { setMargins(inset, inset, inset, inset) }
        )
        root.contentDescription =
            "Bolinha da chamada. Toque para voltar, arraste para " +
                "mover, arraste para baixo para encerrar."

        val type = if (Build.VERSION.SDK_INT >= 26) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val layoutParams = WindowManager.LayoutParams(
            size,
            size,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            // Inteira e nítida dentro da tela (v2.8: antes ficava
            // cortada/apagada na borda na captura do usuário).
            alpha = 1f
            // Posição lembrada (v3.6): ela fica onde ele deixar.
            val prefs = getSharedPreferences("bolinha", MODE_PRIVATE)
            // Posição restaurada de versão anterior também é
            // limitada: inteira dentro da tela, nunca cortada
            // na borda (v3.7, captura dele).
            val (screenW, screenH) = screenSize()
            x = prefs.getInt("x", screenW - size - dp(16))
                .coerceIn(dp(16), (screenW - size - dp(16)).coerceAtLeast(dp(16)))
            y = prefs.getInt("y", dp(140))
                .coerceIn(dp(16), (screenH - size - dp(16)).coerceAtLeast(dp(16)))
        }
        params = layoutParams
        root.setOnTouchListener(BubbleTouchListener())
        try {
            wm.addView(root, layoutParams)
            bubbleView = root
        } catch (_: Exception) {
            stopSelf()
            return
        }
        updateRing()
    }

    private fun hideBubble() {
        val wm = windowManager
        bubbleView?.let { view ->
            try {
                wm?.removeView(view)
            } catch (_: Exception) {
            }
        }
        bubbleView = null
        hideCloseTarget()
    }

    /** Anel discreto: ouvindo/falando/controlando. */
    fun updateRing() {
        clampToScreen()
        bubbleView?.let { view ->
            params?.let { layoutParams ->
                try {
                    windowManager?.updateViewLayout(view, layoutParams)
                } catch (_: Exception) {
                }
            }
        }
        val color = when {
            // Modo quieta/vídeo/espera: anel roxo discreto (v2.8).
            stateModeSilenced -> "#C084FC"
            stateControlling -> "#FB923C"
            stateSpeaking -> "#38BDF8"
            stateListening -> "#4ADE80"
            else -> "#9CA3AF"
        }
        try {
            (ringView?.background as? GradientDrawable)
                ?.setStroke(dp(3), Color.parseColor(color))
        } catch (_: Exception) {
        }
    }

    private fun showCloseTarget() {
        if (closeTarget != null) return
        val wm = windowManager ?: return
        val size = dp(64)
        val target = TextView(this).apply {
            text = "✕"
            textSize = 26f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#E03131"))
            }
            contentDescription = "Encerrar a chamada"
        }
        val type = if (Build.VERSION.SDK_INT >= 26) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val layoutParams = WindowManager.LayoutParams(
            size,
            size,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(48)
        }
        try {
            wm.addView(target, layoutParams)
            closeTarget = target
        } catch (_: Exception) {
        }
    }

    private fun hideCloseTarget() {
        closeTarget?.let { view ->
            try {
                windowManager?.removeView(view)
            } catch (_: Exception) {
            }
        }
        closeTarget = null
    }

    private fun endCallFromBubble() {
        hideCloseTarget()
        try {
            sendBroadcast(
                Intent(CallForegroundService.ACTION_END_CALL)
                    .setPackage(packageName)
            )
        } catch (_: Exception) {
        }
        VoiceSessions.stopAll(this)
        stopSelf()
    }

    private fun openCall() {
        // Prévia sincronizada (v3.15): captura a tela
        // ATUAL (YouTube, notificações, o que estiver na
        // frente) ANTES de trazer o Chat para a frente —
        // senão a parte Celular mostrava quadro velho de
        // outra tela. Se não der para capturar e o quadro
        // guardado for velho, esquece ele.
        val ctx = applicationContext
        Thread {
            val frame = try {
                if (ScreenVision.isAvailable(ctx)) {
                    ScreenVision.captureBitmap(
                        ctx, timeoutMs = 1200L
                    )
                } else {
                    null
                }
            } catch (_: Exception) {
                null
            }
            if (frame == null &&
                ScreenVision.lastFrameAgeSeconds() > 20L
            ) {
                ScreenVision.clearLastFrame()
            }
            android.os.Handler(
                android.os.Looper.getMainLooper()
            ).post { openCallNow() }
        }.apply { isDaemon = true; start() }
    }

    private fun openCallNow() {
        try {
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    action = "com.cysarnujon.chat.SHOW_CALL"
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
            )
        } catch (_: Exception) {
        }
        // A tela da chamada esconde a bolinha ao voltar (ON_START);
        // esconde já aqui também para não ficar por cima do app.
        stopSelf()
    }

    private inner class BubbleTouchListener : View.OnTouchListener {
        private var startX = 0
        private var startY = 0
        private var touchX = 0f
        private var touchY = 0f
        private var downAt = 0L
        private var moved = false
        private var longPressShown = false

        override fun onTouch(view: View, event: MotionEvent): Boolean {
            val layoutParams = params ?: return false
            val wm = windowManager ?: return false
            when (event.actionMasked) {
                MotionEvent.ACTION_OUTSIDE -> {
                    // Toque fora da bolinha: uso compartilhado
                    // (v3.14), não pausa nada.
                    PhoneControl.noteOutsideTouch()
                    return true
                }
                MotionEvent.ACTION_DOWN -> {
                    startX = layoutParams.x
                    startY = layoutParams.y
                    touchX = event.rawX
                    touchY = event.rawY
                    downAt = System.currentTimeMillis()
                    moved = false
                    longPressShown = false
                    view.postDelayed({
                        if (!moved && bubbleView != null) {
                            longPressShown = true
                            showCloseTarget()
                        }
                    }, 550)
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > dp(8) || abs(dy) > dp(8)) {
                        moved = true
                        layoutParams.x = startX + dx
                        layoutParams.y = startY + dy
                        clampToScreen()
                        try {
                            wm.updateViewLayout(view, layoutParams)
                        } catch (_: Exception) {
                        }
                        val screenH = screenSize().second
                        if (event.rawY > screenH * 0.78f) {
                            showCloseTarget()
                        } else if (!longPressShown) {
                            hideCloseTarget()
                        }
                    }
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val screenH = screenSize().second
                    val overClose = closeTarget != null &&
                        event.rawY > screenH * 0.78f
                    hideCloseTarget()
                    if (overClose && moved) {
                        endCallFromBubble()
                        return true
                    }
                    if (!moved &&
                        System.currentTimeMillis() - downAt < 550
                    ) {
                        openCall()
                        return true
                    }
                    if (longPressShown && !moved) {
                        // Segurar mostrou o X: tocar na bolinha de
                        // novo volta; o X some sozinho.
                        return true
                    }
                    // Livre (v3.6, pedido dele): fica exatamente
                    // onde ele soltar, em qualquer lado/tela, sem
                    // grudar no canto; só nunca cortada na borda.
                    clampToScreen()
                    getSharedPreferences("bolinha", MODE_PRIVATE)
                        .edit()
                        .putInt("x", layoutParams.x)
                        .putInt("y", layoutParams.y)
                        .apply()
                    try {
                        wm.updateViewLayout(view, layoutParams)
                    } catch (_: Exception) {
                    }
                    return true
                }
            }
            return false
        }
    }

    companion object {
        // Quase o tamanho do ícone do aplicativo na tela inicial
        // (pedido do usuário, v2.8) — não maior que isso.
        private const val BUBBLE_DP = 52

        @Volatile
        private var instance: CallBubbleService? = null

        // Estado discreto do anel, atualizado pela tela da chamada.
        @Volatile var stateListening = false
        @Volatile var stateSpeaking = false
        @Volatile var stateControlling = false
        @Volatile var stateModeSilenced = false

        /** O usuário liberou exibir sobre outros aplicativos? */
        fun canShow(context: Context): Boolean =
            Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(context)

        /**
         * Bolinha valendo de verdade (v3.0): permissão liberada E
         * chavinha ligada em Comandos ativos. Desligada, a
         * chamada volta para a janelinha quadrada (PiP).
         */
        fun isEnabled(context: Context): Boolean =
            canShow(context) &&
                com.cysarnujon.chat.control.CommandToggles
                    .isOn(context, "bolinha")

        /** Abre a tela do Android para liberar a sobreposição. */
        fun openPermissionSettings(context: Context): Boolean = try {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}")
                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            )
            true
        } catch (_: Exception) {
            try {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
                        .apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                )
                true
            } catch (_: Exception) {
                false
            }
        }

        fun show(context: Context) {
            if (!isEnabled(context)) return
            try {
                context.startService(
                    Intent(context, CallBubbleService::class.java)
                )
            } catch (_: Exception) {
                // Sem poder subir serviço em segundo plano: a
                // chamada segue pela notificação/PiP.
            }
        }

        fun hide(context: Context) {
            // v3.10: some na hora, sem esperar o serviço
            // parar — a flutuante aparecia cortada por cima
            // da tela do que ela está fazendo.
            try {
                instance?.hideBubble()
            } catch (_: Exception) {
            }
            try {
                context.stopService(
                    Intent(context, CallBubbleService::class.java)
                )
            } catch (_: Exception) {
            }
        }

        /** Atualiza o anel da bolinha (ouvindo/falando/controlando). */
        fun updateState(
            listening: Boolean,
            speaking: Boolean,
            controlling: Boolean,
            modeSilenced: Boolean = false
        ) {
            stateListening = listening
            stateSpeaking = speaking
            stateControlling = controlling
            stateModeSilenced = modeSilenced
            instance?.updateRing()
        }

        /**
         * Ícone do aplicativo (balãozinho enviado pelo usuário),
         * guardado em texto base64 em res/raw para o código poder
         * ser publicado e o build gerar os PNGs do ícone.
         */
        fun loadIconBitmap(context: Context): Bitmap? = try {
            val text = context.resources
                .openRawResource(R.raw.app_icon_base64)
                .bufferedReader().use { it.readText() }
            val bytes = Base64.decode(text, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }
}
