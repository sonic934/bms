package com.sonic934.jbdbms.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class TileCache(context: Context) {
    private val dir = File(context.applicationContext.cacheDir, "osm-tiles").apply { mkdirs() }

    fun get(tile: TileId, dark: Boolean): Bitmap? {
        val file = File(dir, tile.cacheKey(dark) + ".png")
        if (file.exists() && file.length() > 0) {
            return BitmapFactory.decodeFile(file.absolutePath)
        }
        return try {
            val conn = URL(OsmTiles.url(tile, dark)).openConnection() as HttpURLConnection
            conn.connectTimeout = 8_000
            conn.readTimeout = 8_000
            conn.setRequestProperty("User-Agent", OsmTiles.USER_AGENT)
            if (conn.responseCode !in 200..299) return null
            val bytes = conn.inputStream.use { it.readBytes() }
            file.writeBytes(bytes)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    fun cachedCount(): Int = dir.listFiles()?.size ?: 0
}
