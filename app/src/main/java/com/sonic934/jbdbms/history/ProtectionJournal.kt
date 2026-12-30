package com.sonic934.jbdbms.history

data class ProtectionSnapshot(
    val timestampMs: Long,
    val flagsRaw: Int,
    val labels: List<String>,
    val voltageV: Double,
    val currentA: Double,
    val soc: Int,
    val temperaturesC: List<Double>,
    val cellsMv: List<Int>,
    val clearedAtMs: Long? = null,
) {
    val durationMs: Long?
        get() = clearedAtMs?.let { it - timestampMs }

    fun exportText(): String = buildString {
        appendLine("Защита: ${labels.joinToString()}")
        appendLine("Начало: $timestampMs")
        appendLine("Длительность: ${durationMs ?: "активна"} мс")
        appendLine("U=%.2f В I=%+.2f А SOC=$soc%%".format(voltageV, currentA))
        appendLine("Температуры: ${temperaturesC.joinToString { "%.1f".format(it) }}")
        appendLine("Ячейки мВ: ${cellsMv.joinToString()}")
    }
}

class ProtectionJournalTracker {
    private var active: ProtectionSnapshot? = null

    fun onSample(
        nowMs: Long,
        flagsRaw: Int,
        labels: List<String>,
        voltageV: Double,
        currentA: Double,
        soc: Int,
        temperaturesC: List<Double>,
        cellsMv: List<Int>,
    ): ProtectionSnapshot? {
        val current = active
        if (flagsRaw != 0 && current == null) {
            val started = ProtectionSnapshot(nowMs, flagsRaw, labels, voltageV, currentA, soc, temperaturesC, cellsMv)
            active = started
            return started
        }
        if (flagsRaw == 0 && current != null) {
            val closed = current.copy(clearedAtMs = nowMs)
            active = null
            return closed
        }
        if (flagsRaw != 0 && current != null && flagsRaw != current.flagsRaw) {
            val closed = current.copy(clearedAtMs = nowMs)
            active = ProtectionSnapshot(nowMs, flagsRaw, labels, voltageV, currentA, soc, temperaturesC, cellsMv)
            return closed
        }
        return null
    }
}
