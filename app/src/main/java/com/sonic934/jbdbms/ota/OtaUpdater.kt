package com.sonic934.jbdbms.ota

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class OtaUpdater(private val context: Context) {
    suspend fun fetchLatest(token: String): GithubRelease = withContext(Dispatchers.IO) {
        val body = httpGet(LATEST_URL, token, accept = "application/vnd.github+json")
        GithubReleaseParser.parse(body)
    }

    suspend fun downloadApk(
        release: GithubRelease,
        token: String,
        onProgress: (Float) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val asset = release.apk ?: error("В релизе нет APK-файла")
        val url = if (token.isNotBlank() && asset.apiUrl.isNotBlank()) asset.apiUrl else asset.downloadUrl
        val accept = if (token.isNotBlank()) "application/octet-stream" else "*/*"
        val target = File(context.cacheDir, "jbd-bms-update.apk")
        val conn = open(url, token, accept)
        conn.instanceFollowRedirects = true
        val code = conn.responseCode
        if (code !in 200..299) {
            throw IllegalStateException("Не удалось скачать APK: HTTP $code")
        }
        val total = conn.contentLengthLong.takeIf { it > 0 } ?: asset.sizeBytes
        conn.inputStream.use { input ->
            target.outputStream().use { output ->
                val buf = ByteArray(16 * 1024)
                var readTotal = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    output.write(buf, 0, n)
                    readTotal += n
                    if (total > 0) onProgress((readTotal.toFloat() / total).coerceIn(0f, 1f))
                }
            }
        }
        onProgress(1f)
        target
    }

    fun canInstallPackages(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun installPermissionIntent(): Intent {
        return Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun installIntent(apk: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", apk)
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun httpGet(url: String, token: String, accept: String): String {
        val conn = open(url, token, accept)
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code == 404) throw IllegalStateException("Релизы не найдены. Если репозиторий закрытый, укажите GitHub token.")
        if (code !in 200..299) throw IllegalStateException("GitHub API: HTTP $code")
        return text
    }

    private fun open(url: String, token: String, accept: String): HttpURLConnection {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 30_000
        conn.setRequestProperty("Accept", accept)
        conn.setRequestProperty("User-Agent", "JBD-BMS-Android")
        if (token.isNotBlank()) {
            conn.setRequestProperty("Authorization", "Bearer $token")
        }
        return conn
    }

    companion object {
        const val LATEST_URL = "https://api.github.com/repos/sonic934/bms/releases/latest"
    }
}
