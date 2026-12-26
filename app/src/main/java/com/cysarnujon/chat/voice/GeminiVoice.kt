package com.cysarnujon.chat.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Build
import android.util.Base64
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Toca PCM 16-bit mono (padrão 24 kHz, saída de voz do Gemini).
 *
 * v2.2 (pedido do usuário: voz da IA muito baixinha mesmo com o volume
 * no máximo): saída de MÍDIA em vez de comunicação (bem mais alta no
 * alto-falante; o usuário controla no volume do aparelho) e
 * amplificação do PCM com limite suave (tanh) para não distorcer.
 * Vale para a chamada ao vivo e para ouvir mensagem (TTS do Gemini).
 */
class PcmPlayer(
    private val sampleRate: Int = 24000,
    /**
     * v3.15: na chamada ao vivo a saída é de COMUNICAÇÃO
     * (não mídia): é o que liga o cancelador de eco do
     * aparelho junto do microfone VOICE_COMMUNICATION.
     * Com saída de mídia amplificada o microfone ouvia a
     * voz dela no alto-falante e ela se autorrespondia.
     */
    private val communication: Boolean = false,
    // v3.23.14: teto de volume do app nesta reprodução.
    // Na chamada o usuário pediu 0,70; fora dela, 1,0.
    // O botão do celular continua mandando.
    private val volume: Float = 1f
) {
    private var track: AudioTrack? = null
    @Volatile private var stopped = false
    // Até quando o áudio enfileirado ainda está tocando
    // (v3.15, anti-eco): o microfone é atenuado nesse
    // intervalo + uma cauda curta de reverberação.
    @Volatile private var speakingUntilMs = 0L

    fun isSpeaking(tailMs: Long = 450L): Boolean =
        System.currentTimeMillis() < speakingUntilMs + tailMs

    @Synchronized
    fun ensureStarted() {
        if (stopped) return
        // v2.6: uma reprodução por vez no processo inteiro; começar
        // esta encerra qualquer player órfão de sessão antiga.
        VoiceSessions.registerPcm(this)
        if (track != null) return
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
        )
        track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(
                        if (communication) {
                            AudioAttributes
                                .USAGE_VOICE_COMMUNICATION
                        } else {
                            AudioAttributes.USAGE_MEDIA
                        }
                    )
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .build()
            )
            .setBufferSizeInBytes(maxOf(minBuf, sampleRate))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        track?.setVolume(volume)
        track?.play()
    }

    @Synchronized
    fun write(pcm: ByteArray) {
        if (stopped) return
        ensureStarted()
        if (stopped) return
        // v3.16: a voz ficou estranha/mais baixa na
        // v3.15 (ganho 1,35 + volume da chamada baixo).
        // Ganho de volta perto do normal, com clip suave;
        // quem segura o eco é o AEC + microfone atenuado
        // + EchoGuard, não o volume baixo.
        // v3.18 (item 4 da lista 2: volume ainda baixo):
        // ganho da chamada 2,0 -> 2,8 (acima dos 2,4 da
        // mídia, porque a saída de comunicação é mais
        // baixa que a de mídia no alto-falante), sempre
        // com clip suave tanh + clamp em amplifyPcm16,
        // então não estoura nem distorce no pico. O eco
        // continua segurado pelo AEC + microfone mais
        // atenuado enquanto ela fala + EchoGuard.
        val gain = if (communication) COMMUNICATION_GAIN else GAIN
        // v3.23.17: ganho 0,5 nos dois caminhos (pedido do
        // usuário: diminuir o ganho pela metade, os dois).
        // Ganho abaixo de 1 escala o PCM linearmente, sem
        // tanh, para não comprimir nem distorcer a voz.
        // Ganho acima de 1 continua com clip suave tanh.
        val amplified = when {
            gain < 1.0 -> scalePcm16(pcm, gain)
            gain > 1.0 -> amplifyPcm16(pcm, gain)
            else -> pcm
        }
        val now = System.currentTimeMillis()
        val durationMs = amplified.size * 1000L /
            (sampleRate * 2L)
        speakingUntilMs = maxOf(speakingUntilMs, now) +
            durationMs
        track?.write(amplified, 0, amplified.size)
    }

    companion object {
        /**
         * Ganho da voz da IA fora da chamada (mídia).
         * v3.23.17: 0,5, metade do 1,0 anterior, a pedido
         * do usuário. Vale também para ouvir mensagem.
         */
        private const val GAIN = 0.5

        /**
         * Ganho na chamada ao vivo (v3.18): a saída de
         * comunicação (necessária para o cancelador de
         * eco) toca mais baixo que a de mídia, então o
         * ganho compensa acima dos 2,4 da mídia. Antes
         * era 2,0 (v3.16) e 1,35 (v3.15). O clip suave
         * tanh de amplifyPcm16 segura o pico.
         */
        // v3.23.17: 0,5, metade do 1,0 anterior, a pedido
        // do usuário. O multiplicador da chamada (0,25)
        // continua valendo por cima, e o botão dele manda.
        private const val COMMUNICATION_GAIN = 0.5

        /** Escala PCM 16-bit little-endian linearmente (ganho < 1). */
        fun scalePcm16(pcm: ByteArray, gain: Double): ByteArray {
            val out = ByteArray(pcm.size)
            var i = 0
            while (i + 1 < pcm.size) {
                val sample = (pcm[i].toInt() and 0xFF) or (pcm[i + 1].toInt() shl 8)
                val value = (sample * gain).toInt().coerceIn(-32768, 32767)
                out[i] = (value and 0xFF).toByte()
                out[i + 1] = ((value shr 8) and 0xFF).toByte()
                i += 2
            }
            if (pcm.size % 2 == 1) out[pcm.size - 1] = pcm[pcm.size - 1]
            return out
        }

        /** Amplifica PCM 16-bit little-endian com clip suave (tanh). */
        fun amplifyPcm16(pcm: ByteArray, gain: Double): ByteArray {
            val out = ByteArray(pcm.size)
            var i = 0
            while (i + 1 < pcm.size) {
                val sample = (pcm[i].toInt() and 0xFF) or (pcm[i + 1].toInt() shl 8)
                val normalized = sample / 32768.0
                val boosted = kotlin.math.tanh(normalized * gain)
                val value = (boosted * 32767.0).toInt().coerceIn(-32768, 32767)
                out[i] = (value and 0xFF).toByte()
                out[i + 1] = ((value shr 8) and 0xFF).toByte()
                i += 2
            }
            if (pcm.size % 2 == 1) out[pcm.size - 1] = pcm[pcm.size - 1]
            return out
        }
    }

    /** Descarta o áudio enfileirado (interrupção/barge-in). */
    @Synchronized
    fun flush() {
        speakingUntilMs = 0L
        try { track?.pause(); track?.flush(); track?.play() } catch (_: Exception) {}
    }

    @Synchronized
    fun stop() {
        stopped = true
        speakingUntilMs = 0L
        VoiceSessions.unregisterPcm(this)
        try { track?.pause() } catch (_: Exception) {}
        try { track?.flush() } catch (_: Exception) {}
        try { track?.stop() } catch (_: Exception) {}
        try { track?.release() } catch (_: Exception) {}
        track = null
    }

    /** Reutilizável depois de um stop (mesma sessão reconectando). */
    fun reset() {
        stopped = false
    }
}

