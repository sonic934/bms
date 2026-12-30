package com.sonic934.jbdbms.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtectionSummaryTest {
    private fun flags(raw: Int) = ProtectionFlags.parse(raw)

    @Test
    fun idlePackShowsNoActiveProtection() {
        val text = ProtectionSummary.text(flags(0), chargeEnabled = true, dischargeEnabled = true)
        assertEquals(ProtectionSummary.NONE, text)
        assertFalse(ProtectionSummary.hasAlert(flags(0), true, true))
    }

    @Test
    fun manualDischargeOffOmitsSoftwareLock() {
        val locked = flags(0x1000)
        val labels = ProtectionSummary.labels(locked, chargeEnabled = true, dischargeEnabled = false)
        assertEquals(listOf(ProtectionSummary.DISCHARGE_OFF), labels)
        assertFalse(labels.contains(ProtectionSummary.SOFTWARE_LOCK))
        assertEquals(ProtectionSummary.DISCHARGE_OFF, ProtectionSummary.text(locked, true, false))
    }

    @Test
    fun manualChargeOffOmitsSoftwareLock() {
        val locked = flags(0x1000)
        val labels = ProtectionSummary.labels(locked, chargeEnabled = false, dischargeEnabled = true)
        assertEquals(listOf(ProtectionSummary.CHARGE_OFF), labels)
        assertFalse(labels.contains(ProtectionSummary.SOFTWARE_LOCK))
    }

    @Test
    fun bothMosfetsOffUseCombinedManualStatus() {
        val locked = flags(0x1000)
        val labels = ProtectionSummary.labels(locked, chargeEnabled = false, dischargeEnabled = false)
        assertEquals(listOf(ProtectionSummary.BOTH_OFF), labels)
        assertFalse(labels.contains(ProtectionSummary.SOFTWARE_LOCK))
    }

    @Test
    fun softwareLockShownWhenBothMosfetsRemainOn() {
        val locked = flags(0x1000)
        val labels = ProtectionSummary.labels(locked, chargeEnabled = true, dischargeEnabled = true)
        assertEquals(listOf(ProtectionSummary.SOFTWARE_LOCK), labels)
        assertTrue(ProtectionSummary.hasAlert(locked, true, true))
    }

    @Test
    fun realProtectionBitsStayVisibleAlongsideManualOff() {
        val raw = 0x1000 or 0x0001
        val labels = ProtectionSummary.labels(flags(raw), chargeEnabled = true, dischargeEnabled = false)
        assertEquals(listOf("Перенапряжение ячейки", ProtectionSummary.DISCHARGE_OFF), labels)
        assertFalse(labels.contains(ProtectionSummary.SOFTWARE_LOCK))
    }

    @Test
    fun softwareLockBitAloneDoesNotHideOtherProtectionsWhenFetsOn() {
        val raw = 0x1000 or 0x0400
        val labels = ProtectionSummary.labels(flags(raw), chargeEnabled = true, dischargeEnabled = true)
        assertEquals(listOf("Короткое замыкание", ProtectionSummary.SOFTWARE_LOCK), labels)
    }
}
