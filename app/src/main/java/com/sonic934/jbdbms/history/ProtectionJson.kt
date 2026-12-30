package com.sonic934.jbdbms.history

import org.json.JSONArray
import org.json.JSONObject

/**
 * JSON codec for the protection journal. Parsing is defensive so logs written by
 * v2.0.0 / v2.1.0 (missing fields, empty arrays, nulls) still load.
 */
object ProtectionJson {
    fun parseAll(raw: String): List<ProtectionSnapshot> {
        if (raw.isBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    parseItem(array.optJSONObject(i))?.let(::add)
                }
            }.sortedByDescending { it.timestampMs }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun parseItem(o: JSONObject?): ProtectionSnapshot? {
        if (o == null) return null
        return try {
            val timestamp = optLong(o, "ts") ?: optLong(o, "timestampMs") ?: return null
            ProtectionSnapshot(
                timestampMs = timestamp,
                flagsRaw = optInt(o, "flags") ?: optInt(o, "flagsRaw") ?: 0,
                labels = readStringList(o.opt("labels")),
                voltageV = optDouble(o, "v") ?: optDouble(o, "voltageV") ?: 0.0,
                currentA = optDouble(o, "a") ?: optDouble(o, "currentA") ?: 0.0,
                soc = optInt(o, "soc") ?: 0,
                temperaturesC = readDoubleList(o.opt("temps") ?: o.opt("temperaturesC")),
                cellsMv = readIntList(o.opt("cells") ?: o.opt("cellsMv")),
                clearedAtMs = optLong(o, "cleared") ?: optLong(o, "clearedAtMs"),
            )
        } catch (_: Exception) {
            null
        }
    }

    fun toJson(items: List<ProtectionSnapshot>): String {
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
                    .put("cleared", s.clearedAtMs ?: JSONObject.NULL),
            )
        }
        return array.toString()
    }

    private fun readStringList(value: Any?): List<String> {
        return when (value) {
            null, JSONObject.NULL -> emptyList()
            is JSONArray -> buildList {
                for (i in 0 until value.length()) {
                    val item = value.opt(i) ?: continue
                    if (item != JSONObject.NULL) add(item.toString())
                }
            }
            is String -> if (value.isBlank()) emptyList() else listOf(value)
            else -> listOf(value.toString())
        }
    }

    private fun readDoubleList(value: Any?): List<Double> {
        val array = value as? JSONArray ?: return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.opt(i) ?: continue
                when (item) {
                    JSONObject.NULL -> Unit
                    is Number -> add(item.toDouble())
                    is String -> item.replace(',', '.').toDoubleOrNull()?.let(::add)
                }
            }
        }
    }

    private fun readIntList(value: Any?): List<Int> {
        val array = value as? JSONArray ?: return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.opt(i) ?: continue
                when (item) {
                    JSONObject.NULL -> Unit
                    is Number -> add(item.toInt())
                    is String -> item.toIntOrNull()?.let(::add)
                }
            }
        }
    }

    private fun optLong(o: JSONObject, key: String): Long? {
        if (!o.has(key) || o.isNull(key)) return null
        return when (val value = o.opt(key)) {
            is Number -> value.toLong()
            is String -> value.toLongOrNull()
            else -> null
        }
    }

    private fun optInt(o: JSONObject, key: String): Int? = optLong(o, key)?.toInt()

    private fun optDouble(o: JSONObject, key: String): Double? {
        if (!o.has(key) || o.isNull(key)) return null
        return when (val value = o.opt(key)) {
            is Number -> value.toDouble()
            is String -> value.replace(',', '.').toDoubleOrNull()
            else -> null
        }
    }
}

fun ProtectionSnapshot.journalSummaryLine(): String =
    "U %.2f В  I %+.2f А  SOC %d%%".format(voltageV, currentA, soc)

fun ProtectionSnapshot.journalDetailLine(): String =
    "Напряжение %.2f В, ток %+.2f А, SOC %d%%".format(voltageV, currentA, soc)
