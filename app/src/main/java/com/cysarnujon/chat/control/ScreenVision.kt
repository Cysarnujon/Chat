package com.cysarnujon.chat.control

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Base64
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import java.io.ByteArrayOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Ela enxerga a tela de verdade (v3.4 — lista "igual ao
 * Skydive"): durante o controle pedido na chamada, quadros
 * pequenos da tela (JPEG, largura máxima de 768 px, cerca de
 * 1 por segundo) vão para o modelo — na chamada ao vivo do
 * Gemini como vídeo em tempo real (realtimeInput.video) e na
 * chamada comum como imagem anexada a cada passo, quando o
 * modelo aceita imagem. Assim ela vê miniatura, imagem e
 * vídeo como ele vê, junto da leitura numerada de
 * acessibilidade (visão para entender, número para agir).
 *
 * Privacidade (regras dele):
 * - só captura durante controle pedido na chamada, nunca fora;
 * - indicador visível "Enxergando a tela" por cima das outras
 *   telas enquanto captura (com a permissão de sobreposição);
 * - para ao encerrar/pausar e não captura a tela do próprio
 *   Chat;
 * - nada é guardado no aparelho: o quadro vai direto ao
 *   provedor e é descartado;
 * - chavinha "Visão da tela" em Comandos ativos desliga de
 *   verdade; sem acessibilidade ou Android antigo, não finge
 *   que enxerga — o controle continua pela leitura numerada.
 *
 * A captura usa o serviço de acessibilidade que ele já ligou
 * para o controle (takeScreenshot, Android 11+), sem pedir
 * uma permissão nova de gravação de tela a cada chamada.
 */
object ScreenVision {

    /** Pode enxergar agora? Permissão real + chavinhas. */
    fun isAvailable(context: Context): Boolean =
        Build.VERSION.SDK_INT >= 30 &&
            PhoneControlService.instance != null &&
            CommandToggles.isOn(context, "controlar_celular") &&
            CommandToggles.isOn(context, "visao_tela")

    /** Motivo curto de não enxergar, ou "" se enxerga. */
    fun unavailableReason(context: Context): String = when {
        !CommandToggles.isOn(context, "visao_tela") ->
            "Controlar celular está desativado no " +
                "aplicativo (registro em Avisos)"
        !CommandToggles.isOn(context, "controlar_celular") ->
            "Controlar celular está desativado no " +
                "aplicativo (registro em Avisos)"
        Build.VERSION.SDK_INT < 30 ->
            "este Android é antigo para capturar a tela assim"
        PhoneControlService.instance == null ->
            "Controlar celular está desativado no " +
                "aplicativo (registro em Avisos)"
        else -> ""
    }

    /** Último quadro capturado (v3.10): prévia do celular
     * na tela do que ela está fazendo. Só em memória. */
    @Volatile
    var lastFrameBitmap: Bitmap? = null
        private set

    @Volatile
    var lastFrameAt: Long = 0L
        private set

    /** De qual aplicativo era o último quadro (v3.15). */
    @Volatile
    var lastFramePackage: String = ""
        private set

    /** Idade do último quadro em segundos, ou -1. */
    fun lastFrameAgeSeconds(): Long =
        if (lastFrameAt <= 0L) -1L
        else (System.currentTimeMillis() - lastFrameAt) / 1000L

    /** Esquece o quadro velho (v3.15): prévia errada é
     * pior que prévia vazia. */
    fun clearLastFrame() {
        lastFrameBitmap = null
        lastFrameAt = 0L
        lastFramePackage = ""
    }

    /**
     * Um quadro da tela como Bitmap reduzido (bloqueante,
     * chamar fora da thread principal). Null se não der.
     * Guarda o quadro como último visto (prévia v3.10).
     */
    fun captureBitmap(
        context: Context,
        maxWidth: Int = 768,
        timeoutMs: Long = 3000L
    ): Bitmap? {
        val svc = PhoneControlService.instance ?: return null
        if (Build.VERSION.SDK_INT < 30) return null
        val latch = CountDownLatch(1)
        var result: Bitmap? = null
        try {
            svc.takeScreenshot(
                Display.DEFAULT_DISPLAY,
                context.mainExecutor,
                object : AccessibilityService.TakeScreenshotCallback {
                    override fun onSuccess(
                        screenshot: AccessibilityService.ScreenshotResult
                    ) {
                        try {
                            val bitmap = Bitmap.wrapHardwareBuffer(
                                screenshot.hardwareBuffer,
                                screenshot.colorSpace
                            )?.copy(Bitmap.Config.ARGB_8888, false)
                            screenshot.hardwareBuffer.close()
                            if (bitmap != null) {
                                result = if (bitmap.width > maxWidth) {
                                    val scaled =
                                        Bitmap.createScaledBitmap(
                                            bitmap,
                                            maxWidth,
                                            (bitmap.height *
                                                maxWidth.toFloat() /
                                                bitmap.width)
                                                .toInt()
                                                .coerceAtLeast(1),
                                            true
                                        )
                                    bitmap.recycle()
                                    scaled
                                } else {
                                    bitmap
                                }
                            }
                        } catch (_: Exception) {
                        } finally {
                            latch.countDown()
                        }
                    }

                    override fun onFailure(errorCode: Int) {
                        latch.countDown()
                    }
                }
            )
        } catch (_: Exception) {
            return null
        }
        latch.await(timeoutMs, TimeUnit.MILLISECONDS)
        val frame = result
        if (frame != null) {
            lastFrameBitmap = frame
            lastFrameAt = System.currentTimeMillis()
            lastFramePackage = try {
                svc.rootInActiveWindow?.packageName
                    ?.toString().orEmpty()
            } catch (_: Exception) {
                ""
            }
        }
        return frame
    }

    /**
     * Um quadro da tela em JPEG base64 (bloqueante, chamar fora
     * da thread principal). Null se não der (tela protegida,
     * serviço desligado, tempo esgotado) — quem chama continua
     * pela leitura numerada, sem quebrar.
     */
    fun captureJpegBase64(
        context: Context,
        maxWidth: Int = 768,
        quality: Int = 55
    ): String? {
        val bitmap = captureBitmap(context, maxWidth)
            ?: return null
        return try {
            val out = ByteArrayOutputStream()
            bitmap.compress(
                Bitmap.CompressFormat.JPEG, quality, out
            )
            Base64.encodeToString(
                out.toByteArray(), Base64.NO_WRAP
            )
        } catch (_: Exception) {
            null
        }
    }

    // ---- Indicador visível "Enxergando a tela" ----

    private val mainHandler = Handler(Looper.getMainLooper())
    private var indicatorView: View? = null
    private var windowManager: WindowManager? = null

    @Volatile
    var indicatorVisible: Boolean = false
        private set

    /**
     * Mostra o indicador pequeno no topo, sem bloquear toque.
     * Sem permissão de sobreposição ele não aparece (a linha
     * da chamada mostra o estado); nunca sobre o próprio Chat
     * — quem chama esconde ao voltar para o Chat.
     */
    fun showIndicator(context: Context) {
        val appContext = context.applicationContext
        mainHandler.post {
            if (indicatorView != null) return@post
            if (Build.VERSION.SDK_INT >= 23 &&
                !Settings.canDrawOverlays(appContext)
            ) {
                return@post
            }
            if (!CommandToggles.isOn(appContext, "visao_tela")) {
                return@post
            }
            val wm = appContext.getSystemService(
                WindowManager::class.java
            ) ?: return@post
            windowManager = wm
            val density = appContext.resources.displayMetrics.density
            fun dp(value: Int): Int = (value * density).toInt()
            val view = TextView(appContext).apply {
                text = "👁 Enxergando a tela"
                textSize = 12f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(dp(10), dp(4), dp(10), dp(4))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(999).toFloat()
                    setColor(Color.argb(175, 13, 148, 136))
                    setStroke(dp(1), Color.argb(200, 255, 255, 255))
                }
                contentDescription = "Ela está enxergando a tela"
            }
            val type = if (Build.VERSION.SDK_INT >= 26) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                alpha = 0.95f
                y = dp(10)
            }
            try {
                wm.addView(view, params)
                indicatorView = view
                indicatorVisible = true
            } catch (_: Exception) {
                indicatorView = null
                indicatorVisible = false
            }
        }
    }

    /** Esconde o indicador (pausou, encerrou, voltou ao Chat). */
    fun hideIndicator() {
        mainHandler.post {
            val view = indicatorView
            indicatorView = null
            indicatorVisible = false
            if (view != null) {
                try {
                    windowManager?.removeView(view)
                } catch (_: Exception) {
                }
            }
        }
    }
}
