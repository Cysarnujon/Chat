package com.cysarnujon.chat.voice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.cysarnujon.chat.CallState
import com.cysarnujon.chat.MainActivity

/**
 * "Ei, Chat" (v2.8 — pedido do usuário, frase escolhida por ele):
 * chamar a IA por voz fora do aplicativo, tipo "Hey Google".
 *
 * Limite honesto, já explicado a ele: com a tela apagada, só o
 * Google consegue (é do sistema). Aqui são os dois jeitos que dá:
 * 1. assistente padrão do celular (ChatVoiceInteractionService);
 * 2. este modo "sempre ouvindo", OPCIONAL e desligado por padrão:
 *    com a tela ligada, em qualquer aplicativo, o reconhecedor do
 *    aparelho escuta a frase "Ei, Chat" e abre a chamada. A frase
 *    é detectada no aparelho; nada é mandado para a nuvem pelo
 *    aplicativo antes dela (o reconhecedor do Android pode usar
 *    o serviço de voz do sistema, como no ditado comum).
 *
 * Indicador visível: notificação fixa enquanto ouve. Gasta
 * bateria; o realme pode matar o serviço em segundo plano — aí é
 * só ligar de novo em Configurações → Controlar o celular.
 * Durante uma chamada ativa ele pausa (nunca duplica a voz).
 */
class WakeWordService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    @Volatile private var running = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        running = true
        startForegroundWithNotification()
        handler.post { listenLoop() }
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {
        if (!running) {
            running = true
            startForegroundWithNotification()
            handler.post { listenLoop() }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacksAndMessages(null)
        stopRecognizer()
        if (instance === this) instance = null
        super.onDestroy()
    }

    private fun startForegroundWithNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        if (manager?.getNotificationChannel(CHANNEL_ID) == null) {
            manager?.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Ei, Chat",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description =
                        "Ouvindo a frase \"Ei, Chat\" para abrir a chamada"
                }
            )
        }
        val open = PendingIntent.getActivity(
            this,
            7,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )
        val notification: Notification =
            NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentTitle("\"Ei, Chat\" ouvindo")
                .setContentText(
                    "Fale \"Ei, Chat\" para abrir a chamada. " +
                        "Desligue em Configurações → Controlar o celular."
                )
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(open)
                .build()
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (_: Exception) {
            stopSelf()
        }
    }

    private fun screenOn(): Boolean = try {
        getSystemService(PowerManager::class.java)?.isInteractive == true
    } catch (_: Exception) {
        true
    }

    private fun listenLoop() {
        if (!running) return
        // Pausa durante a chamada (uma voz por vez) e com a tela
        // apagada (aí só o Google chama, limite do Android).
        if (CallState.active || !screenOn()) {
            stopRecognizer()
            handler.postDelayed({ listenLoop() }, 2500)
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            handler.postDelayed({ listenLoop() }, 10000)
            return
        }
        stopRecognizer()
        val rec = try {
            SpeechRecognizer.createSpeechRecognizer(this)
        } catch (_: Exception) {
            handler.postDelayed({ listenLoop() }, 5000)
            return
        }
        recognizer = rec
        rec.setRecognitionListener(object : RecognitionListener {
            private fun alive(): Boolean = recognizer === rec && running

            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onError(error: Int) {
                if (!alive()) return
                // Erro comum: silêncio/sem correspondência. Espera
                // um pouco e escuta de novo, sem gastar à toa.
                val delay = when (error) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                        30000L
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 4000L
                    else -> 1200L
                }
                handler.postDelayed({ listenLoop() }, delay)
            }

            override fun onResults(results: Bundle?) {
                if (!alive()) return
                val text = results
                    ?.getStringArrayList(
                        SpeechRecognizer.RESULTS_RECOGNITION
                    )
                    ?.firstOrNull().orEmpty()
                if (isWakePhrase(text)) {
                    openCall()
                } else {
                    handler.postDelayed({ listenLoop() }, 600)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (!alive()) return
                val text = partialResults
                    ?.getStringArrayList(
                        SpeechRecognizer.RESULTS_RECOGNITION
                    )
                    ?.firstOrNull().orEmpty()
                if (isWakePhrase(text)) {
                    openCall()
                }
            }
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
        try {
            rec.startListening(intent)
        } catch (_: Exception) {
            handler.postDelayed({ listenLoop() }, 3000)
        }
    }

    private fun stopRecognizer() {
        val rec = recognizer
        recognizer = null
        try { rec?.cancel() } catch (_: Exception) {}
        try { rec?.destroy() } catch (_: Exception) {}
    }

    private fun openCall() {
        stopRecognizer()
        try {
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    action = MainActivity.ACTION_START_CALL
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
            )
        } catch (_: Exception) {
        }
        // Volta a escutar depois; durante a chamada o laço pausa.
        handler.postDelayed({ listenLoop() }, 4000)
    }

    companion object {
        private const val CHANNEL_ID = "ei_chat"
        private const val NOTIFICATION_ID = 2801
        private const val PREFS = "chat_wake_word"
        private const val KEY_ENABLED = "sempre_ouvindo"

        @Volatile
        private var instance: WakeWordService? = null

        /** "Ei, Chat" e variações que o reconhecedor costuma ouvir. */
        fun isWakePhrase(text: String): Boolean {
            val clean = CallModes.normalize(text)
            return Regex(
                "\\b(ei|ei ai|hey|oi|ola) chat\\b|\\beichat\\b"
            ).containsMatchIn(clean)
        }

        fun isEnabled(context: Context): Boolean =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_ENABLED, false)

        fun setEnabled(context: Context, enabled: Boolean) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_ENABLED, enabled).apply()
            if (enabled) start(context) else stop(context)
        }

        fun start(context: Context) {
            if (!isEnabled(context)) return
            try {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, WakeWordService::class.java)
                )
            } catch (_: Exception) {
                // Segundo plano bloqueado: liga ao abrir o app.
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(
                    Intent(context, WakeWordService::class.java)
                )
            } catch (_: Exception) {
            }
        }

        /** A chamada começou: pausa a escuta na hora. */
        fun pauseForCall() {
            instance?.let { service ->
                service.handler.post {
                    service.stopRecognizer()
                }
            }
        }
    }
}
