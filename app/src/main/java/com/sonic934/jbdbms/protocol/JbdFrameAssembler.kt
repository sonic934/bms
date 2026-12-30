package com.sonic934.jbdbms.protocol

/**
 * Собирает кадры JBD из фрагментированных BLE-уведомлений.
 * Ищет стартовый байт 0xDD, читает длину, проверяет сумму и конечный байт 0x77.
 */
class JbdFrameAssembler(
    private val maxBuffer: Int = 512,
) {
    private val buffer = ArrayList<Byte>(128)

    fun reset() {
        buffer.clear()
    }

    fun push(chunk: ByteArray): List<JbdRxFrame> {
        for (b in chunk) {
            buffer.add(b)
        }
        if (buffer.size > maxBuffer) {
            val drop = buffer.size - maxBuffer
            repeat(drop) { buffer.removeAt(0) }
        }
        val frames = mutableListOf<JbdRxFrame>()
        while (true) {
            val frame = tryExtract() ?: break
            frames += frame
        }
        return frames
    }

    fun pendingSize(): Int = buffer.size

    private fun tryExtract(): JbdRxFrame? {
        while (buffer.isNotEmpty() && (buffer[0].toInt() and 0xFF) != JbdProtocol.START) {
            buffer.removeAt(0)
        }
        if (buffer.size < 4) return null
        val length = buffer[3].toInt() and 0xFF
        val frameSize = 7 + length
        if (frameSize > maxBuffer) {
            buffer.removeAt(0)
            return tryExtract()
        }
        if (buffer.size < frameSize) return null
        val raw = ByteArray(frameSize) { i -> buffer[i] }
        return try {
            val decoded = JbdProtocol.decodeRx(raw)
            repeat(frameSize) { buffer.removeAt(0) }
            decoded
        } catch (_: JbdFrameException) {
            buffer.removeAt(0)
            tryExtract()
        }
    }
}
