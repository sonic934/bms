package com.sonic934.jbdbms.ui.components

import kotlin.math.cos
import kotlin.math.sin

/**
 * Геометрия спидометра: дуга 240°, подписи шкалы стоят у делений, а не в ряд под циферблатом.
 */
object SpeedometerGeometry {
    const val START_ANGLE_DEG = 150f
    const val SWEEP_DEG = 240f
    const val MAJOR_COUNT = 5

    fun labels(scale: Int): List<Int> {
        val safe = scale.coerceAtLeast(4)
        return listOf(0, safe / 4, safe / 2, safe * 3 / 4, safe)
    }

    fun angleDeg(index: Int, count: Int = MAJOR_COUNT): Float {
        val last = (count - 1).coerceAtLeast(1)
        return START_ANGLE_DEG + SWEEP_DEG * index / last.toFloat()
    }

    fun polar(cx: Float, cy: Float, radius: Float, angleDeg: Float): Pair<Float, Float> {
        val rad = Math.toRadians(angleDeg.toDouble())
        return (cx + radius * cos(rad).toFloat()) to (cy + radius * sin(rad).toFloat())
    }
}
