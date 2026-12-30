package com.sonic934.jbdbms.map

import com.sonic934.jbdbms.capacity.CapacityTestState
import com.sonic934.jbdbms.history.ProtectionJournalTracker
import com.sonic934.jbdbms.trip.GpxExport
import com.sonic934.jbdbms.trip.GpsJitterFilter
import com.sonic934.jbdbms.trip.SavedTrack
import com.sonic934.jbdbms.trip.TrackPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class V2FeatureTest {
    @Test
    fun osmTileMathRoundTrip() {
        val z = 14
        val x = OsmTiles.lonToTileX(37.6173, z)
        val y = OsmTiles.latToTileY(55.7558, z)
        assertEquals(37.6173, OsmTiles.tileXToLon(x, z), 0.01)
        assertEquals(55.7558, OsmTiles.tileYToLat(y, z), 0.01)
        val tiles = OsmTiles.visibleTiles(55.7558, 37.6173, 12, 512, 512)
        assertTrue(tiles.isNotEmpty())
        assertTrue(OsmTiles.url(tiles.first(), dark = false).contains("openstreetmap"))
        assertTrue(OsmTiles.url(tiles.first(), dark = true).contains("cartocdn"))
        assertEquals("d_12_1_2", TileId(12, 1, 2).cacheKey(true))
        assertTrue(OsmTiles.USER_AGENT.contains("JBD-BMS-Android"))
        assertTrue(OsmTiles.USER_AGENT.contains("sonic934/bms"))
        assertTrue(OsmTiles.metersPerPixel(55.75, 14) > 0.0)
    }

    @Test
    fun gpxContainsTrackPoints() {
        val track = SavedTrack(
            id = "t1",
            startedAtMs = 1,
            endedAtMs = 2,
            distanceKm = 1.2,
            avgSpeedKmh = 20.0,
            maxSpeedKmh = 30.0,
            durationSec = 60,
            whPerKm = 15.0,
            ahPerKm = 0.3,
            points = listOf(TrackPoint(1_700_000_000_000, 55.75, 37.61, 22.0, 49.2, -6.4, -315.0, 71)),
        )
        val gpx = GpxExport.toGpx(track)
        assertTrue(gpx.contains("<trkpt lat=\"55.75\" lon=\"37.61\">"))
        assertTrue(gpx.contains("<power>-315"))
    }

    @Test
    fun capacityIntegratesDischargeAndSoh() {
        val state = CapacityTestState(running = true).accumulate(-10.0, -500.0, 360.0)
        assertEquals(1.0, state.dischargedAh, 0.001)
        assertEquals(50.0, state.dischargedWh, 0.001)
        assertEquals(50.0, state.sohPercent(2.0), 0.01)
    }

    @Test
    fun protectionJournalCapturesSnapshotAndDuration() {
        val tracker = ProtectionJournalTracker()
        val started = tracker.onSample(1000, 0x0002, listOf("Недонапряжение ячейки"), 49.2, 0.0, 71, listOf(21.2), listOf(3785, 3782))
        assertEquals(listOf(3785, 3782), started!!.cellsMv)
        val closed = tracker.onSample(4000, 0, emptyList(), 49.2, 0.0, 71, listOf(21.2), listOf(3785, 3782))
        assertEquals(3000L, closed!!.durationMs)
    }

    @Test
    fun protectionJournalPersistsNewFlagAfterChange() {
        val tracker = ProtectionJournalTracker()
        val first = tracker.drainChanged(1000, 0x0002, listOf("Недонапряжение ячейки"), 49.2, 0.0, 71, listOf(21.2), listOf(3785, 3782))
        assertEquals(1, first.size)
        val changed = tracker.drainChanged(2500, 0x0001, listOf("Перенапряжение ячейки"), 50.1, 1.0, 80, listOf(22.0), listOf(4200, 4190))
        assertEquals(2, changed.size)
        assertEquals(1500L, changed[0].durationMs)
        assertEquals(0x0001, changed[1].flagsRaw)
        assertEquals(listOf(4200, 4190), tracker.activeSnapshot()!!.cellsMv)
    }

    @Test
    fun gpsJitterIgnoresStationaryDrift() {
        assertFalse(GpsJitterFilter.accept(speedKmh = 0.4, stepKm = 0.002))
        assertTrue(GpsJitterFilter.accept(speedKmh = 12.0, stepKm = 0.01))
        assertEquals(0.0, GpsJitterFilter.filteredSpeed(0.5, 8.0), 0.001)
    }
}
