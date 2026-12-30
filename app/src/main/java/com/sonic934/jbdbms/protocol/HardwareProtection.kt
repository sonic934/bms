package com.sonic934.jbdbms.protocol

/**
 * Декодирование аппаратных защит регистров 0x38 и 0x39.
 */
data class HardwareProtection(
    val doubleOcSc: Boolean,
    val scDelayIndex: Int,
    val scValueIndex: Int,
    val dsgOc2DelayIndex: Int,
    val dsgOc2Index: Int,
    val hcuvpDelayIndex: Int,
    val hcovpDelayIndex: Int,
    val scReleaseSeconds: Int,
) {
    val scDelayUs: Int get() = SC_DELAYS_US[scDelayIndex.coerceIn(0, SC_DELAYS_US.lastIndex)]
    val scValueMv: Int get() = SC_VALUES_MV[scValueIndex.coerceIn(0, SC_VALUES_MV.lastIndex)]
    val dsgOc2DelayMs: Int get() = DSGOC2_DELAYS_MS[dsgOc2DelayIndex.coerceIn(0, DSGOC2_DELAYS_MS.lastIndex)]
    val dsgOc2Mv: Int get() = DSGOC2_VALUES_MV[dsgOc2Index.coerceIn(0, DSGOC2_VALUES_MV.lastIndex)]
    val hcuvpDelayS: Int get() = HCUVP_DELAYS_S[hcuvpDelayIndex.coerceIn(0, HCUVP_DELAYS_S.lastIndex)]
    val hcovpDelayS: Int get() = HCOVP_DELAYS_S[hcovpDelayIndex.coerceIn(0, HCOVP_DELAYS_S.lastIndex)]

    fun encode38(): Int {
        var b0 = 0
        if (doubleOcSc) b0 = b0 or 0x80
        b0 = b0 or ((scDelayIndex and 0x03) shl 3)
        b0 = b0 or (scValueIndex and 0x07)
        var b1 = 0
        b1 = b1 or ((dsgOc2DelayIndex and 0x0F) shl 4)
        b1 = b1 or (dsgOc2Index and 0x0F)
        return ((b0 and 0xFF) shl 8) or (b1 and 0xFF)
    }

    fun encode39(): Int {
        var b0 = 0
        b0 = b0 or ((hcuvpDelayIndex and 0x03) shl 6)
        b0 = b0 or ((hcovpDelayIndex and 0x03) shl 4)
        return ((b0 and 0xFF) shl 8) or (scReleaseSeconds and 0xFF)
    }

    fun summaryRu(): String = buildString {
        append("КЗ ${scValueMv} мВ / ${scDelayUs} мкс; ")
        append("OC2 ${dsgOc2Mv} мВ / ${dsgOc2DelayMs} мс; ")
        if (doubleOcSc) append("×2; ")
        append("HCOV ${hcovpDelayS} с; HCUV ${hcuvpDelayS} с; ")
        append("восстановление КЗ ${scReleaseSeconds} с")
    }

    companion object {
        val SC_DELAYS_US = intArrayOf(70, 100, 200, 400)
        val SC_VALUES_MV = intArrayOf(22, 33, 44, 56, 67, 78, 89, 100)
        val DSGOC2_DELAYS_MS = intArrayOf(8, 20, 40, 80, 160, 320, 640, 1280)
        val DSGOC2_VALUES_MV = intArrayOf(8, 11, 14, 17, 19, 22, 25, 28, 31, 33, 36, 39, 42, 44, 47, 50)
        val HCOVP_DELAYS_S = intArrayOf(1, 2, 4, 8)
        val HCUVP_DELAYS_S = intArrayOf(1, 4, 8, 16)

        fun decode(reg38: Int, reg39: Int): HardwareProtection {
            val b0 = (reg38 shr 8) and 0xFF
            val b1 = reg38 and 0xFF
            val c0 = (reg39 shr 8) and 0xFF
            val c1 = reg39 and 0xFF
            return HardwareProtection(
                doubleOcSc = b0 and 0x80 != 0,
                scDelayIndex = (b0 shr 3) and 0x03,
                scValueIndex = b0 and 0x07,
                dsgOc2DelayIndex = (b1 shr 4) and 0x0F,
                dsgOc2Index = b1 and 0x0F,
                hcuvpDelayIndex = (c0 shr 6) and 0x03,
                hcovpDelayIndex = (c0 shr 4) and 0x03,
                scReleaseSeconds = c1,
            )
        }
    }
}

data class PackedDelays(
    val lowByte: Int,
    val highByte: Int,
) {
    fun encode(): Int = ((lowByte and 0xFF) shl 8) or (highByte and 0xFF)

    companion object {
        fun decode(raw: Int): PackedDelays = PackedDelays(
            lowByte = (raw shr 8) and 0xFF,
            highByte = raw and 0xFF,
        )
    }
}

object TemperatureCodec {
    fun rawToCelsius(raw: Int): Double = (raw - 2731) / 10.0

    fun celsiusToRaw(celsius: Double): Int = ((celsius * 10.0) + 2731.0).toInt()
}

object ConfigFlags {
    const val SWITCH = 0
    const val SCRL = 1
    const val BALANCE_EN = 2
    const val CHARGE_BALANCE = 3
    const val LED_EN = 4
    const val LED_NUM = 5

    fun isSet(raw: Int, bit: Int): Boolean = raw and (1 shl bit) != 0

    fun withBit(raw: Int, bit: Int, enabled: Boolean): Int =
        if (enabled) raw or (1 shl bit) else raw and (1 shl bit).inv()
}
