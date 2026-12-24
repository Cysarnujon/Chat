package com.cysarnujon.chat

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.FileProvider
import com.cysarnujon.chat.data.Conversation
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Prompt pronto criado pelo usuário. */
data class QuickPrompt(val title: String, val text: String)

fun promptsToJson(list: List<QuickPrompt>): String {
    val arr = JSONArray()
    for (p in list) arr.put(JSONObject().put("title", p.title).put("text", p.text))
    return arr.toString()
}

fun promptsFromJson(json: String): List<QuickPrompt> = try {
    val arr = JSONArray(json.ifBlank { "[]" })
    (0 until arr.length()).map {
        val o = arr.getJSONObject(it)
        QuickPrompt(o.optString("title"), o.optString("text"))
    }.filter { it.text.isNotBlank() }
} catch (_: Exception) {
    emptyList()
}

/** Contador de uso: {"2026-12-23": {"gemini": 3, ...}} */
fun usageToday(json: String): Map<String, Int> {
    val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    return try {
        val day = JSONObject(json.ifBlank { "{}" }).optJSONObject(today) ?: return emptyMap()
        day.keys().asSequence().associateWith { day.optInt(it, 0) }
    } catch (_: Exception) {
        emptyMap()
    }
}

fun usageIncrement(json: String, providerId: String): String {
    val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    val root = try { JSONObject(json.ifBlank { "{}" }) } catch (_: Exception) { JSONObject() }
    // Mantém só hoje e ontem, para não crescer sem fim.
    val keep = root.keys().asSequence().filter { it >= today.dropLast(2) }.toList()
    for (k in root.keys().asSequence().toList()) if (k !in keep) root.remove(k)
    val day = root.optJSONObject(today) ?: JSONObject().also { root.put(today, it) }
    day.put(providerId, day.optInt(providerId, 0) + 1)
    return root.toString()
}

private fun stamp(ms: Long): String =
    SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR")).format(Date(ms))

fun conversationToText(conv: Conversation): String {
    val sb = StringBuilder()
    sb.append(conv.title).append("\n")
    sb.append("Exportado do aplicativo Chat em ").append(stamp(System.currentTimeMillis()))
        .append("\n\n")
    for (m in conv.messages) {
        val who = when (m.role) {
            "user" -> "Você"
            "assistant" -> "IA" + (m.via?.let { " ($it)" } ?: "")
            else -> "Aviso"
        }
        sb.append(who).append(" · ").append(stamp(m.createdAt)).append("\n")
        if (!m.quotedText.isNullOrBlank()) {
            sb.append("> ").append(m.quotedText.replace("\n", "\n> ")).append("\n")
        }
        if (m.text.isNotBlank()) sb.append(m.text).append("\n")
        if (!m.audioFileName.isNullOrBlank()) {
            val secs = (m.audioDurationMs / 1000).coerceAtLeast(1)
            sb.append("[Mensagem de voz ")
                .append(secs / 60).append(":")
                .append(String.format(java.util.Locale.US, "%02d", secs % 60))
                .append("]\n")
        }
        for (a in m.attachments) sb.append("[Anexo: ").append(a.name).append("]\n")
        sb.append("\n")
    }
    return sb.toString()
}

private fun safeFileName(title: String): String =
    title.replace(Regex("[^\\p{L}\\p{N} _-]"), "").trim().take(50).ifBlank { "conversa" }

/** Gera o arquivo (texto ou PDF) no cache e abre o compartilhar do Android. */
fun shareConversation(context: Context, conv: Conversation, pdf: Boolean) {
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val base = safeFileName(conv.title)
    val file: File
    val mime: String
    if (pdf) {
        file = File(dir, "$base.pdf")
        mime = "application/pdf"
        writePdf(file, conversationToText(conv))
    } else {
        file = File(dir, "$base.txt")
        mime = "text/plain"
        file.writeText(conversationToText(conv))
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, conv.title)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Exportar conversa"))
}

private fun writePdf(file: File, text: String) {
    val doc = PdfDocument()
    val paint = Paint().apply { textSize = 12f; color = android.graphics.Color.BLACK }
    val titlePaint = Paint().apply {
        textSize = 15f; color = android.graphics.Color.BLACK; isFakeBoldText = true
    }
    val pageW = 595 // A4 em pontos
    val pageH = 842
    val margin = 44f
    val maxWidth = pageW - margin * 2
    // Quebra em linhas que cabem na página.
    val lines = mutableListOf<String>()
    for (raw in text.split("\n")) {
        var rest = raw
        if (rest.isEmpty()) { lines.add(""); continue }
        while (rest.isNotEmpty()) {
            var count = paint.breakText(rest, true, maxWidth, null)
            if (count <= 0) count = 1
            if (count < rest.length) {
                val space = rest.lastIndexOf(' ', count)
                if (space > count / 2) count = space
            }
            lines.add(rest.substring(0, count).trimEnd())
            rest = rest.substring(count).trimStart()
        }
    }
    var pageNum = 1
    var y = margin + 16f
    var page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
    var canvas = page.canvas
    lines.forEachIndexed { i, line ->
        if (y > pageH - margin) {
            doc.finishPage(page)
            pageNum++
            page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
            canvas = page.canvas
            y = margin + 16f
        }
        canvas.drawText(line, margin, y, if (i == 0) titlePaint else paint)
        y += if (line.isEmpty()) 10f else 17f
    }
    doc.finishPage(page)
    file.outputStream().use { doc.writeTo(it) }
    doc.close()
}

/** Ela te chama (v3.6): terminou algo ou deu erro, sem ele perguntar. */
fun notifyCallEvent(context: Context, title: String, text: String, silent: Boolean = false) {
    val manager = context.getSystemService(NotificationManager::class.java) ?: return
    if (Build.VERSION.SDK_INT >= 26) {
        manager.createNotificationChannel(
            NotificationChannel(
                if (silent) "chamada-silenciosa" else "respostas",
                if (silent) "Avisos silenciosos da chamada" else "Respostas da IA",
                if (silent) NotificationManager.IMPORTANCE_LOW
                else NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Avisa quando ela termina ou algo dá errado" }
        )
    }
    val open = PendingIntent.getActivity(
        context, 8,
        Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val notif = NotificationCompat.Builder(
        context, if (silent) "chamada-silenciosa" else "respostas"
    )
        .setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle(title)
        .setContentText(text.take(140))
        .setContentIntent(open)
        .setAutoCancel(true)
        .setSilent(silent)
        .build()
    try {
        NotificationManagerCompat.from(context).notify(1002, notif)
    } catch (_: SecurityException) {
    }
}

/** Notificação de "resposta pronta" (só chamada com o app em segundo plano). */
fun notifyReplyDone(context: Context, convTitle: String) {
    val manager = context.getSystemService(NotificationManager::class.java) ?: return
    if (Build.VERSION.SDK_INT >= 26) {
        manager.createNotificationChannel(
            NotificationChannel(
                "respostas", "Respostas da IA",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Avisa quando uma resposta termina" }
        )
    }
    val open = PendingIntent.getActivity(
        context, 7,
        Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val notif = NotificationCompat.Builder(context, "respostas")
        .setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle("Resposta pronta")
        .setContentText(convTitle)
        .setContentIntent(open)
        .setAutoCancel(true)
        .build()
    try {
        NotificationManagerCompat.from(context).notify(1001, notif)
    } catch (_: SecurityException) {
        // Sem permissão de notificação: simplesmente não avisa.
    }
}
