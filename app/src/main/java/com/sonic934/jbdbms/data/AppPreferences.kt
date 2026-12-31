package com.sonic934.jbdbms.data

import android.content.Context
import com.sonic934.jbdbms.alerts.AlertConfig

class AppPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("jbd_bms", Context.MODE_PRIVATE)

    var filterJbdOnly: Boolean
        get() = prefs.getBoolean("filter_jbd", true)
        set(value) { prefs.edit().putBoolean("filter_jbd", value).apply() }

    var autoReconnect: Boolean
        get() = prefs.getBoolean("auto_reconnect", true)
        set(value) { prefs.edit().putBoolean("auto_reconnect", value).apply() }

    var pollIntervalMs: Long
        get() = prefs.getLong("poll_ms", 1000L)
        set(value) { prefs.edit().putLong("poll_ms", value).apply() }

    var lastAddress: String?
        get() = prefs.getString("last_address", null)
        set(value) { prefs.edit().putString("last_address", value).apply() }

    var darkTheme: Boolean?
        get() = ThemePreference.resolve(
            if (prefs.contains(ThemePreference.KEY)) prefs.getBoolean(ThemePreference.KEY, ThemePreference.DEFAULT_DARK) else null,
        )
        set(value) {
            if (value == null) prefs.edit().remove(ThemePreference.KEY).apply()
            else prefs.edit().putBoolean(ThemePreference.KEY, value).apply()
        }

    var githubToken: String
        get() = prefs.getString("github_token", "") ?: ""
        set(value) { prefs.edit().putString("github_token", value).apply() }

    var autoCheckUpdates: Boolean
        get() = prefs.getBoolean("auto_check_updates", true)
        set(value) { prefs.edit().putBoolean("auto_check_updates", value).apply() }

    var keepScreenOn: Boolean
        get() = prefs.getBoolean("keep_screen", false)
        set(value) { prefs.edit().putBoolean("keep_screen", value).apply() }

    var autoConnectLast: Boolean
        get() = prefs.getBoolean("auto_connect_last", true)
        set(value) { prefs.edit().putBoolean("auto_connect_last", value).apply() }

    var speedScale: Int
        get() = prefs.getInt("speed_scale", 60)
        set(value) { prefs.edit().putInt("speed_scale", value).apply() }

    var backgroundService: Boolean
        get() = prefs.getBoolean("bg_service", false)
        set(value) { prefs.edit().putBoolean("bg_service", value).apply() }

    var alertConfig: AlertConfig
        get() = AlertConfig(
            enabled = prefs.getBoolean("alert_enabled", true),
            sound = prefs.getBoolean("alert_sound", true),
            vibrate = prefs.getBoolean("alert_vibrate", true),
            protectionEnabled = prefs.getBoolean("alert_protection", true),
            deltaEnabled = prefs.getBoolean("alert_delta_en", true),
            socEnabled = prefs.getBoolean("alert_soc_en", true),
            tempEnabled = prefs.getBoolean("alert_temp_en", true),
            restDeltaEnabled = prefs.getBoolean("alert_rest_delta_en", true),
            deltaMvThreshold = prefs.getInt("alert_delta", 50),
            restDeltaMvThreshold = prefs.getInt("alert_rest_delta", 40),
            lowSocPercent = prefs.getInt("alert_soc", 15),
            highTempC = prefs.getFloat("alert_temp", 55f).toDouble(),
        )
        set(value) {
            prefs.edit()
                .putBoolean("alert_enabled", value.enabled)
                .putBoolean("alert_sound", value.sound)
                .putBoolean("alert_vibrate", value.vibrate)
                .putBoolean("alert_protection", value.protectionEnabled)
                .putBoolean("alert_delta_en", value.deltaEnabled)
                .putBoolean("alert_soc_en", value.socEnabled)
                .putBoolean("alert_temp_en", value.tempEnabled)
                .putBoolean("alert_rest_delta_en", value.restDeltaEnabled)
                .putInt("alert_delta", value.deltaMvThreshold)
                .putInt("alert_rest_delta", value.restDeltaMvThreshold)
                .putInt("alert_soc", value.lowSocPercent)
                .putFloat("alert_temp", value.highTempC.toFloat())
                .apply()
        }
}
