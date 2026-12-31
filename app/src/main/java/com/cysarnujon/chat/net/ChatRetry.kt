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
    /**
     * Espera crescente entre tentativas, em milissegundos.
     * v3.23.50: 6 novas tentativas (2s, 5s, 10s, 20s, 30s, 30s); sem
     * internet, antes de cada uma o app espera a conexão voltar (até
     * 10 minutos), como no chatcode.
     */
    val waitsMs: List<Long> = listOf(2_000L, 5_000L, 10_000L, 20_000L, 30_000L, 30_000L)

    /** Quanto tempo esperar a internet voltar antes de desistir. */
    const val OFFLINE_WAIT_MS = 10L * 60 * 1000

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