/** Grava do microfone em PCM 16 kHz mono e devolve WAV ao parar. */
class WavRecorder {
    private val recording = AtomicBoolean(false)
    private var thread: Thread? = null
    private val pcm = ByteArrayOutputStream()

    val isRecording: Boolean get() = recording.get()

    @SuppressLint("MissingPermission")
    fun start() {
        if (recording.get()) return
        VoiceSessions.registerRecorder(this)
        pcm.reset()
        recording.set(true)
        thread = Thread {
            val minBuf = AudioRecord.getMinBufferSize(
                16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
            )
            val record = AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION, 16000,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuf, 16000)
            )
            try {
                record.startRecording()
                val buffer = ByteArray(3200)
                while (recording.get()) {
                    val read = record.read(buffer, 0, buffer.size)
                    if (read > 0) synchronized(pcm) { pcm.write(buffer, 0, read) }
                }
            } catch (_: Exception) {
            } finally {
                try { record.stop() } catch (_: Exception) {}
                record.release()
            }
        }.apply { start() }
    }

    /** Para e devolve o WAV completo (cabeçalho + PCM). */
    fun stopToWav(): ByteArray {
        VoiceSessions.unregisterRecorder(this)
        recording.set(false)
        try { thread?.join(600) } catch (_: Exception) {}
        thread = null
        val data = synchronized(pcm) { pcm.toByteArray() }
        return wavHeader(data.size, 16000) + data
    }

    fun cancel() {
        VoiceSessions.unregisterRecorder(this)
        recording.set(false)
        try { thread?.join(300) } catch (_: Exception) {}
        thread = null
    }

    private fun wavHeader(dataSize: Int, sampleRate: Int): ByteArray {
        val out = ByteArrayOutputStream()
        fun writeIntLE(v: Int) { for (i in 0..3) out.write((v shr (8 * i)) and 0xFF) }
        fun writeShortLE(v: Int) { for (i in 0..1) out.write((v shr (8 * i)) and 0xFF) }
        out.write("RIFF".toByteArray()); writeIntLE(36 + dataSize)
        out.write("WAVE".toByteArray())
        out.write("fmt ".toByteArray()); writeIntLE(16); writeShortLE(1); writeShortLE(1)
        writeIntLE(sampleRate); writeIntLE(sampleRate * 2); writeShortLE(2); writeShortLE(16)
        out.write("data".toByteArray()); writeIntLE(dataSize)
        return out.toByteArray()
    }
}

/**
 * Chamada de voz ao vivo com a Live API do Gemini (WebSocket
 * BidiGenerateContent). Envia PCM 16 kHz do microfone e toca o PCM
 * 24 kHz que o modelo devolve. Transcrições de entrada/saída vêm em
 * serverContent.inputTranscription / outputTranscription.
 *
 * Correções da v2.1 (tela presa em "Conectando..." em todos os modelos):
 * - O servidor manda as mensagens JSON também em frames BINÁRIOS do
 *   WebSocket (no navegador chegam como Blob). Antes só o onMessage de
 *   texto era tratado, então o setupComplete era ignorado e a tela nunca
 *   saía do "Conectando".
 * - Quando o servidor recusa o setup (modelo pago com chave gratuita,
 *   voz/modelo inválido etc.) ele manda um frame de fechamento. Sem
 *   tratar onClosing, o OkHttp nunca chamava onClosed/onFailure e a
 *   tela ficava "conectando" para sempre, sem mostrar o motivo.
 * - Timeout de conexão/setup: se o Gemini não confirmar em 20 s, a
 *   chamada falha com diagnóstico visível em vez de travar.
 * - Erros mostram código/motivo do servidor (sem a chave) para o
 *   próximo teste dizer exatamente o que houve.
 */
