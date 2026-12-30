package com.sonic934.jbdbms.data

import android.content.Context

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
        get() = if (prefs.contains("dark_theme")) prefs.getBoolean("dark_theme", true) else null
        set(value) {
            if (value == null) prefs.edit().remove("dark_theme").apply()
            else prefs.edit().putBoolean("dark_theme", value).apply()
        }
}
