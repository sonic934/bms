package com.sonic934.jbdbms.demo

import com.sonic934.jbdbms.protocol.EepromCatalog
import com.sonic934.jbdbms.protocol.JbdParser
import com.sonic934.jbdbms.protocol.JbdProtocol
import com.sonic934.jbdbms.protocol.JbdTxFrame
import com.sonic934.jbdbms.protocol.MosfetMask
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Симулятор JBD SP14S004 13S для демо-режима.
 */
class DemoBms(
    private val random: Random = Random(42),
) {
    var factoryMode: Boolean = false
        private set
    var chargeFetOn: Boolean = true
        private set
    var dischargeFetOn: Boolean = true
        private set

    private val eeprom = EepromCatalog.defaultSp14s00413s()
    private val eepromBackup = eeprom.toMutableMap()

    private var tick = 0
    private val cellCount = 13
    private val cellsMv = IntArray(cellCount) { i ->
        val base = 3680 + i * 3
        if (i == 6) base - 28 else base
    }
    private var residualRaw = 1860
    private var rsoc = 62
    private var btName = "JBD-SP14S004"
    private var barcode = "SP14S004-13S-DEMO"
    var demoSpeedKmh: Double = 0.0
        private set
    var lastCurrentA: Double = 0.0
        private set

    fun handle(request: ByteArray): ByteArray {
        val tx = JbdProtocol.decodeTx(request)
        tick++
        evolve()
        return when (tx.command) {
            JbdProtocol.CMD_READ -> handleRead(tx)
            JbdProtocol.CMD_WRITE -> handleWrite(tx)
            else -> JbdProtocol.encodeResponse(tx.register, JbdProtocol.STATUS_ERROR, byteArrayOf())
        }
    }

    fun snapshotCells(): IntArray = cellsMv.copyOf()

    private fun handleRead(tx: JbdTxFrame): ByteArray {
        return when (tx.register) {
            JbdProtocol.REG_BASIC_INFO -> JbdProtocol.encodeResponse(tx.register, 0, basicInfoPayload())
            JbdProtocol.REG_CELL_VOLTAGES -> JbdProtocol.encodeResponse(tx.register, 0, cellPayload())
            JbdProtocol.REG_HARDWARE -> {
                val name = "SP14S004-13S".toByteArray(Charsets.US_ASCII)
                JbdProtocol.encodeResponse(tx.register, 0, name)
            }
            in 0x10..0x3F -> {
                if (!factoryMode) {
                    JbdProtocol.encodeResponse(tx.register, JbdProtocol.STATUS_ERROR, byteArrayOf())
                } else {
                    val value = eeprom[tx.register] ?: 0
                    JbdProtocol.encodeResponse(tx.register, 0, JbdParser.putU16(value))
                }
            }
            0xA1 -> JbdProtocol.encodeResponse(tx.register, 0, com.sonic934.jbdbms.protocol.EepromStrings.encode(btName))
            0xA2 -> JbdProtocol.encodeResponse(tx.register, 0, com.sonic934.jbdbms.protocol.EepromStrings.encode(barcode))
            else -> JbdProtocol.encodeResponse(tx.register, JbdProtocol.STATUS_ERROR, byteArrayOf())
        }
    }

    private fun handleWrite(tx: JbdTxFrame): ByteArray {
        when (tx.register) {
            JbdProtocol.REG_ENTER_FACTORY -> {
                if (tx.payload.contentEquals(byteArrayOf(0x56, 0x78))) {
                    factoryMode = true
                    eepromBackup.clear()
                    eepromBackup.putAll(eeprom)
                    return JbdProtocol.encodeResponse(tx.register, 0, byteArrayOf())
                }
            }
            JbdProtocol.REG_EXIT_FACTORY -> {
                if (tx.payload.contentEquals(byteArrayOf(0x28, 0x28))) {
                    factoryMode = false
                    eepromBackup.clear()
                    eepromBackup.putAll(eeprom)
                    return JbdProtocol.encodeResponse(tx.register, 0, byteArrayOf())
                }
                if (tx.payload.contentEquals(byteArrayOf(0x00, 0x00))) {
                    factoryMode = false
                    eeprom.clear()
                    eeprom.putAll(eepromBackup)
                    return JbdProtocol.encodeResponse(tx.register, 0, byteArrayOf())
                }
            }
            JbdProtocol.REG_MOSFET -> {
                if (tx.payload.size >= 2) {
                    val mask = tx.payload[1].toInt() and 0xFF
                    chargeFetOn = mask and 0x01 == 0
                    dischargeFetOn = mask and 0x02 == 0
                    return JbdProtocol.encodeResponse(tx.register, 0, byteArrayOf())
                }
            }
            in 0x10..0x3F -> {
                if (!factoryMode || tx.payload.size < 2) {
                    return JbdProtocol.encodeResponse(tx.register, JbdProtocol.STATUS_ERROR, byteArrayOf())
                }
                eeprom[tx.register] = JbdParser.u16(tx.payload, 0)
                return JbdProtocol.encodeResponse(tx.register, 0, byteArrayOf())
            }
            0xA1, 0xA2 -> {
                if (!factoryMode) {
                    return JbdProtocol.encodeResponse(tx.register, JbdProtocol.STATUS_ERROR, byteArrayOf())
                }
                val text = com.sonic934.jbdbms.protocol.EepromStrings.decode(tx.payload)
                if (tx.register == 0xA1) btName = text else barcode = text
                return JbdProtocol.encodeResponse(tx.register, 0, byteArrayOf())
            }
        }
        return JbdProtocol.encodeResponse(tx.register, JbdProtocol.STATUS_ERROR, byteArrayOf())
    }

    private fun evolve() {
        for (i in cellsMv.indices) {
            val drift = random.nextInt(-2, 3)
            val sag = if (lastCurrentA < -1.0 && i == 6) -4 else 0
            cellsMv[i] = (cellsMv[i] + drift + sag).coerceIn(3500, 4100)
            if (i == 6) cellsMv[i] = cellsMv[i].coerceAtMost(cellsMv.filterIndexed { idx, _ -> idx != 6 }.average().toInt() - 18)
        }
        // Имитация балансировки самой высокой ячейки.
        val maxIndex = cellsMv.indices.maxBy { cellsMv[it] }
        if (cellsMv[maxIndex] - cellsMv.min() > 25) {
            cellsMv[maxIndex] = (cellsMv[maxIndex] - 1).coerceAtLeast(cellsMv.min())
        }
    }

    private fun cellPayload(): ByteArray {
        val out = ByteArray(cellCount * 2)
        for (i in 0 until cellCount) {
            val bytes = JbdParser.putU16(cellsMv[i])
            out[i * 2] = bytes[0]
            out[i * 2 + 1] = bytes[1]
        }
        return out
    }

    private fun basicInfoPayload(): ByteArray {
        val packMv = cellsMv.sum()
        val packRaw = (packMv / 10.0).roundToInt()
        val phase = tick % 40
        val currentA = when {
            !dischargeFetOn && !chargeFetOn -> 0.0
            phase < 10 -> 5.4
            phase < 18 -> -2.2
            phase < 28 -> -11.8
            else -> -6.4
        }
        lastCurrentA = currentA
        demoSpeedKmh = if (currentA < -1.0) 18.0 + (phase % 7) else 0.0
        if (currentA < 0) residualRaw = (residualRaw - 1).coerceAtLeast(400)
        if (currentA > 0) residualRaw = (residualRaw + 1).coerceAtMost(3000)
        rsoc = ((residualRaw / 3000.0) * 100.0).roundToInt().coerceIn(0, 100)
        val currentRaw = (currentA / 0.01).roundToInt()
        val residual = residualRaw
        val nominal = 3000
        val cycles = eeprom[0x17] ?: 12
        val date = eeprom[0x15] ?: 0
        val maxIndex = cellsMv.indices.maxBy { cellsMv[it] }
        val balanceLow = if (cellsMv[maxIndex] - cellsMv.min() > 20) 1 shl maxIndex else 0
        var protections = if (phase == 39) 0x0002 else 0
        if (!chargeFetOn || !dischargeFetOn) protections = protections or 0x1000
        val version = 0x32
        // rsoc already updated above
        var fet = 0
        if (chargeFetOn) fet = fet or 0x01
        if (dischargeFetOn) fet = fet or 0x02
        if (factoryMode) fet = fet or 0x40
        val ntc1 = 2731 + 246 + (tick % 5)
        val ntc2 = 2731 + 251 + (tick % 4)
        val payload = ByteArray(27)
        fun put(offset: Int, value: Int) {
            payload[offset] = ((value shr 8) and 0xFF).toByte()
            payload[offset + 1] = (value and 0xFF).toByte()
        }
        put(0, packRaw)
        put(2, currentRaw and 0xFFFF)
        put(4, residual)
        put(6, nominal)
        put(8, cycles)
        put(10, date)
        put(12, balanceLow)
        put(14, 0)
        put(16, protections)
        payload[18] = version.toByte()
        payload[19] = rsoc.toByte()
        payload[20] = fet.toByte()
        payload[21] = cellCount.toByte()
        payload[22] = 2
        put(23, ntc1)
        put(25, ntc2)
        return payload
    }

    fun mosfetMask(): MosfetMask = MosfetMask.fromDesired(chargeFetOn, dischargeFetOn)
}
