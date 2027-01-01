package com.sonic934.jbdbms.trip

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Одна точка GPS без привязки к Android Location — удобно для unit-тестов.
 */
data class GpsMotionSample(
    val latitude: Double,
    val longitude: Double,
    val timeMs: Long,
    val speedMps: Double? = null,
    val accuracyM: Float? = null,
)

data class GpsMotionFix(
    val speedKmh: Double,
    val rawSpeedKmh: Double,
    val usedDoppler: Boolean,
    val derivedFromDistance: Boolean,
)

/**
 * Скорость для спидометра и статистики поездки.
 *
 * Предпочитает доплеровскую скорость чипа, если она есть.
 * Если [GpsMotionSample.speedMps] нет — считает скорость по расстоянию и времени между фиксами.
 * Мелкий джиттер на месте гасится, скачки отбрасываются, результат сглаживается.
 */
class GpsSpeedEstimator(
    private val maxPlausibleKmh: Double = 120.0,
    private val minDtSec: Double = 0.25,
    private val maxDtSec: Double = 8.0,
    private val stationaryKmh: Double = 1.2,
    private val jitterSpeedKmh: Double = 1.8,
    private val minStepKm: Double = 0.004,
    private val maxJumpKm: Double = 0.25,
    private val smoothAlpha: Double = 0.40,
) {
    private var last: GpsMotionSample? = null
    private var filteredKmh: Double = 0.0

    val speedKmh: Double get() = filteredKmh

    fun reset() {
        last = null
        filteredKmh = 0.0
    }

    fun onSample(sample: GpsMotionSample): GpsMotionFix {
        val previous = last
        last = sample

        val dopplerKmh = sample.speedMps
            ?.takeIf { it.isFinite() && it >= 0.0 }
            ?.times(3.6)
            ?.takeIf { it <= maxPlausibleKmh }

        val derived = if (dopplerKmh == null && previous != null) deriveSpeedKmh(previous, sample) else null
        val raw = dopplerKmh ?: derived ?: 0.0
        val usedDoppler = dopplerKmh != null
        val derivedUsed = dopplerKmh == null && derived != null

        val stepKm = if (previous != null) {
            haversineKm(previous.latitude, previous.longitude, sample.latitude, sample.longitude)
        } else {
            0.0
        }

        val candidate = when {
            raw > maxPlausibleKmh -> filteredKmh
            !usedDoppler && raw < jitterSpeedKmh && stepKm < minStepKm -> 0.0
            raw < stationaryKmh -> 0.0
            else -> raw
        }

        filteredKmh = when {
            candidate <= 0.0 -> 0.0
            filteredKmh <= 0.0 -> candidate
            else -> filteredKmh * (1.0 - smoothAlpha) + candidate * smoothAlpha
        }

        return GpsMotionFix(
            speedKmh = filteredKmh,
            rawSpeedKmh = raw,
            usedDoppler = usedDoppler,
            derivedFromDistance = derivedUsed,
        )
    }

    private fun deriveSpeedKmh(previous: GpsMotionSample, sample: GpsMotionSample): Double? {
        val dtSec = (sample.timeMs - previous.timeMs) / 1000.0
        if (dtSec < minDtSec || dtSec > maxDtSec) return null
        val stepKm = haversineKm(previous.latitude, previous.longitude, sample.latitude, sample.longitude)
        if (stepKm > maxJumpKm) return null
        val accuracyM = listOfNotNull(previous.accuracyM, sample.accuracyM).maxOrNull()
        if (accuracyM != null && accuracyM > 80f && stepKm * 1000.0 < accuracyM) return 0.0
        return (stepKm / dtSec) * 3600.0
    }

    companion object {
        fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6371.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
            return 2 * r * asin(sqrt(a))
        }
    }
}
