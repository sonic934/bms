package com.sonic934.jbdbms.trip

data class TrackPoint(
    val timestampMs: Long,
    val lat: Double,
    val lon: Double,
    val speedKmh: Double,
    val voltageV: Double,
    val currentA: Double,
    val powerW: Double,
    val soc: Int,
)

data class SavedTrack(
    val id: String,
    val startedAtMs: Long,
    val endedAtMs: Long,
    val distanceKm: Double,
    val avgSpeedKmh: Double,
    val maxSpeedKmh: Double,
    val durationSec: Long,
    val whPerKm: Double,
    val ahPerKm: Double,
    val points: List<TrackPoint>,
)

object GpxExport {
    fun toGpx(track: SavedTrack): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8"?>""").append('\n')
        sb.append("""<gpx version="1.1" creator="JBD BMS 2.0" xmlns="http://www.topografix.com/GPX/1/1">""").append('\n')
        sb.append("  <trk><name>JBD trip ${track.id}</name><trkseg>\n")
        track.points.forEach { p ->
            sb.append("""    <trkpt lat="${p.lat}" lon="${p.lon}">""")
            sb.append("<ele>0</ele>")
            sb.append("<time>${java.time.Instant.ofEpochMilli(p.timestampMs)}</time>")
            sb.append("<extensions><speed>${"%.2f".format(p.speedKmh)}</speed>")
            sb.append("<power>${"%.1f".format(p.powerW)}</power>")
            sb.append("<voltage>${"%.2f".format(p.voltageV)}</voltage></extensions>")
            sb.append("</trkpt>\n")
        }
        sb.append("  </trkseg></trk>\n</gpx>\n")
        return sb.toString()
    }
}
