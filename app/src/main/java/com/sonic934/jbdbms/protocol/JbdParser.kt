package com.sonic934.jbdbms.protocol

object JbdParser {
    fun parseBasicInfo(payload: ByteArray): BasicInfo {
        if (payload.size < 23) {
            throw JbdFrameException("Слишком короткий ответ 0x03: ${payload.size} байт")
        }
        val packRaw = u16(payload, 0)
        val currentRaw = s16(payload, 2)
        val residualRaw = u16(payload, 4)
        val nominalRaw = u16(payload, 6)
        val cycles = u16(payload, 8)
        val dateRaw = u16(payload, 10)
        val year = 2000 + ((dateRaw shr 9) and 0x7F)
        val month = (dateRaw shr 5) and 0x0F
        val day = dateRaw and 0x1F
        val balanceLow = u16(payload, 12)
        val balanceHigh = u16(payload, 14)
        val protections = ProtectionFlags.parse(u16(payload, 16))
        val versionByte = payload[18].toInt() and 0xFF
        val softwareVersion = "${versionByte shr 4}.${versionByte and 0x0F}"
        val rsoc = payload[19].toInt() and 0xFF
        val fet = FetStatus.parse(payload[20].toInt() and 0xFF)
        val cellCount = payload[21].toInt() and 0xFF
        val ntcCount = payload[22].toInt() and 0xFF
        val unitScale = if (fet.highCurrentUnits) 10.0 else 1.0
        val temps = mutableListOf<Double>()
        var offset = 23
        repeat(ntcCount) {
            if (offset + 1 >= payload.size) return@repeat
            val raw = u16(payload, offset)
            temps += (raw - 2731) / 10.0
            offset += 2
        }
        return BasicInfo(
            packVoltageV = packRaw * 0.01,
            currentA = currentRaw * 0.01 * unitScale,
            residualCapacityAh = residualRaw * 0.01 * unitScale,
            nominalCapacityAh = nominalRaw * 0.01 * unitScale,
            cycles = cycles,
            productionYear = year,
            productionMonth = month.coerceIn(1, 12),
            productionDay = day.coerceIn(1, 31),
            balanceLow = balanceLow,
            balanceHigh = balanceHigh,
            protections = protections,
            softwareVersion = softwareVersion,
            rsocPercent = rsoc.coerceIn(0, 100),
            fet = fet,
            cellCount = cellCount,
            temperaturesC = temps,
        )
    }

    fun parseCellVoltages(payload: ByteArray, expectedCells: Int? = null): CellVoltages {
        if (payload.size < 2 || payload.size % 2 != 0) {
            throw JbdFrameException("Некорректный ответ 0x04: ${payload.size} байт")
        }
        val countFromPayload = payload.size / 2
        val count = when {
            expectedCells != null && expectedCells in 1..32 -> minOf(expectedCells, countFromPayload)
            else -> countFromPayload
        }
        val cells = (0 until count).map { i -> u16(payload, i * 2) }
        return CellVoltages(cells)
    }

    fun parseHardware(payload: ByteArray): HardwareInfo {
        if (payload.isEmpty()) return HardwareInfo("JBD BMS")
        val text = if (payload.size > 1) {
            val declared = payload[0].toInt() and 0xFF
            if (declared in 1 until payload.size && declared == payload.size - 1) {
                payload.copyOfRange(1, payload.size)
            } else {
                payload
            }
        } else {
            payload
        }
        val model = text.toString(Charsets.US_ASCII)
            .trim { it <= ' ' || it == '\u0000' }
            .ifBlank { "JBD BMS" }
        return HardwareInfo(model)
    }

    fun u16(data: ByteArray, offset: Int): Int =
        ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)

    fun s16(data: ByteArray, offset: Int): Int {
        val value = u16(data, offset)
        return if (value and 0x8000 != 0) value - 0x10000 else value
    }

    fun putU16(value: Int): ByteArray = byteArrayOf(
        ((value shr 8) and 0xFF).toByte(),
        (value and 0xFF).toByte(),
    )
}
