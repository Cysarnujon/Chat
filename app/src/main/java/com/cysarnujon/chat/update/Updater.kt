package com.cysarnujon.chat.update

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.cysarnujon.chat.MainActivity
import java.util.concurrent.TimeUnit
import java.io.File
import java.security.MessageDigest
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/**
 * Atualização do aplicativo pela última Release do GitHub (Cysarnujon/Chat).
 *
 * v1.7 — investigação do "verifica, acha atualização, mas não atualiza":
 * a verificação e o download funcionavam; a falha estava na instalação,
 * que era um Intent ACTION_VIEW para o instalador do sistema. Se a
 * assinatura do APK baixado diferia da instalada (ex.: versão instalada
 * vinda da compilação automática do GitHub Actions, que assina diferente
 * do APK assinado localmente que vai para a Release), o Android recusava
 * com "conflito com um pacote já existente" e o app não ficava sabendo —
 * parecia que simplesmente não atualizava. Também não havia validação do
 * arquivo baixado (download incompleto/corrompido falhava calado) e o
 * arquivo antigo em cache era reutilizado sem conferir.
 *
 * Correções: validar o APK baixado antes de instalar (tamanho esperado,
 * pacote, versão mais nova e assinatura igual à instalada), instalar via
 * PackageInstaller (que devolve o resultado de verdade) e mostrar qualquer
 * falha com mensagem clara em pt-BR — nunca falhar calado.
 */
object Updater {
    private const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/Cysarnujon/Chat/releases/latest"

    // Aviso automático de versão nova (v3.23.41): a
    // verificação roda ao abrir o app e cada versão avisa
    // uma vez só (KEY_NOTIFIED guarda a versão já avisada).
    // v3.23.44: sem throttle de 12h — com ele, versão saindo
    // logo depois de uma abertura ficava até 12h sem avisar.
    // Uma chamada ao GitHub por abertura é o custo aceito.
    private const val PREFS = "atualizacoes_app"
    private const val KEY_LAST_CHECK = "ultima_verificacao"
    private const val KEY_NOTIFIED = "versao_avisada"
    private const val CHECK_INTERVAL_MS = 0L
    private const val UPDATE_CHANNEL = "atualizacoes"
    private const val UPDATE_NOTIFICATION_ID = 1003

    data class ReleaseInfo(
        val version: String,
        val apkUrl: String,
        val apkName: String,
        val apkSize: Long = -1L
    )

    sealed interface CheckResult {
        data class UpdateAvailable(val release: ReleaseInfo) : CheckResult
        data class UpToDate(val latestVersion: String = "") : CheckResult
        data class Error(val message: String) : CheckResult
    }

    /** Resultado da conferência do APK baixado, antes de tentar instalar. */
    sealed interface ApkCheck {
        data object Ok : ApkCheck

        /** [redownload] = true quando baixar de novo pode resolver. */
        data class Problem(val message: String, val redownload: Boolean) : ApkCheck
    }

