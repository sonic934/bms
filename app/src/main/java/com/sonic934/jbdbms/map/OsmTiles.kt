package com.sonic934.jbdbms.map

import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sinh
import kotlin.math.tan

data class TileId(val z: Int, val x: Int, val y: Int) {
    fun cacheKey(dark: Boolean): String = "${if (dark) "d" else "l"}_${z}_${x}_${y}"
}

object OsmTiles {
    const val TILE_SIZE = 256
    const val USER_AGENT = "JBD-BMS-Android/2.1 (https://github.com/sonic934/bms; contact=sonic934)"

    fun lonToTileX(lon: Double, zoom: Int): Double =
        (lon + 180.0) / 360.0 * (1 shl zoom)

    fun latToTileY(lat: Double, zoom: Int): Double {
        val rad = Math.toRadians(lat.coerceIn(-85.0511, 85.0511))
        return (1.0 - ln(tan(rad) + 1.0 / cos(rad)) / PI) / 2.0 * (1 shl zoom)
    }

    fun tileXToLon(x: Double, zoom: Int): Double = x / (1 shl zoom) * 360.0 - 180.0

    fun tileYToLat(y: Double, zoom: Int): Double {
        val n = PI - 2.0 * PI * y / (1 shl zoom)
        return Math.toDegrees(atan(sinh(n)))
    }

    fun url(tile: TileId, dark: Boolean): String {
        return if (dark) {
            "https://basemaps.cartocdn.com/dark_all/${tile.z}/${tile.x}/${tile.y}.png"
        } else {
            "https://tile.openstreetmap.org/${tile.z}/${tile.x}/${tile.y}.png"
        }
    }

    fun visibleTiles(
        centerLat: Double,
        centerLon: Double,
        zoom: Int,
        widthPx: Int,
        heightPx: Int,
    ): List<TileId> {
        val z = zoom.coerceIn(2, 18)
        val cx = lonToTileX(centerLon, z)
        val cy = latToTileY(centerLat, z)
        val halfX = widthPx / 2.0 / TILE_SIZE
        val halfY = heightPx / 2.0 / TILE_SIZE
        val minX = kotlin.math.floor(cx - halfX).toInt()
        val maxX = kotlin.math.floor(cx + halfX).toInt()
        val minY = kotlin.math.floor(cy - halfY).toInt()
        val maxY = kotlin.math.floor(cy + halfY).toInt()
        val maxIndex = (1 shl z) - 1
        val tiles = mutableListOf<TileId>()
        for (x in minX..maxX) {
            for (y in minY..maxY) {
                if (y in 0..maxIndex) {
                    tiles += TileId(z, ((x % (maxIndex + 1)) + (maxIndex + 1)) % (maxIndex + 1), y)
                }
            }
        }
        return tiles
    }

    fun metersPerPixel(lat: Double, zoom: Int): Double {
        return 156543.03392 * cos(Math.toRadians(lat)) / (1 shl zoom)
    }
}
