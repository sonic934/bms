package com.sonic934.jbdbms.analytics

import kotlin.math.abs
import kotlin.math.max

object BatteryMath {
    fun remainingWh(residualAh: Double, packVoltageV: Double): Double =
        max(0.0, residualAh) * max(0.0, packVoltageV)

    fun hoursToEmpty(residualAh: Double, currentA: Double): Double? {
        if (currentA >= -0.05) return null
        return residualAh / abs(currentA)
    }

    fun hoursToFull(residualAh: Double, nominalAh: Double, currentA: Double): Double? {
        if (currentA <= 0.05) return null
        val missing = (nominalAh - residualAh).coerceAtLeast(0.0)
        return missing / currentA
    }

    fun formatDuration(hours: Double?): String {
        if (hours == null || hours.isNaN() || hours.isInfinite() || hours < 0) return "—"
        val totalMin = (hours * 60.0).toInt()
        val h = totalMin / 60
        val m = totalMin % 60
        return if (h > 0) "%d ч %02d мин".format(h, m) else "%d мин".format(m)
    }

    fun integrateAh(currentA: Double, dtSeconds: Double): Double = currentA * dtSeconds / 3600.0

    fun integrateWh(powerW: Double, dtSeconds: Double): Double = powerW * dtSeconds / 3600.0
}

data class SessionStats(
    val chargedAh: Double = 0.0,
    val dischargedAh: Double = 0.0,
    val chargedWh: Double = 0.0,
    val dischargedWh: Double = 0.0,
    val peakChargeA: Double = 0.0,
    val peakDischargeA: Double = 0.0,
    val peakPowerW: Double = 0.0,
    val minPackV: Double = Double.POSITIVE_INFINITY,
    val maxPackV: Double = 0.0,
    val maxDeltaMv: Int = 0,
    val startedAtMs: Long = 0L,
) {
    fun reset(nowMs: Long = System.currentTimeMillis()): SessionStats = SessionStats(startedAtMs = nowMs)

    fun accumulate(
        voltageV: Double,
        currentA: Double,
        powerW: Double,
        deltaMv: Int,
        dtSeconds: Double,
    ): SessionStats {
        val ah = BatteryMath.integrateAh(currentA, dtSeconds)
        val wh = BatteryMath.integrateWh(powerW, dtSeconds)
        return copy(
            chargedAh = chargedAh + if (ah > 0) ah else 0.0,
            dischargedAh = dischargedAh + if (ah < 0) -ah else 0.0,
            chargedWh = chargedWh + if (wh > 0) wh else 0.0,
            dischargedWh = dischargedWh + if (wh < 0) -wh else 0.0,
            peakChargeA = max(peakChargeA, currentA.coerceAtLeast(0.0)),
            peakDischargeA = max(peakDischargeA, (-currentA).coerceAtLeast(0.0)),
            peakPowerW = max(peakPowerW, abs(powerW)),
            minPackV = minOf(minPackV, voltageV),
            maxPackV = max(maxPackV, voltageV),
            maxDeltaMv = max(maxDeltaMv, deltaMv),
        )
    }
}

data class ChartSample(
    val timestampMs: Long,
    val voltageV: Double,
    val currentA: Double,
    val powerW: Double,
    val deltaMv: Int,
    val temperaturesC: List<Double>,
)

class ChartBuffer(private val maxSamples: Int = 1800) {
    private val samples = ArrayDeque<ChartSample>()

    fun add(sample: ChartSample) {
        samples.addLast(sample)
        while (samples.size > maxSamples) samples.removeFirst()
    }

    fun clear() = samples.clear()

    fun window(durationMs: Long, nowMs: Long = System.currentTimeMillis()): List<ChartSample> {
        val from = nowMs - durationMs
        return samples.filter { it.timestampMs >= from }
    }

    fun all(): List<ChartSample> = samples.toList()
}

data class CellSessionStats(
    val minMv: IntArray,
    val maxMv: IntArray,
    val irMilliOhm: DoubleArray,
) {
    fun copyOf(): CellSessionStats = CellSessionStats(minMv.copyOf(), maxMv.copyOf(), irMilliOhm.copyOf())
}

