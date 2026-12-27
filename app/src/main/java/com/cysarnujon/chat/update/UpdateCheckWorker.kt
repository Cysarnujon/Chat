package com.cysarnujon.chat.update

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker.Result
import androidx.work.WorkerParameters

/**
 * Verificação periódica de atualização em segundo plano
 * (v3.23.45, pedido dele): roda mesmo com o app fechado,
 * no ciclo do WorkManager (mínimo de 15 min do sistema;
 * aqui 1h). Se houver versão nova, posta a mesma
 * notificação de [Updater.maybeNotifyUpdate] uma vez
 * por versão.
 */
class UpdateCheckWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        Updater.maybeNotifyUpdate(applicationContext)
        return Result.success()
    }
}
