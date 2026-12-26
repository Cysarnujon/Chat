package com.cysarnujon.chat.voice

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** Reconhecimento de voz (pt-BR) usando o SpeechRecognizer do Android. */
class VoiceRecognizer(
    private val context: Context,
    private val onPartial: (String) -> Unit,
    private val onFinal: (String) -> Unit,
    private val onErrorPt: (String) -> Unit,
    private val onListeningChanged: (Boolean) -> Unit
) {
    private var recognizer: SpeechRecognizer? = null

    val isAvailable: Boolean get() = SpeechRecognizer.isRecognitionAvailable(context)

    fun start() {
        // v2.6: um reconhecedor por vez no processo inteiro.
        VoiceSessions.registerRecognizer(this)
        if (!isAvailable) {
            onErrorPt("Reconhecimento de voz não está disponível neste aparelho.")
            return
        }
        stop()
        val rec = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = rec
        rec.setRecognitionListener(object : RecognitionListener {
            // Callback de reconhecedor morto/substituído é ignorado.
            private fun alive(): Boolean = recognizer === rec
            override fun onReadyForSpeech(params: Bundle?) {
                if (alive()) onListeningChanged(true)
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                if (alive()) onListeningChanged(false)
            }
            override fun onError(error: Int) {
                if (!alive()) return
                onListeningChanged(false)
                onErrorPt(
                    when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            "Não ouvi nada. Toque no microfone e fale de novo."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            "Permissão de microfone negada. Libere o microfone nas configurações do aplicativo."
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "O reconhecimento de voz precisa de internet neste aparelho."
                        else -> "Erro no reconhecimento de voz (código $error)."
                    }
                )
            }

            override fun onResults(results: Bundle?) {
                if (!alive()) return
                onListeningChanged(false)
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty()
                if (text.isNotBlank()) onFinal(text)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (!alive()) return
                val text = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty()
                if (text.isNotBlank()) onPartial(text)
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            // Esperar concluir o raciocínio (v2.7): silêncio maior
            // antes de fechar a frase (alguns reconhecedores
            // ignoram estes extras; a junção de trechos na tela da
            // chamada cobre o resto).
            putExtra(
                RecognizerIntent
                    .EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
                2600L
            )
            putExtra(
                RecognizerIntent
                    .EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
                2600L
            )
            putExtra(
                RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS,
                4000L
            )
        }
        rec.startListening(intent)
    }

    /** Termina de ouvir e entrega o resultado final (ditado v2.9). */
    fun finishListening() {
        try { recognizer?.stopListening() } catch (_: Exception) {}
    }

    fun stop() {
        VoiceSessions.unregisterRecognizer(this)
        val rec = recognizer
        recognizer = null
        try { rec?.cancel() } catch (_: Exception) {}
        try { rec?.stopListening() } catch (_: Exception) {}
        try { rec?.destroy() } catch (_: Exception) {}
        onListeningChanged(false)
    }
}

/**
 * Rota de áudio da chamada (v3.23.19, pedido do usuário):
 * fone de ouvido do aparelho, igual ligação comum, sem
 * alto-falante forçado. Fone/Bluetooth conectado continua
 * respeitado. Modo de comunicação continua, então o
 * cancelador de eco trabalha e os botões mandam no volume
 * da chamada. Donos nomeados: a rota só sai quando o
 * último dono sai (chamada comum e ao vivo dividem).
 */
object CallAudioRoute {
    private val owners = mutableSetOf<String>()
    private var previousMode = AudioManager.MODE_NORMAL

    @Synchronized
    fun enter(context: Context, owner: String) {
        try {
            val am = context.applicationContext
                .getSystemService(AudioManager::class.java) ?: return
            if (owners.isEmpty()) previousMode = am.mode
            owners.add(owner)
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val devices = am.availableCommunicationDevices
                val external = devices.firstOrNull {
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                        it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                        it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                        it.type == AudioDeviceInfo.TYPE_USB_HEADSET
                }
                val target = external ?: devices.firstOrNull {
                    it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                }
                if (target != null) {
                    am.setCommunicationDevice(target)
                } else {
                    am.clearCommunicationDevice()
                }
            }
        } catch (_: Exception) {
        }
    }

    @Synchronized
    fun exit(context: Context, owner: String) {
        try {
            owners.remove(owner)
            if (owners.isNotEmpty()) return
            val am = context.applicationContext
                .getSystemService(AudioManager::class.java) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                try {
                    am.clearCommunicationDevice()
                } catch (_: Exception) {
                }
            }
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = false
            am.mode = previousMode
        } catch (_: Exception) {
        }
    }
}

