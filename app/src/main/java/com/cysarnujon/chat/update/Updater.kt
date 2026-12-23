package com.cysarnujon.chat.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/** Atualização do aplicativo pela última Release do GitHub (Cysarnujon/Chat). */
object Updater {
    private const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/Cysarnujon/Chat/releases/latest"

    data class ReleaseInfo(val version: String, val apkUrl: String, val apkName: String)

    sealed interface CheckResult {
        data class UpdateAvailable(val release: ReleaseInfo) : CheckResult
        data object UpToDate : CheckResult
        data class Error(val message: String) : CheckResult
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
                        val assets = json.optJSONArray("assets")
                        var apkUrl = ""
                        var apkName = "chat.apk"
                        if (assets != null) {
                            for (i in 0 until assets.length()) {
                                val asset = assets.getJSONObject(i)
                                val name = asset.optString("name")
                                if (name.endsWith(".apk", ignoreCase = true)) {
                                    apkUrl = asset.optString("browser_download_url")
                                    apkName = name
                                    break
                                }
                            }
                        }
                        when {
                            tag.isBlank() || apkUrl.isBlank() -> CheckResult.Error(
                                "A última versão publicada não tem o arquivo do aplicativo para baixar."
                            )
                            isNewer(tag, installedVersion(context)) -> CheckResult.UpdateAvailable(
                                ReleaseInfo(tag.removePrefix("v").removePrefix("V"), apkUrl, apkName)
                            )
                            else -> CheckResult.UpToDate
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
     * Baixa o APK para o cache interno. Chamada de rede: rode fora da thread
     * principal. [onProgress] recebe 0f..1f (ou -1f se o tamanho for desconhecido).
     */
    fun download(context: Context, release: ReleaseInfo, onProgress: (Float) -> Unit): File {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val out = File(dir, release.apkName.ifBlank { "chat.apk" })
        val client = OkHttpClient()
        val request = Request.Builder()
            .url(release.apkUrl)
            .header("User-Agent", "Chat-Android")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Erro ${response.code} ao baixar a atualização.")
            }
            val body = response.body ?: throw IllegalStateException("Download vazio.")
            val total = body.contentLength()
            body.byteStream().use { input ->
                out.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var downloaded = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        onProgress(if (total > 0) downloaded.toFloat() / total else -1f)
                    }
                }
            }
        }
        return out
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

    /** Abre o instalador do Android para o APK baixado. */
    fun install(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", apk
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
