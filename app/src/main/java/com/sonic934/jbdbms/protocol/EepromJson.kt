package com.sonic934.jbdbms.protocol

import org.json.JSONObject
import java.time.Instant

object EepromJson {
    const val FORMAT = "jbd-eeprom-v1"

    fun export(
        registers: Map<Int, Int>,
        model: String,
        exportedAt: Instant = Instant.now(),
    ): String {
        val root = JSONObject()
        root.put("format", FORMAT)
        root.put("model", model)
        root.put("exportedAt", exportedAt.toString())
        val regs = JSONObject()
        registers.toSortedMap().forEach { (addr, value) ->
            regs.put("0x%02X".format(addr), value)
        }
        root.put("registers", regs)
        return root.toString(2)
    }

    fun import(json: String): Map<Int, Int> {
        val root = JSONObject(json)
        val format = root.optString("format")
        if (format.isNotBlank() && format != FORMAT) {
            throw IllegalArgumentException("Неизвестный формат файла: $format")
        }
        val regs = root.optJSONObject("registers")
            ?: throw IllegalArgumentException("В файле нет блока registers")
        val result = linkedMapOf<Int, Int>()
        val keys = regs.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val address = parseAddress(key)
            val value = regs.getInt(key) and 0xFFFF
            if (EepromCatalog.byAddress.containsKey(address)) {
                result[address] = value
            }
        }
        if (result.isEmpty()) {
            throw IllegalArgumentException("В файле нет известных регистров EEPROM")
        }
        return result
    }

    private fun parseAddress(key: String): Int {
        val trimmed = key.trim()
        return if (trimmed.startsWith("0x", ignoreCase = true)) {
            trimmed.substring(2).toInt(16)
        } else {
            trimmed.toInt()
        }
    }
}
