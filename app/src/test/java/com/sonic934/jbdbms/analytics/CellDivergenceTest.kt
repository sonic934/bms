package com.sonic934.jbdbms.analytics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CellDivergenceTest {
    @Test
    fun regimeSplitsRestLoadAndCharge() {
        assertEquals(PackRegime.REST, CellDivergenceMath.regime(0.1))
        assertEquals(PackRegime.REST, CellDivergenceMath.regime(-0.3))
        assertEquals(PackRegime.LOAD, CellDivergenceMath.regime(-8.0))
        assertEquals(PackRegime.CHARGE, CellDivergenceMath.regime(3.2))
    }

    @Test
    fun restHintDetectsWeakGroup() {
        val now = 1_700_000_000_000L
        val samples = (0 until 12).map { i ->
            val cells = IntArray(13) { 3700 }
            cells[6] = 3672
            CellSnapshot(now + i * 3_600_000L, 0.05, 60, 24.0, cells)
        }
        val report = CellDivergenceAnalyzer.analyze(samples, now + 12 * 3_600_000L)
        assertEquals(6, report.worstCellIndex)
        assertTrue(report.hints.any { it.textRu.contains("Группа 7") && it.textRu.contains("ниже среднего") })
        assertTrue(report.hints.any { it.textRu.contains("саморазряд") || it.textRu.contains("параллель") })
        val rank = report.ranks.first { it.index == 6 }
        assertTrue(rank.restDeviationMv < -20)
    }

    @Test
    fun loadSagRanksHighResistanceGroup() {
        val now = 1_700_000_000_000L
        val rest = (0 until 6).map { i ->
            CellSnapshot(now + i * 60_000L, 0.02, 55, 23.0, IntArray(13) { 3680 })
        }
        val load = (0 until 6).map { i ->
            val cells = IntArray(13) { 3600 }
            cells[6] = 3540
            CellSnapshot(now + 400_000L + i * 60_000L, -11.0, 54, 26.0, cells)
        }
        val report = CellDivergenceAnalyzer.analyze(rest + load, now + 800_000L)
        val rank = report.ranks.first { it.index == 6 }
        assertTrue(rank.loadSagMv >= 30)
        assertTrue(report.hints.any { it.textRu.contains("проседает под нагрузкой") })
    }

    @Test
    fun selfDischargeEstimateUsesRestAfterCharge() {
        val start = 1_700_000_000_000L
        val charge = CellSnapshot(start, 4.5, 90, 25.0, IntArray(13) { 4100 })
        val rest = (0 until 10).map { i ->
            val cells = IntArray(13) { 4000 - i }
            cells[6] = 4000 - i * 4
            CellSnapshot(start + 3_600_000L + i * 3_600_000L, 0.04, 88, 24.0, cells)
        }
        val report = CellDivergenceAnalyzer.analyze(listOf(charge) + rest, start + 12 * 3_600_000L)
        val rank = report.ranks.first { it.index == 6 }
        assertTrue(rank.selfDischargeMvPerDay > 8.0)
        assertTrue(report.hints.any { it.textRu.contains("Группа 7") && it.textRu.contains("мВ/сутки") })
    }

    @Test
    fun retentionKeepsStorageSmallAndPreservesRecentDetail() {
        val now = 1_800_000_000_000L
        val samples = (0 until 8000).map { i ->
            val ts = now - (8000 - i) * 5L * 60_000L
            CellSnapshot(ts, 0.0, 50, 22.0, intArrayOf(3700, 3690, 3710))
        }
        val compact = CellSnapshotRetention.compact(samples, now)
        assertTrue(compact.size < samples.size)
        assertTrue(compact.size <= CellSnapshotRetention.MAX_SAMPLES)
        assertTrue(compact.last().timestampMs == samples.last().timestampMs)
        val recent = compact.filter { now - it.timestampMs <= CellSnapshotRetention.FINE_AGE_MS }
        assertTrue(recent.size >= 100)
        val old = compact.filter { now - it.timestampMs > CellSnapshotRetention.MID_AGE_MS }
        if (old.size >= 2) {
            assertTrue(old[1].timestampMs - old[0].timestampMs >= CellSnapshotRetention.COARSE_INTERVAL_MS - 1)
        }
    }

    @Test
    fun shouldRecordHonorsIntervalAndRegimeChange() {
        val a = CellSnapshot(1_000L, 0.0, 50, 22.0, intArrayOf(3700, 3700))
        val tooSoon = CellSnapshot(2_000L, 0.0, 50, 22.0, intArrayOf(3700, 3690))
        val later = CellSnapshot(40_000L, 0.0, 50, 22.0, intArrayOf(3700, 3690))
        val load = CellSnapshot(8_000L, -10.0, 50, 22.0, intArrayOf(3600, 3580))
        assertFalse(CellSnapshotRetention.shouldRecord(a, tooSoon))
        assertTrue(CellSnapshotRetention.shouldRecord(a, later))
        assertTrue(CellSnapshotRetention.shouldRecord(a, load))
    }

    @Test
    fun codecAndCsvRoundTrip() {
        val sample = CellSnapshot(1_700_000_000_000L, -2.5, 61, 24.5, intArrayOf(3700, 3675, 3710))
        val json = CellSnapshotCodec.toJson("AA:BB", listOf(sample))
        val (mac, parsed) = CellSnapshotCodec.fromJson(json)
        assertEquals("AA:BB", mac)
        assertEquals(1, parsed.size)
        assertEquals(35, parsed[0].deltaMv)
        val csv = CellDivergenceCsv.export("AA:BB", parsed)
        assertTrue(csv.startsWith("time;mac;current_a"))
        assertTrue(csv.contains("3700,3675,3710"))
        assertTrue(csv.contains("load") || csv.contains("other") || csv.contains("rest"))
    }

    @Test
    fun demoSeedHighlightsGroupSeven() {
        val now = 1_800_000_000_000L
        val samples = DemoDivergenceSeed.snapshots(now)
        val report = CellDivergenceAnalyzer.analyze(samples, now)
        assertTrue(samples.size > 50)
        assertEquals(6, report.worstCellIndex)
        assertTrue(report.hints.any { it.textRu.contains("Группа 7") })
    }
}
