package com.sonic934.jbdbms.ble

import com.sonic934.jbdbms.protocol.BasicInfo
import com.sonic934.jbdbms.protocol.CellVoltages
import com.sonic934.jbdbms.protocol.EepromCatalog
import com.sonic934.jbdbms.protocol.EepromStrings
import com.sonic934.jbdbms.protocol.HardwareInfo
import com.sonic934.jbdbms.protocol.JbdFrameAssembler
import com.sonic934.jbdbms.protocol.JbdParser
import com.sonic934.jbdbms.protocol.JbdProtocol
import com.sonic934.jbdbms.protocol.JbdRxFrame
import com.sonic934.jbdbms.protocol.JbdTransport
import com.sonic934.jbdbms.protocol.MosfetMask
import com.sonic934.jbdbms.protocol.PacketLogEntry
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout

class JbdClient(
    private val transport: JbdTransport,
    private val onLog: (PacketLogEntry) -> Unit,
) {
    private val mutex = Mutex()
    private val assembler = JbdFrameAssembler()
    private var pending: CompletableDeferred<JbdRxFrame>? = null
    private var expectedRegister: Int? = null

    suspend fun connect() {
        assembler.reset()
        transport.setNotificationListener { chunk ->
            onLog(
                PacketLogEntry(
                    System.currentTimeMillis(),
                    PacketLogEntry.Direction.RX,
                    JbdProtocol.toHex(chunk),
                    "фрагмент ${chunk.size} байт",
                ),
            )
            val frames = assembler.push(chunk)
            for (frame in frames) {
                onLog(
                    PacketLogEntry(
                        System.currentTimeMillis(),
                        PacketLogEntry.Direction.RX,
                        JbdProtocol.toHex(frame.raw),
                        summarize(frame),
                    ),
                )
                val waiter = pending
                val expected = expectedRegister
                if (waiter != null && expected != null && frame.register == expected) {
                    waiter.complete(frame)
                }
            }
        }
        transport.connect()
        onLog(
            PacketLogEntry(
                System.currentTimeMillis(),
                PacketLogEntry.Direction.INFO,
                "",
                "Соединение установлено",
            ),
        )
    }

    suspend fun disconnect() {
        transport.setNotificationListener(null)
        transport.disconnect()
        pending?.cancel()
        pending = null
    }

    suspend fun readBasicInfo(): BasicInfo {
        val frame = transact(JbdProtocol.encodeRead(JbdProtocol.REG_BASIC_INFO), JbdProtocol.REG_BASIC_INFO)
        return JbdParser.parseBasicInfo(frame.payload)
    }

    suspend fun readCells(expected: Int?): CellVoltages {
        val frame = transact(JbdProtocol.encodeRead(JbdProtocol.REG_CELL_VOLTAGES), JbdProtocol.REG_CELL_VOLTAGES)
        return JbdParser.parseCellVoltages(frame.payload, expected)
    }

    suspend fun readHardware(): HardwareInfo {
        val frame = transact(JbdProtocol.encodeRead(JbdProtocol.REG_HARDWARE), JbdProtocol.REG_HARDWARE)
        return JbdParser.parseHardware(frame.payload)
    }

    suspend fun setMosfet(mask: MosfetMask) {
        transact(JbdProtocol.encodeMosfet(mask.value), JbdProtocol.REG_MOSFET)
    }

    suspend fun enterFactory() {
        transact(JbdProtocol.encodeEnterFactory(), JbdProtocol.REG_ENTER_FACTORY)
    }

    suspend fun exitFactorySave() {
        transact(JbdProtocol.encodeExitFactorySave(), JbdProtocol.REG_EXIT_FACTORY)
    }

    suspend fun exitFactoryDiscard() {
        transact(JbdProtocol.encodeExitFactoryDiscard(), JbdProtocol.REG_EXIT_FACTORY)
    }

    suspend fun readEepromRegister(address: Int): Int {
        val frame = transact(JbdProtocol.encodeRead(address), address)
        return EepromCatalog.decodeRegister(frame.payload)
    }

    suspend fun writeEepromRegister(address: Int, raw: Int) {
        transact(JbdProtocol.encodeWrite(address, EepromCatalog.encodeRegister(raw)), address)
    }

    suspend fun readStringRegister(address: Int): String {
        val frame = transact(JbdProtocol.encodeRead(address), address)
        return EepromStrings.decode(frame.payload)
    }

    suspend fun writeStringRegister(address: Int, value: String) {
        transact(JbdProtocol.encodeWrite(address, EepromStrings.encode(value)), address)
    }

    private suspend fun transact(request: ByteArray, register: Int): JbdRxFrame = mutex.withLock {
        var lastError: Exception? = null
        repeat(3) { attempt ->
            try {
                val waiter = CompletableDeferred<JbdRxFrame>()
                pending = waiter
                expectedRegister = register
                onLog(
                    PacketLogEntry(
                        System.currentTimeMillis(),
                        PacketLogEntry.Direction.TX,
                        JbdProtocol.toHex(request),
                        "рег. 0x%02X".format(register),
                    ),
                )
                transport.write(request)
                val response = withTimeout(2_500) { waiter.await() }
                pending = null
                expectedRegister = null
                if (!response.isOk) {
                    throw IllegalStateException("BMS вернула ошибку 0x%02X для регистра 0x%02X".format(response.status, register))
                }
                return@withLock response
            } catch (e: TimeoutCancellationException) {
                lastError = IllegalStateException("Нет ответа BMS на регистр 0x%02X".format(register), e)
            } catch (e: Exception) {
                lastError = e
            } finally {
                pending = null
                expectedRegister = null
            }
            kotlinx.coroutines.delay(120L * (attempt + 1))
        }
        throw lastError ?: IllegalStateException("Команда не выполнена")
    }

    private fun summarize(frame: JbdRxFrame): String {
        val status = if (frame.isOk) "OK" else "ERR 0x%02X".format(frame.status)
        return "рег. 0x%02X %s, %d байт".format(frame.register, status, frame.payload.size)
    }
}