/** Síntese de voz (pt-BR) usando o TextToSpeech do Android. */
class VoiceSpeaker(context: Context) {
    var onError: ((String) -> Unit)? = null
    private var ready = false
    private var onDone: (() -> Unit)? = null
    // Geração da fala atual: callback de fala parada/substituída não
    // pode religar o microfone nem continuar um laço morto (v2.6).
    @Volatile private var speakGeneration = 0

    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        if (status == TextToSpeech.SUCCESS) {
            ready = true
        } else {
            onError?.invoke(
                "A voz do aparelho não iniciou (código $status)."
            )
        }
    }

    init {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) { finish(utteranceId) }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                onError?.invoke("A voz do aparelho falhou ao falar.")
                finish(utteranceId)
            }
            override fun onError(utteranceId: String?, errorCode: Int) {
                onError?.invoke(
                    "A voz do aparelho falhou ao falar (código $errorCode)."
                )
                finish(utteranceId)
            }
        })
    }

    private fun finish(utteranceId: String?) {
        val gen = utteranceId?.removePrefix("chat-utterance-")?.toIntOrNull()
        if (gen == null || gen != speakGeneration) return
        val done = onDone
        onDone = null
        done?.invoke()
    }

    fun speak(
        text: String,
        volume: Float = 1f,
        inCall: Boolean = false,
        onFinished: () -> Unit
    ) {
        // v2.6: uma voz do aparelho por vez; falar de novo para a anterior.
        VoiceSessions.registerSpeaker(this)
        val gen = ++speakGeneration
        onDone = onFinished
        val clean = text
            .replace(Regex("```[\\s\\S]*?```"), " bloco de código ")
            .replace(Regex("[#*_`>]"), "")
            .take(3500)
        if (!ready) {
            // TTS ainda inicializando: espera um pouco e tenta; se não der, segue o fluxo.
            Thread {
                var tries = 0
                while (!ready && tries < 20) { Thread.sleep(150); tries++ }
                if (gen != speakGeneration) return@Thread
                if (ready) speakNow(clean, gen, volume, inCall) else finish("chat-utterance-$gen")
            }.start()
            return
        }
        speakNow(clean, gen, volume, inCall)
    }

    private fun speakNow(
        text: String,
        gen: Int,
        volume: Float,
        inCall: Boolean
    ) {
        if (gen != speakGeneration) return
        tts.language = Locale("pt", "BR")
        // v3.23.19: na chamada a voz do aparelho sai pela
        // comunicação (fone de ouvido, volume só no botão,
        // multiplicador 1,0); ouvir mensagem fora da
        // chamada continua na mídia, em 1,0.
        try {
            tts.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(
                        if (inCall) {
                            AudioAttributes.USAGE_VOICE_COMMUNICATION
                        } else {
                            AudioAttributes.USAGE_MEDIA
                        }
                    )
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
        } catch (_: Exception) {
        }
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume)
        }
        val result = tts.speak(
            text, TextToSpeech.QUEUE_FLUSH, params,
            "chat-utterance-$gen"
        )
        if (result == TextToSpeech.ERROR) {
            onError?.invoke("A voz do aparelho recusou falar o texto.")
            finish("chat-utterance-$gen")
        }
    }

    fun stop() {
        // Invalida o callback pendente: parar não continua laço nenhum.
        speakGeneration++
        onDone = null
        VoiceSessions.unregisterSpeaker(this)
        try { tts.stop() } catch (_: Exception) {}
    }

    fun shutdown() {
        stop()
        try { tts.shutdown() } catch (_: Exception) {}
    }
}
