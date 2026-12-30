package com.sonic934.jbdbms.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class SavedBmsDevice(
    val address: String,
    val customName: String,
    val bleName: String,
    val lastSoc: Int?,
    val lastVoltageV: Double?,
    val lastSeenMs: Long,
)

class SavedDeviceStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("jbd_devices", Context.MODE_PRIVATE)

    fun all(): List<SavedBmsDevice> {
        val raw = prefs.getString("items", "[]") ?: "[]"
        val array = JSONArray(raw)
        return buildList {
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                add(
                    SavedBmsDevice(
                        address = o.getString("address"),
                        customName = o.optString("customName"),
                        bleName = o.optString("bleName"),
                        lastSoc = if (o.has("lastSoc")) o.getInt("lastSoc") else null,
                        lastVoltageV = if (o.has("lastVoltageV")) o.getDouble("lastVoltageV") else null,
                        lastSeenMs = o.optLong("lastSeenMs"),
                    ),
                )
            }
        }.sortedByDescending { it.lastSeenMs }
    }

    fun upsert(device: SavedBmsDevice) {
        val items = all().filterNot { it.address == device.address } + device
        save(items)
    }

    fun rename(address: String, customName: String) {
        save(all().map { if (it.address == address) it.copy(customName = customName) else it })
    }

    fun remove(address: String) {
        save(all().filterNot { it.address == address })
    }

    private fun save(items: List<SavedBmsDevice>) {
        val array = JSONArray()
        items.forEach { d ->
            array.put(
                JSONObject()
                    .put("address", d.address)
                    .put("customName", d.customName)
                    .put("bleName", d.bleName)
                    .put("lastSoc", d.lastSoc)
                    .put("lastVoltageV", d.lastVoltageV)
                    .put("lastSeenMs", d.lastSeenMs),
            )
        }
        prefs.edit().putString("items", array.toString()).apply()
    }
}

data class EepromProfile(
    val name: String,
    val savedAtMs: Long,
    val registers: Map<Int, Int>,
    val btName: String = "",
    val barcode: String = "",
)

class EepromProfileStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("jbd_profiles", Context.MODE_PRIVATE)

    fun all(): List<EepromProfile> {
        val array = JSONArray(prefs.getString("items", "[]") ?: "[]")
        return buildList {
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                val regs = o.getJSONObject("registers")
                val map = linkedMapOf<Int, Int>()
                val keys = regs.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    map[key.toInt()] = regs.getInt(key)
                }
                add(
                    EepromProfile(
                        name = o.getString("name"),
                        savedAtMs = o.optLong("savedAtMs"),
                        registers = map,
                        btName = o.optString("btName"),
                        barcode = o.optString("barcode"),
                    ),
                )
            }
        }
    }

    fun save(profile: EepromProfile) {
        val items = all().filterNot { it.name == profile.name } + profile
        val array = JSONArray()
        items.forEach { p ->
            val regs = JSONObject()
            p.registers.forEach { (k, v) -> regs.put(k.toString(), v) }
            array.put(
                JSONObject()
                    .put("name", p.name)
                    .put("savedAtMs", p.savedAtMs)
                    .put("registers", regs)
                    .put("btName", p.btName)
                    .put("barcode", p.barcode),
            )
        }
        prefs.edit().putString("items", array.toString()).apply()
    }

    fun delete(name: String) {
        val remaining = all().filterNot { it.name == name }
        prefs.edit().putString(
            "items",
            JSONArray().also { array ->
                remaining.forEach { p ->
                    val regs = JSONObject()
                    p.registers.forEach { (k, v) -> regs.put(k.toString(), v) }
                    array.put(
                        JSONObject()
                            .put("name", p.name)
                            .put("savedAtMs", p.savedAtMs)
                            .put("registers", regs)
                            .put("btName", p.btName)
                            .put("barcode", p.barcode),
                    )
                }
            }.toString(),
        ).apply()
    }
}

data class HistoryEvent(
    val timestampMs: Long,
    val kind: String,
    val messageRu: String,
)

class EventHistoryStore(context: Context) {
    private val file = File(context.applicationContext.filesDir, "event-history.json")

    fun all(): List<HistoryEvent> {
        if (!file.exists()) return emptyList()
        return try {
            val array = JSONArray(file.readText())
            buildList {
                for (i in 0 until array.length()) {
                    val o = array.getJSONObject(i)
                    add(HistoryEvent(o.getLong("ts"), o.getString("kind"), o.getString("message")))
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun add(event: HistoryEvent) {
        val items = (all() + event).takeLast(500)
        val array = JSONArray()
        items.forEach {
            array.put(JSONObject().put("ts", it.timestampMs).put("kind", it.kind).put("message", it.messageRu))
        }
        file.writeText(array.toString())
    }

    fun clear() {
        file.writeText("[]")
    }
}
