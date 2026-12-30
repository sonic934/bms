package com.sonic934.jbdbms.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.content.Context
import android.os.Build
import com.sonic934.jbdbms.protocol.JbdTransport
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import java.util.UUID

/**
 * BLE GATT транспорт JBD с сериализованной очередью операций.
 */
class GattTransport(
    context: Context,
    private val address: String,
) : JbdTransport {
    private val appContext = context.applicationContext
    private val adapter: BluetoothAdapter =
        (appContext.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter

    private val mutex = Mutex()
    private var gatt: BluetoothGatt? = null
    private var notifyChar: BluetoothGattCharacteristic? = null
    private var writeChar: BluetoothGattCharacteristic? = null
    private var listener: ((ByteArray) -> Unit)? = null
    private var negotiatedMtu: Int = 23

    override var isConnected: Boolean = false
        private set

    private var connectWaiter: CompletableDeferred<Unit>? = null
    private var servicesWaiter: CompletableDeferred<Unit>? = null
    private var mtuWaiter: CompletableDeferred<Int>? = null
    private var descriptorWaiter: CompletableDeferred<Unit>? = null
    private var writeWaiter: CompletableDeferred<Unit>? = null

    private val callback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                isConnected = true
                connectWaiter?.complete(Unit)
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                isConnected = false
                connectWaiter?.completeExceptionally(IllegalStateException("Соединение BLE разорвано ($status)"))
                failPending("Устройство отключилось")
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                servicesWaiter?.complete(Unit)
            } else {
                servicesWaiter?.completeExceptionally(IllegalStateException("Не удалось обнаружить службы GATT"))
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                negotiatedMtu = mtu
                mtuWaiter?.complete(mtu)
            } else {
                mtuWaiter?.complete(23)
            }
        }

        override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                descriptorWaiter?.complete(Unit)
            } else {
                descriptorWaiter?.completeExceptionally(IllegalStateException("Не удалось включить уведомления"))
            }
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                writeWaiter?.complete(Unit)
            } else {
                writeWaiter?.completeExceptionally(IllegalStateException("Ошибка записи BLE ($status)"))
            }
        }

        @Deprecated("Deprecated in Java")
        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            val value = characteristic.value ?: return
            listener?.invoke(value.copyOf())
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            listener?.invoke(value.copyOf())
        }
    }

    @SuppressLint("MissingPermission")
    override suspend fun connect() {
        mutex.withLock {
            disconnectLocked()
            val device = adapter.getRemoteDevice(address)
            connectWaiter = CompletableDeferred()
            gatt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                device.connectGatt(appContext, false, callback, BluetoothDevice.TRANSPORT_LE)
            } else {
                device.connectGatt(appContext, false, callback)
            }
            await("подключение", 12_000) { connectWaiter!!.await() }

            servicesWaiter = CompletableDeferred()
            if (gatt?.discoverServices() != true) {
                error("Не удалось запустить обнаружение служб")
            }
            await("обнаружение служб", 8_000) { servicesWaiter!!.await() }

            val service = gatt?.getService(SERVICE) ?: error("Служба FF00 не найдена. Это не модуль JBD?")
            notifyChar = service.getCharacteristic(NOTIFY) ?: error("Характеристика FF01 не найдена")
            writeChar = service.getCharacteristic(WRITE) ?: error("Характеристика FF02 не найдена")

            // Telink BLE-модули часто не отвечают на requestMtu и зависают.
            // Запрашиваем MTU коротко и при любой задержке продолжаем с 23.
            negotiatedMtu = 23
            mtuWaiter = CompletableDeferred()
            if (gatt?.requestMtu(185) == true) {
                try {
                    negotiatedMtu = withTimeout(700) { mtuWaiter!!.await() }.coerceAtLeast(23)
                } catch (_: Exception) {
                    negotiatedMtu = 23
                }
            }

            enableNotifications()
        }
    }

    @SuppressLint("MissingPermission")
    override suspend fun disconnect() {
        mutex.withLock { disconnectLocked() }
    }

    override suspend fun write(frame: ByteArray) {
        mutex.withLock {
            val characteristic = writeChar ?: error("Нет характеристики записи")
            // Для Telink и Xiaoxiang UART безопаснее всегда слать не больше 20 байт.
            val chunkSize = 20
            var offset = 0
            while (offset < frame.size) {
                val end = minOf(offset + chunkSize, frame.size)
                writeChunk(characteristic, frame.copyOfRange(offset, end))
                offset = end
                if (offset < frame.size) delay(15)
            }
        }
    }

    override fun setNotificationListener(listener: ((ByteArray) -> Unit)?) {
        this.listener = listener
    }

    @SuppressLint("MissingPermission")
    private suspend fun enableNotifications() {
        val gatt = gatt ?: error("GATT не создан")
        val characteristic = notifyChar ?: error("Нет характеристики уведомлений")
        if (!gatt.setCharacteristicNotification(characteristic, true)) {
            error("Не удалось подписаться на FF01")
        }
        val cccd = characteristic.getDescriptor(CCCD) ?: error("Дескриптор CCCD 0x2902 не найден")
        descriptorWaiter = CompletableDeferred()
        val value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        val ok = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeDescriptor(cccd, value) == BluetoothStatusCodes.SUCCESS
        } else {
            @Suppress("DEPRECATION")
            cccd.value = value
            @Suppress("DEPRECATION")
            gatt.writeDescriptor(cccd)
        }
        if (!ok) error("Не удалось записать CCCD")
        await("CCCD", 5_000) { descriptorWaiter!!.await() }
    }

    @SuppressLint("MissingPermission")
    private suspend fun writeChunk(characteristic: BluetoothGattCharacteristic, chunk: ByteArray) {
        val gatt = gatt ?: error("GATT не создан")
        val props = characteristic.properties
        val writeType = when {
            props and BluetoothGattCharacteristic.PROPERTY_WRITE != 0 ->
                BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE != 0 ->
                BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
            else -> BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        }
        characteristic.writeType = writeType
        var lastError: Exception? = null
        repeat(3) { attempt ->
            try {
                writeWaiter = CompletableDeferred()
                val started = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    gatt.writeCharacteristic(characteristic, chunk, writeType) == BluetoothStatusCodes.SUCCESS
                } else {
                    @Suppress("DEPRECATION")
                    characteristic.value = chunk
                    @Suppress("DEPRECATION")
                    gatt.writeCharacteristic(characteristic)
                }
                if (!started) error("Стек BLE отклонил запись")
                if (writeType == BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE) {
                    // Для Write Without Response колбэк всё равно обычно приходит; ждём коротко.
                    try {
                        withTimeout(800) { writeWaiter!!.await() }
                    } catch (_: TimeoutCancellationException) {
                        delay(20)
                    }
                } else {
                    await("запись", 3_000) { writeWaiter!!.await() }
                }
                return
            } catch (e: Exception) {
                lastError = e
                delay(80L * (attempt + 1))
            }
        }
        throw lastError ?: IllegalStateException("Не удалось записать кадр BLE")
    }

    @SuppressLint("MissingPermission")
    private fun disconnectLocked() {
        failPending("Отключение")
        try {
            gatt?.disconnect()
        } catch (_: Exception) {
        }
        try {
            gatt?.close()
        } catch (_: Exception) {
        }
        gatt = null
        notifyChar = null
        writeChar = null
        isConnected = false
    }

    private fun failPending(reason: String) {
        connectWaiter?.completeExceptionally(IllegalStateException(reason))
        servicesWaiter?.completeExceptionally(IllegalStateException(reason))
        mtuWaiter?.completeExceptionally(IllegalStateException(reason))
        descriptorWaiter?.completeExceptionally(IllegalStateException(reason))
        writeWaiter?.completeExceptionally(IllegalStateException(reason))
    }

    private suspend fun <T> await(label: String, timeoutMs: Long, block: suspend () -> T): T {
        return try {
            withTimeout(timeoutMs) { block() }
        } catch (e: TimeoutCancellationException) {
            throw IllegalStateException("Таймаут BLE: $label", e)
        }
    }

    companion object {
        val SERVICE: UUID = UUID.fromString("0000ff00-0000-1000-8000-00805f9b34fb")
        val NOTIFY: UUID = UUID.fromString("0000ff01-0000-1000-8000-00805f9b34fb")
        val WRITE: UUID = UUID.fromString("0000ff02-0000-1000-8000-00805f9b34fb")
        val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }
}
