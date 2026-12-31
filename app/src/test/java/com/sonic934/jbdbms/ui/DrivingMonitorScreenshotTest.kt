package com.sonic934.jbdbms.ui

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.NightMode
import com.sonic934.jbdbms.ui.monitor.DrivingPreviewScreen
import com.sonic934.jbdbms.ui.monitor.MonitorBadgesPreview
import org.junit.Rule
import org.junit.Test

class DrivingScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(
            screenHeight = 2340,
            nightMode = NightMode.NIGHT,
            softButtons = false,
        ),
        theme = "android:Theme.Material.NoActionBar",
        showSystemUi = false,
    )

    @Test
    fun drivingScale60() {
        paparazzi.snapshot(name = "driving_scale_60") {
            DrivingPreviewScreen(speedKmh = 16.5, scale = 60, soc = 62)
        }
    }

    @Test
    fun drivingScale120() {
        paparazzi.snapshot(name = "driving_scale_120") {
            DrivingPreviewScreen(speedKmh = 16.5, scale = 120, soc = 62)
        }
    }
}

class DrivingCompactScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(
            screenWidth = 720,
            screenHeight = 1600,
            nightMode = NightMode.NIGHT,
            softButtons = false,
        ),
        theme = "android:Theme.Material.NoActionBar",
        showSystemUi = false,
    )

    @Test
    fun drivingScale60Compact() {
        paparazzi.snapshot(name = "driving_scale_60_compact") {
            DrivingPreviewScreen(speedKmh = 16.5, scale = 60, soc = 62)
        }
    }
}

class MonitorBadgesScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(
            screenHeight = 900,
            nightMode = NightMode.NIGHT,
            softButtons = false,
        ),
        theme = "android:Theme.Material.NoActionBar",
        showSystemUi = false,
    )

    @Test
    fun monitorBadgesLongRemainingTime() {
        paparazzi.snapshot(name = "monitor_badges") {
            MonitorBadgesPreview(remaining = "8 ч 27 мин")
        }
    }
}