object CellSagEstimator {
    fun updateIr(
        previousMv: IntArray?,
        currentMv: IntArray,
        previousCurrentA: Double?,
        currentA: Double,
        previousIr: DoubleArray?,
        minDeltaA: Double = 1.5,
    ): DoubleArray {
        val ir = previousIr?.copyOf() ?: DoubleArray(currentMv.size) { Double.NaN }
        if (previousMv == null || previousCurrentA == null) return ir
        val dI = currentA - previousCurrentA
        if (abs(dI) < minDeltaA) return ir
        val n = minOf(previousMv.size, currentMv.size, ir.size)
        for (i in 0 until n) {
            val dV = (currentMv[i] - previousMv[i]) / 1000.0
            val estimate = abs(dV / dI) * 1000.0
            if (estimate in 0.2..80.0) {
                ir[i] = if (ir[i].isNaN()) estimate else ir[i] * 0.7 + estimate * 0.3
            }
        }
        return ir
    }

    fun updateMinMax(previous: CellSessionStats?, cellsMv: List<Int>): CellSessionStats {
        if (previous == null || previous.minMv.size != cellsMv.size) {
            return CellSessionStats(
                minMv = cellsMv.toIntArray(),
                maxMv = cellsMv.toIntArray(),
                irMilliOhm = DoubleArray(cellsMv.size) { Double.NaN },
            )
        }
        val min = previous.minMv.copyOf()
        val max = previous.maxMv.copyOf()
        cellsMv.forEachIndexed { i, mv ->
            min[i] = minOf(min[i], mv)
            max[i] = maxOf(max[i], mv)
        }
        return CellSessionStats(min, max, previous.irMilliOhm.copyOf())
    }
}

data class TripStats(
    val running: Boolean = false,
    val distanceKm: Double = 0.0,
    val movingSeconds: Double = 0.0,
    val maxSpeedKmh: Double = 0.0,
    val energyWh: Double = 0.0,
    val lastLat: Double? = null,
    val lastLon: Double? = null,
    val gpsAvailable: Boolean = false,
) {
    val avgSpeedKmh: Double
        get() = if (movingSeconds <= 0.5) 0.0 else distanceKm / (movingSeconds / 3600.0)

    val whPerKm: Double
        get() = if (distanceKm < 0.02) 0.0 else energyWh / distanceKm

    fun remainingRangeKm(remainingWh: Double): Double? {
        if (whPerKm <= 0.5) return null
        return remainingWh / whPerKm
    }

    fun addGps(lat: Double, lon: Double, speedKmh: Double, dtSeconds: Double, powerW: Double): TripStats {
        if (!running) return copy(gpsAvailable = true, lastLat = lat, lastLon = lon)
        val added = if (lastLat != null && lastLon != null) haversineKm(lastLat, lastLon, lat, lon) else 0.0
        val step = if (added in 0.0..0.2) added else 0.0
        return copy(
            distanceKm = distanceKm + step,
            movingSeconds = movingSeconds + if (speedKmh > 1.0) dtSeconds else 0.0,
            maxSpeedKmh = max(maxSpeedKmh, speedKmh),
            energyWh = energyWh + if (powerW < 0) BatteryMath.integrateWh(-powerW, dtSeconds) else 0.0,
            lastLat = lat,
            lastLon = lon,
            gpsAvailable = true,
        )
    }

    fun addDemo(speedKmh: Double, dtSeconds: Double, powerW: Double): TripStats {
        if (!running) return this
        val dist = speedKmh * dtSeconds / 3600.0
        return copy(
            distanceKm = distanceKm + dist,
            movingSeconds = movingSeconds + dtSeconds,
            maxSpeedKmh = max(maxSpeedKmh, speedKmh),
            energyWh = energyWh + if (powerW < 0) BatteryMath.integrateWh(-powerW, dtSeconds) else 0.0,
            gpsAvailable = false,
        )
    }

    companion object {
        fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6371.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = kotlin.math.sin(dLat / 2) * kotlin.math.sin(dLat / 2) +
                kotlin.math.cos(Math.toRadians(lat1)) * kotlin.math.cos(Math.toRadians(lat2)) *
                kotlin.math.sin(dLon / 2) * kotlin.math.sin(dLon / 2)
            return 2 * r * kotlin.math.asin(kotlin.math.sqrt(a))
        }
    }
}
