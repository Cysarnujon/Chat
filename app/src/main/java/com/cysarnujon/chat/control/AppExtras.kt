package com.cysarnujon.chat.control

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import com.cysarnujon.chat.MainActivity
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Extras da v2.8 pedidos na lista do usuário: ler notificações em
 * voz alta (responder/dispensar falando), lembrete por hora,
 * anotar ideia rápido e e-mail para o Trevor.
 */

/**
 * Leitura de notificações: só funciona se o usuário liberar o
 * acesso a notificações do Android (passo a passo em
 * Configurações → Controlar o celular). Nada é lido sem isso.
 */
class ChatNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        instance = this
    }

    override fun onListenerDisconnected() {
        if (instance === this) instance = null
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    fun active(): List<StatusBarNotification> = try {
        activeNotifications?.filter {
            it.packageName != packageName && it.isClearable
        }.orEmpty()
    } catch (_: Exception) {
        emptyList()
    }

    companion object {
        @Volatile
        var instance: ChatNotificationListener? = null

        fun isAllowed(context: Context): Boolean = try {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ).orEmpty()
            enabled.contains(context.packageName)
        } catch (_: Exception) {
            false
        }

        fun openSettings(context: Context): Boolean = try {
            context.startActivity(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            true
        } catch (_: Exception) {
            false
        }

        private fun appLabel(
            context: Context,
            pkg: String
        ): String = try {
            val pm = context.packageManager
            pm.getApplicationLabel(
                pm.getApplicationInfo(pkg, 0)
            ).toString()
        } catch (_: Exception) {
            pkg
        }

        /** Resumo falável das notificações atuais. */
        fun summary(context: Context): String {
            val listener = instance
                ?: return "A leitura de notificações ainda não está " +
                    "liberada. Explique: Configurações do aplicativo, " +
                    "Controlar o celular, Notificações, e liberar o " +
                    "acesso do Chat."
            val items = listener.active()
            if (items.isEmpty()) {
                return "Não há notificações novas agora."
            }
            return items.take(10).mapIndexed { index, sbn ->
                val extras = sbn.notification.extras
                val title = extras
                    .getCharSequence("android.title")?.toString()
                    .orEmpty()
                val text = extras
                    .getCharSequence("android.text")?.toString()
                    .orEmpty()
                val app = appLabel(context, sbn.packageName)
                "${index + 1}. $app" +
                    (if (title.isNotBlank()) ", $title" else "") +
                    (if (text.isNotBlank()) ": $text" else "")
            }.joinToString("\n")
        }

        /** Dispensa uma notificação pelo número da lista ou todas. */
        fun dismiss(number: Int): String {
            val listener = instance
                ?: return "Leitura de notificações não liberada."
            val items = listener.active()
            if (items.isEmpty()) return "Não há notificações."
            return try {
                if (number <= 0) {
                    listener.cancelAllNotifications()
                    "Dispensei todas as notificações."
                } else {
                    val item = items.getOrNull(number - 1)
                        ?: return "Não achei a notificação $number."
                    listener.cancelNotification(item.key)
                    "Dispensei a notificação $number."
                }
            } catch (e: Exception) {
                "Não consegui dispensar: ${e.message ?: "erro"}."
            }
        }

        /**
         * Responde uma notificação pelo campo de resposta dela
         * (quando o aplicativo oferece). Só chamar após o sim do
         * usuário — a confirmação é conferida antes, no controle.
         */
        fun reply(context: Context, number: Int, text: String): String {
            val listener = instance
                ?: return "Leitura de notificações não liberada."
            val item = listener.active().getOrNull(number - 1)
                ?: return "Não achei a notificação $number."
            val action = item.notification.actions?.firstOrNull {
                !it.remoteInputs.isNullOrEmpty()
            } ?: return "Essa notificação não aceita resposta " +
                "direta. Ofereça abrir o aplicativo dela."
            return try {
                val intent = Intent()
                val bundle = android.os.Bundle()
                for (input in action.remoteInputs) {
                    bundle.putCharSequence(input.resultKey, text)
                }
                android.app.RemoteInput.addResultsToIntent(
                    action.remoteInputs, intent, bundle
                )
                action.actionIntent.send(context, 0, intent)
                "Respondi a notificação $number."
            } catch (e: Exception) {
                "Não consegui responder: ${e.message ?: "erro"}."
            }
        }
    }
}

