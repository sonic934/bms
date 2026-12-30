package com.sonic934.jbdbms.protocol

import com.sonic934.jbdbms.demo.DemoBms
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class JbdProtocolTest {
    @Test
    fun readBasicInfoFrameMatchesKnownBytes() {
        val frame = JbdProtocol.encodeRead(0x03)
        assertEquals("DD A5 03 00 FF FD 77", JbdProtocol.toHex(frame))
    }

    @Test
    fun readCellVoltagesFrameMatchesKnownBytes() {
        val frame = JbdProtocol.encodeRead(0x04)
        assertEquals("DD A5 04 00 FF FC 77", JbdProtocol.toHex(frame))
    }

    @Test
    fun enterFactoryChecksum() {
        val frame = JbdProtocol.encodeEnterFactory()
        assertEquals("DD 5A 00 02 56 78 FF 30 77", JbdProtocol.toHex(frame))
    }

    @Test
    fun exitFactorySaveAndDiscardChecksums() {
        assertEquals("DD 5A 01 02 28 28 FF AD 77", JbdProtocol.toHex(JbdProtocol.encodeExitFactorySave()))
        assertEquals("DD 5A 01 02 00 00 FF FD 77", JbdProtocol.toHex(JbdProtocol.encodeExitFactoryDiscard()))
    }

    @Test
    fun mosfetMasksEncodeCorrectly() {
        assertEquals("DD 5A E1 02 00 00 FF 1D 77", JbdProtocol.toHex(JbdProtocol.encodeMosfet(0x00)))
        assertEquals("DD 5A E1 02 00 01 FF 1C 77", JbdProtocol.toHex(JbdProtocol.encodeMosfet(0x01)))
        assertEquals("DD 5A E1 02 00 02 FF 1B 77", JbdProtocol.toHex(JbdProtocol.encodeMosfet(0x02)))
        assertEquals("DD 5A E1 02 00 03 FF 1A 77", JbdProtocol.toHex(JbdProtocol.encodeMosfet(0x03)))
        assertEquals(MosfetMask.BOTH_ON, MosfetMask.fromDesired(true, true))
        assertEquals(MosfetMask.CHARGE_OFF, MosfetMask.fromDesired(false, true))
        assertEquals(MosfetMask.DISCHARGE_OFF, MosfetMask.fromDesired(true, false))
        assertEquals(MosfetMask.BOTH_OFF, MosfetMask.fromDesired(false, false))
    }

    @Test
    fun decodeTxRoundTrip() {
        val encoded = JbdProtocol.encodeWrite(0x10, byteArrayOf(0x0B, 0xB8.toByte()))
        val decoded = JbdProtocol.decodeTx(encoded)
        assertEquals(JbdProtocol.CMD_WRITE, decoded.command)
        assertEquals(0x10, decoded.register)
        assertArrayEquals(byteArrayOf(0x0B, 0xB8.toByte()), decoded.payload)
    }

    @Test
    fun decodeRxRejectsBadChecksum() {
        val good = JbdProtocol.encodeResponse(0x03, 0x00, byteArrayOf(0x01, 0x02))
        val bad = good.copyOf()
        bad[bad.size - 2] = (bad[bad.size - 2] + 1).toByte()
        try {
            JbdProtocol.decodeRx(bad)
            fail("Ожидалась ошибка контрольной суммы")
        } catch (e: JbdFrameException) {
            assertTrue(e.message!!.contains("контрольн"))
        }
    }

    @Test
    fun checksumUsesStatusByteOnResponses() {
        val payload = byteArrayOf(0x11, 0x22)
        val ok = JbdProtocol.encodeResponse(0x04, 0x00, payload)
        val err = JbdProtocol.encodeResponse(0x04, 0x80, payload)
        assertTrue(JbdProtocol.decodeRx(ok).isOk)
        assertFalse(JbdProtocol.decodeRx(err).isOk)
        assertEquals(0x80, JbdProtocol.decodeRx(err).status)
    }
}

class JbdFrameAssemblerTest {
    @Test
    fun reassemblesFragmentedNotification() {
        val payload = ByteArray(27) { it.toByte() }
        val frame = JbdProtocol.encodeResponse(0x03, 0x00, payload)
        val assembler = JbdFrameAssembler()
        val first = assembler.push(frame.copyOfRange(0, 20))
        assertTrue(first.isEmpty())
        val second = assembler.push(frame.copyOfRange(20, frame.size))
        assertEquals(1, second.size)
        assertEquals(0x03, second[0].register)
        assertArrayEquals(payload, second[0].payload)
    }

