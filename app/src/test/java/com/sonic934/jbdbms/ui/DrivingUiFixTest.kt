package com.sonic934.jbdbms.ui

import com.sonic934.jbdbms.analytics.TripStats
import com.sonic934.jbdbms.ota.AppVersion
import com.sonic934.jbdbms.ota.GithubRelease
import com.sonic934.jbdbms.ui.components.BadgeText
import com.sonic934.jbdbms.ui.components.SpeedometerGeometry
import com.sonic934.jbdbms.ui.trip.TripUiFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class DrivingUiFixTest {
    @Test
    fun speedometerLabelsSitOnArcTicksForEveryScale() {
        listOf(60, 120, 180).forEach { scale ->
            val labels = SpeedometerGeometry.labels(scale)
            assertEquals(listOf(0, scale / 4, scale / 2, scale * 3 / 4, scale), labels)
            labels.indices.forEach { index ->
                val angle = SpeedometerGeometry.angleDeg(index)
                val expected = 150f + 240f * index / 4f
                assertEquals(expected, angle, 0.01f)
                val (x, y) = SpeedometerGeometry.polar(100f, 100f, 70f, angle)
                val dx = x - 100f
                val dy = y - 100f
                assertEquals(70.0, kotlin.math.hypot(dx.toDouble(), dy.toDouble()), 0.05)
            }
        }
        assertEquals(150f, SpeedometerGeometry.angleDeg(0), 0.01f)
        assertEquals(270f, SpeedometerGeometry.angleDeg(2), 0.01f)
        assertEquals(390f, SpeedometerGeometry.angleDeg(4), 0.01f)
        val (topX, topY) = SpeedometerGeometry.polar(0f, 0f, 10f, 270f)
        assertTrue(abs(topX) < 0.05f)
        assertTrue(topY < 0f)
    }

    @Test
    fun tripConsumptionShowsDashUntilEnoughDistance() {
        val empty = TripStats()
        assertEquals("Оценка: —", TripUiFormat.consumptionLine(empty, 0.0, 17.0))
        assertFalse(TripUiFormat.hasConsumptionEstimate(0.0))
        assertFalse(TripUiFormat.hasConsumptionEstimate(0.02))
        val moving = TripStats(running = true, distanceKm = 1.0, energyWh = 18.0)
        assertTrue(TripUiFormat.hasConsumptionEstimate(moving.distanceKm))
        val line = TripUiFormat.consumptionLine(moving, 0.4, 17.0)
        assertTrue(line.contains("0,400 А·ч/км"))
        assertTrue(line.contains("18,0 Вт·ч/км"))
        assertTrue(line.contains("17 км/ч"))
        assertEquals("Запас хода: —", TripUiFormat.rangeLabel(null))
        assertEquals("Запас хода: 12,4 км", TripUiFormat.rangeLabel(12.4))
    }

    @Test
    fun remainingTimeBadgeWrapsHoursAndMinutes() {
        assertEquals("8 ч\n27 мин", BadgeText.wrap("8 ч 27 мин"))
        assertEquals("8 ч\n07 мин", BadgeText.wrap("8 ч 07 мин"))
        assertEquals("27 мин", BadgeText.wrap("27 мин"))
        assertEquals("24,8", BadgeText.wrap("24,8"))
        assertTrue(BadgeText.fontSp("8 ч\n27 мин") <= 14f)
        assertEquals(18f, BadgeText.fontSp("24,8"), 0.01f)
    }

    @Test
    fun release221IsNewerThanInstalled220() {
        assertTrue(AppVersion.parse("v2.2.1") > AppVersion.parse("2.2.0"))
        assertTrue(AppVersion.parse("2.2.1") > AppVersion.parse("2.2.0-debug"))
        val latest = GithubRelease("v2.2.1", "JBD BMS v2.2.1", "", AppVersion.parse("v2.2.1"), null)
        assertTrue(latest.isNewerThan("2.2.0"))
        assertFalse(latest.isNewerThan("2.2.1"))
    }

    @Test
    fun release222IsNewerThanInstalled221() {
        assertTrue(AppVersion.parse("v2.2.2") > AppVersion.parse("2.2.1"))
        val latest = GithubRelease("v2.2.2", "JBD BMS v2.2.2", "", AppVersion.parse("v2.2.2"), null)
        assertTrue(latest.isNewerThan("2.2.1"))
        assertFalse(latest.isNewerThan("2.2.2"))
    }
}
