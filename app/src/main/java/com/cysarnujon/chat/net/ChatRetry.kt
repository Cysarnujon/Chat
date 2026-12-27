package com.cysarnujon.chat.net

import com.cysarnujon.chat.data.Provider

/** Resultado de uma chamada de chat (com novas tentativas e troca de provedor). */
class StreamOutcome(
    val text: String,
    val calls: List<ToolCall>,
    val errorText: String?,
    val errorCode: Int,
    val provider: Provider,
    val model: String,
    /** Texto curto quando quem respondeu foi outro provedor/modelo. */
    val viaNote: String = ""
)

/**
 * Política de novas tentativas (v3.23.38): sobrecarga (503), cota
 * (429), outros 5xx e queda de rede tentam de novo com espera
 * crescente; se persistir, o aplicativo troca para outro provedor
 * pronto (com chave salva) antes de mostrar erro.
 */
object ChatRetry {
    /** Espera crescente entre tentativas, em milissegundos (2s, 5s, 10s, 20s). */
    val waitsMs: List<Long> = listOf(2_000L, 5_000L, 10_000L, 20_000L)

    fun isTransient(code: Int, message: String?): Boolean {
        if (code == 429 || code in 500..599) return true
        if (code == 0 && message != null) {
            val m = message.lowercase()
            return "conectar" in m || "interrompida" in m || "rede" in m
        }
        return false
    }

    fun isNetworkish(message: String?): Boolean {
        if (message == null) return false
        val m = message.lowercase()
        return "conectar" in m || "interrompida" in m || "rede" in m
    }
}
