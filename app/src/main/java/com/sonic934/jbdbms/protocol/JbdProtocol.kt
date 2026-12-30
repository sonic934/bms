package com.sonic934.jbdbms.protocol

/**
 * Кадрирование протокола Jiabaida (JBD / Xiaoxiang).
 *
 * Запрос чтения:  DD A5 [reg] 00 [chk_hi] [chk_lo] 77
 * Запрос записи:  DD 5A [reg] [len] [data...] [chk_hi] [chk_lo] 77
 * Ответ BMS:      DD [reg] [status] [len] [data...] [chk_hi] [chk_lo] 77
 *
 * Контрольная сумма: 0x10000 − сумма байт начиная с индекса 2 до конца полезной нагрузки.
 */
object JbdProtocol {
    const val START: Int = 0xDD
    const val END: Int = 0x77
    const val CMD_READ: Int = 0xA5
    const val CMD_WRITE: Int = 0x5A
    const val STATUS_OK: Int = 0x00
    const val STATUS_ERROR: Int = 0x80

    const val REG_BASIC_INFO: Int = 0x03
    const val REG_CELL_VOLTAGES: Int = 0x04
    const val REG_HARDWARE: Int = 0x05
    const val REG_ENTER_FACTORY: Int = 0x00
    const val REG_EXIT_FACTORY: Int = 0x01
    const val REG_MOSFET: Int = 0xE1

    const val FACTORY_ENTER_HI: Int = 0x56
    const val FACTORY_ENTER_LO: Int = 0x78
    const val FACTORY_SAVE_HI: Int = 0x28
    const val FACTORY_SAVE_LO: Int = 0x28
    const val FACTORY_DISCARD_HI: Int = 0x00
    const val FACTORY_DISCARD_LO: Int = 0x00

    fun checksum(bytesFromIndex2: ByteArray, offset: Int = 0, length: Int = bytesFromIndex2.size): Int {
        var sum = 0
        val end = offset + length
        for (i in offset until end) {
            sum += bytesFromIndex2[i].toInt() and 0xFF
        }
        return (0x10000 - sum) and 0xFFFF
    }

    fun encodeRead(register: Int): ByteArray {
        val body = byteArrayOf(
            CMD_READ.toByte(),
            (register and 0xFF).toByte(),
            0x00,
        )
        return wrapTx(body)
    }

    fun encodeWrite(register: Int, payload: ByteArray): ByteArray {
        require(payload.size <= 255) { "Слишком длинная полезная нагрузка" }
        val body = ByteArray(3 + payload.size)
        body[0] = CMD_WRITE.toByte()
        body[1] = (register and 0xFF).toByte()
        body[2] = payload.size.toByte()
        payload.copyInto(body, 3)
        return wrapTx(body)
    }

    fun encodeEnterFactory(): ByteArray =
        encodeWrite(REG_ENTER_FACTORY, byteArrayOf(FACTORY_ENTER_HI.toByte(), FACTORY_ENTER_LO.toByte()))

    fun encodeExitFactorySave(): ByteArray =
        encodeWrite(REG_EXIT_FACTORY, byteArrayOf(FACTORY_SAVE_HI.toByte(), FACTORY_SAVE_LO.toByte()))

    fun encodeExitFactoryDiscard(): ByteArray =
        encodeWrite(REG_EXIT_FACTORY, byteArrayOf(FACTORY_DISCARD_HI.toByte(), FACTORY_DISCARD_LO.toByte()))

    fun encodeMosfet(mask: Int): ByteArray =
        encodeWrite(REG_MOSFET, byteArrayOf(0x00, (mask and 0xFF).toByte()))

    fun encodeResponse(register: Int, status: Int, payload: ByteArray): ByteArray {
        val frame = ByteArray(7 + payload.size)
        frame[0] = START.toByte()
        frame[1] = (register and 0xFF).toByte()
        frame[2] = (status and 0xFF).toByte()
        frame[3] = payload.size.toByte()
        payload.copyInto(frame, 4)
        val chk = checksum(frame, 2, 2 + payload.size)
        frame[4 + payload.size] = ((chk shr 8) and 0xFF).toByte()
        frame[5 + payload.size] = (chk and 0xFF).toByte()
        frame[6 + payload.size] = END.toByte()
        return frame
    }