/** Lembrete por hora (v2.8): notificação na hora marcada. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val text = intent.getStringExtra(EXTRA_TEXT)
            .orEmpty().ifBlank { "Lembrete" }
        val manager = context.getSystemService(
            NotificationManager::class.java
        ) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Lembretes",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply { description = "Lembretes criados falando" }
            )
        }
        val open = PendingIntent.getActivity(
            context,
            text.hashCode(),
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(
            context, CHANNEL_ID
        )
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Lembrete")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            manager.notify(
                4000 + (text.hashCode() and 0x3FF),
                notification
            )
        } catch (_: Exception) {
        }
    }

    companion object {
        const val EXTRA_TEXT = "texto"
        private const val CHANNEL_ID = "lembretes"

        /**
         * Agenda o lembrete. minutos > 0 = daqui a X minutos;
         * senão hora/minuto do relógio (hoje, ou amanhã se passou).
         * Devolve a descrição falável ou o erro.
         */
        fun schedule(
            context: Context,
            text: String,
            minutes: Int,
            hour: Int,
            minute: Int
        ): String {
            if (text.isBlank()) {
                return "Faltou o texto do lembrete. Pergunte do que " +
                    "ele quer ser lembrado."
            }
            val whenMs: Long
            val description: String
            if (minutes > 0) {
                whenMs = System.currentTimeMillis() +
                    minutes.coerceAtMost(60 * 24 * 30) * 60_000L
                description = "daqui a $minutes " +
                    if (minutes == 1) "minuto" else "minutos"
            } else if (hour in 0..23) {
                val cal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, hour)
                    set(Calendar.MINUTE, minute.coerceIn(0, 59))
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                    if (timeInMillis <= System.currentTimeMillis()) {
                        add(Calendar.DAY_OF_YEAR, 1)
                    }
                }
                whenMs = cal.timeInMillis
                description = "às %02d:%02d".format(
                    hour, minute.coerceIn(0, 59)
                )
            } else {
                return "Faltou a hora do lembrete. Pergunte que " +
                    "horas, ou daqui a quantos minutos."
            }
            val pending = PendingIntent.getBroadcast(
                context,
                (whenMs / 1000).toInt(),
                Intent(context, ReminderReceiver::class.java)
                    .putExtra(EXTRA_TEXT, text),
                PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
            )
            val alarms = context.getSystemService(
                AlarmManager::class.java
            ) ?: return "Não consegui agendar o lembrete neste aparelho."
            return try {
                val exactAllowed = Build.VERSION.SDK_INT < 31 ||
                    alarms.canScheduleExactAlarms()
                if (exactAllowed) {
                    alarms.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP, whenMs, pending
                    )
                } else {
                    // Sem permissão de alarme exato: agenda do jeito
                    // comum (pode atrasar alguns minutos).
                    alarms.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP, whenMs, pending
                    )
                }
                "Lembrete criado $description: $text." +
                    if (!exactAllowed) {
                        " Sem a permissão de alarme exato do Android, " +
                            "pode atrasar alguns minutos."
                    } else {
                        ""
                    }
            } catch (e: Exception) {
                "Não consegui criar o lembrete: ${e.message ?: "erro"}."
            }
        }
    }
}

/** Ideias anotadas falando (v2.8): arquivo no aparelho + conversa. */
object Ideas {
    fun append(context: Context, text: String): String {
        val clean = text.trim()
        if (clean.isBlank()) return "Faltou a ideia. Pergunte qual é."
        return try {
            val stamp = SimpleDateFormat(
                "dd/MM/yyyy HH:mm", Locale("pt", "BR")
            ).format(Date())
            File(context.filesDir, "ideias.md").appendText(
                "- [$stamp] $clean\n"
            )
            "Ideia anotada: $clean"
        } catch (e: Exception) {
            "Não consegui anotar a ideia: ${e.message ?: "erro"}."
        }
    }
}

/**
 * E-mail para o Trevor (v2.8, aprovado pelo usuário): o aplicativo
 * monta o e-mail preenchido e abre no aplicativo de e-mail dele —
 * sai do e-mail dele, sem guardar senha e sem envio escondido.
 * Só abre depois da confirmação dele; enviar é o toque dele (ou
 * dela, pelo controle, depois do sim).
 */
object TrevorEmail {
    const val ADDRESS = "trevor56@muse.ai"

    fun open(context: Context, subject: String, body: String): Boolean {
        val safeBody = body
            .replace(
                Regex("(?i)(api[_ -]?key|chave|senha|password|token)" +
                    "\\s*[:=]\\s*\\S+"),
                "$1: (removido)"
            )
            .take(6000)
        val intent = Intent(
            Intent.ACTION_SENDTO,
            Uri.parse("mailto:$ADDRESS")
        ).apply {
            putExtra(Intent.EXTRA_SUBJECT, subject.take(120))
            putExtra(Intent.EXTRA_TEXT, safeBody)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            try {
                context.startActivity(
                    Intent.createChooser(
                        Intent(Intent.ACTION_SEND).apply {
                            type = "message/rfc822"
                            putExtra(
                                Intent.EXTRA_EMAIL,
                                arrayOf(ADDRESS)
                            )
                            putExtra(
                                Intent.EXTRA_SUBJECT,
                                subject.take(120)
                            )
                            putExtra(Intent.EXTRA_TEXT, safeBody)
                        },
                        "Enviar e-mail para o Trevor"
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                true
            } catch (_: Exception) {
                false
            }
        }
    }
}
