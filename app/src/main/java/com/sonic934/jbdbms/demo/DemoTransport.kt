package com.sonic934.jbdbms.demo

import com.sonic934.jbdbms.protocol.JbdTransport
import kotlinx.coroutines.delay

class DemoTransport(
    private val bms: DemoBms = DemoBms(),
    private val fragmentSize: Int = 20,
    private val latencyMs: Long = 40,
) : JbdTransport {
    override var isConnected: Boolean = false
        private set

    private var listener: ((ByteArray) -> Unit)? = null

    val simulator: DemoBms get() = bms

    override suspend fun connect() {
        delay(250)
        isConnected = true
    }

    override suspend fun disconnect() {
        isConnected = false
        listener = null
    }

    override suspend fun write(frame: ByteArray) {
        if (!isConnected) error("Демо-устройство не подключено")
        delay(latencyMs)
        val response = bms.handle(frame)
        var offset = 0
        while (offset < response.size) {
            val end = minOf(offset + fragmentSize, response.size)
            listener?.invoke(response.copyOfRange(offset, end))
            offset = end
            if (offset < response.size) delay(8)
        }
    }

    override fun setNotificationListener(listener: ((ByteArray) -> Unit)?) {
        this.listener = listener
    }
}
