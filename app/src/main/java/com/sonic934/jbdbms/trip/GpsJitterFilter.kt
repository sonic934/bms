package com.sonic934.jbdbms.trip

import kotlin.math.abs

object GpsJitterFilter {
    fun accept(
        speedKmh: Double,
        stepKm: Double,
        minSpeedKmh: Double = 1.8,
        minStepKm: Double = 0.008,
    ): Boolean {
        if (speedKmh < minSpeedKmh && stepKm < minStepKm) return false
        if (stepKm > 0.25) return false
        return stepKm >= minStepKm || speedKmh >= minSpeedKmh
    }

    fun filteredSpeed(rawKmh: Double, previousKmh: Double, alpha: Double = 0.35): Double {
        if (rawKmh < 1.2) return 0.0
        return previousKmh * (1 - alpha) + rawKmh * alpha
    }

    fun isStationary(speedKmh: Double): Boolean = abs(speedKmh) < 1.2
}