    fun decodeTx(frame: ByteArray): JbdTxFrame {
        require(frame.size >= 7) { "Кадр слишком короткий" }
        require((frame[0].toInt() and 0xFF) == START) { "Нет стартового байта 0xDD" }
        require((frame.last().toInt() and 0xFF) == END) { "Нет конечного байта 0x77" }
        val command = frame[1].toInt() and 0xFF
        val register = frame[2].toInt() and 0xFF
        val length = frame[3].toInt() and 0xFF
        require(frame.size == 7 + length) { "Длина кадра не совпадает с полем длины" }
        val payload = frame.copyOfRange(4, 4 + length)
        val expected = checksum(frame, 2, 2 + length)
        val actual = ((frame[4 + length].toInt() and 0xFF) shl 8) or (frame[5 + length].toInt() and 0xFF)
        require(expected == actual) {
            "Неверная контрольная сумма TX: ожидалось 0x${expected.toString(16)}, получено 0x${actual.toString(16)}"
        }
        return JbdTxFrame(command, register, payload)
    }

    fun decodeRx(frame: ByteArray): JbdRxFrame {
        if (frame.size < 7) {
            throw JbdFrameException("Кадр слишком короткий: ${frame.size}")
        }
        if ((frame[0].toInt() and 0xFF) != START) {
            throw JbdFrameException("Нет стартового байта 0xDD")
        }
        if ((frame.last().toInt() and 0xFF) != END) {
            throw JbdFrameException("Нет конечного байта 0x77")
        }
        val register = frame[1].toInt() and 0xFF
        val status = frame[2].toInt() and 0xFF
        val length = frame[3].toInt() and 0xFF
        if (frame.size != 7 + length) {
            throw JbdFrameException("Длина кадра ${frame.size} не совпадает с полем длины $length")
        }
        val payload = frame.copyOfRange(4, 4 + length)
        val expected = checksum(frame, 2, 2 + length)
        val actual = ((frame[4 + length].toInt() and 0xFF) shl 8) or (frame[5 + length].toInt() and 0xFF)
        if (expected != actual) {
            throw JbdFrameException(
                "Неверная контрольная сумма: ожидалось 0x${expected.toString(16)}, получено 0x${actual.toString(16)}",
            )
        }
        return JbdRxFrame(register, status, payload, frame.copyOf())
    }

    fun toHex(data: ByteArray): String =
        data.joinToString(" ") { b -> "%02X".format(b.toInt() and 0xFF) }

    fun fromHex(hex: String): ByteArray {
        val clean = hex.replace(" ", "").replace("\n", "")
        require(clean.length % 2 == 0) { "Нечётная длина hex-строки" }
        return ByteArray(clean.length / 2) { i ->
            clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }

    private fun wrapTx(body: ByteArray): ByteArray {
        val frame = ByteArray(body.size + 4)
        frame[0] = START.toByte()
        body.copyInto(frame, 1)
        val chk = checksum(body, 1, body.size - 1)
        frame[frame.size - 3] = ((chk shr 8) and 0xFF).toByte()
        frame[frame.size - 2] = (chk and 0xFF).toByte()
        frame[frame.size - 1] = END.toByte()
        return frame
    }
}

data class JbdTxFrame(
    val command: Int,
    val register: Int,
    val payload: ByteArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is JbdTxFrame) return false
        return command == other.command && register == other.register && payload.contentEquals(other.payload)
    }

    override fun hashCode(): Int = 31 * (31 * command + register) + payload.contentHashCode()
}

data class JbdRxFrame(
    val register: Int,
    val status: Int,
    val payload: ByteArray,
    val raw: ByteArray,
) {
    val isOk: Boolean get() = status == JbdProtocol.STATUS_OK

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is JbdRxFrame) return false
        return register == other.register && status == other.status && payload.contentEquals(other.payload)
    }

    override fun hashCode(): Int = 31 * (31 * register + status) + payload.contentHashCode()
}

class JbdFrameException(message: String) : Exception(message)
