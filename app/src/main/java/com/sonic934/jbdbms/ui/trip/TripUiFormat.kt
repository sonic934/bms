package com.sonic934.jbdbms.ui.trip

import com.sonic934.jbdbms.analytics.TripStats

object TripUiFormat {
    /** Минимальный пробег, после которого оценка расхода уже не шумит нулями. */
    const val MIN_CONSUMPTION_DISTANCE_KM = 0.05

    fun hasConsumptionEstimate(distanceKm: Double): Boolean =
        distanceKm >= MIN_CONSUMPTION_DISTANCE_KM

    fun consumptionLine(
        trip: TripStats,
        dischargedAh: Double,
        speedKmh: Double,
    ): String {
        if (!hasConsumptionEstimate(trip.distanceKm)) return "Оценка: —"
        val ahPerKm = dischargedAh / trip.distanceKm
        return "Оценка: %.3f А·ч/км · %.1f Вт·ч/км при %.0f км/ч"
            .format(ahPerKm, trip.whPerKm, speedKmh)
            .replace('.', ',')
    }

    fun rangeLabel(rangeKm: Double?): String =
        rangeKm?.let { "Запас хода: %.1f км".format(it).replace('.', ',') } ?: "Запас хода: —"
}
