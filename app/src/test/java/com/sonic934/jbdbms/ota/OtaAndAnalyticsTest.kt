package com.sonic934.jbdbms.ota

import com.sonic934.jbdbms.alerts.AlertConfig
import com.sonic934.jbdbms.alerts.AlertEngine
import com.sonic934.jbdbms.analytics.BatteryMath
import com.sonic934.jbdbms.analytics.CellSagEstimator
import com.sonic934.jbdbms.analytics.SessionStats
import com.sonic934.jbdbms.analytics.TripStats
import com.sonic934.jbdbms.protocol.EepromCatalog
import com.sonic934.jbdbms.protocol.EepromPresets
import com.sonic934.jbdbms.protocol.EepromStrings
import com.sonic934.jbdbms.protocol.FetStatus
import com.sonic934.jbdbms.protocol.ProtectionFlags
import com.sonic934.jbdbms.protocol.BasicInfo
import com.sonic934.jbdbms.protocol.CellVoltages
import com.sonic934.jbdbms.ui.components.cellFill
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OtaAndAnalyticsTest {
    @Test
    fun versionCompareAndDebugSuffix() {
        assertTrue(AppVersion.parse("v1.2.0") > AppVersion.parse("1.1.0-debug"))
        assertTrue(AppVersion.parse("1.1.0") > AppVersion.parse("1.0.9"))
        assertEquals(0, AppVersion.parse("1.1.0").compareTo(AppVersion.parse("v1.1.0")))
        assertFalse(AppVersion.parse("1.0.0") > AppVersion.parse("1.1.0"))
    }

    @Test
    fun debugBuildSeesGithubReleaseCorrectly() {
        val current = "2.0.0-debug"
        val latest210 = GithubRelease("v2.1.0", "JBD BMS v2.1.0", "", AppVersion.parse("v2.1.0"), null)
        val latest200 = GithubRelease("v2.0.0", "JBD BMS v2.0.0", "", AppVersion.parse("v2.0.0"), null)
        assertTrue(latest210.isNewerThan(current))
        assertFalse(latest200.isNewerThan(current))
        assertFalse(latest200.isNewerThan("2.0.0"))
        assertTrue(AppVersion.parse("v2.1.0") > AppVersion.parse("2.0.0-debug"))
        assertEquals(0, AppVersion.parse("2.0.0-debug").compareTo(AppVersion.parse("v2.0.0")))
        assertEquals(0, AppVersion.parse("2.1.0-debug").compareTo(AppVersion.parse("v2.1.0")))
    }

    @Test
    fun release220IsNewerThanInstalled212() {
        assertTrue(AppVersion.parse("v2.2.0") > AppVersion.parse("2.1.2-debug"))
        assertTrue(AppVersion.parse("2.2.0") > AppVersion.parse("2.1.2"))
        assertTrue(AppVersion.parse("v2.2.0") > AppVersion.parse("2.1.2"))
        val latest = GithubRelease("v2.2.0", "JBD BMS v2.2.0", "", AppVersion.parse("v2.2.0"), null)
        assertTrue(latest.isNewerThan("2.1.2-debug"))
        assertTrue(latest.isNewerThan("2.1.2"))
        assertFalse(latest.isNewerThan("2.2.0"))
        assertEquals(0, AppVersion.parse("2.2.0").compareTo(AppVersion.parse("v2.2.0")))
    }

    @Test
    fun parseGithubReleaseJson() {
        val json = """
            {
              "tag_name": "v1.2.0",
              "name": "JBD BMS 1.2.0",
              "body": "Исправления",
              "assets": [
                {"name": "notes.txt", "size": 10, "browser_download_url": "https://example/notes", "url": "https://api/notes"},
                {"name": "jbd-bms-app.apk", "size": 1234567, "browser_download_url": "https://example/app.apk", "url": "https://api/app"}
              ]
            }
        """.trimIndent()
        val release = GithubReleaseParser.parse(json)
        assertEquals("v1.2.0", release.tag)
        assertEquals("jbd-bms-app.apk", release.apk?.name)
        assertEquals(1234567L, release.apk?.sizeBytes)
        assertTrue(release.isNewerThan("1.1.0-debug"))
    }

    @Test
    fun otaRedirectsStripAuthOnCdnAndKeepOnGithub() {
        assertTrue(OtaHttp.isRedirect(301))
        assertTrue(OtaHttp.isRedirect(302))
        assertTrue(OtaHttp.isRedirect(307))
        assertTrue(OtaHttp.isRedirect(308))
        assertFalse(OtaHttp.isRedirect(200))
        assertTrue(OtaHttp.shouldSendAuthorization("https://api.github.com/repos/sonic934/bms/releases/latest", "tok"))
        assertTrue(OtaHttp.shouldSendAuthorization("https://github.com/sonic934/bms/releases/download/v2.1.0/jbd-bms-app.apk", "tok"))
        assertFalse(OtaHttp.shouldSendAuthorization("https://objects.githubusercontent.com/github-production-release-asset/1/2", "tok"))
        assertFalse(OtaHttp.shouldSendAuthorization("https://release-assets.githubusercontent.com/foo", "tok"))
        assertFalse(OtaHttp.shouldSendAuthorization("https://api.github.com/x", ""))
        val next = OtaHttp.resolveRedirect(
            "https://github.com/sonic934/bms/releases/download/v2.1.0/jbd-bms-app.apk",
            "https://objects.githubusercontent.com/github-production-release-asset/abc",
        )
        assertTrue(next.contains("objects.githubusercontent.com"))
        val relative = OtaHttp.resolveRedirect("https://github.com/sonic934/bms/releases/download/v2.1.0/app.apk", "/cdn/app.apk")
        assertEquals("https://github.com/cdn/app.apk", relative)
    }

    @Test
    fun apkMagicAndEmptyFileRejected() {
        assertTrue(OtaHttp.isApkMagic(byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x00)))
        assertFalse(OtaHttp.isApkMagic(byteArrayOf(0x00, 0x01, 0x02)))
        assertFalse(OtaHttp.isApkMagic("<htm".toByteArray()))
        try {
            OtaHttp.validateApkFile(0, byteArrayOf(0x50, 0x4B, 0x03, 0x04))
            throw AssertionError("empty file must fail")
        } catch (e: IllegalStateException) {
            assertTrue(e.message!!.contains("пустой"))
        }
        try {
            OtaHttp.validateApkFile(12, "<html>".toByteArray())
            throw AssertionError("html must fail")
        } catch (e: IllegalStateException) {
            assertTrue(e.message!!.contains("APK"))
        }
        OtaHttp.validateApkFile(100, byteArrayOf(0x50, 0x4B, 0x03, 0x04))
    }

    @Test
    fun cellFillMathUsesUvpOvpWindow() {
        assertEquals(0f, cellFill(2800, 2800, 4250), 0.001f)
        assertEquals(1f, cellFill(4250, 2800, 4250), 0.001f)
        val mid = cellFill(3525, 2800, 4250)
        assertTrue(mid in 0.45f..0.55f)
        assertEquals(0f, cellFill(2000, 2800, 4250), 0.001f)
    }

    @Test
    fun energyAndRangeMath() {
        assertEquals(100.0, BatteryMath.remainingWh(2.0, 50.0), 0.001)
        assertEquals(2.0, BatteryMath.hoursToEmpty(10.0, -5.0)!!, 0.001)
        assertEquals(1.0, BatteryMath.hoursToFull(8.0, 10.0, 2.0)!!, 0.001)
        val session = SessionStats().reset(0).accumulate(50.0, -10.0, -500.0, 12, 360.0)
        assertEquals(1.0, session.dischargedAh, 0.001)
        assertEquals(50.0, session.dischargedWh, 0.001)
        val trip = TripStats(running = true).addDemo(20.0, 180.0, -400.0)
        assertEquals(1.0, trip.distanceKm, 0.001)
        assertTrue(trip.whPerKm > 0)
        assertEquals(5.0, trip.remainingRangeKm(trip.whPerKm * 5)!!, 0.05)
    }

    @Test
    fun cellIrEstimatorUsesDeltaVOverDeltaI() {
        val prev = intArrayOf(3800, 3810)
        val now = intArrayOf(3780, 3795)
        val ir = CellSagEstimator.updateIr(prev, now, 0.0, -10.0, null, minDeltaA = 1.0)
        assertEquals(2.0, ir[0], 0.05)
        assertEquals(1.5, ir[1], 0.05)
    }

    @Test
    fun presetsChangeVoltageWindowWithoutTouchingCapacity() {
        val base = EepromCatalog.defaultSp14s00413s()
        val gentle = EepromPresets.byId("liion_gentle")!!
        val applied = EepromPresets.applyTo(base, gentle)
        assertEquals(4150, applied[0x12])
        assertEquals(3000, applied[0x13])
        assertEquals(base[0x10], applied[0x10])
        val lfp = EepromPresets.applyTo(base, EepromPresets.byId("lifepo4")!!)
        assertEquals(3650, lfp[0x12])
        assertEquals(2500, lfp[0x13])
    }

    @Test
    fun stringRegisterCodec() {
        val encoded = EepromStrings.encode("VELO-13S")
        assertEquals("VELO-13S", EepromStrings.decode(encoded))
    }

    @Test
    fun alertsFireOnProtectionAndDelta() {
        val engine = AlertEngine()
        val info = BasicInfo(
            packVoltageV = 49.7,
            currentA = 0.0,
            residualCapacityAh = 9.0,
            nominalCapacityAh = 13.0,
            cycles = 1,
            productionYear = 2026,
            productionMonth = 7,
            productionDay = 20,
            balanceLow = 0,
            balanceHigh = 0,
            protections = ProtectionFlags.parse(0x0002),
            softwareVersion = "3.2",
            rsocPercent = 10,
            fet = FetStatus.parse(0x03),
            cellCount = 13,
            temperaturesC = listOf(25.0),
        )
        val cells = CellVoltages(List(13) { if (it == 0) 3700 else 3800 })
        val events = engine.evaluate(info, cells, AlertConfig(deltaMvThreshold = 50, lowSocPercent = 15))
        assertTrue(events.any { it.kind == "protection" })
        assertTrue(events.any { it.kind == "delta" })
        assertTrue(events.any { it.kind == "soc" })
    }

    @Test
    fun restDeltaAlertRespectsToggleAndCurrent() {
        val engine = AlertEngine()
        val info = BasicInfo(
            packVoltageV = 49.7,
            currentA = 0.05,
            residualCapacityAh = 9.0,
            nominalCapacityAh = 13.0,
            cycles = 1,
            productionYear = 2026,
            productionMonth = 7,
            productionDay = 20,
            balanceLow = 0,
            balanceHigh = 0,
            protections = ProtectionFlags.parse(0),
            softwareVersion = "3.2",
            rsocPercent = 60,
            fet = FetStatus.parse(0x03),
            cellCount = 13,
            temperaturesC = listOf(25.0),
        )
        val cells = CellVoltages(List(13) { if (it == 6) 3700 else 3750 })
        val fired = engine.evaluate(info, cells, AlertConfig(deltaEnabled = false, restDeltaEnabled = true, restDeltaMvThreshold = 40))
        assertTrue(fired.any { it.kind == "rest_delta" })
        val muted = AlertEngine().evaluate(info, cells, AlertConfig(enabled = true, restDeltaEnabled = false, deltaEnabled = false))
        assertTrue(muted.none { it.kind == "rest_delta" })
        val underLoad = AlertEngine().evaluate(info.copy(currentA = -8.0), cells, AlertConfig(deltaEnabled = false, restDeltaEnabled = true, restDeltaMvThreshold = 40))
        assertTrue(underLoad.none { it.kind == "rest_delta" })
    }
}
