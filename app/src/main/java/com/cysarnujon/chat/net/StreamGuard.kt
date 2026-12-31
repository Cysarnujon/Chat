package com.cysarnujon.chat.net

import org.json.JSONObject

/**
 * v3.23.50 (motor do chatcode): cuidados com a resposta que chega em
 * pedaços. Puro, sem Android, testado no JVM.
 */
object StreamGuard {

    /**
     * Erro que o provedor manda dentro da própria resposta em tempo
     * real ({"error": ...}), em vez de pelo código HTTP. Devolve o
     * código (400 a 599, ou 500 quando não vem) e a mensagem.
     */
    fun errorIn(obj: JSONObject): Pair<Int, String>? {
        val err = obj.opt("error") ?: return null
        if (err == JSONObject.NULL) return null
        val msg = when (err) {
            is JSONObject -> err.optString("message").ifBlank { err.toString() }
            else -> err.toString()
        }.replace(Regex("\\s+"), " ").trim().take(220)
        val code = (err as? JSONObject)?.optInt("code", 500)?.takeIf { it in 400..599 }
            ?: (err as? JSONObject)?.optString("code")?.toIntOrNull()?.takeIf { it in 400..599 }
            ?: 500
        return code to msg
    }

    /** Erro numa linha solta (sem "data:") que é JSON puro. */
    fun errorInLine(line: String): Pair<Int, String>? {
        val t = line.trim()
        if (!t.startsWith("{")) return null
        val o = try { JSONObject(t) } catch (_: Exception) { return null }
        return errorIn(o)
    }

    /** Texto do erro do provedor, em português. */
    fun errorText(providerName: String, code: Int, msg: String): String {
        val base = when (code) {
            429 -> "O $providerName atingiu o limite de uso agora (429)."
            in 500..599 -> "O $providerName está com problema agora ($code)."
            else -> "O $providerName recusou o pedido ($code)."
        }
        return if (msg.isBlank()) base else "$base $msg"
    }
}

/**
 * Separa o raciocínio que alguns modelos mandam entre <think> e
 * </think> do texto da resposta, mesmo quando a marca chega quebrada
 * em pedaços. O raciocínio não aparece na resposta e não vai de volta
 * ao modelo.
 */
class ThinkFilter {
    private var inThink = false
    private var pending = ""
    private var started = false
    val thought = StringBuilder()

    /** Recebe um pedaço e devolve só o texto da resposta. */
    fun feed(chunk: String): String {
        if (chunk.isEmpty()) return ""
        val out = StringBuilder()
        var s = pending + chunk
        pending = ""
        while (s.isNotEmpty()) {
            val tag = if (inThink) "</think>" else "<think>"
            val idx = s.indexOf(tag)
            if (idx >= 0) {
                emit(s.substring(0, idx), out)
                inThink = !inThink
                s = s.substring(idx + tag.length)
                if (!inThink) s = s.trimStart('\n')
                continue
            }
            var keep = 0
            for (k in minOf(tag.length - 1, s.length) downTo 1) {
                if (tag.startsWith(s.substring(s.length - k))) { keep = k; break }
            }
            emit(s.substring(0, s.length - keep), out)
            pending = s.substring(s.length - keep)
            s = ""
        }
        return out.toString()
    }

    /** Fim da resposta: solta o que ficou guardado. */
    fun finish(): String {
        if (pending.isEmpty()) return ""
        val p = pending
        pending = ""
        val out = StringBuilder()
        emit(p, out)
        return out.toString()
    }

    private fun emit(part: String, out: StringBuilder) {
        if (part.isEmpty()) return
        if (inThink) { thought.append(part); return }
        val text = if (!started) part.trimStart() else part
        if (text.isEmpty()) return
        started = true
        out.append(text)
    }
}