class GeminiLiveCall(
    private val appContext: Context,
    private val apiKey: String,
    private val model: String,
    private val voiceName: String = "Kore",
    private val systemInstruction: String,
    private val onStatus: (String) -> Unit,
    private val onTranscript: (String) -> Unit,
    private val onError: (String) -> Unit,
    /** Transcrição acumulada da fala do usuário no turno atual (v2.3). */
    private val onUserTranscript: (String) -> Unit = {},
    /** Fim de um turno: (fala do usuário, resposta da IA) transcritas. */
    private val onTurnComplete: (String, String) -> Unit = { _, _ -> },
    /**
     * Ferramentas de controle do celular (v2.5): declaradas no setup
     * (functionDeclarations) e executadas pelo aplicativo quando o
     * modelo pede (toolCall). Devolve o resultado em JSON.
     */
    private val toolDeclarations: JSONArray? = null,
    private val onToolCall: ((String, JSONObject) -> JSONObject)? = null,
    /** Modelo recusou as ferramentas: chamada segue sem controle. */
    private val onToolsUnavailable: (String) -> Unit = {},
    /** Modelo recusou os quadros da tela: segue sem enxergar. */
    private val onVisionUnavailable: (String) -> Unit = {},
    /** Problema real de conexão/ferramenta para registrar sem mascarar. */
    private val onConnectionProblem: (String) -> Unit = {},
    /** Reconectou após queda transitória: a tela reinjeta o histórico. */
    private val onReconnected: () -> Unit = {}
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()
    @Volatile private var webSocket: WebSocket? = null
    private val player = PcmPlayer(24000, communication = true, volume = 0.25f)
    private val running = AtomicBoolean(false)
    private val failed = AtomicBoolean(false)
    @Volatile private var setupDone = false
    // Transcrições do turno atual (os trechos chegam em pedaços).
    private val userTranscript = StringBuilder()
    private val modelTranscript = StringBuilder()
    private var recordThread: Thread? = null
    private var timeoutThread: Thread? = null
    // Ferramentas (v2.5): se o modelo recusar o setup com ferramentas,
    // reconecta uma vez sem elas para não quebrar a chamada normal.
    @Volatile private var toolsEnabled = toolDeclarations != null && onToolCall != null
    @Volatile private var retriedWithoutTools = false
    // VAD paciente (v2.7): esperar o usuário concluir o raciocínio.
    // Se o modelo recusar a configuração, reconecta sem ela.
    @Volatile private var vadEnabled = true
    @Volatile private var retriedWithoutVad = false
    // Comando "espere" (v2.7): corta o áudio dela na hora e não
    // retoma sozinha; volta a tocar quando o usuário falar de novo.
    @Volatile private var modelAudioMuted = false
    // Modo quieta/vídeo/espera (v2.8): silêncio persistente da voz
    // dela — ela continua agindo (ferramentas), só não fala. Só
    // sai quando o usuário falar "continuar" (comando atual vence).
    @Volatile private var voiceSilenced = false
    private val cancelledToolIds = java.util.Collections.synchronizedSet(HashSet<String>())
    // Visão da tela (v3.4): quadros JPEG da tela como vídeo em
    // tempo real (realtimeInput.video, ~1 fps). Se o modelo
    // recusar logo depois do primeiro quadro, reconecta uma
    // vez sem vídeo: a chamada segue pela leitura numerada.
    @Volatile private var videoEnabled = true
    @Volatile private var retriedWithoutVideo = false
    @Volatile private var firstVideoAt = 0L
    // Anti-autorresposta (v3.15): última fala dela, para
    // reconhecer o eco voltando como "fala do usuário".
    @Volatile private var recentModelSpeech = ""
    @Volatile private var recentModelSpeechAt = 0L
    private var previousAudioMode = AudioManager.MODE_NORMAL
    private var speakerForced = false
    @Volatile private var connectionGeneration = 0
    @Volatile private var transientRetries = 0
    @Volatile private var reconnectPending = false
    @Volatile private var bargeLoudChunks = 0
    @Volatile private var bargeUntilMs = 0L
    @Volatile private var bargeMutedAtMs = 0L
    @Volatile private var userSpeechDuringModelAudio = false
    // v3.18: roteamos para o alto-falante pela API nova
    // (setCommunicationDevice); só limpamos se fomos nós.
    private var communicationDeviceSet = false
    @Volatile private var greeted = false

    /**
     * Modo de comunicação durante a chamada (v3.15): sem
     * ele o cancelador de eco do aparelho não trabalha e
     * o microfone ouve a voz dela no alto-falante. Volta
     * ao modo anterior ao encerrar.
     */
    private fun setCommunicationAudio(on: Boolean) {
        try {
            val am = appContext.getSystemService(
                AudioManager::class.java
            ) ?: return
            if (on) {
                previousAudioMode = am.mode
                am.mode = AudioManager.MODE_IN_COMMUNICATION
                // Lista 7: não forçar volume nem apagar o ajuste
                // feito nos botões. O modo de comunicação faz os
                // botões controlarem a chamada e liga o AEC.
                // Alto-falante só quando não há fone/Bluetooth:
                // sem isso alguns aparelhos caem no fone de
                // ouvido e a voz some; com fone conectado, a
                // rota dele é respeitada.
                val external = if (Build.VERSION.SDK_INT >=
                    Build.VERSION_CODES.S
                ) {
                    am.availableCommunicationDevices.any {
                        it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                            it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                            it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                            it.type == AudioDeviceInfo.TYPE_USB_HEADSET
                    }
                } else {
                    @Suppress("DEPRECATION")
                    am.isWiredHeadsetOn || am.isBluetoothScoOn
                }
                speakerForced = !external
                if (speakerForced) {
                    @Suppress("DEPRECATION")
                    am.isSpeakerphoneOn = true
                    if (Build.VERSION.SDK_INT >=
                        Build.VERSION_CODES.S
                    ) {
                        try {
                            val speaker = am
                                .availableCommunicationDevices
                                .firstOrNull {
                                    it.type ==
                                        AudioDeviceInfo
                                            .TYPE_BUILTIN_SPEAKER
                                }
                            if (speaker != null) {
                                communicationDeviceSet =
                                    am.setCommunicationDevice(
                                        speaker
                                    )
                            }
                        } catch (e: Exception) {
                            onConnectionProblem(
                                "Não consegui rotear a chamada para o alto-falante: " +
                                    sanitize(e.message)
                            )
                        }
                    }
                }
            } else {
                if (Build.VERSION.SDK_INT >=
                    Build.VERSION_CODES.S &&
                    communicationDeviceSet
                ) {
                    try {
                        am.clearCommunicationDevice()
                    } catch (_: Exception) {
                    }
                    communicationDeviceSet = false
                }
                if (speakerForced) {
                    @Suppress("DEPRECATION")
                    am.isSpeakerphoneOn = false
                    speakerForced = false
                }
                am.mode = previousAudioMode
            }
        } catch (e: Exception) {
            onConnectionProblem(
                "Não consegui ajustar o áudio da chamada: " +
                    sanitize(e.message)
            )
        }
    }

    private val cleanModel = model.trim().ifBlank { "gemini-4-live" }
    private val cleanVoice = voiceName.trim().ifBlank { "Kore" }

    /** Tira a chave de qualquer texto de erro e limita o tamanho. */
    private fun sanitize(text: String?): String =
        (text ?: "").replace(apiKey.trim(), "***").trim().take(400)

    /** Falha uma única vez, fecha o socket e avisa com diagnóstico. */
    /** Esta ainda é a sessão viva do processo? (v2.6) */
    private fun isCurrent(): Boolean =
        running.get() && VoiceSessions.isCurrentLive(this)

    private fun looksLikeAuthQuotaOrModel(message: String): Boolean {
        val text = message.lowercase()
        return listOf(
            "http 400", "http 401", "http 403", "http 404",
            "http 429", "api key", "api_key", "permission",
            "quota", "resource_exhausted", "not found",
            "invalid argument", "unauthenticated"
        ).any { it in text }
    }

    private fun reconnectAfterProblem(
        message: String,
        status: String
    ): Boolean {
        if (!running.get() || transientRetries >= 2) return false
        transientRetries++
        reconnectPending = true
        setupDone = false
        player.flush()
        try { webSocket?.cancel() } catch (_: Exception) {}
        webSocket = null
        onConnectionProblem(message)
        onStatus(status)
        val generation = ++connectionGeneration
        Thread {
            try {
                Thread.sleep(if (transientRetries == 1) 1000 else 3000)
            } catch (_: InterruptedException) {
                return@Thread
            }
            if (isCurrent() && generation == connectionGeneration) {
                startConnection()
            }
        }.apply { isDaemon = true; start() }
        return true
    }

    private fun fail(
        message: String,
        transient: Boolean = false
    ) {
        // Callback de sessão morta/substituída: ignora, sem falar nada.
        if (!VoiceSessions.isCurrentLive(this)) return
        val hardSetupError = looksLikeAuthQuotaOrModel(message)
        // Queda logo depois do primeiro quadro pode ser o vídeo,
        // mas a causa real continua visível e registrada; não
        // afirmamos que foi o vídeo sem prova.
        if (running.get() && setupDone && videoEnabled &&
            !retriedWithoutVideo && firstVideoAt > 0L &&
            System.currentTimeMillis() - firstVideoAt < 15_000L &&
            !hardSetupError
        ) {
            retriedWithoutVideo = true
            videoEnabled = false
            firstVideoAt = 0L
            setupDone = false
            try { webSocket?.cancel() } catch (_: Exception) {}
            webSocket = null
            onConnectionProblem(message)
            onVisionUnavailable(message)
            onStatus(
                "A conexão caiu logo depois do vídeo da tela; " +
                    "tentando sem enxergar. Detalhe: " +
                    message.lineSequence().lastOrNull().orEmpty()
            )
            startConnection()
            return
        }
        // Recusa de setup sem ser chave/quota/modelo: tenta uma
        // vez sem ferramentas e depois sem VAD, sempre mostrando
        // e registrando o erro original que causou a tentativa.
        if (running.get() && !setupDone && toolsEnabled &&
            !retriedWithoutTools && !hardSetupError && !transient
        ) {
            retriedWithoutTools = true
            toolsEnabled = false
            try { webSocket?.cancel() } catch (_: Exception) {}
            webSocket = null
            onConnectionProblem(message)
            onToolsUnavailable(message)
            onStatus(
                "O Gemini recusou a configuração com controle; " +
                    "tentando sem controle. Detalhe: " +
                    message.lineSequence().lastOrNull().orEmpty()
            )
            startConnection()
            return
        }
        if (running.get() && !setupDone && vadEnabled &&
            !retriedWithoutVad && !hardSetupError && !transient
        ) {
            retriedWithoutVad = true
            vadEnabled = false
            try { webSocket?.cancel() } catch (_: Exception) {}
            webSocket = null
            onConnectionProblem(message)
            onStatus(
                "O Gemini recusou a configuração de espera; " +
                    "tentando do jeito padrão. Detalhe: " +
                    message.lineSequence().lastOrNull().orEmpty()
            )
            startConnection()
            return
        }
        if (transient && setupDone && reconnectAfterProblem(
                message,
                "A conexão da chamada caiu; reconectando... " +
                    "O histórico da conversa será reinjetado."
            )
        ) {
            return
        }
        if (transient && !setupDone && reconnectAfterProblem(
                message,
                "A conexão falhou; tentando de novo..."
            )
        ) {
            return
        }
        if (!running.get() || !failed.compareAndSet(false, true)) return
        running.set(false)
        setupDone = false
        VoiceSessions.unregisterLive(this)
        try { webSocket?.cancel() } catch (_: Exception) {}
        webSocket = null
        player.stop()
        setCommunicationAudio(false)
        onError(message)
    }

    fun start() {
        // v2.6: sessão nova mata qualquer sessão anterior do processo,
        // mesmo órfã de uma tela recriada/fechada.
        VoiceSessions.registerLive(this)
        setCommunicationAudio(true)
        recentModelSpeech = ""
        recentModelSpeechAt = 0L
        player.reset()
        running.set(true)
        failed.set(false)
        retriedWithoutTools = false
        videoEnabled = true
        retriedWithoutVideo = false
        firstVideoAt = 0L
        vadEnabled = true
        retriedWithoutVad = false
        modelAudioMuted = false
        transientRetries = 0
        reconnectPending = false
        bargeLoudChunks = 0
        bargeUntilMs = 0L
        bargeMutedAtMs = 0L
        userSpeechDuringModelAudio = false
        toolsEnabled = toolDeclarations != null && onToolCall != null
        cancelledToolIds.clear()
        startConnection()
    }

    private fun startConnection() {
        setupDone = false
        val generation = ++connectionGeneration
        onStatus("Conectando na voz ao vivo do Gemini ($cleanModel)...")
        val url = HttpUrl.Builder()
            .scheme("https")
            .host("generativelanguage.googleapis.com")
            .addPathSegments(
                "ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent"
            )
            .addQueryParameter("key", apiKey.trim())
            .build()
        val request = Request.Builder().url(url).build()
        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(ws: WebSocket, response: Response) {
                if (ws !== webSocket || !isCurrent()) return
                onStatus("Conectado. Aguardando o Gemini aceitar a chamada ($cleanModel, voz $cleanVoice)...")
                val generationConfig = JSONObject()
                    .put("responseModalities", JSONArray().put("AUDIO"))
                    .put("speechConfig", JSONObject()
                        .put("voiceConfig", JSONObject().put(
                            "prebuiltVoiceConfig", JSONObject().put("voiceName", cleanVoice)
                        ))
                        .put("languageCode", "pt-BR"))
                if (cleanModel.contains("translate")) {
                    // O modelo de tradução exige o idioma de destino no setup.
                    generationConfig.put("translationConfig", JSONObject()
                        .put("targetLanguageCode", "pt-BR")
                        .put("echoTargetLanguage", true))
                }
                val setup = JSONObject().put("setup", JSONObject()
                    .put("model", "models/$cleanModel")
                    .put("generationConfig", generationConfig)
                    .put("systemInstruction", JSONObject().put(
                        "parts", JSONArray().put(JSONObject().put("text", systemInstruction))
                    ))
                    .put("inputAudioTranscription", JSONObject())
                    .put("outputAudioTranscription", JSONObject())
                    .apply {
                        if (vadEnabled) {
                            // Esperar concluir o raciocínio (v2.7):
                            // fim de fala menos sensível e silêncio
                            // maior antes de ela responder.
                            put(
                                "realtimeInputConfig",
                                JSONObject().put(
                                    "automaticActivityDetection",
                                    JSONObject()
                                        .put("disabled", false)
                                        .put(
                                            "startOfSpeechSensitivity",
                                            "START_SENSITIVITY_HIGH"
                                        )
                                        .put(
                                            "endOfSpeechSensitivity",
                                            "END_SENSITIVITY_LOW"
                                        )
                                        .put("prefixPaddingMs", 300)
                                        .put("silenceDurationMs", 2400)
                                )
                            )
                        }
                    }
                    .apply {
                        if (toolsEnabled && toolDeclarations != null) {
                            put(
                                "tools",
                                JSONArray().put(
                                    JSONObject().put(
                                        "functionDeclarations",
                                        toolDeclarations
                                    )
                                )
                            )
                        }
                    }
                )
                if (!ws.send(setup.toString())) {
                    fail(
                        "Não consegui enviar a configuração da chamada ao Gemini " +
                            "(modelo $cleanModel, voz $cleanVoice). Toque em Tentar de novo."
                    )
                }
            }

            override fun onMessage(ws: WebSocket, text: String) {
                if (ws !== webSocket || !isCurrent()) return
                parseMessage(text)
            }

            // O Gemini também manda o JSON em frames binários; sem isto o
            // setupComplete era ignorado e a tela ficava em "Conectando".
            override fun onMessage(ws: WebSocket, bytes: ByteString) {
                if (ws !== webSocket || !isCurrent()) return
                parseMessage(bytes.utf8())
            }

            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                if (ws !== webSocket || !VoiceSessions.isCurrentLive(this@GeminiLiveCall)) return
                val http = response?.let { "HTTP ${it.code}" }
                val body = try {
                    response?.body?.string()?.let { sanitize(it) }?.takeIf { it.isNotBlank() }
                } catch (_: Exception) { null }
                val detail = listOfNotNull(http, body, sanitize(t.message).takeIf { it.isNotBlank() })
                    .joinToString(" — ")
                fail(
                    "A voz ao vivo do Gemini falhou ao conectar (modelo $cleanModel)." +
                        if (detail.isNotBlank()) "\nDetalhe: $detail" else "",
                    transient = response == null ||
                        response.code in setOf(408, 500, 502, 503, 504)
                )
            }

            override fun onClosing(ws: WebSocket, code: Int, reason: String) {
                if (ws !== webSocket || !VoiceSessions.isCurrentLive(this@GeminiLiveCall)) return
                // Recusa do servidor (setup/modelo/voz/chave) chega aqui.
                // Sem responder ao fechamento, nada mais era chamado.
                try { ws.close(1000, null) } catch (_: Exception) {}
                if (running.get()) {
                    val etapa = if (setupDone) "durante a chamada" else "antes de conectar"
                    val motivo = sanitize(reason).takeIf { it.isNotBlank() }
                    fail(
                        "O Gemini encerrou a voz ao vivo $etapa (modelo $cleanModel, voz $cleanVoice)." +
                            "\nDetalhe: código $code" + (motivo?.let { " — $it" } ?: ""),
                        transient = code in setOf(1000, 1001, 1011, 1012, 1013)
                    )
                }
            }

            override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                if (ws !== webSocket || !VoiceSessions.isCurrentLive(this@GeminiLiveCall)) return
                if (running.get()) {
                    val etapa = if (setupDone) "durante a chamada" else "antes de conectar"
                    val motivo = sanitize(reason).takeIf { it.isNotBlank() }
                    fail(
                        "O Gemini encerrou a voz ao vivo $etapa (modelo $cleanModel, voz $cleanVoice)." +
                            "\nDetalhe: código $code" + (motivo?.let { " — $it" } ?: ""),
                        transient = code in setOf(1000, 1001, 1011, 1012, 1013)
                    )
                }
            }
        })
        // Nunca ficar "conectando" para sempre: sem setupComplete em 20 s, falha.
        timeoutThread = Thread {
            try { Thread.sleep(20_000) } catch (_: InterruptedException) { return@Thread }
            if (isCurrent() && generation == connectionGeneration && !setupDone) {
                fail(
                    "O Gemini não confirmou a chamada em 20 segundos " +
                        "(modelo $cleanModel, voz $cleanVoice).\n" +
                        "Confira a chave do Gemini e a internet, ou troque o modelo " +
                        "aqui embaixo e toque em Tentar de novo."
                )
            }
        }.apply { isDaemon = true; start() }
    }

    private fun parseMessage(text: String) {
        try {
            handleMessage(JSONObject(text))
        } catch (e: Exception) {
            val detail = "O Gemini respondeu algo inesperado " +
                "(modelo $cleanModel).\nDetalhe: " +
                "${sanitize(e.message)} — ${sanitize(text).take(200)}"
            if (!setupDone) {
                fail(detail)
            } else {
                onConnectionProblem(detail)
                onStatus("Recebi uma resposta inesperada do Gemini; a chamada continua.")
            }
        }
    }

    private fun handleMessage(obj: JSONObject) {
        if (!isCurrent()) return
        obj.optJSONObject("error")?.let { error ->
            val code = error.opt("code")?.toString().orEmpty()
            val status = error.optString("status")
            val message = sanitize(error.optString("message"))
            fail(
                "O Gemini recusou a voz ao vivo (modelo $cleanModel, voz $cleanVoice)." +
                    "\nDetalhe: " + listOf(code, status, message)
                        .filter { it.isNotBlank() }.joinToString(" — ")
            )
            return
        }
        if (obj.has("setupComplete")) {
            setupDone = true
            onStatus("Ouvindo... pode falar (voz ao vivo do Gemini)")
            startMicrophone()
            if (reconnectPending) {
                reconnectPending = false
                onReconnected()
            }
            // Saudação (v3.16 — pedido dele: ao começar a
            // chamada ela fala "oi, pode falar", para ele
            // saber que já está ativa). Uma vez só, mesmo
            // se reconectar sem ferramentas/vídeo.
            if (!greeted) {
                greeted = true
                sendTextContext(
                    "[Mensagem do aplicativo: a chamada " +
                        "acabou de começar. Diga exatamente, " +
                        "curto e natural: \"Oi, pode falar.\" " +
                        "Nada além disso; depois espere ele.]"
                )
            }
            return
        }
        obj.optJSONObject("goAway")?.let {
            fail(
                "O Gemini pediu para encerrar esta sessão de voz ao vivo " +
                    "(modelo $cleanModel).",
                transient = true
            )
            return
        }
        obj.optJSONObject("toolCallCancellation")?.optJSONArray("ids")?.let { ids ->
            for (i in 0 until ids.length()) cancelledToolIds.add(ids.optString(i))
        }
        obj.optJSONObject("toolCall")?.optJSONArray("functionCalls")?.let { calls ->
            handleToolCalls(calls)
            return
        }
        val server = obj.optJSONObject("serverContent") ?: return
        if (server.optBoolean("interrupted")) {
            player.flush()
            modelAudioMuted = false
            bargeMutedAtMs = 0L
        }
        server.optJSONObject("inputTranscription")?.optString("text")
            ?.takeIf { it.isNotBlank() }?.let { chunk ->
                // Eco da própria voz (v3.15): o que voltou
                // igual ao que ela acabou de falar NÃO é
                // ele — não entra como turno dele, não
                // dispara comando, ela não se responde.
                val heardSoFar = synchronized(userTranscript) {
                    userTranscript.toString()
                } + chunk
                val sheSaid = synchronized(modelTranscript) {
                    modelTranscript.toString()
                }.ifBlank { recentModelSpeech }
                if ((player.isSpeaking(1500L) ||
                        System.currentTimeMillis() -
                        recentModelSpeechAt < 6000L) &&
                    EchoGuard.isEcho(heardSoFar, sheSaid)
                ) {
                    return@let
                }
                if (player.isSpeaking(1500L)) {
                    userSpeechDuringModelAudio = true
                }
                // Usuário voltou a falar depois do "espere": libera
                // o áudio dela para a próxima resposta.
                val normalizedChunk = chunk.lowercase().trim()
                if (modelAudioMuted && !voiceSilenced &&
                    normalizedChunk !in setOf(
                        "espere", "espera", "peraí", "perai"
                    )
                ) {
                    modelAudioMuted = false
                }
                synchronized(userTranscript) { userTranscript.append(chunk) }
                val full = synchronized(userTranscript) { userTranscript.toString() }
                onTranscript(full)
                onUserTranscript(full)
            }
        server.optJSONObject("outputTranscription")?.optString("text")
            ?.takeIf { it.isNotBlank() }?.let { chunk ->
                synchronized(modelTranscript) { modelTranscript.append(chunk) }
                recentModelSpeech = synchronized(modelTranscript) {
                    modelTranscript.toString()
                }
                recentModelSpeechAt = System.currentTimeMillis()
                onTranscript(chunk)
            }
        val parts = server.optJSONObject("modelTurn")?.optJSONArray("parts")
        for (i in 0 until (parts?.length() ?: 0)) {
            if (parts == null) break
            val part = parts.getJSONObject(i)
            val inline = part.optJSONObject("inlineData")
            val data = inline?.optString("data").orEmpty()
            if (data.isNotBlank() && !modelAudioMuted &&
                !voiceSilenced
            ) {
                onStatus("Falando...")
                player.write(Base64.decode(data, Base64.DEFAULT))
            }
            part.optString("text").takeIf { it.isNotBlank() }?.let { chunk ->
                synchronized(modelTranscript) { modelTranscript.append(chunk) }
                onTranscript(chunk)
            }
        }
        if (server.optBoolean("turnComplete")) {
            onStatus("Ouvindo... pode falar (voz ao vivo do Gemini)")
            val userText = synchronized(userTranscript) {
                userTranscript.toString().also { userTranscript.setLength(0) }
            }
            val modelText = synchronized(modelTranscript) {
                modelTranscript.toString().also { modelTranscript.setLength(0) }
            }
            // v2.9: avisa SEMPRE, mesmo turno vazio — antes um
            // turno sem transcrição nunca encerrava a tarefa e o
            // estado de controle ficava ligado.
            cancelledToolIds.clear()
            if (modelText.isNotBlank()) {
                recentModelSpeech = modelText
                recentModelSpeechAt = System.currentTimeMillis()
            }
            // Só apaga como eco se a fala chegou enquanto ela
            // falava. Se ela repetiu o que ele disse, a fala
            // dele continua sendo dele.
            val sheSaid = modelText.ifBlank {
                if (System.currentTimeMillis() -
                    recentModelSpeechAt < 6000L
                ) recentModelSpeech else ""
            }
            val cleanUser = if (userSpeechDuringModelAudio &&
                EchoGuard.isEcho(userText, sheSaid)
            ) "" else userText
            userSpeechDuringModelAudio = false
            modelAudioMuted = false
            bargeMutedAtMs = 0L
            onTurnComplete(cleanUser, modelText)
        }
    }

    /**
     * Pedido de ferramenta do modelo (controle do celular, v2.5):
     * executa fora da thread do WebSocket (gestos/esperas bloqueiam)
     * e devolve toolResponse para a IA continuar falando/agindo.
     */
    private fun handleToolCalls(calls: JSONArray) {
        val handler = onToolCall ?: return
        val snapshot = JSONArray(calls.toString())
        Thread {
            val responses = JSONArray()
            for (i in 0 until snapshot.length()) {
                val call = snapshot.optJSONObject(i) ?: continue
                val id = call.optString("id")
                val name = call.optString("name")
                val args = call.optJSONObject("args") ?: JSONObject()
                val response = if (!isCurrent()) {
                    JSONObject()
                        .put("ok", false)
                        .put("mensagem", "A chamada foi encerrada.")
                } else if (id.isNotBlank() &&
                    cancelledToolIds.remove(id)
                ) {
                    JSONObject()
                        .put("ok", false)
                        .put("mensagem", "Ação cancelada antes de executar.")
                } else {
                    try {
                        handler(name, args)
                    } catch (e: Exception) {
                        JSONObject()
                            .put("ok", false)
                            .put(
                                "mensagem",
                                "A ação falhou: ${sanitize(e.message)}"
                            )
                    }
                }
                responses.put(
                    JSONObject()
                        .put("id", id)
                        .put("name", name)
                        .put("response", JSONObject().put("result", response))
                        .put("scheduling", "WHEN_IDLE")
                )
            }
            if (isCurrent()) {
                val msg = JSONObject().put(
                    "toolResponse",
                    JSONObject().put("functionResponses", responses)
                )
                val sent = try {
                    webSocket?.send(msg.toString()) == true
                } catch (e: Exception) {
                    onConnectionProblem(
                        "Não consegui devolver o resultado da ação ao Gemini: " +
                            sanitize(e.message)
                    )
                    false
                }
                if (!sent && isCurrent()) {
                    onConnectionProblem(
                        "Não consegui devolver o resultado da ação ao Gemini: conexão fechada."
                    )
                    onStatus("A ação foi feita, mas a conexão caiu ao devolver o resultado.")
                }
            }
        }.apply { isDaemon = true; start() }
    }

    @SuppressLint("MissingPermission")
    private fun startMicrophone() {
        if (recordThread != null) return
        recordThread = Thread {
            val minBuf = AudioRecord.getMinBufferSize(
                16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
            )
            val record = AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION, 16000,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuf, 16000)
            )
            // Cancelador de eco + supressor de ruído do
            // aparelho na sessão do microfone (v3.15).
            val effects = mutableListOf<android.media.audiofx.AudioEffect>()
            try {
                if (AcousticEchoCanceler.isAvailable()) {
                    AcousticEchoCanceler.create(
                        record.audioSessionId
                    )?.let { it.enabled = true; effects.add(it) }
                }
                if (NoiseSuppressor.isAvailable()) {
                    NoiseSuppressor.create(
                        record.audioSessionId
                    )?.let { it.enabled = true; effects.add(it) }
                }
            } catch (_: Exception) {
            }
            try {
                record.startRecording()
                val buffer = ByteArray(3200) // ~100 ms de PCM 16 kHz
                while (isCurrent()) {
                    val read = record.read(buffer, 0, buffer.size)
                    if (read > 0 && setupDone && isCurrent()) {
                        var chunk = buffer.copyOf(read)
                        val now = System.currentTimeMillis()
                        if (bargeMutedAtMs > 0L &&
                            now - bargeMutedAtMs > 4000L
                        ) {
                            // Interrupção local sem transcrição:
                            // não deixa a voz dela muda para sempre.
                            modelAudioMuted = false
                            bargeMutedAtMs = 0L
                        }
                        if (player.isSpeaking()) {
                            val rms = rmsPcm16(chunk)
                            if (rms > 0.22) {
                                bargeLoudChunks++
                            } else {
                                bargeLoudChunks = 0
                            }
                            if (bargeLoudChunks >= 3 &&
                                now >= bargeUntilMs
                            ) {
                                // Ele falou por cima falando
                                // normal: corta o áudio dela já,
                                // sem esperar o servidor decidir.
                                player.flush()
                                modelAudioMuted = true
                                bargeMutedAtMs = now
                                bargeUntilMs = now + 2000L
                                bargeLoudChunks = 0
                            }
                            if (now >= bargeUntilMs) {
                                chunk = attenuatePcm16(
                                    chunk,
                                    if (rms > 0.22) 0.75 else 0.30
                                )
                            }
                        } else {
                            bargeLoudChunks = 0
                        }
                        val msg = JSONObject().put("realtimeInput", JSONObject().put(
                            "audio", JSONObject()
                                .put("data", Base64.encodeToString(chunk, Base64.NO_WRAP))
                                .put("mimeType", "audio/pcm;rate=16000")
                        ))
                        if (webSocket?.send(msg.toString()) != true) {
                            fail(
                                "A conexão com o Gemini caiu durante a chamada " +
                                    "(modelo $cleanModel).",
                                transient = true
                            )
                            break
                        }
                    }
                }
            } catch (e: Exception) {
                fail(
                    "Não consegui usar o microfone na voz ao vivo." +
                        "\nDetalhe: ${sanitize(e.message)}"
                )
            } finally {
                effects.forEach {
                    try { it.release() } catch (_: Exception) {}
                }
                try { record.stop() } catch (_: Exception) {}
                record.release()
            }
        }.apply { start() }
    }

    private fun rmsPcm16(pcm: ByteArray): Double {
        var sum = 0.0
        var count = 0
        var i = 0
        while (i + 1 < pcm.size) {
            val sample = ((pcm[i].toInt() and 0xFF) or
                (pcm[i + 1].toInt() shl 8)).toShort()
            val v = sample / 32768.0
            sum += v * v
            count++
            i += 2
        }
        return if (count == 0) 0.0
        else kotlin.math.sqrt(sum / count)
    }

    private fun attenuatePcm16(
        pcm: ByteArray, factor: Double
    ): ByteArray {
        val out = ByteArray(pcm.size)
        var i = 0
        while (i + 1 < pcm.size) {
            val sample = ((pcm[i].toInt() and 0xFF) or
                (pcm[i + 1].toInt() shl 8)).toShort()
            val value = (sample * factor).toInt()
                .coerceIn(-32768, 32767)
            out[i] = (value and 0xFF).toByte()
            out[i + 1] = ((value shr 8) and 0xFF).toByte()
            i += 2
        }
        return out
    }

    /**
     * Injeta um texto na sessão (resultados da pesquisa pedida falando,
     * v2.3): o modelo recebe como turno do usuário e responde falando
     * sobre ele. Devolve false se a sessão não estiver pronta.
     */
    /**
     * Comando "espere" (v2.7): corta o áudio dela imediatamente no
     * aplicativo e segura o resto da resposta; ela não retoma
     * sozinha — só volta a tocar quando o usuário falar de novo.
     */
    fun silenceModelAudio() {
        modelAudioMuted = true
        player.flush()
        onStatus("Aguardando você continuar...")
    }

    /** Liga/desliga o silêncio do modo quieta/vídeo/espera (v2.8). */
    fun setVoiceSilenced(silenced: Boolean) {
        voiceSilenced = silenced
        if (silenced) {
            modelAudioMuted = true
            player.flush()
        } else {
            modelAudioMuted = false
        }
    }

    /**
     * Um quadro da tela para ela enxergar (v3.4): JPEG em
     * realtimeInput.video, o canal de vídeo ao vivo da Live
     * API (~1 quadro por segundo). Devolve false se a sessão
     * não estiver pronta ou o modelo já tiver recusado vídeo.
     */
    fun sendVideoFrame(jpegBase64: String): Boolean {
        if (!isCurrent() || !setupDone || !videoEnabled) return false
        if (jpegBase64.isBlank()) return false
        val msg = JSONObject().put(
            "realtimeInput",
            JSONObject().put(
                "video",
                JSONObject()
                    .put("data", jpegBase64)
                    .put("mimeType", "image/jpeg")
            )
        )
        val sent = try {
            webSocket?.send(msg.toString()) == true
        } catch (_: Exception) {
            false
        }
        if (sent && firstVideoAt == 0L) {
            firstVideoAt = System.currentTimeMillis()
        }
        return sent
    }

    /** Ela ainda pode enxergar nesta sessão? */
    val visionAccepted: Boolean get() = videoEnabled

    fun sendTextContext(text: String, turnComplete: Boolean = true): Boolean {
        if (!isCurrent() || !setupDone) return false
        val msg = JSONObject().put(
            "clientContent",
            JSONObject()
                .put(
                    "turns",
                    JSONArray().put(
                        JSONObject().put("role", "user").put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", text))
                        )
                    )
                )
                .put("turnComplete", turnComplete)
        )
        val sent = try {
            webSocket?.send(msg.toString()) == true
        } catch (e: Exception) {
            if (setupDone) {
                onConnectionProblem(
                    "Não consegui enviar contexto ao Gemini: " +
                        sanitize(e.message)
                )
            }
            false
        }
        if (!sent && setupDone) {
            onConnectionProblem(
                "Não consegui enviar contexto ao Gemini: conexão fechada."
            )
        }
        return sent
    }

    fun stop() {
        // Idempotente e imediato: cancela o socket (não espera o
        // fechamento educado), para microfone e player, e se
        // desregistra da guarda global.
        running.set(false)
        setupDone = false
        connectionGeneration++
        VoiceSessions.unregisterLive(this)
        try { timeoutThread?.interrupt() } catch (_: Exception) {}
        timeoutThread = null
        try { webSocket?.cancel() } catch (_: Exception) {}
        webSocket = null
        player.stop()
        setCommunicationAudio(false)
        recordThread = null
    }
}
