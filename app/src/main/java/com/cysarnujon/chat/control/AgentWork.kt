package com.cysarnujon.chat.control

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
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.cysarnujon.chat.MainActivity

/**
 * v3.23.50 (motor do chatcode): segundo plano de verdade.
 *
 * Enquanto a IA responde, um serviço em primeiro plano mostra a
 * notificação "Chat trabalhando" com o que ela está fazendo. Com ele o
 * Android não congela o app nem corta a internet quando ele sai do
 * app, desliga a tela ou troca de app. O processador fica acordado
 * (no máximo 1 hora) para terminar a resposta com a tela desligada.
 *
 * Também guarda a "resposta pendente": se o app for fechado mesmo
 * assim (tirado dos recentes), ao abrir de novo a última mensagem que
 * ficou sem resposta é respondida sozinha.
 */
class AgentWorkService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        AgentWork.channels(this)
        val text = intent?.getStringExtra(AgentWork.EXTRA_TEXT).orEmpty().ifBlank { "Pensando..." }
        val n = AgentWork.workNotification(this, text)
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(AgentWork.WORK_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            } else {
                startForeground(AgentWork.WORK_ID, n)
            }
            AgentWork.running = true
        } catch (_: Exception) {
            // O Android recusou o serviço (por exemplo, limite diário do
            // tipo dataSync): a resposta segue com a tela aberta, e a
            // resposta pendente continua valendo se o app fechar.
            AgentWork.running = false
            stopSelf()
            return START_NOT_STICKY
        }
        if (wakeLock?.isHeld != true) {
            wakeLock = try {
                getSystemService(PowerManager::class.java)
                    .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Chat:resposta")
                    .apply { setReferenceCounted(false); acquire(60 * 60 * 1000L) }
            } catch (_: Exception) { null }
        }
        if (!AgentWork.isBusy()) {
            // Terminou antes do serviço subir: sai já.
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        stopSelf()
    }

    override fun onDestroy() {
        AgentWork.running = false
        try { wakeLock?.takeIf { it.isHeld }?.release() } catch (_: Exception) {}
        wakeLock = null
        try { stopForeground(STOP_FOREGROUND_REMOVE) } catch (_: Exception) {}
        super.onDestroy()
    }
}

object AgentWork {
    const val CHANNEL_WORK = "trabalhando"
    const val WORK_ID = 4101
    const val EXTRA_TEXT = "texto"

    private const val PREFS = "resposta_pendente"
    private const val KEY_CONV = "conversa"
    private const val KEY_AT = "desde"

    /** Quanto tempo uma resposta pendente ainda vale para responder sozinha. */
    const val PENDING_MAX_AGE_MS = 2L * 60 * 60 * 1000

    @Volatile var running = false
    @Volatile private var busy = 0
    @Volatile private var userStopped = false

    fun isBusy(): Boolean = busy > 0

    internal fun channels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_WORK) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_WORK, "IA trabalhando", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Aparece enquanto a IA está respondendo"
                    setShowBadge(false)
                }
            )
        }
    }

    internal fun workNotification(ctx: Context, text: String): Notification {
        val open = PendingIntent.getActivity(
            ctx, 41,
            Intent(ctx, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            ),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(ctx, CHANNEL_WORK)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("Chat trabalhando")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(open)
            .build()
    }

    /** Começou uma resposta (chame com o app aberto, ao enviar). */
    fun start(ctx: Context, text: String) {
        busy++
        userStopped = false
        val app = ctx.applicationContext
        channels(app)
        try {
            ContextCompat.startForegroundService(
                app, Intent(app, AgentWorkService::class.java).putExtra(EXTRA_TEXT, text)
            )
        } catch (_: Exception) {
            // Sem serviço a resposta segue com a tela aberta.
        }
    }

    /** Troca o texto da notificação enquanto trabalha. */
    fun update(ctx: Context, text: String) {
        if (!running || busy <= 0) return
        try {
            ctx.getSystemService(NotificationManager::class.java)
                ?.notify(WORK_ID, workNotification(ctx.applicationContext, text))
        } catch (_: Exception) {
        }
    }

    /** Terminou (ou foi parada): solta o serviço. */
    fun stop(ctx: Context) {
        if (busy > 0) busy--
        if (busy > 0) return
        // Só para o serviço que já subiu: parar antes do startForeground
        // derruba o app no Android novo. O que ainda não subiu vê que
        // não há mais trabalho e sai sozinho (onStartCommand).
        if (!running) return
        try {
            ctx.applicationContext.stopService(Intent(ctx.applicationContext, AgentWorkService::class.java))
        } catch (_: Exception) {
        }
    }

    /** Ele tocou em Parar: a resposta cortada não fica pendente. */
    fun markUserStop() { userStopped = true }

    fun consumeUserStop(): Boolean {
        val was = userStopped
        userStopped = false
        return was
    }

    // ---- Resposta pendente ----

    fun markPending(ctx: Context, convId: String) {
        if (convId.isBlank()) return
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_CONV, convId).putLong(KEY_AT, System.currentTimeMillis()).apply()
    }

    fun clearPending(ctx: Context) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }

    /** Conversa que ficou sem resposta, se for recente. */
    fun pendingConversation(ctx: Context): String? {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val conv = p.getString(KEY_CONV, null)?.takeIf { it.isNotBlank() } ?: return null
        val age = System.currentTimeMillis() - p.getLong(KEY_AT, 0L)
        return if (age in 0..PENDING_MAX_AGE_MS) conv else null
    }
}