    @Test
    fun skipsGarbageBeforeStartByte() {
        val frame = JbdProtocol.encodeResponse(0x05, 0x00, "JBD".toByteArray())
        val assembler = JbdFrameAssembler()
        val junk = byteArrayOf(0x00, 0x11, 0x22) + frame
        val frames = assembler.push(junk)
        assertEquals(1, frames.size)
        assertEquals("JBD", frames[0].payload.toString(Charsets.US_ASCII))
    }

    @Test
    fun resynchronizesAfterBadChecksum() {
        val good = JbdProtocol.encodeResponse(0x04, 0x00, byteArrayOf(0x0E, 0x10))
        val bad = good.copyOf()
        bad[bad.size - 3] = 0x00
        val assembler = JbdFrameAssembler()
        val frames = assembler.push(bad + good)
        assertEquals(1, frames.size)
        assertEquals(0x04, frames[0].register)
    }
}

class JbdParserTest {
    @Test
    fun parseBasicInfo03() {
        val payload = JbdProtocol.fromHex(
            "14 50 FF 9C 07 D0 0B B8 00 0C 34 4F 00 05 00 00 00 01 20 3E 03 0D 02 0B 9A 0B A0",
        )
        val info = JbdParser.parseBasicInfo(payload)
        assertEquals(52.00, info.packVoltageV, 0.001)
        assertEquals(-1.00, info.currentA, 0.001)
        assertEquals(20.00, info.residualCapacityAh, 0.001)
        assertEquals(30.00, info.nominalCapacityAh, 0.001)
        assertEquals(12, info.cycles)
        assertEquals(2.0, info.softwareVersion.toDouble(), 0.01)
        assertEquals(62, info.rsocPercent)
        assertTrue(info.fet.chargeEnabled)
        assertTrue(info.fet.dischargeEnabled)
        assertEquals(13, info.cellCount)
        assertEquals(2, info.temperaturesC.size)
        assertEquals(23.9, info.temperaturesC[0], 0.05)
        assertTrue(info.protections.cellOvervoltage)
        assertTrue(info.isBalancing(0))
        assertTrue(info.isBalancing(2))
        assertEquals(-52.0, info.powerW, 0.1)
    }

    @Test
    fun parseCellVoltages04AdaptsToCount() {
        val payload = JbdProtocol.fromHex("0E 74 0E 70 0E 6C 0E 68 0E 64 0E 60 0E 5C")
        val cells = JbdParser.parseCellVoltages(payload, expectedCells = 7)
        assertEquals(7, cells.millivolts.size)
        assertEquals(3700, cells.millivolts[0])
        assertEquals(3676, cells.minMv)
        assertEquals(3700, cells.maxMv)
        assertEquals(24, cells.deltaMv)
    }

    @Test
    fun parseHardware05AsciiAndLengthPrefixed() {
        val ascii = JbdParser.parseHardware("SP14S004".toByteArray())
        assertEquals("SP14S004", ascii.model)
        val prefixed = JbdParser.parseHardware(byteArrayOf(8) + "SP14S004".toByteArray())
        assertEquals("SP14S004", prefixed.model)
    }

    @Test
    fun protectionFlagsCoverThirteenBits() {
        val flags = ProtectionFlags.parse(0x1FFF)
        assertEquals(13, flags.activeRussianLabels().size)
        assertTrue(flags.shortCircuit)
        assertTrue(flags.softwareLock)
    }
}

class EepromCodecTest {
    @Test
    fun unitlessFieldLabelsOmitEmptyParentheses() {
        assertEquals("Дата производства", EepromCatalog.fieldLabel(EepromCatalog.byAddress.getValue(0x15)))
        assertEquals("Серийный номер", EepromCatalog.fieldLabel(EepromCatalog.byAddress.getValue(0x16)))
        assertEquals("Счётчик циклов", EepromCatalog.fieldLabel(EepromCatalog.byAddress.getValue(0x17)))
        assertEquals("Номинальная ёмкость (А·ч)", EepromCatalog.fieldLabel(EepromCatalog.byAddress.getValue(0x10)))
        EepromCatalog.registers.filter { it.unitRu.isBlank() }.forEach { def ->
            val label = EepromCatalog.fieldLabel(def)
            assertEquals(def.titleRu, label)
            assertFalse(label.contains("()"))
        }
    }

    @Test
    fun capacityAndTemperatureRoundTrip() {
        val cap = EepromCatalog.byAddress.getValue(0x10)
        val raw = EepromCatalog.parseEditorValue(cap, "30,00").getOrThrow()
        assertEquals(3000, raw)
        assertEquals("30.00", EepromCatalog.editorValue(cap, raw))

        val temp = EepromCatalog.byAddress.getValue(0x18)
        val tempRaw = EepromCatalog.parseEditorValue(temp, "55.0").getOrThrow()
        assertEquals(55.0, TemperatureCodec.rawToCelsius(tempRaw), 0.05)
    }

