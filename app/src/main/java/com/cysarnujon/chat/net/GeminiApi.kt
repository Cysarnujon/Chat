package com.cysarnujon.chat.net

import android.util.Base64
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.math.sqrt

/**
 * Chamadas nativas da API do Gemini (generateContent / embedContent),
 * usadas pelos modelos gratuitos de fala, transcrição e embeddings.
 * Todas as funções são bloqueantes: chamar fora da thread principal.
 */
object GeminiApi {
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun post(apiKey: String, path: String, body: JSONObject): JSONObject {
        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/$path")
            .header("x-goog-api-key", apiKey)
            .header("Content-Type", "application/json")
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(request).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val detail = try {
                    JSONObject(text).optJSONObject("error")?.optString("message").orEmpty()
                } catch (_: Exception) { text.take(200) }
                throw IOException(
                    when (resp.code) {
                        401, 403 -> "Chave do Gemini recusada (${resp.code}). Confira a chave em Configurações → Provedores."
                        404 -> "Modelo não encontrado no Gemini (404). Ele pode não estar liberado para a sua conta."
                        429 -> "Limite gratuito do Gemini atingido por agora (429). Espere um pouco."
                        else -> "Erro do Gemini (código ${resp.code})."
                    } + if (detail.isNotBlank()) " Detalhe: ${detail.take(250)}" else ""
                )
            }
            return JSONObject(text)
        }
    }

    private fun firstParts(obj: JSONObject): JSONArray? =
        obj.optJSONArray("candidates")?.optJSONObject(0)
            ?.optJSONObject("content")?.optJSONArray("parts")

    private fun textFrom(obj: JSONObject): String {
        val parts = firstParts(obj) ?: return ""
        val sb = StringBuilder()
        for (i in 0 until parts.length()) sb.append(parts.getJSONObject(i).optString("text"))
        return sb.toString()
    }

    /**
     * Texto pra fala (gemini-3.8-flash-tts / -lite-tts).
     * Devolve PCM 16-bit mono 24 kHz (bytes crus, sem cabeçalho WAV).
     */
    fun textToSpeechPcm(apiKey: String, model: String, text: String, voiceName: String = "Kore"): ByteArray {
        val clean = text
            .replace(Regex("```[\\s\\S]*?```"), " bloco de código ")
            .replace(Regex("[#*_`>]"), "")
            .take(3000)
        val body = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put(
                "parts", JSONArray().put(JSONObject().put("text", clean))
            )))
            .put("generationConfig", JSONObject()
                .put("responseModalities", JSONArray().put("AUDIO"))
                .put("speechConfig", JSONObject().put(
                    "voiceConfig", JSONObject().put(
                        "prebuiltVoiceConfig", JSONObject().put("voiceName", voiceName)
                    )
                )))
        val obj = post(apiKey, "models/$model:generateContent", body)
        val parts = firstParts(obj) ?: throw IOException("O Gemini não devolveu áudio.")
        for (i in 0 until parts.length()) {
            val inline = parts.getJSONObject(i).optJSONObject("inlineData") ?: continue
            val data = inline.optString("data")
            if (data.isNotBlank()) return Base64.decode(data, Base64.DEFAULT)
        }
        throw IOException("O Gemini não devolveu áudio desta vez. Tente de novo.")
    }

    /**
     * Transcrição de áudio gravado (gemini-transcribe-1; cai para
     * gemini-3.5-transcribe se o primeiro falhar). Áudio em WAV.
     */
    fun transcribeWav(apiKey: String, wavBytes: ByteArray): String {
        var lastError: Exception? = null
        for (model in listOf("gemini-transcribe-1", "gemini-3.5-transcribe")) {
            try {
                val body = JSONObject().put("contents", JSONArray().put(JSONObject().put(
                    "parts", JSONArray()
                        .put(JSONObject().put("text",
                            "Transcreva este áudio em português brasileiro, só a transcrição, sem comentários."))
                        .put(JSONObject().put("inlineData", JSONObject()
                            .put("mimeType", "audio/wav")
                            .put("data", Base64.encodeToString(wavBytes, Base64.NO_WRAP))))
                )))
                val text = textFrom(post(apiKey, "models/$model:generateContent", body)).trim()
                if (text.isNotBlank()) return text
                lastError = IOException("Transcrição vazia.")
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IOException("Não consegui transcrever o áudio.")
    }

    /**
     * Transcrição da mensagem de voz (oculta): tenta o Gemini com a chave
     * salva; sem chave do Gemini (ou se ele falhar), tenta o Whisper da
     * Groq com a chave salva da Groq. Assim a mensagem de voz funciona
     * com qualquer provedor/modelo de conversa. Bloqueante.
     */
    fun transcribeVoiceMessage(
        geminiKey: String?,
        groqKey: String?,
        wavBytes: ByteArray
    ): String {
        var lastError: Exception? = null
        if (!geminiKey.isNullOrBlank()) {
            try {
                return transcribeWav(geminiKey, wavBytes)
            } catch (e: Exception) {
                lastError = e
            }
        }
        if (!groqKey.isNullOrBlank()) {
            try {
                return transcribeGroq(groqKey, wavBytes)
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IOException(
            "Para a IA entender a mensagem de voz, salve a chave do " +
                "Google Gemini (ou da Groq) em Configurações → Provedores."
        )
    }

    /** Whisper da Groq (grátis com a chave da Groq): WAV -> texto pt-BR. */
    fun transcribeGroq(apiKey: String, wavBytes: ByteArray): String {
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
                "file", "mensagem-de-voz.wav",
                wavBytes.toRequestBody("audio/wav".toMediaType())
            )
            .addFormDataPart("model", "whisper-large-v3-turbo")
            .addFormDataPart("language", "pt")
            .addFormDataPart("response_format", "json")
            .build()
        val request = Request.Builder()
            .url("https://api.groq.com/openai/v1/audio/transcriptions")
            .header("Authorization", "Bearer $apiKey")
            .post(body)
            .build()
        client.newCall(request).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IOException(
                    "A transcrição pela Groq falhou (código ${resp.code})."
                )
            }
            val transcript = JSONObject(text).optString("text").trim()
            if (transcript.isBlank()) throw IOException("Transcrição vazia.")
            return transcript
        }
    }

    /** Embedding de um texto (gemini-embedding-2; cai para gemini-embedding-001). */
    fun embed(apiKey: String, text: String): FloatArray {
        var lastError: Exception? = null
        for (model in listOf("gemini-embedding-2", "gemini-embedding-001")) {
            try {
                val body = JSONObject()
                    .put("model", "models/$model")
                    .put("content", JSONObject().put(
                        "parts", JSONArray().put(JSONObject().put("text", text.take(8000)))
                    ))
                    .put("embedContentConfig", JSONObject().put("outputDimensionality", 768))
                val obj = post(apiKey, "models/$model:embedContent", body)
                val values = obj.optJSONObject("embedding")?.optJSONArray("values")
                    ?: throw IOException("Embedding vazio.")
                return FloatArray(values.length()) { values.getDouble(it).toFloat() }
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IOException("Não consegui gerar o embedding.")
    }

    fun cosine(a: FloatArray, b: FloatArray): Double {
        val n = minOf(a.size, b.size)
        if (n == 0) return 0.0
        var dot = 0.0; var na = 0.0; var nb = 0.0
        for (i in 0 until n) {
            dot += a[i] * b[i]; na += a[i] * a[i]; nb += b[i] * b[i]
        }
        val denom = sqrt(na) * sqrt(nb)
        return if (denom == 0.0) 0.0 else dot / denom
    }

    /**
     * Teste simples dos modelos Decision (gemini-decision-2 / -1) via
     * generateContent. Devolve o texto cru da resposta ou lança o erro.
     */
    fun decisionTest(apiKey: String, question: String): String {
        var lastError: Exception? = null
        for (model in listOf("gemini-decision-2", "gemini-decision-1")) {
            try {
                val body = JSONObject().put("contents", JSONArray().put(JSONObject().put(
                    "parts", JSONArray().put(JSONObject().put("text", question))
                )))
                val text = textFrom(post(apiKey, "models/$model:generateContent", body)).trim()
                return if (text.isNotBlank()) "$model respondeu: $text"
                else "$model aceitou o pedido, mas não devolveu texto (ele responde sim/não, escolha ou nota pela API de decisões)."
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IOException("Não consegui falar com os modelos Decision.")
    }
}
