package com.sonic934.jbdbms.protocol

interface JbdTransport {
    val isConnected: Boolean
    suspend fun connect()
    suspend fun disconnect()
    suspend fun write(frame: ByteArray)
    fun setNotificationListener(listener: ((ByteArray) -> Unit)?)
}

data class PacketLogEntry(
    val timestampMs: Long,
    val direction: Direction,
    val hex: String,
    val summary: String,
) {
    enum class Direction { TX, RX, INFO }
}
