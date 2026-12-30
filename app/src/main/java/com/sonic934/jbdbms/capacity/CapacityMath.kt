package com.sonic934.jbdbms.capacity

data class CapacityTestState(
    val running: Boolean = false,
    val startedAtMs: Long = 0L,
    val dischargedAh: Double = 0.0,
    val dischargedWh: Double = 0.0,
    val startSoc: Int = 0,
    val lastCurrentA: Double = 0.0,
) {
    fun sohPercent(nominalAh: Double): Double {
        if (nominalAh <= 0.05) return 0.0
        return (dischargedAh / nominalAh * 100.0).coerceIn(0.0, 150.0)
    }

    fun accumulate(currentA: Double, powerW: Double, dtSeconds: Double): CapacityTestState {
        if (!running) return this
        val ah = if (currentA < 0) -currentA * dtSeconds / 3600.0 else 0.0
        val wh = if (powerW < 0) -powerW * dtSeconds / 3600.0 else 0.0
        return copy(
            dischargedAh = dischargedAh + ah,
            dischargedWh = dischargedWh + wh,
            lastCurrentA = currentA,
        )
    }
}

data class CapacityTestResult(
    val timestampMs: Long,
    val dischargedAh: Double,
    val dischargedWh: Double,
    val nominalAh: Double,
    val sohPercent: Double,
    val reason: String,
)
