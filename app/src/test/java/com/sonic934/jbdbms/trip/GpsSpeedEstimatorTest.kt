package com.sonic934.jbdbms.trip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GpsSpeedEstimatorTest {
    @Test
    fun usesDopplerSpeedWhenChipReportsIt() {
        val estimator = GpsSpeedEstimator()
        val fix = estimator.onSample(
            GpsMotionSample(
                latitude = 55.75,
                longitude = 37.61,
                timeMs = 1_000L,
                speedMps = 5.0,
                accuracyM = 4f,
            ),
        )
        assertTrue(fix.usedDoppler)
        assertFalse(fix.derivedFromDistance)
        assertEquals(18.0, fix.speedKmh, 0.05)
    }

    @Test
    fun fallsBackToDistanceOverTimeWhenHasSpeedIsFalse() {
        val estimator = GpsSpeedEstimator()
        estimator.onSample(sample(lat = 55.75000, lon = 37.61000, timeMs = 0L, speedMps = null))
        // ~27.8 м на север за 2 с ≈ 50 км/ч
        val second = estimator.onSample(sample(lat = 55.75025, lon = 37.61000, timeMs = 2_000L, speedMps = null))
        assertFalse(second.usedDoppler)
        assertTrue(second.derivedFromDistance)
        assertTrue("derived speed should be near 50 km/h, was ${second.rawSpeedKmh}", second.rawSpeedKmh in 40.0..60.0)
        assertTrue(second.speedKmh > 20.0)
    }

    @Test
    fun prefersDopplerOverNoisyDistanceFallback() {
        val estimator = GpsSpeedEstimator()
        estimator.onSample(sample(lat = 55.75000, lon = 37.61000, timeMs = 0L, speedMps = 4.0))
        val second = estimator.onSample(sample(lat = 55.75100, lon = 37.61000, timeMs = 1_000L, speedMps = 4.2))
        assertTrue(second.usedDoppler)
        assertEquals(15.12, second.rawSpeedKmh, 0.05)
    }

    @Test
    fun ignoresStationaryJitterWithoutDoppler() {
        val estimator = GpsSpeedEstimator()
        estimator.onSample(sample(lat = 55.75000, lon = 37.61000, timeMs = 0L, speedMps = null, accuracyM = 6f))
        val second = estimator.onSample(sample(lat = 55.750002, lon = 37.61000, timeMs = 1_000L, speedMps = null, accuracyM = 6f))
        assertEquals(0.0, second.speedKmh, 0.001)
    }

    @Test
    fun rejectsImpossibleJump() {
        val estimator = GpsSpeedEstimator()
        estimator.onSample(sample(lat = 55.75000, lon = 37.61000, timeMs = 0L, speedMps = 5.0))
        val jumped = estimator.onSample(sample(lat = 55.76000, lon = 37.61000, timeMs = 1_000L, speedMps = null))
        assertFalse(jumped.derivedFromDistance)
        assertEquals(0.0, jumped.rawSpeedKmh, 0.001)
    }

    @Test
    fun smoothsSuccessiveDopplerReadings() {
        val estimator = GpsSpeedEstimator()
        estimator.onSample(sample(speedMps = 10.0, timeMs = 0L))
        val second = estimator.onSample(sample(speedMps = 0.0, timeMs = 1_000L))
        assertEquals(0.0, second.speedKmh, 0.001)
        val third = estimator.onSample(sample(speedMps = 10.0, timeMs = 2_000L))
        val fourth = estimator.onSample(sample(speedMps = 5.0, timeMs = 3_000L))
        assertTrue(fourth.speedKmh < third.speedKmh)
        assertTrue(fourth.speedKmh > 18.0)
    }

    @Test
    fun driveStatusMessagesAreExplicit() {
        assertEquals("Поиск GPS…", GpsDriveStatus.searching().messageRu)
        assertEquals("Геолокация выключена", GpsDriveStatus.locationOff().messageRu)
        assertEquals("Нужна точная геолокация", GpsDriveStatus.needPrecise().messageRu)
        assertTrue(GpsDriveStatus.locationOff().canOpenLocationSettings)
        assertTrue(GpsDriveStatus.needPrecise().needsPrecisePermission)
        val fix = GpsDriveStatus.fix(accuracyM = 7.4f, satellitesUsed = 8, satellitesVisible = 12)
        assertEquals("GPS · ±7 м · 8/12 спутн.", fix.messageRu)
        assertTrue(fix.hasFix)
        assertFalse(GpsDriveStatus.searching().hasFix)
    }

    private fun sample(
        lat: Double = 55.75,
        lon: Double = 37.61,
        timeMs: Long,
        speedMps: Double? = 0.0,
        accuracyM: Float? = 5f,
    ) = GpsMotionSample(lat, lon, timeMs, speedMps, accuracyM)
}
