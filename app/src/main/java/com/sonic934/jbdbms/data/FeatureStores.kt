package com.sonic934.jbdbms.data

import android.content.Context
import com.sonic934.jbdbms.capacity.CapacityTestResult
import com.sonic934.jbdbms.history.ProtectionSnapshot
import com.sonic934.jbdbms.trip.SavedTrack
import com.sonic934.jbdbms.trip.TrackPoint
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class TrackStore(context: Context) {
    private val file = File(context.applicationContext.filesDir, "tracks.json")

    fun all(): List<SavedTrack> {
        if (!file.exists()) return emptyList()
        return try {
            val array = JSONArray(file.readText())
            buildList {
                for (i in 0 until array.length()) add(parse(array.getJSONObject(i)))
            }.sortedByDescending { it.startedAtMs }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun save(track: SavedTrack) {
        val items = (all().filterNot { it.id == track.id } + track).sortedByDescending { it.startedAtMs }
        val array = JSONArray()
        items.forEach { array.put(toJson(it)) }
        file.writeText(array.toString())
    }

    fun delete(id: String) {
        val items = all().filterNot { it.id == id }
        val array = JSONArray()
        items.forEach { array.put(toJson(it)) }
        file.writeText(array.toString())
    }

    fun totalDistanceKm(): Double = all().sumOf { it.distanceKm }

    private fun toJson(track: SavedTrack): JSONObject {
        val points = JSONArray()
        track.points.forEach { p ->
            points.put(
                JSONObject()
                    .put("t", p.timestampMs)
                    .put("lat", p.lat)
                    .put("lon", p.lon)
                    .put("spd", p.speedKmh)
                    .put("v", p.voltageV)
                    .put("a", p.currentA)
                    .put("w", p.powerW)
                    .put("soc", p.soc),
            )
        }
        return JSONObject()
            .put("id", track.id)
            .put("startedAtMs", track.startedAtMs)
            .put("endedAtMs", track.endedAtMs)
            .put("distanceKm", track.distanceKm)
            .put("avgSpeedKmh", track.avgSpeedKmh)
            .put("maxSpeedKmh", track.maxSpeedKmh)
            .put("durationSec", track.durationSec)
            .put("whPerKm", track.whPerKm)
            .put("ahPerKm", track.ahPerKm)
            .put("points", points)
    }

    private fun parse(o: JSONObject): SavedTrack {
        val points = mutableListOf<TrackPoint>()
        val array = o.optJSONArray("points") ?: JSONArray()
        for (i in 0 until array.length()) {
            val p = array.getJSONObject(i)
            points += TrackPoint(
                timestampMs = p.getLong("t"),
                lat = p.getDouble("lat"),
                lon = p.getDouble("lon"),
                speedKmh = p.optDouble("spd"),
                voltageV = p.optDouble("v"),
                currentA = p.optDouble("a"),
                powerW = p.optDouble("w"),
                soc = p.optInt("soc"),
            )
        }
        return SavedTrack(
            id = o.getString("id"),
            startedAtMs = o.getLong("startedAtMs"),
            endedAtMs = o.getLong("endedAtMs"),
            distanceKm = o.getDouble("distanceKm"),
            avgSpeedKmh = o.getDouble("avgSpeedKmh"),
            maxSpeedKmh = o.getDouble("maxSpeedKmh"),
            durationSec = o.getLong("durationSec"),
            whPerKm = o.optDouble("whPerKm"),
            ahPerKm = o.optDouble("ahPerKm"),
            points = points,
        )
    }
}

class ProtectionStore(context: Context) {
    private val file = File(context.applicationContext.filesDir, "protections.json")

    fun all(): List<ProtectionSnapshot> {
        if (!file.exists()) return emptyList()
        return try {
            val array = JSONArray(file.readText())
            buildList {
                for (i in 0 until array.length()) {
                    val o = array.getJSONObject(i)
                    val labels = mutableListOf<String>()
                    val la = o.optJSONArray("labels") ?: JSONArray()
                    for (j in 0 until la.length()) labels += la.getString(j)
                    val temps = mutableListOf<Double>()
                    val ta = o.optJSONArray("temps") ?: JSONArray()
                    for (j in 0 until ta.length()) temps += ta.getDouble(j)
                    val cells = mutableListOf<Int>()
                    val ca = o.optJSONArray("cells") ?: JSONArray()
                    for (j in 0 until ca.length()) cells += ca.getInt(j)
                    add(
                        ProtectionSnapshot(
                            timestampMs = o.getLong("ts"),
                            flagsRaw = o.getInt("flags"),
                            labels = labels,
                            voltageV = o.getDouble("v"),
                            currentA = o.getDouble("a"),
                            soc = o.getInt("soc"),
                            temperaturesC = temps,
                            cellsMv = cells,
                            clearedAtMs = if (o.has("cleared") && !o.isNull("cleared")) o.getLong("cleared") else null,
                        ),
                    )
                }
            }.sortedByDescending { it.timestampMs }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun upsert(snapshot: ProtectionSnapshot) {
        val items = all().toMutableList()
        val idx = items.indexOfFirst { it.timestampMs == snapshot.timestampMs && it.flagsRaw == snapshot.flagsRaw }
        if (idx >= 0) items[idx] = snapshot else items.add(0, snapshot)
        write(items.take(200))
    }

    fun clear() = write(emptyList())

    fun exportText(): String = all().joinToString("\n\n") { it.exportText() }

    private fun write(items: List<ProtectionSnapshot>) {
        val array = JSONArray()
        items.forEach { s ->
            array.put(
                JSONObject()
                    .put("ts", s.timestampMs)
                    .put("flags", s.flagsRaw)
                    .put("labels", JSONArray(s.labels))
                    .put("v", s.voltageV)
                    .put("a", s.currentA)
                    .put("soc", s.soc)
                    .put("temps", JSONArray(s.temperaturesC))
                    .put("cells", JSONArray(s.cellsMv))
                    .put("cleared", s.clearedAtMs),
            )
        }
        file.writeText(array.toString())
    }
}

class CapacityStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("jbd_capacity", Context.MODE_PRIVATE)

    fun all(): List<CapacityTestResult> {
        val array = JSONArray(prefs.getString("items", "[]") ?: "[]")
        return buildList {
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                add(
                    CapacityTestResult(
                        timestampMs = o.getLong("ts"),
                        dischargedAh = o.getDouble("ah"),
                        dischargedWh = o.getDouble("wh"),
                        nominalAh = o.getDouble("nom"),
                        sohPercent = o.getDouble("soh"),
                        reason = o.optString("reason"),
                    ),
                )
            }
        }.sortedByDescending { it.timestampMs }
    }

    fun add(result: CapacityTestResult) {
        val items = listOf(result) + all()
        val array = JSONArray()
        items.take(50).forEach {
            array.put(
                JSONObject()
                    .put("ts", it.timestampMs)
                    .put("ah", it.dischargedAh)
                    .put("wh", it.dischargedWh)
                    .put("nom", it.nominalAh)
                    .put("soh", it.sohPercent)
                    .put("reason", it.reason),
            )
        }
        prefs.edit().putString("items", array.toString()).apply()
    }
}
