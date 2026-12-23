package com.cysarnujon.chat.voice

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.util.Base64
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** Toca PCM 16-bit mono (padrão 24 kHz, saída de voz do Gemini). */
class PcmPlayer(private val sampleRate: Int = 24000) {
    private var track: AudioTrack? = null

    @Synchronized
    fun ensureStarted() {
        if (track != null) return
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
        )
        track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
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
        track?.play()
    }

    @Synchronized
    fun write(pcm: ByteArray) {
        ensureStarted()
        track?.write(pcm, 0, pcm.size)
    }

    /** Descarta o áudio enfileirado (interrupção/barge-in). */
    @Synchronized
    fun flush() {
        try { track?.pause(); track?.flush(); track?.play() } catch (_: Exception) {}
    }

    @Synchronized
    fun stop() {
        try { track?.stop() } catch (_: Exception) {}
        try { track?.release() } catch (_: Exception) {}
        track = null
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
        recording.set(false)
        try { thread?.join(600) } catch (_: Exception) {}
        thread = null
        val data = synchronized(pcm) { pcm.toByteArray() }
        return wavHeader(data.size, 16000) + data
    }

    fun cancel() {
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
 */
class GeminiLiveCall(
    private val apiKey: String,
    private val model: String,
    private val voiceName: String = "Kore",
    private val systemInstruction: String,
    private val onStatus: (String) -> Unit,
    private val onTranscript: (String) -> Unit,
    private val onError: (String) -> Unit
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()
    private var webSocket: WebSocket? = null
    private val player = PcmPlayer(24000)
    private val running = AtomicBoolean(false)
    @Volatile private var setupDone = false
    private var recordThread: Thread? = null

    fun start() {
        running.set(true)
        onStatus("Conectando na voz ao vivo do Gemini ($model)...")
        val request = Request.Builder()
            .url(
                "wss://generativelanguage.googleapis.com/ws/" +
                    "google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent" +
                    "?key=$apiKey"
            )
            .build()
        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(ws: WebSocket, response: Response) {
                val setup = JSONObject().put("setup", JSONObject()
                    .put("model", "models/$model")
                    .put("generationConfig", JSONObject()
                        .put("responseModalities", JSONArray().put("AUDIO"))
                        .put("speechConfig", JSONObject()
                            .put("voiceConfig", JSONObject().put(
                                "prebuiltVoiceConfig", JSONObject().put("voiceName", voiceName)
                            ))
                            .put("languageCode", "pt-BR")))
                    .put("systemInstruction", JSONObject().put(
                        "parts", JSONArray().put(JSONObject().put("text", systemInstruction))
                    ))
                    .put("inputAudioTranscription", JSONObject())
                    .put("outputAudioTranscription", JSONObject())
                )
                ws.send(setup.toString())
            }

            override fun onMessage(ws: WebSocket, text: String) {
                try { handleMessage(JSONObject(text)) } catch (_: Exception) {}
            }

            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                if (running.get()) {
                    onError(
                        "A voz ao vivo do Gemini falhou (${t.message ?: "erro de conexão"}). " +
                            "Vou continuar na chamada comum."
                    )
                }
            }

            override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                if (running.get() && code != 1000) {
                    onError("A voz ao vivo do Gemini encerrou (código $code). Vou continuar na chamada comum.")
                }
            }
        })
    }

    private fun handleMessage(obj: JSONObject) {
        if (obj.has("setupComplete")) {
            setupDone = true
            onStatus("Ouvindo... pode falar (voz ao vivo do Gemini)")
            startMicrophone()
            return
        }
        val server = obj.optJSONObject("serverContent") ?: return
        if (server.optBoolean("interrupted")) player.flush()
        server.optJSONObject("inputTranscription")?.optString("text")
            ?.takeIf { it.isNotBlank() }?.let { onTranscript(it) }
        server.optJSONObject("outputTranscription")?.optString("text")
            ?.takeIf { it.isNotBlank() }?.let { onTranscript(it) }
        val parts = server.optJSONObject("modelTurn")?.optJSONArray("parts") ?: return
        for (i in 0 until parts.length()) {
            val part = parts.getJSONObject(i)
            val inline = part.optJSONObject("inlineData")
            val data = inline?.optString("data").orEmpty()
            if (data.isNotBlank()) {
                onStatus("Falando...")
                player.write(Base64.decode(data, Base64.DEFAULT))
            }
            part.optString("text").takeIf { it.isNotBlank() }?.let { onTranscript(it) }
        }
        if (server.optBoolean("turnComplete")) {
            onStatus("Ouvindo... pode falar (voz ao vivo do Gemini)")
        }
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
            try {
                record.startRecording()
                val buffer = ByteArray(3200) // ~100 ms de PCM 16 kHz
                while (running.get()) {
                    val read = record.read(buffer, 0, buffer.size)
                    if (read > 0 && setupDone) {
                        val chunk = buffer.copyOf(read)
                        val msg = JSONObject().put("realtimeInput", JSONObject().put(
                            "audio", JSONObject()
                                .put("data", Base64.encodeToString(chunk, Base64.NO_WRAP))
                                .put("mimeType", "audio/pcm;rate=16000")
                        ))
                        webSocket?.send(msg.toString())
                    }
                }
            } catch (e: Exception) {
                if (running.get()) onError("Não consegui usar o microfone na voz ao vivo. Vou continuar na chamada comum.")
            } finally {
                try { record.stop() } catch (_: Exception) {}
                record.release()
            }
        }.apply { start() }
    }

    fun stop() {
        running.set(false)
        setupDone = false
        try { webSocket?.close(1000, "fim da chamada") } catch (_: Exception) {}
        webSocket = null
        player.stop()
        recordThread = null
    }
}
