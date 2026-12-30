package com.sonic934.jbdbms.ui.theme

import androidx.compose.ui.graphics.Color
import com.sonic934.jbdbms.data.MemoryBooleanStore
import com.sonic934.jbdbms.data.ThemePreference
import com.sonic934.jbdbms.data.ThemePreferenceStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemePreferenceTest {
    @Test
    fun defaultThemeIsDarkWhenUnset() {
        assertTrue(ThemePreference.resolve(null))
        val store = ThemePreferenceStore(MemoryBooleanStore())
        assertTrue(store.darkTheme)
    }

    @Test
    fun togglePersistsAcrossRestart() {
        val memory = MemoryBooleanStore()
        val first = ThemePreferenceStore(memory)
        first.darkTheme = false
        assertFalse(first.darkTheme)

        val restartedMemory = MemoryBooleanStore().also { it.restore(memory.snapshot()) }
        val restarted = ThemePreferenceStore(restartedMemory)
        assertFalse(restarted.darkTheme)

        restarted.darkTheme = true
        val again = ThemePreferenceStore(MemoryBooleanStore().also { it.restore(restartedMemory.snapshot()) })
        assertTrue(again.darkTheme)
    }

    @Test
    fun paletteSwitchesWithPreference() {
        val dark = BmsPalettes.of(true)
        val light = BmsPalettes.of(false)
        assertTrue(dark.dark)
        assertFalse(light.dark)
        assertEquals(Color(0xFF0A0F17), dark.background)
        assertEquals(Color(0xFF131C28), dark.card)
        assertEquals(Color(0xFFF5A623), dark.amber)
        assertEquals(Color(0xFFF4F6F9), light.background)
        assertEquals(Color(0xFFFFFFFF), light.card)
        assertEquals(Color(0xFFDCE3EC), light.cardBorder)
        assertEquals(Color(0xFF0F172A), light.text)
        assertEquals(Color(0xFFE59400), light.amber)
        assertNotEquals(dark.background, light.background)
        assertNotEquals(dark.text, light.text)
        assertNotEquals(dark.oceanTop, light.oceanTop)
        assertTrue(dark.lightSystemBars.not())
        assertTrue(light.lightSystemBars)
        assertEquals(Color(0xFF131C28), dark.card)
        assertEquals(Color(0xFF1F2D3D), dark.cardBorder)
        assertEquals(Color(0xFFFFFFFF), light.card)
        assertNotEquals(dark.fieldBorder, dark.card)
        assertNotEquals(light.fieldBorder, light.card)
        assertEquals(dark.amber, dark.fieldBorderFocused)
        assertEquals(light.amber, light.fieldBorderFocused)
    }
}