    fun installedVersion(context: Context): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
    } catch (e: Exception) {
        "?"
    }

    /** Compara versões tipo "1.1" / "v1.2.3" numericamente. */
    fun isNewer(remote: String, installed: String): Boolean {
        fun parts(v: String) = v.trim().removePrefix("v").removePrefix("V")
            .split(".", "-", "_").map { it.filter { c -> c.isDigit() }.toIntOrNull() ?: 0 }
        val r = parts(remote)
        val i = parts(installed)
        for (idx in 0 until maxOf(r.size, i.size)) {
            val rv = r.getOrElse(idx) { 0 }
            val iv = i.getOrElse(idx) { 0 }
            if (rv != iv) return rv > iv
        }
        return false
    }

    /** Chamada de rede: rode fora da thread principal. */
    fun check(context: Context): CheckResult {
        val client = OkHttpClient()
        val request = Request.Builder()
            .url(LATEST_RELEASE_URL)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Chat-Android")
            .build()
        return try {
            client.newCall(request).execute().use { response ->
                when {
                    response.code == 404 -> CheckResult.Error(
                        "Ainda não há nenhuma versão publicada para atualizar."
                    )
                    !response.isSuccessful -> CheckResult.Error(
                        "Não consegui verificar a atualização (erro ${response.code}). Tente de novo mais tarde."
                    )
                    else -> {
                        val body = response.body?.string().orEmpty()
                        val json = JSONObject(body)
                        val tag = json.optString("tag_name").ifBlank { json.optString("name") }
                        val version = tag.removePrefix("v").removePrefix("V")
                        val assets = json.optJSONArray("assets")
                        var apkUrl = ""
                        var apkName = "chat.apk"
                        var apkSize = -1L
                        if (assets != null) {
                            // Prefere o asset com o nome esperado da versão
                            // (chat-v<versão>.apk); senão, o primeiro .apk.
                            var fallback: Triple<String, String, Long>? = null
                            for (i in 0 until assets.length()) {
                                val asset = assets.getJSONObject(i)
                                val name = asset.optString("name")
                                if (!name.endsWith(".apk", ignoreCase = true)) continue
                                val entry = Triple(
                                    asset.optString("browser_download_url"),
                                    name,
                                    asset.optLong("size", -1L)
                                )
                                if (name.equals("chat-v$version.apk", ignoreCase = true)) {
                                    fallback = entry
                                    break
                                }
                                if (fallback == null) fallback = entry
                            }
                            if (fallback != null) {
                                apkUrl = fallback.first
                                apkName = fallback.second
                                apkSize = fallback.third
                            }
                        }
                        when {
                            tag.isBlank() || apkUrl.isBlank() -> CheckResult.Error(
                                "A última versão publicada não tem o arquivo do aplicativo para baixar."
                            )
                            isNewer(tag, installedVersion(context)) -> CheckResult.UpdateAvailable(
                                ReleaseInfo(version, apkUrl, apkName, apkSize)
                            )
                            else -> CheckResult.UpToDate(version)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            CheckResult.Error(
                "Não consegui verificar a atualização. Confira sua internet e tente de novo."
            )
        }
    }

    /**
     * Agenda a verificação periódica em segundo plano
     * (v3.23.45): a cada 1h com rede, mesmo com o app
     * fechado. Chamar ao abrir o app é seguro — o
     * ExistingPeriodicWorkPolicy.UPDATE só atualiza a
     * agenda, sem duplicar.
     */
    fun enqueuePeriodicCheck(context: Context) {
        try {
            val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(
                1, TimeUnit.HOURS
            )
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(
                    "chat_update_check",
                    ExistingPeriodicWorkPolicy.UPDATE,
                    request
                )
        } catch (_: Exception) {
            // Sem agenda: a verificação ao abrir continua valendo.
        }
    }

    /**
     * Verifica em segundo plano e avisa por notificação quando
     * sai versão nova (v3.23.41, pedido dele). Verifica a
     * cada abertura e avisa uma vez por versão.
     * Chamada de rede: rode fora da thread principal.
     */
    fun maybeNotifyUpdate(context: Context) {
        try {
            val prefs = context.getSharedPreferences(
                PREFS, Context.MODE_PRIVATE
            )
            val now = System.currentTimeMillis()
            if (now - prefs.getLong(KEY_LAST_CHECK, 0L) <
                CHECK_INTERVAL_MS
            ) {
                return
            }
            prefs.edit().putLong(KEY_LAST_CHECK, now).apply()
            val available = check(context) as? CheckResult.UpdateAvailable
                ?: return
            val version = available.release.version
            if (version.isBlank() ||
                prefs.getString(KEY_NOTIFIED, "") == version
            ) {
                return
            }
            if (notifyUpdate(context, version)) {
                prefs.edit().putString(KEY_NOTIFIED, version).apply()
            }
        } catch (_: Exception) {
            // Verificação de fundo nunca atrapalha quem abre o app.
        }
    }

    /** Notificação "versão nova disponível"; tocar abre o Chat. */
    private fun notifyUpdate(context: Context, version: String): Boolean {
        val manager = context.getSystemService(
            NotificationManager::class.java
        ) ?: return false
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(
                    UPDATE_CHANNEL,
                    "Atualizações do app",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description =
                        "Avisa quando sai uma versão nova do Chat"
                }
            )
        }
        val open = PendingIntent.getActivity(
            context, 9,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )
        val text = "A versão $version já pode ser instalada. " +
            "Abra o Chat em Configurações > Atualização " +
            "para atualizar."
        val notif = NotificationCompat.Builder(
            context, UPDATE_CHANNEL
        )
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Nova versão do Chat disponível")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        return try {
            NotificationManagerCompat.from(context)
                .notify(UPDATE_NOTIFICATION_ID, notif)
            true
        } catch (_: SecurityException) {
            // Sem permissão de notificação: simplesmente não avisa.
            false
        }
    }

    /**
     * Baixa o APK para o cache interno e confere o tamanho esperado.
     * Chamada de rede: rode fora da thread principal.
     * [onProgress] recebe 0f..1f (ou -1f se o tamanho for desconhecido).
     */
    fun download(context: Context, release: ReleaseInfo, onProgress: (Float) -> Unit): File {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val out = File(dir, release.apkName.ifBlank { "chat.apk" })
        // Nunca reutiliza arquivo velho/parcial sem conferir: baixa num
        // temporário e só vira o APK final quando o download termina inteiro.
        val tmp = File(dir, out.name + ".part")
        tmp.delete()
        val client = OkHttpClient()
        val request = Request.Builder()
            .url(release.apkUrl)
            .header("User-Agent", "Chat-Android")
            .build()
        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException(
                        "Erro ${response.code} ao baixar a atualização. Tente de novo."
                    )
                }
                val body = response.body
                    ?: throw IllegalStateException("O download da atualização veio vazio. Tente de novo.")
                val total = when {
                    release.apkSize > 0 -> release.apkSize
                    else -> body.contentLength()
                }
                var downloaded = 0L
                body.byteStream().use { input ->
                    tmp.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            onProgress(if (total > 0) downloaded.toFloat() / total else -1f)
                        }
                    }
                }
                if (downloaded <= 0L) {
                    throw IllegalStateException("O download da atualização veio vazio. Tente de novo.")
                }
                if (release.apkSize > 0 && downloaded != release.apkSize) {
                    throw IllegalStateException(
                        "O download da atualização veio incompleto " +
                            "($downloaded de ${release.apkSize} bytes). " +
                            "Confira sua internet e toque para baixar de novo."
                    )
                }
            }
        } catch (e: Exception) {
            tmp.delete()
            throw e
        }
        out.delete()
        if (!tmp.renameTo(out)) {
            tmp.copyTo(out, overwrite = true)
            tmp.delete()
        }
        return out
    }

    @Suppress("DEPRECATION")
    private fun versionCodeOf(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode
        else info.versionCode.toLong()

    /** SHA-256 dos certificados de assinatura, para comparar instalado x baixado. */
    @Suppress("DEPRECATION")
    private fun signerDigests(info: PackageInfo): Set<String> {
        val certs: List<ByteArray> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners?.map { it.toByteArray() } ?: emptyList()
        } else {
            info.signatures?.map { it.toByteArray() } ?: emptyList()
        }
        val md = MessageDigest.getInstance("SHA-256")
        return certs.map { cert ->
            md.reset()
            md.digest(cert).joinToString("") { "%02x".format(it) }
        }.toSet()
    }

    private fun signingFlags(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
        }

    /**
     * Confere o APK baixado ANTES de abrir o instalador: arquivo íntegro,
     * mesmo aplicativo, versão mais nova e — o ponto que já falhou duas
     * vezes — mesma assinatura da versão instalada. Se a assinatura for
     * diferente, o Android nunca instala por cima; a saída é desinstalar
     * uma vez e instalar a nova (avisando que chaves/conversas se perdem).
     */
    fun inspectApk(context: Context, apk: File): ApkCheck {
        if (!apk.exists() || apk.length() <= 0L) {
            return ApkCheck.Problem(
                "O arquivo da atualização não está mais no aparelho. Toque para baixar de novo.",
                redownload = true
            )
        }
        val pm = context.packageManager
        val archive = try {
            pm.getPackageArchiveInfo(apk.absolutePath, signingFlags())
        } catch (e: Exception) {
            null
        } ?: return ApkCheck.Problem(
            "O arquivo baixado está corrompido ou incompleto. " +
                "Toque para baixar a atualização de novo.",
            redownload = true
        )
        if (archive.packageName != context.packageName) {
            return ApkCheck.Problem(
                "O arquivo baixado não é deste aplicativo " +
                    "(pacote ${archive.packageName}). Atualização cancelada.",
                redownload = false
            )
        }
        val installed = try {
            pm.getPackageInfo(context.packageName, signingFlags())
        } catch (e: Exception) {
            null
        }
        if (installed != null && versionCodeOf(archive) <= versionCodeOf(installed)) {
            return ApkCheck.Problem(
                "O arquivo baixado (versão ${archive.versionName ?: "?"}) não é " +
                    "mais novo que a instalada (${installed.versionName ?: "?"}). " +
                    "Verifique a atualização de novo daqui a pouco.",
                redownload = false
            )
        }
        if (installed != null) {
            val installedSigners = signerDigests(installed)
            val archiveSigners = signerDigests(archive)
            if (installedSigners.isNotEmpty() && archiveSigners.isNotEmpty() &&
                installedSigners != archiveSigners
            ) {
                return ApkCheck.Problem(
                    "A atualização foi assinada de um jeito diferente da versão " +
                        "instalada neste aparelho, e o Android não deixa instalar " +
                        "por cima nesse caso (é o erro de \"conflito com um pacote " +
                        "já existente\"). Para resolver de uma vez: desinstale o " +
                        "Chat e instale a versão nova pelo arquivo da atualização. " +
                        "Atenção: desinstalar apaga as chaves e conversas salvas " +
                        "neste aparelho. Depois disso, as próximas atualizações " +
                        "instalam por cima normalmente.",
                    redownload = false
                )
            }
        }
        return ApkCheck.Ok
    }

    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()

    /** Abre a tela do Android para permitir instalar apps por este aplicativo. */
    fun openInstallPermissionSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    // ---- Instalação via PackageInstaller (resultado de verdade) ----

    private var pendingCallback: ((Boolean, String) -> Unit)? = null
    private var statusReceiver: BroadcastReceiver? = null

    private fun unregisterStatusReceiver(context: Context) {
        statusReceiver?.let {
            try {
                context.applicationContext.unregisterReceiver(it)
            } catch (_: Exception) {
            }
        }
        statusReceiver = null
    }

    /**
     * Instala o APK pela sessão do PackageInstaller e chama [onResult] com
     * sucesso/erro em pt-BR. Nunca falha calado: conflito de assinatura,
     * arquivo inválido, cancelamento etc. viram mensagem na tela.
     * A escrita do arquivo é bloqueante: rode fora da thread principal
     * (o callback pode vir em qualquer thread; trate na UI).
     */
    fun install(context: Context, apk: File, onResult: (Boolean, String) -> Unit) {
        val appContext = context.applicationContext
        val action = "${context.packageName}.UPDATE_INSTALL_STATUS"
        pendingCallback = onResult
        unregisterStatusReceiver(context)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                val status = intent.getIntExtra(
                    PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE
                )
                val detail = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                when (status) {
                    PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                        @Suppress("DEPRECATION")
                        val confirm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                        } else {
                            intent.getParcelableExtra(Intent.EXTRA_INTENT) as? Intent
                        }
                        if (confirm != null) {
                            try {
                                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                ctx.startActivity(confirm)
                            } catch (e: Exception) {
                                finish(false, "Não consegui abrir a tela de instalação do Android. Tente de novo.")
                            }
                        } else {
                            finish(false, "O Android não abriu a confirmação de instalação. Tente de novo.")
                        }
                    }
                    PackageInstaller.STATUS_SUCCESS ->
                        finish(true, "Atualização instalada.")
                    PackageInstaller.STATUS_FAILURE_CONFLICT ->
                        finish(
                            false,
                            "O Android recusou instalar por cima: conflito com a " +
                                "versão já instalada (assinatura ou versão). " +
                                "Desinstale o Chat uma vez e instale a versão nova " +
                                "pelo arquivo — atenção: desinstalar apaga as " +
                                "chaves e conversas salvas neste aparelho."
                        )
                    PackageInstaller.STATUS_FAILURE_ABORTED ->
                        finish(false, "Instalação cancelada. A atualização continua baixada; toque para tentar de novo.")
                    PackageInstaller.STATUS_FAILURE_BLOCKED ->
                        finish(
                            false,
                            "O Android bloqueou a instalação. Confira a permissão " +
                                "\"instalar aplicativos desconhecidos\" para o Chat " +
                                "nas configurações do aparelho e tente de novo."
                        )
                    PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ->
                        finish(false, "Esta atualização não é compatível com o aparelho.")
                    PackageInstaller.STATUS_FAILURE_INVALID ->
                        finish(
                            false,
                            "O arquivo da atualização é inválido ou está corrompido. " +
                                "Toque para baixar de novo."
                        )
                    PackageInstaller.STATUS_FAILURE_STORAGE ->
                        finish(false, "Sem espaço livre no aparelho para instalar a atualização.")
                    else -> finish(
                        false,
                        "Não consegui instalar a atualização" +
                            (if (!detail.isNullOrBlank()) " ($detail)" else "") +
                            ". Tente de novo; se repetir, desinstale o Chat uma " +
                            "vez e instale a versão nova pelo arquivo."
                    )
                }
            }

            private fun finish(ok: Boolean, message: String) {
                unregisterStatusReceiver(appContext)
                val callback = pendingCallback
                pendingCallback = null
                callback?.invoke(ok, message)
            }
        }
        statusReceiver = receiver
        val filter = IntentFilter(action)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            appContext.registerReceiver(receiver, filter)
        }

        try {
            val installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL
            ).apply {
                setAppPackageName(context.packageName)
                setSize(apk.length())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setRequireUserAction(
                        PackageInstaller.SessionParams.USER_ACTION_REQUIRED
                    )
                }
            }
            val sessionId = installer.createSession(params)
            installer.openSession(sessionId).use { session ->
                apk.inputStream().use { input ->
                    session.openWrite("chat-update.apk", 0, apk.length()).use { output ->
                        input.copyTo(output)
                        session.fsync(output)
                    }
                }
                val statusIntent = Intent(action).setPackage(context.packageName)
                var flags = PendingIntent.FLAG_UPDATE_CURRENT
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    // Mutável: o sistema preenche status/mensagem no intent.
                    flags = flags or PendingIntent.FLAG_MUTABLE
                }
                val pending = PendingIntent.getBroadcast(
                    appContext, sessionId, statusIntent, flags
                )
                session.commit(pending.intentSender)
            }
        } catch (e: Exception) {
            unregisterStatusReceiver(context)
            pendingCallback = null
            onResult(
                false,
                "Não consegui iniciar a instalação da atualização" +
                    (e.message?.let { " ($it)" } ?: "") +
                    ". Tente de novo."
            )
        }
    }
}
