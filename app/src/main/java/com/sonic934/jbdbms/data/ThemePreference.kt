package com.sonic934.jbdbms.data

/**
 * Dark-theme preference helpers. Default is dark (true) when nothing is stored.
 * Persistence itself lives in [AppPreferences] SharedPreferences.
 */
object ThemePreference {
    const val KEY = "dark_theme"
    const val DEFAULT_DARK = true

    fun resolve(stored: Boolean?): Boolean = stored ?: DEFAULT_DARK
}

/**
 * In-memory stand-in for SharedPreferences boolean keys, used by unit tests
 * to verify theme persistence across "restarts".
 */
class MemoryBooleanStore {
    private val values = mutableMapOf<String, Boolean>()

    fun contains(key: String): Boolean = key in values

    fun getBoolean(key: String, default: Boolean): Boolean = values[key] ?: default

    fun putBoolean(key: String, value: Boolean) {
        values[key] = value
    }

    fun remove(key: String) {
        values.remove(key)
    }

    fun snapshot(): Map<String, Boolean> = values.toMap()

    fun restore(snapshot: Map<String, Boolean>) {
        values.clear()
        values.putAll(snapshot)
    }
}

class ThemePreferenceStore(private val store: MemoryBooleanStore) {
    var darkTheme: Boolean
        get() = ThemePreference.resolve(
            if (store.contains(ThemePreference.KEY)) store.getBoolean(ThemePreference.KEY, ThemePreference.DEFAULT_DARK) else null,
        )
        set(value) {
            store.putBoolean(ThemePreference.KEY, value)
        }
}
