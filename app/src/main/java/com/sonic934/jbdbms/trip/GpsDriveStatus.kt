package com.sonic934.jbdbms.trip

import kotlin.math.roundToInt

enum class GpsFixKind {
    Idle,
    Searching,
    Fix,
    LocationOff,
    NeedPrecise,
    NoPermission,
}

data class GpsDriveStatus(
    val kind: GpsFixKind = GpsFixKind.Idle,
    val messageRu: String = "",
    val accuracyM: Float? = null,
    val satellitesUsed: Int? = null,
    val satellitesVisible: Int? = null,
    val hasFix: Boolean = false,
) {
    val canOpenLocationSettings: Boolean get() = kind == GpsFixKind.LocationOff
    val needsPrecisePermission: Boolean get() = kind == GpsFixKind.NeedPrecise || kind == GpsFixKind.NoPermission

    companion object {
        fun idle() = GpsDriveStatus()

        fun searching(
            accuracyM: Float? = null,
            satellitesUsed: Int? = null,
            satellitesVisible: Int? = null,
        ) = GpsDriveStatus(
            kind = GpsFixKind.Searching,
            messageRu = searchingMessage(satellitesUsed, satellitesVisible),
            accuracyM = accuracyM,
            satellitesUsed = satellitesUsed,
            satellitesVisible = satellitesVisible,
            hasFix = false,
        )

        fun locationOff() = GpsDriveStatus(
            kind = GpsFixKind.LocationOff,
            messageRu = "Геолокация выключена",
        )

        fun needPrecise() = GpsDriveStatus(
            kind = GpsFixKind.NeedPrecise,
            messageRu = "Нужна точная геолокация",
        )

        fun noPermission() = GpsDriveStatus(
            kind = GpsFixKind.NoPermission,
            messageRu = "Нужна точная геолокация",
        )

        fun fix(
            accuracyM: Float? = null,
            satellitesUsed: Int? = null,
            satellitesVisible: Int? = null,
        ) = GpsDriveStatus(
            kind = GpsFixKind.Fix,
            messageRu = fixMessage(accuracyM, satellitesUsed, satellitesVisible),
            accuracyM = accuracyM,
            satellitesUsed = satellitesUsed,
            satellitesVisible = satellitesVisible,
            hasFix = true,
        )

        fun searchingMessage(satellitesUsed: Int?, satellitesVisible: Int?): String {
            val sats = satelliteText(satellitesUsed, satellitesVisible)
            return if (sats != null) "Поиск GPS… · $sats" else "Поиск GPS…"
        }

        fun fixMessage(accuracyM: Float?, satellitesUsed: Int?, satellitesVisible: Int?): String {
            val parts = mutableListOf("GPS")
            if (accuracyM != null && accuracyM.isFinite() && accuracyM > 0f) {
                parts += "±${accuracyM.roundToInt()} м"
            }
            satelliteText(satellitesUsed, satellitesVisible)?.let { parts += it }
            return parts.joinToString(" · ")
        }

        fun satelliteText(satellitesUsed: Int?, satellitesVisible: Int?): String? {
            return when {
                satellitesUsed != null && satellitesVisible != null && satellitesVisible > 0 ->
                    "$satellitesUsed/$satellitesVisible спутн."
                satellitesUsed != null && satellitesUsed > 0 -> "$satellitesUsed спутн."
                satellitesVisible != null && satellitesVisible > 0 -> "$satellitesVisible спутн."
                else -> null
            }
        }
    }
}
