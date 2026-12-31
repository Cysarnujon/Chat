package com.cysarnujon.chat.net

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

/**
 * v3.23.50 (motor do chatcode): quando a internet cai no meio de uma
 * resposta, o app espera a conexão voltar e continua do mesmo ponto,
 * em vez de desistir depois de poucas tentativas.
 */
object NetworkWait {

    fun isOnline(context: Context): Boolean = try {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
        caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    } catch (_: Exception) {
        true
    }

    /** Espera a internet voltar. Devolve true se voltou dentro do prazo. */
    suspend fun awaitOnline(context: Context, timeoutMs: Long): Boolean {
        if (isOnline(context)) return true
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return true
        val back = CompletableDeferred<Unit>()
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { back.complete(Unit) }
        }
        return try {
            cm.registerDefaultNetworkCallback(cb)
            withTimeoutOrNull(timeoutMs) { back.await() } != null || isOnline(context)
        } catch (_: Exception) {
            true
        } finally {
            try { cm.unregisterNetworkCallback(cb) } catch (_: Exception) {}
        }
    }
}
