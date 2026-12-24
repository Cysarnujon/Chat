package com.cysarnujon.chat.voice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.cysarnujon.chat.MainActivity

/**
 * Serviço em primeiro plano da chamada de voz (v2.3): mantém microfone
 * e áudio vivos quando a chamada vai para a janelinha flutuante
 * (Picture-in-Picture) ou o app sai da frente, e mostra a notificação
 * da chamada com botão Encerrar. Sem ele, o Android atual corta o
 * microfone de app em segundo plano.
 */
class CallForegroundService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val status = intent?.getStringExtra(EXTRA_STATUS).orEmpty()
            .ifBlank { "Chamada de voz em andamento" }
        val notification = buildNotification(status)
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (_: Exception) {
            // Sem permissão de microfone/serviço o Android recusa: a
            // chamada continua em tela cheia, só não sobrevive atrás.
            stopSelf()
        }
        // v2.6: NÃO ressuscitar sozinho se o processo morrer —
        // serviço/notificação órfãos faziam a chamada "voltar".
        return START_NOT_STICKY
    }

    /**
     * Usuário removeu o app dos recentes: a chamada morre junto,
     * sem voz, microfone ou notificação órfãos (v2.6).
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        VoiceSessions.stopAll(this)
        try {
            sendBroadcast(Intent(ACTION_END_CALL).setPackage(packageName))
        } catch (_: Exception) {
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    private fun buildNotification(status: String): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Chamada de voz",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Chamada de voz em andamento no Chat"
                }
            )
        }
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                    action = "com.cysarnujon.chat.SHOW_CALL"
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val endIntent = PendingIntent.getBroadcast(
            this,
            1,
            Intent(ACTION_END_CALL).setPackage(packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.sym_call_outgoing)
            .setContentTitle("Chamada de voz")
            .setContentText(status)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setContentIntent(openIntent)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Encerrar",
                endIntent
            )
            .build()
    }

    companion object {
        const val ACTION_END_CALL = "com.cysarnujon.chat.END_CALL"
        private const val CHANNEL_ID = "chamada"
        private const val NOTIFICATION_ID = 2301
        private const val EXTRA_STATUS = "status"

        /** Liga/atualiza o serviço da chamada (status vai na notificação). */
        fun start(context: Context, status: String) {
            try {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, CallForegroundService::class.java)
                        .putExtra(EXTRA_STATUS, status)
                )
            } catch (_: Exception) {
                // App em segundo plano sem poder subir serviço: a
                // chamada segue como estava, sem derrubar nada.
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(
                    Intent(context, CallForegroundService::class.java)
                )
            } catch (_: Exception) {
            }
        }
    }
}