    @Test
    fun dischargeOvercurrentIsNegative() {
        val def = EepromCatalog.byAddress.getValue(0x29)
        val raw = EepromCatalog.parseEditorValue(def, "-40").getOrThrow()
        assertEquals((-4000) and 0xFFFF, raw)
        assertEquals("-40.00", EepromCatalog.editorValue(def, raw))
    }

    @Test
    fun hardwareProtection38And39RoundTrip() {
        val hw = HardwareProtection(
            doubleOcSc = true,
            scDelayIndex = 2,
            scValueIndex = 5,
            dsgOc2DelayIndex = 4,
            dsgOc2Index = 9,
            hcuvpDelayIndex = 2,
            hcovpDelayIndex = 3,
            scReleaseSeconds = 8,
        )
        val decoded = HardwareProtection.decode(hw.encode38(), hw.encode39())
        assertEquals(hw, decoded)
        assertEquals(200, decoded.scDelayUs)
        assertEquals(78, decoded.scValueMv)
        assertEquals(8, decoded.hcovpDelayS)
        assertEquals(8, decoded.hcuvpDelayS)
    }

    @Test
    fun jsonBackupRoundTrip() {
        val original = EepromCatalog.defaultSp14s00413s()
        val json = EepromJson.export(original, "SP14S004")
        val imported = EepromJson.import(json)
        assertEquals(original[0x10], imported[0x10])
        assertEquals(original[0x2F], imported[0x2F])
        assertEquals(original[0x38], imported[0x38])
    }

    @Test
    fun validationRejectsOutOfRange() {
        val def = EepromCatalog.byAddress.getValue(0x2F)
        assertTrue(EepromCatalog.parseEditorValue(def, "3").isFailure)
        assertTrue(EepromCatalog.parseEditorValue(def, "13").isSuccess)
    }

    @Test
    fun diffReportsOnlyChangedRegisters() {
        val original = mapOf(0x10 to 3000, 0x2F to 13)
        val edited = mapOf(0x10 to 2800, 0x2F to 13)
        val diff = EepromDiff.compute(original, edited)
        assertEquals(1, diff.size)
        assertEquals(0x10, diff[0].address)
    }
}

class DemoBmsProtocolTest {
    @Test
    fun demoRespondsToTelemetryAndMosfet() {
        val bms = DemoBms()
        val hw = JbdProtocol.decodeRx(bms.handle(JbdProtocol.encodeRead(0x05)))
        assertEquals("SP14S004-13S", JbdParser.parseHardware(hw.payload).model)

        val infoFrame = JbdProtocol.decodeRx(bms.handle(JbdProtocol.encodeRead(0x03)))
        val info = JbdParser.parseBasicInfo(infoFrame.payload)
        assertEquals(13, info.cellCount)
        assertTrue(info.fet.chargeEnabled)

        val cells = JbdParser.parseCellVoltages(
            JbdProtocol.decodeRx(bms.handle(JbdProtocol.encodeRead(0x04))).payload,
            13,
        )
        assertEquals(13, cells.millivolts.size)

        val mos = JbdProtocol.decodeRx(bms.handle(JbdProtocol.encodeMosfet(0x02)))
        assertTrue(mos.isOk)
        val after = JbdParser.parseBasicInfo(
            JbdProtocol.decodeRx(bms.handle(JbdProtocol.encodeRead(0x03))).payload,
        )
        assertTrue(after.fet.chargeEnabled)
        assertFalse(after.fet.dischargeEnabled)
    }

    @Test
    fun demoEepromRequiresFactoryMode() {
        val bms = DemoBms()
        val denied = JbdProtocol.decodeRx(bms.handle(JbdProtocol.encodeRead(0x10)))
        assertFalse(denied.isOk)

        assertTrue(JbdProtocol.decodeRx(bms.handle(JbdProtocol.encodeEnterFactory())).isOk)
        val value = EepromCatalog.decodeRegister(
            JbdProtocol.decodeRx(bms.handle(JbdProtocol.encodeRead(0x10))).payload,
        )
        assertEquals(3000, value)

        val write = JbdProtocol.encodeWrite(0x10, EepromCatalog.encodeRegister(2800))
        assertTrue(JbdProtocol.decodeRx(bms.handle(write)).isOk)
        assertTrue(JbdProtocol.decodeRx(bms.handle(JbdProtocol.encodeExitFactorySave())).isOk)

        assertTrue(JbdProtocol.decodeRx(bms.handle(JbdProtocol.encodeEnterFactory())).isOk)
        val reread = EepromCatalog.decodeRegister(
            JbdProtocol.decodeRx(bms.handle(JbdProtocol.encodeRead(0x10))).payload,
        )
        assertEquals(2800, reread)
        assertTrue(JbdProtocol.decodeRx(bms.handle(JbdProtocol.encodeExitFactoryDiscard())).isOk)
    }
}
