package com.sonic934.jbdbms.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

data class ScannedDevice(
    val name: String,
    val address: String,
    val rssi: Int,
    val looksLikeJbd: Boolean,
)

class BleScanner(context: Context) {
    private val appContext = context.applicationContext
    private val adapter: BluetoothAdapter? =
        (appContext.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter

    private val _devices = MutableStateFlow<List<ScannedDevice>>(emptyList())
    val devices: StateFlow<List<ScannedDevice>> = _devices

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning

    private val found = linkedMapOf<String, ScannedDevice>()

    private val callback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val name = result.scanRecord?.deviceName ?: device.name ?: "Без имени"
            val uuids = result.scanRecord?.serviceUuids.orEmpty()
            val looksLikeJbd = uuids.any { it.uuid == JBD_SERVICE } || isJbdName(name)
            val item = ScannedDevice(
                name = name,
                address = device.address,
                rssi = result.rssi,
                looksLikeJbd = looksLikeJbd,
            )
            found[item.address] = item
            _devices.value = found.values.sortedByDescending { it.rssi }
        }

        override fun onScanFailed(errorCode: Int) {
            _scanning.value = false
        }
    }

    fun bluetoothEnabled(): Boolean = adapter?.isEnabled == true

    @SuppressLint("MissingPermission")
    fun start() {
        val scanner = adapter?.bluetoothLeScanner
        if (scanner == null) {
            _scanning.value = false
            return
        }
        found.clear()
        _devices.value = emptyList()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        scanner.startScan(null, settings, callback)
        _scanning.value = true
    }

    @SuppressLint("MissingPermission")
    fun stop() {
        adapter?.bluetoothLeScanner?.stopScan(callback)
        _scanning.value = false
    }

    companion object {
        val JBD_SERVICE: UUID = UUID.fromString("0000ff00-0000-1000-8000-00805f9b34fb")
        fun isJbdName(name: String): Boolean {
            val n = name.lowercase()
            return listOf("jbd", "xiaoxiang", "sp14", "sp04", "bms", "jiabaida", "llit", "overkill")
                .any { n.contains(it) }
        }
    }
}
