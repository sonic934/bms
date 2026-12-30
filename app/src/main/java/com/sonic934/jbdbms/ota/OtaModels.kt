package com.sonic934.jbdbms.ota

import org.json.JSONObject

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
            val major = parts.getOrNull(0)?.toIntOrNull() ?: 0
            val minor = parts.getOrNull(1)?.toIntOrNull() ?: 0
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
