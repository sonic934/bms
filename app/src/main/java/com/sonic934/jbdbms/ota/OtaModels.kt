package com.sonic934.jbdbms.ota

import org.json.JSONObject
import java.net.URI

data class AppVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val raw: String,
) : Comparable<AppVersion> {
    override fun compareTo(other: AppVersion): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        return patch.compareTo(other.patch)
    }

    companion object {
        fun parse(text: String): AppVersion {
            val cleaned = text.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore("-")
                .substringBefore("+")
            val parts = cleaned.split('.')
            val major = parts.getOrNull(0)?.filter { it.isDigit() }?.toIntOrNull() ?: 0
            val minor = parts.getOrNull(1)?.filter { it.isDigit() }?.toIntOrNull() ?: 0
            val patch = parts.getOrNull(2)?.filter { it.isDigit() }?.toIntOrNull() ?: 0
            return AppVersion(major, minor, patch, text)
        }
    }
}

data class GithubAsset(
    val name: String,
    val sizeBytes: Long,
    val downloadUrl: String,
    val apiUrl: String,
)

data class GithubRelease(
    val tag: String,
    val name: String,
    val notes: String,
    val version: AppVersion,
    val apk: GithubAsset?,
) {
    fun isNewerThan(currentVersionName: String): Boolean =
        version > AppVersion.parse(currentVersionName)
}

object GithubReleaseParser {
    fun parse(json: String): GithubRelease {
        val root = JSONObject(json)
        val tag = root.optString("tag_name")
        val name = root.optString("name").ifBlank { tag }
        val notes = root.optString("body")
        val assets = root.optJSONArray("assets")
        var apk: GithubAsset? = null
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val item = assets.getJSONObject(i)
                val assetName = item.optString("name")
                if (assetName.endsWith(".apk", ignoreCase = true)) {
                    apk = GithubAsset(
                        name = assetName,
                        sizeBytes = item.optLong("size"),
                        downloadUrl = item.optString("browser_download_url"),
                        apiUrl = item.optString("url"),
                    )
                    break
                }
            }
        }
        return GithubRelease(
            tag = tag,
            name = name,
            notes = notes,
            version = AppVersion.parse(tag.ifBlank { name }),
            apk = apk,
        )
    }
}

object OtaFormat {
    fun sizeText(bytes: Long): String {
        if (bytes <= 0) return "—"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) "%.1f МБ".format(mb) else "%.0f КБ".format(bytes / 1024.0)
    }
}

object OtaHttp {
    const val MAX_REDIRECTS = 8
    val APK_MAGIC = byteArrayOf(0x50, 0x4B, 0x03, 0x04)

    fun isRedirect(code: Int): Boolean = code == 301 || code == 302 || code == 303 || code == 307 || code == 308

    fun resolveRedirect(currentUrl: String, location: String?): String {
        val loc = location?.trim().orEmpty()
        if (loc.isEmpty()) throw IllegalStateException("Сервер вернул перенаправление без адреса")
        return URI(currentUrl).resolve(loc).toString()
    }

    fun hostOf(url: String): String = runCatching { URI(url).host.orEmpty().lowercase() }.getOrDefault("")

    fun shouldSendAuthorization(url: String, token: String): Boolean {
        if (token.isBlank()) return false
        val host = hostOf(url)
        if (host.isEmpty()) return false
        if (host.contains("githubusercontent.com")) return false
        if (host.contains("amazonaws.com")) return false
        return host == "api.github.com" || host == "github.com" || host.endsWith(".github.com")
    }

    fun isApkMagic(header: ByteArray): Boolean {
        if (header.size < 4) return false
        return header[0] == APK_MAGIC[0] &&
            header[1] == APK_MAGIC[1] &&
            header[2] == APK_MAGIC[2] &&
            header[3] == APK_MAGIC[3]
    }

    fun validateApkFile(sizeBytes: Long, header: ByteArray) {
        if (sizeBytes <= 0L) throw IllegalStateException("Скачанный файл пустой. Повторите загрузку.")
        if (!isApkMagic(header)) {
            throw IllegalStateException("Скачанный файл не является APK. Проверьте сеть и повторите.")
        }
    }

    fun httpErrorRu(code: Int, action: String): String = when (code) {
        401, 403 -> "$action: доступ запрещён (HTTP $code). Для закрытого репозитория укажите GitHub token."
        404 -> "$action: файл не найден (HTTP 404)."
        429 -> "$action: слишком много запросов к GitHub. Подождите и повторите."
        in 500..599 -> "$action: сервер GitHub временно недоступен (HTTP $code)."
        else -> "$action: HTTP $code"
    }
}
