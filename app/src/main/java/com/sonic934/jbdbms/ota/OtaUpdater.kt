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
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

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
        if (url.isBlank()) error("В релизе нет ссылки на APK")
        val accept = if (token.isNotBlank() && url.contains("api.github.com")) {
            "application/octet-stream"
        } else {
            "*/*"
        }
        val target = File(context.cacheDir, "jbd-bms-update.apk")
        if (target.exists()) target.delete()
        val conn = openFollowingRedirects(url, token, accept)
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException(OtaHttp.httpErrorRu(code, "Не удалось скачать APK"))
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
            val header = ByteArray(4)
            target.inputStream().use { input ->
                val n = input.read(header)
                if (n < 4) header.fill(0)
            }
            OtaHttp.validateApkFile(target.length(), header)
            if (asset.sizeBytes > 0 && target.length() < asset.sizeBytes / 2) {
                throw IllegalStateException("APK скачался не полностью (${target.length()} из ${asset.sizeBytes} байт)")
            }
            onProgress(1f)
            target
        } catch (e: Exception) {
            target.delete()
            throw wrapNetwork(e, "Не удалось скачать APK")
        } finally {
            conn.disconnect()
        }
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
        val conn = try {
            openFollowingRedirects(url, token, accept)
        } catch (e: Exception) {
            throw wrapNetwork(e, "Не удалось проверить обновления")
        }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code == 404) throw IllegalStateException("Релизы не найдены. Если репозиторий закрытый, укажите GitHub token.")
            if (code !in 200..299) throw IllegalStateException(OtaHttp.httpErrorRu(code, "GitHub API"))
            return text
        } catch (e: Exception) {
            throw wrapNetwork(e, "Не удалось проверить обновления")
        } finally {
            conn.disconnect()
        }
    }

    private fun openFollowingRedirects(url: String, token: String, accept: String): HttpURLConnection {
        var current = url
        repeat(OtaHttp.MAX_REDIRECTS) {
            val conn = open(current, token, accept)
            conn.instanceFollowRedirects = false
            val code = try {
                conn.responseCode
            } catch (e: Exception) {
                conn.disconnect()
                throw e
            }
            if (!OtaHttp.isRedirect(code)) return conn
            val next = OtaHttp.resolveRedirect(current, conn.getHeaderField("Location"))
            conn.disconnect()
            current = next
        }
        throw IllegalStateException("Слишком много перенаправлений при обращении к GitHub")
    }

    private fun open(url: String, token: String, accept: String): HttpURLConnection {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 30_000
        conn.instanceFollowRedirects = false
        conn.setRequestProperty("Accept", accept)
        conn.setRequestProperty("User-Agent", "JBD-BMS-Android")
        if (OtaHttp.shouldSendAuthorization(url, token)) {
            conn.setRequestProperty("Authorization", "Bearer $token")
        }
        return conn
    }

    private fun wrapNetwork(error: Exception, prefix: String): Exception {
        if (error is IllegalStateException) return error
        val message = when (error) {
            is UnknownHostException -> "$prefix: нет сети или GitHub недоступен"
            is SocketTimeoutException -> "$prefix: истекло время ожидания сети"
            is IOException -> "$prefix: ошибка сети (${error.message ?: "ввод-вывод"})"
            is SecurityException -> "$prefix: нет доступа к хранилищу приложения"
            else -> error.message ?: prefix
        }
        return IllegalStateException(message, error)
    }

    companion object {
        const val LATEST_URL = "https://api.github.com/repos/sonic934/bms/releases/latest"
        const val FILE_PROVIDER_SUFFIX = ".files"
    }
}
