package com.cysarnujon.chat.control

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.delay
import java.util.concurrent.atomic.AtomicInteger

/**
 * Segundo plano sem notificação (v3.23.49).
 *
 * Causa da queda: com o app atrás de outro app, o Android congela o
 * processo (congelador de apps em cache) e a conexão com o provedor
 * morre no meio da resposta. Só a chamada de voz tinha proteção
 * (serviço com notificação), e ele não quer notificação.
 *
 * Solução: enquanto uma resposta ou tarefa do agente está rodando, um
 * trabalho do WorkManager fica ativo. Processo com trabalho em
 * execução não é tratado como "em cache", então não é congelado, e a
 * conexão continua. Não é expedido e não tem notificação. O sistema
 * limita cada trabalho a cerca de 10 minutos; antes disso ele passa a
 * vez para um novo trabalho, sem buraco no meio.
 *
 * Também guarda a "resposta pendente": se o Android fechar o app
 * mesmo assim, ao abrir de novo o app sabe que a última mensagem
 * ficou sem resposta e responde sozinho.
 */
object AgentKeepAlive {

    private const val WORK_A = "chat_mantem_conexao_a"
    private const val WORK_B = "chat_mantem_conexao_b"
    private const val PREFS = "resposta_pendente"
    private const val KEY_CONV = "conversa"
    private const val KEY_AT = "desde"

    /** Quanto tempo uma resposta pendente ainda vale para retomar. */
    const val PENDING_MAX_AGE_MS = 2L * 60 * 60 * 1000

    private val active = AtomicInteger(0)

    fun isActive(): Boolean = active.get() > 0

    @Volatile private var userStopped = false

    /** Ele tocou em Parar: a resposta cortada não fica pendente. */
    fun markUserStop() {
        userStopped = true
    }

    /** Lê e zera o aviso de Parar. */
    fun consumeUserStop(): Boolean {
        val was = userStopped
        userStopped = false
        return was
    }

    /** Começou uma resposta/tarefa: mantém o processo vivo. */
    fun start(context: Context) {
        active.incrementAndGet()
        enqueue(context.applicationContext, WORK_A)
    }

    /** Terminou (ou foi parada): solta o processo. */
    fun stop() {
        while (true) {
            val now = active.get()
            if (now <= 0) return
            if (active.compareAndSet(now, now - 1)) return
        }
    }

    internal fun enqueue(context: Context, name: String) {
        try {
            val request = OneTimeWorkRequestBuilder<KeepAliveWorker>()
                .setInputData(workDataOf("nome" to name))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                name, ExistingWorkPolicy.KEEP, request
            )
        } catch (_: Exception) {
            // Sem WorkManager o app segue como antes; a retomada
            // ao voltar continua valendo.
        }
    }

    internal fun otherName(name: String): String =
        if (name == WORK_A) WORK_B else WORK_A

    // ---- Resposta pendente ----

    fun markPending(context: Context, convId: String) {
        if (convId.isBlank()) return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_CONV, convId)
            .putLong(KEY_AT, System.currentTimeMillis())
            .apply()
    }

    fun clearPending(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .clear().apply()
    }

    /** Conversa que ficou sem resposta, se for recente. */
    fun pendingConversation(context: Context): String? {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val conv = p.getString(KEY_CONV, null)?.takeIf { it.isNotBlank() }
            ?: return null
        val age = System.currentTimeMillis() - p.getLong(KEY_AT, 0L)
        return if (age in 0..PENDING_MAX_AGE_MS) conv else null
    }
}

/**
 * Trabalho que só existe para o processo não ser congelado enquanto
 * uma resposta está rodando. Confere a cada 2 segundos; sai quando a
 * resposta termina ou perto do limite de 10 minutos do sistema,
 * deixando outro trabalho no lugar.
 */
class KeepAliveWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val name = inputData.getString("nome").orEmpty()
        val startedAt = System.currentTimeMillis()
        val limitMs = 9L * 60 * 1000
        while (AgentKeepAlive.isActive()) {
            if (System.currentTimeMillis() - startedAt >= limitMs) {
                // Passa a vez antes do limite: o próximo trabalho
                // começa enquanto este ainda está ativo.
                AgentKeepAlive.enqueue(
                    applicationContext, AgentKeepAlive.otherName(name)
                )
                delay(5_000)
                return Result.success()
            }
            delay(2_000)
        }
        return Result.success()
    }
}
