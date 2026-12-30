package com.sonic934.jbdbms.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sonic934.jbdbms.ble.BlePermissions
import com.sonic934.jbdbms.ble.BleScanner
import com.sonic934.jbdbms.ble.GattTransport
import com.sonic934.jbdbms.ble.JbdClient
import com.sonic934.jbdbms.ble.ScannedDevice
import com.sonic934.jbdbms.data.AppPreferences
import com.sonic934.jbdbms.data.TelemetryRecorder
import com.sonic934.jbdbms.demo.DemoTransport
import com.sonic934.jbdbms.protocol.BasicInfo
import com.sonic934.jbdbms.protocol.CellVoltages
import com.sonic934.jbdbms.protocol.EepromCatalog
import com.sonic934.jbdbms.protocol.EepromDiff
import com.sonic934.jbdbms.protocol.EepromDiffItem
import com.sonic934.jbdbms.protocol.EepromJson
import com.sonic934.jbdbms.protocol.HardwareInfo
import com.sonic934.jbdbms.protocol.JbdTransport
import com.sonic934.jbdbms.protocol.MosfetMask
import com.sonic934.jbdbms.protocol.PacketLogEntry
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class BmsUiState(
    val connected: Boolean = false,
    val connecting: Boolean = false,
    val demoMode: Boolean = false,
    val deviceName: String = "",
    val deviceAddress: String = "",
    val scanning: Boolean = false,
    val devices: List<ScannedDevice> = emptyList(),
    val filterJbdOnly: Boolean = true,
    val autoReconnect: Boolean = true,
    val pollIntervalMs: Long = 1000L,
    val permissionsGranted: Boolean = false,
    val bluetoothEnabled: Boolean = false,
    val basicInfo: BasicInfo? = null,
    val cells: CellVoltages? = null,
    val hardware: HardwareInfo? = null,
    val error: String? = null,
    val status: String = "Нет соединения",
    val eepromOriginal: Map<Int, Int> = emptyMap(),
    val eepromEdited: Map<Int, Int> = emptyMap(),
    val eepromBusy: Boolean = false,
    val eepromProgress: Float = 0f,
    val eepromMessage: String = "",
    val packetLog: List<PacketLogEntry> = emptyList(),
    val recording: Boolean = false,
    val recordedRows: Int = 0,
    val darkThemeOverride: Boolean? = null,
    val lastCsvPath: String? = null,
)

class BmsViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = AppPreferences(application)
    private val scanner = BleScanner(application)
    private val recorder = TelemetryRecorder()

    private val _state = MutableStateFlow(
        BmsUiState(
            filterJbdOnly = prefs.filterJbdOnly,
            autoReconnect = prefs.autoReconnect,
            pollIntervalMs = prefs.pollIntervalMs,
            darkThemeOverride = prefs.darkTheme,
            permissionsGranted = BlePermissions.granted(application),
            bluetoothEnabled = scanner.bluetoothEnabled(),
        ),
    )
    val state: StateFlow<BmsUiState> = _state

    private var client: JbdClient? = null
    private var transport: JbdTransport? = null
    private var pollJob: Job? = null
    private var scanJob: Job? = null
    private var reconnectJob: Job? = null
    private var userDisconnected = false
    private var eepromSession = false

    init {
        viewModelScope.launch {
            scanner.devices.collect { list ->
                _state.update { it.copy(devices = list) }
            }
        }
        viewModelScope.launch {
            scanner.scanning.collect { scanning ->
                _state.update { it.copy(scanning = scanning) }
            }
        }
    }

    fun refreshPermissions() {
        val app = getApplication<Application>()
        _state.update {
            it.copy(
                permissionsGranted = BlePermissions.granted(app),
                bluetoothEnabled = scanner.bluetoothEnabled(),
            )
        }
    }

    fun setFilterJbdOnly(value: Boolean) {
        prefs.filterJbdOnly = value
        _state.update { it.copy(filterJbdOnly = value) }
    }

    fun setAutoReconnect(value: Boolean) {
        prefs.autoReconnect = value
        _state.update { it.copy(autoReconnect = value) }
    }

    fun setPollInterval(ms: Long) {
        prefs.pollIntervalMs = ms
        _state.update { it.copy(pollIntervalMs = ms) }
    }

    fun setDarkTheme(value: Boolean?) {
        prefs.darkTheme = value
        _state.update { it.copy(darkThemeOverride = value) }
    }

    fun startScan() {
        refreshPermissions()
        if (!_state.value.permissionsGranted) {
            _state.update { it.copy(error = "Нужны разрешения Bluetooth") }
            return
        }
        if (!scanner.bluetoothEnabled()) {
            _state.update { it.copy(error = "Включите Bluetooth", bluetoothEnabled = false) }
            return
        }
        scanner.start()
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            delay(12_000)
            scanner.stop()
        }
    }

    fun stopScan() {
        scanJob?.cancel()
        scanner.stop()
    }

    fun connectDemo() {
        viewModelScope.launch {
            connectInternal(
                transport = DemoTransport(),
                name = "Демо SP14S004 13S",
                address = "DEMO:SP14S004",
                demo = true,
            )
        }
    }

    fun connectDevice(device: ScannedDevice) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            connectInternal(
                transport = GattTransport(app, device.address),
                name = device.name,
                address = device.address,
                demo = false,
            )
        }
    }

    fun disconnect() {
        userDisconnected = true
        reconnectJob?.cancel()
        viewModelScope.launch { disconnectInternal("Отключено пользователем") }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    fun toggleCharge(enable: Boolean) {
        val info = _state.value.basicInfo ?: return
        setMosfets(chargeOn = enable, dischargeOn = info.fet.dischargeEnabled)
    }

    fun toggleDischarge(enable: Boolean) {
        val info = _state.value.basicInfo ?: return
        setMosfets(chargeOn = info.fet.chargeEnabled, dischargeOn = enable)
    }

    fun readEeprom() {
        viewModelScope.launch {
            val jbd = client ?: run {
                _state.update { it.copy(error = "Сначала подключитесь к BMS") }
                return@launch
            }
            pausePolling()
            eepromSession = true
            _state.update { it.copy(eepromBusy = true, eepromProgress = 0f, eepromMessage = "Вход в режим EEPROM…") }
            try {
                jbd.enterFactory()
                val values = linkedMapOf<Int, Int>()
                val order = EepromCatalog.readOrder
                order.forEachIndexed { index, address ->
                    _state.update {
                        it.copy(
                            eepromProgress = (index + 1f) / order.size,
                            eepromMessage = "Чтение регистра 0x%02X (%d/%d)".format(address, index + 1, order.size),
                        )
                    }
                    values[address] = jbd.readEepromRegister(address)
                }
                jbd.exitFactoryDiscard()
                _state.update {
                    it.copy(
                        eepromOriginal = values,
                        eepromEdited = values.toMap(),
                        eepromBusy = false,
                        eepromProgress = 1f,
                        eepromMessage = "Параметры прочитаны: ${values.size}",
                    )
                }
            } catch (e: Exception) {
                runCatching { jbd.exitFactoryDiscard() }
                _state.update {
                    it.copy(eepromBusy = false, error = e.message ?: "Ошибка чтения EEPROM", eepromMessage = "Ошибка чтения")
                }
            } finally {
                eepromSession = false
                resumePolling()
            }
        }
    }

    fun updateEepromField(address: Int, text: String): String? {
        val def = EepromCatalog.byAddress[address] ?: return "Неизвестный регистр"
        val parsed = EepromCatalog.parseEditorValue(def, text)
        return parsed.fold(
            onSuccess = { raw ->
                _state.update { it.copy(eepromEdited = it.eepromEdited + (address to raw)) }
                null
            },
            onFailure = { it.message },
        )
    }

    fun setEepromRaw(address: Int, raw: Int) {
        _state.update { it.copy(eepromEdited = it.eepromEdited + (address to (raw and 0xFFFF))) }
    }

    fun currentDiff(): List<EepromDiffItem> =
        EepromDiff.compute(_state.value.eepromOriginal, _state.value.eepromEdited)

    fun writeEepromChanges() {
        viewModelScope.launch {
            val jbd = client ?: return@launch
            val diff = currentDiff()
            if (diff.isEmpty()) {
                _state.update { it.copy(eepromMessage = "Изменений нет") }
                return@launch
            }
            pausePolling()
            eepromSession = true
            _state.update { it.copy(eepromBusy = true, eepromProgress = 0f, eepromMessage = "Запись EEPROM…") }
            try {
                jbd.enterFactory()
                diff.forEachIndexed { index, item ->
                    val raw = _state.value.eepromEdited[item.address] ?: return@forEachIndexed
                    _state.update {
                        it.copy(
                            eepromProgress = (index + 1f) / (diff.size + 2),
                            eepromMessage = "Запись 0x%02X %s".format(item.address, item.titleRu),
                        )
                    }
                    jbd.writeEepromRegister(item.address, raw)
                }
                jbd.exitFactorySave()
                _state.update { it.copy(eepromMessage = "Повторное чтение для проверки…") }
                jbd.enterFactory()
                val verified = linkedMapOf<Int, Int>()
                EepromCatalog.readOrder.forEach { address ->
                    verified[address] = jbd.readEepromRegister(address)
                }
                jbd.exitFactoryDiscard()
                val mismatches = diff.filter { verified[it.address] != _state.value.eepromEdited[it.address] }
                _state.update {
                    it.copy(
                        eepromOriginal = verified,
                        eepromEdited = verified.toMap(),
                        eepromBusy = false,
                        eepromProgress = 1f,
                        eepromMessage = if (mismatches.isEmpty()) {
                            "Запись подтверждена, параметры совпадают"
                        } else {
                            "Запись выполнена, но ${mismatches.size} регистров не совпали"
                        },
                        error = if (mismatches.isEmpty()) it.error else "Проверка EEPROM: есть расхождения",
                    )
                }
            } catch (e: Exception) {
                runCatching { jbd.exitFactoryDiscard() }
                _state.update {
                    it.copy(eepromBusy = false, error = e.message ?: "Ошибка записи EEPROM")
                }
            } finally {
                eepromSession = false
                resumePolling()
            }
        }
    }

    fun exportEepromJson(): String {
        val regs = _state.value.eepromEdited.ifEmpty { _state.value.eepromOriginal }
        val model = _state.value.hardware?.model ?: "SP14S004"
        return EepromJson.export(regs, model)
    }

    fun importEepromJson(text: String) {
        try {
            val imported = EepromJson.import(text)
            _state.update {
                val merged = it.eepromEdited.toMutableMap()
                merged.putAll(imported)
                it.copy(eepromEdited = merged, eepromMessage = "Импортировано регистров: ${imported.size}")
            }
        } catch (e: Exception) {
            _state.update { it.copy(error = e.message ?: "Ошибка импорта JSON") }
        }
    }

    fun startRecording() {
        recorder.start()
        _state.update { it.copy(recording = true, recordedRows = 0) }
    }

    fun stopRecording(): File? {
        recorder.stop()
        val file = File(getApplication<Application>().cacheDir, "jbd-telemetry.csv")
        recorder.writeTo(file)
        _state.update { it.copy(recording = false, recordedRows = recorder.rowCount(), lastCsvPath = file.absolutePath) }
        return file
    }

    fun clearLog() {
        _state.update { it.copy(packetLog = emptyList()) }
    }

    fun readUriText(uri: Uri): String {
        return getApplication<Application>().contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: ""
    }

    fun writeUriText(uri: Uri, text: String) {
        getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
            out.write(text.toByteArray(Charsets.UTF_8))
        }
    }

    private fun setMosfets(chargeOn: Boolean, dischargeOn: Boolean) {
        viewModelScope.launch {
            val jbd = client ?: return@launch
            try {
                pausePolling()
                jbd.setMosfet(MosfetMask.fromDesired(chargeOn, dischargeOn))
                delay(150)
                refreshTelemetry()
            } catch (e: Exception) {
                _state.update { it.copy(error = e.message ?: "Не удалось переключить MOSFET") }
            } finally {
                resumePolling()
            }
        }
    }

    private suspend fun connectInternal(
        transport: JbdTransport,
        name: String,
        address: String,
        demo: Boolean,
    ) {
        userDisconnected = false
        stopScan()
        disconnectInternal("Переподключение")
        _state.update {
            it.copy(
                connecting = true,
                demoMode = demo,
                deviceName = name,
                deviceAddress = address,
                status = "Подключение…",
                error = null,
            )
        }
        val jbd = JbdClient(transport) { entry ->
            _state.update { current ->
                current.copy(packetLog = (current.packetLog + entry).takeLast(400))
            }
        }
        try {
            jbd.connect()
            val hardware = runCatching { jbd.readHardware() }.getOrNull()
            this.transport = transport
            this.client = jbd
            if (!demo) prefs.lastAddress = address
            _state.update {
                it.copy(
                    connected = true,
                    connecting = false,
                    hardware = hardware,
                    status = "Подключено: $name",
                )
            }
            refreshTelemetry()
            startPolling()
        } catch (e: Exception) {
            runCatching { jbd.disconnect() }
            _state.update {
                it.copy(
                    connected = false,
                    connecting = false,
                    error = e.message ?: "Ошибка подключения",
                    status = "Ошибка подключения",
                )
            }
        }
    }

    private suspend fun disconnectInternal(status: String) {
        pollJob?.cancel()
        pollJob = null
        runCatching { client?.disconnect() }
        client = null
        transport = null
        _state.update {
            it.copy(
                connected = false,
                connecting = false,
                status = status,
                basicInfo = if (status.startsWith("Отключено")) null else it.basicInfo,
            )
        }
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            while (isActive) {
                if (!eepromSession && !_state.value.eepromBusy) {
                    try {
                        refreshTelemetry()
                    } catch (e: Exception) {
                        _state.update { it.copy(error = e.message ?: "Потеря телеметрии", status = "Связь потеряна") }
                        handleDrop()
                        break
                    }
                }
                delay(_state.value.pollIntervalMs)
            }
        }
    }

    private fun pausePolling() {
        eepromSession = true
    }

    private fun resumePolling() {
        eepromSession = false
    }

    private suspend fun refreshTelemetry() {
        val jbd = client ?: return
        val info = jbd.readBasicInfo()
        val cells = jbd.readCells(info.cellCount)
        recorder.append(info, cells)
        _state.update {
            it.copy(
                basicInfo = info,
                cells = cells,
                recordedRows = recorder.rowCount(),
                status = if (it.demoMode) "Демо-режим активен" else "Телеметрия обновлена",
            )
        }
    }

    private fun handleDrop() {
        val snapshot = _state.value
        viewModelScope.launch { disconnectInternal("Связь потеряна") }
        if (!userDisconnected && snapshot.autoReconnect && !snapshot.demoMode && snapshot.deviceAddress.isNotBlank()) {
            reconnectJob?.cancel()
            reconnectJob = viewModelScope.launch {
                delay(1500)
                val app = getApplication<Application>()
                connectInternal(
                    transport = GattTransport(app, snapshot.deviceAddress),
                    name = snapshot.deviceName,
                    address = snapshot.deviceAddress,
                    demo = false,
                )
            }
        } else if (!userDisconnected && snapshot.autoReconnect && snapshot.demoMode) {
            connectDemo()
        }
    }
}
