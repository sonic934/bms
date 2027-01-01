package com.sonic934.jbdbms.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sonic934.jbdbms.alerts.AlertConfig
import com.sonic934.jbdbms.alerts.AlertEngine
import com.sonic934.jbdbms.analytics.BatteryMath
import com.sonic934.jbdbms.analytics.CellDivergenceAnalyzer
import com.sonic934.jbdbms.analytics.CellDivergenceCsv
import com.sonic934.jbdbms.analytics.CellSagEstimator
import com.sonic934.jbdbms.analytics.CellSnapshot
import com.sonic934.jbdbms.analytics.DemoDivergenceSeed
import com.sonic934.jbdbms.analytics.DivergenceReport
import com.sonic934.jbdbms.analytics.CellSessionStats
import com.sonic934.jbdbms.analytics.ChartBuffer
import com.sonic934.jbdbms.analytics.ChartSample
import com.sonic934.jbdbms.analytics.SessionStats
import com.sonic934.jbdbms.analytics.TripStats
import com.sonic934.jbdbms.ble.BlePermissions
import com.sonic934.jbdbms.ble.BleScanner
import com.sonic934.jbdbms.ble.GattTransport
import com.sonic934.jbdbms.ble.JbdClient
import com.sonic934.jbdbms.ble.ScannedDevice
import com.sonic934.jbdbms.data.AppPreferences
import com.sonic934.jbdbms.data.CellSnapshotStore
import com.sonic934.jbdbms.data.CellTelemetryHub
import com.sonic934.jbdbms.data.EepromProfile
import com.sonic934.jbdbms.data.LiveCellTelemetry
import com.sonic934.jbdbms.data.EepromProfileStore
import com.sonic934.jbdbms.data.EventHistoryStore
import com.sonic934.jbdbms.data.GpsTracker
import com.sonic934.jbdbms.data.HistoryEvent
import com.sonic934.jbdbms.data.SavedBmsDevice
import com.sonic934.jbdbms.data.SavedDeviceStore
import com.sonic934.jbdbms.data.TelemetryRecorder
import com.sonic934.jbdbms.demo.DemoTransport
import com.sonic934.jbdbms.ota.GithubRelease
import com.sonic934.jbdbms.ota.OtaUpdater
import com.sonic934.jbdbms.pdf.DiagnosticPdf
import com.sonic934.jbdbms.protocol.BasicInfo
import com.sonic934.jbdbms.protocol.CellVoltages
import com.sonic934.jbdbms.protocol.EepromCatalog
import com.sonic934.jbdbms.protocol.EepromDiff
import com.sonic934.jbdbms.protocol.EepromDiffItem
import com.sonic934.jbdbms.protocol.EepromJson
import com.sonic934.jbdbms.protocol.EepromPresets
import com.sonic934.jbdbms.protocol.EepromStrings
import com.sonic934.jbdbms.protocol.HardwareInfo
import com.sonic934.jbdbms.protocol.JbdTransport
import com.sonic934.jbdbms.protocol.MosfetMask
import com.sonic934.jbdbms.protocol.PacketLogEntry
import com.sonic934.jbdbms.service.BmsForegroundService
import com.sonic934.jbdbms.trip.GpsDriveStatus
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
    val savedDevices: List<SavedBmsDevice> = emptyList(),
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
    val btNameOriginal: String = "",
    val btNameEdited: String = "",
    val barcodeOriginal: String = "",
    val barcodeEdited: String = "",
    val profiles: List<EepromProfile> = emptyList(),
    val packetLog: List<PacketLogEntry> = emptyList(),
    val recording: Boolean = false,
    val recordedRows: Int = 0,
    val darkThemeOverride: Boolean? = true,
    val lastCsvPath: String? = null,
    val lastPdfPath: String? = null,
    val session: SessionStats = SessionStats(),
    val chartSamples: List<ChartSample> = emptyList(),
    val chartWindowMs: Long = 60_000L,
    val cellSession: CellSessionStats? = null,
    val trip: TripStats = TripStats(),
    val speedKmh: Double = 0.0,
    val gpsStatus: GpsDriveStatus = GpsDriveStatus.idle(),
    val remainingWh: Double = 0.0,
    val timeToEmpty: String = "—",
    val timeToFull: String = "—",
    val history: List<HistoryEvent> = emptyList(),
    val alertConfig: AlertConfig = AlertConfig(),
    val backgroundService: Boolean = false,
    val githubToken: String = "",
    val autoCheckUpdates: Boolean = true,
    val otaBusy: Boolean = false,
    val otaProgress: Float = 0f,
    val otaMessage: String = "",
    val availableRelease: GithubRelease? = null,
    val showUpdateDialog: Boolean = false,
    val appVersion: String = "2.2.2",
    val notice: String? = null,
    val pendingInstallApk: String? = null,
    val showInstallPermissionDialog: Boolean = false,
    val selectedProtectionTs: Long? = null,
    val customDeltaDraft: String = "",
    val driveMode: Boolean = false,
    val speedScale: Int = 60,
    val keepScreenOn: Boolean = false,
    val autoConnectLast: Boolean = true,
    val reconnectBanner: Boolean = false,
    val totalDistanceKm: Double = 0.0,
    val trackPoints: Int = 0,
    val tracks: List<com.sonic934.jbdbms.trip.SavedTrack> = emptyList(),
    val selectedTrack: com.sonic934.jbdbms.trip.SavedTrack? = null,
    val protections: List<com.sonic934.jbdbms.history.ProtectionSnapshot> = emptyList(),
    val capacity: com.sonic934.jbdbms.capacity.CapacityTestState = com.sonic934.jbdbms.capacity.CapacityTestState(),
    val capacityHistory: List<com.sonic934.jbdbms.capacity.CapacityTestResult> = emptyList(),
    val reportCustomer: String = "",
    val reportNote: String = "",
    val reportComment: String = "",
    val selectedCell: Int? = null,
    val showAllNtc: Boolean = false,
    val historyTab: Int = 0,
    val divergenceSamples: List<CellSnapshot> = emptyList(),
    val divergenceReport: DivergenceReport = CellDivergenceAnalyzer.analyze(emptyList()),
    val mapDark: Boolean = true,
    val routeColorByPower: Boolean = false,
)

class BmsViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = AppPreferences(application)
    private val scanner = BleScanner(application)
    private val recorder = TelemetryRecorder()
    private val deviceStore = SavedDeviceStore(application)
    private val profileStore = EepromProfileStore(application)
    private val historyStore = EventHistoryStore(application)
    private val gps = GpsTracker(application)
    private val ota = OtaUpdater(application)
    private val alerts = AlertEngine()
    private val charts = ChartBuffer()
    private val trackStore = com.sonic934.jbdbms.data.TrackStore(application)
    private val protectionStore = com.sonic934.jbdbms.data.ProtectionStore(application)
    private val capacityStore = com.sonic934.jbdbms.data.CapacityStore(application)
    private val cellSnapshotStore = CellSnapshotStore(application)
    private val protectionTracker = com.sonic934.jbdbms.history.ProtectionJournalTracker()
    private val liveTrack = mutableListOf<com.sonic934.jbdbms.trip.TrackPoint>()
    private var tripStartedAt = 0L
    private var filteredSpeed = 0.0

    private val _state = MutableStateFlow(
        BmsUiState(
            filterJbdOnly = prefs.filterJbdOnly,
            autoReconnect = prefs.autoReconnect,
            pollIntervalMs = prefs.pollIntervalMs,
            darkThemeOverride = prefs.darkTheme ?: true,
            permissionsGranted = BlePermissions.granted(application),
            bluetoothEnabled = scanner.bluetoothEnabled(),
            savedDevices = deviceStore.all(),
            profiles = profileStore.all(),
            history = historyStore.all().reversed(),
            alertConfig = prefs.alertConfig,
            backgroundService = prefs.backgroundService,
            githubToken = prefs.githubToken,
            autoCheckUpdates = prefs.autoCheckUpdates,
            session = SessionStats().reset(),
            tracks = trackStore.all(),
            protections = protectionStore.all(),
            capacityHistory = capacityStore.all(),
            totalDistanceKm = trackStore.totalDistanceKm(),
            keepScreenOn = prefs.keepScreenOn,
            autoConnectLast = prefs.autoConnectLast,
            speedScale = prefs.speedScale,
            appVersion = currentVersionName(),
            divergenceSamples = emptyList(),
            divergenceReport = CellDivergenceAnalyzer.analyze(emptyList()),
        ),
    )
    val state: StateFlow<BmsUiState> = _state

    private var client: JbdClient? = null
    private var transport: JbdTransport? = null
    private var demoTransport: DemoTransport? = null
    private var pollJob: Job? = null
    private var scanJob: Job? = null
    private var reconnectJob: Job? = null
    private var userDisconnected = false
    private var eepromSession = false
    private var lastSampleMs = 0L
    private var prevCells: IntArray? = null
    private var prevCurrent: Double? = null
    private var autoConnectDone = false

    init {
        viewModelScope.launch { scanner.devices.collect { list -> _state.update { it.copy(devices = list) } } }
        viewModelScope.launch { scanner.scanning.collect { scanning -> _state.update { it.copy(scanning = scanning) } } }
        gps.onUpdate = { tracker ->
            if (!_state.value.demoMode) {
                _state.update {
                    it.copy(
                        speedKmh = if (tracker.status.hasFix) tracker.speedKmh else 0.0,
                        gpsStatus = tracker.status,
                    )
                }
            }
        }
        if (prefs.autoCheckUpdates) checkUpdates(manual = false)
        maybeAutoConnect()
    }

    fun refreshPermissions() {
        val app = getApplication<Application>()
        _state.update {
            it.copy(
                permissionsGranted = BlePermissions.granted(app),
                bluetoothEnabled = scanner.bluetoothEnabled(),
            )
        }
        maybeAutoConnect()
        resumePendingInstall()
        syncGps()
    }

    fun onResumeFromInstaller() {
        resumePendingInstall()
    }

    private fun maybeAutoConnect() {
        if (autoConnectDone) return
        if (_state.value.connected || _state.value.connecting) return
        if (!prefs.autoConnectLast) return
        if (!_state.value.permissionsGranted) return
        val address = prefs.lastAddress ?: return
        if (address.isBlank()) return
        autoConnectDone = true
        connectDevice(ScannedDevice("Последняя BMS", address, 0, true))
    }

    fun setSpeedScale(scale: Int) {
        val next = when (scale) { 60, 120, 180 -> scale; else -> 60 }
        prefs.speedScale = next
        _state.update { it.copy(speedScale = next, notice = "Шкала скорости: $next км/ч") }
    }

    fun setFilterJbdOnly(value: Boolean) { prefs.filterJbdOnly = value; _state.update { it.copy(filterJbdOnly = value) } }
    fun setAutoReconnect(value: Boolean) { prefs.autoReconnect = value; _state.update { it.copy(autoReconnect = value) } }
    fun setPollInterval(ms: Long) { prefs.pollIntervalMs = ms; _state.update { it.copy(pollIntervalMs = ms) } }
    fun setDarkTheme(value: Boolean?) { prefs.darkTheme = value; _state.update { it.copy(darkThemeOverride = value ?: true) } }
    fun setChartWindow(ms: Long) { _state.update { it.copy(chartWindowMs = ms, chartSamples = charts.window(ms)) } }
    fun setGithubToken(value: String) {
        prefs.githubToken = value
        _state.update { it.copy(githubToken = value, notice = "GitHub token сохранён") }
    }
    fun setAutoCheckUpdates(value: Boolean) { prefs.autoCheckUpdates = value; _state.update { it.copy(autoCheckUpdates = value) } }
    fun setAlertConfig(config: AlertConfig) { prefs.alertConfig = config; _state.update { it.copy(alertConfig = config) } }

    fun setBackgroundService(enabled: Boolean) {
        prefs.backgroundService = enabled
        _state.update { it.copy(backgroundService = enabled) }
        val app = getApplication<Application>()
        if (enabled && _state.value.connected) {
            BmsForegroundService.start(app, liveNotificationText(), location = _state.value.trip.running)
        }
        if (!enabled && !_state.value.trip.running) BmsForegroundService.stop(app)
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

    fun stopScan() { scanJob?.cancel(); scanner.stop() }

    fun connectDemo() {
        viewModelScope.launch {
            val demo = DemoTransport()
            demoTransport = demo
            connectInternal(demo, "Демо SP14S004 13S", "DEMO:SP14S004", true)
        }
    }

    fun connectDevice(device: ScannedDevice) {
        viewModelScope.launch {
            demoTransport = null
            connectInternal(GattTransport(getApplication(), device.address), device.name, device.address, false)
        }
    }

    fun connectSaved(device: SavedBmsDevice) {
        connectDevice(ScannedDevice(device.customName.ifBlank { device.bleName }, device.address, 0, true))
    }

    fun renameSaved(address: String, name: String) {
        deviceStore.rename(address, name)
        _state.update { it.copy(savedDevices = deviceStore.all()) }
    }

    fun forgetSaved(address: String) {
        deviceStore.remove(address)
        _state.update { it.copy(savedDevices = deviceStore.all()) }
    }

    fun disconnect() {
        userDisconnected = true
        reconnectJob?.cancel()
        viewModelScope.launch { disconnectInternal("Отключено пользователем") }
    }

    fun clearError() { _state.update { it.copy(error = null) } }
    fun clearNotice() { _state.update { it.copy(notice = null) } }
    fun dismissUpdate() { _state.update { it.copy(showUpdateDialog = false) } }
    fun dismissInstallPermission() { _state.update { it.copy(showInstallPermissionDialog = false) } }

    fun showNeedConnection(action: String) {
        _state.update {
            it.copy(error = "$action: нет связи с BMS. Подключитесь или включите демо-режим.")
        }
    }

    fun showUserError(message: String) {
        _state.update { it.copy(error = message) }
    }

    fun showNotice(message: String) {
        _state.update { it.copy(notice = message) }
    }

    fun toggleCharge(enable: Boolean) {
        if (!ensureConnected("Переключение зарядки")) return
        val info = _state.value.basicInfo ?: run {
            showNeedConnection("Переключение зарядки")
            return
        }
        setMosfets(chargeOn = enable, dischargeOn = info.fet.dischargeEnabled)
    }

    fun toggleDischarge(enable: Boolean) {
        if (!ensureConnected("Переключение нагрузки")) return
        val info = _state.value.basicInfo ?: run {
            showNeedConnection("Переключение нагрузки")
            return
        }
        setMosfets(chargeOn = info.fet.chargeEnabled, dischargeOn = enable)
    }

    private fun ensureConnected(action: String): Boolean {
        if (_state.value.connected && client != null) return true
        showNeedConnection(action)
        return false
    }

    fun resetSession() {
        charts.clear()
        prevCells = null
        prevCurrent = null
        _state.update { it.copy(session = SessionStats().reset(), cellSession = null, chartSamples = emptyList()) }
        logEvent("session", "Счётчик сессии сброшен")
    }

    fun setDriveMode(enabled: Boolean) {
        _state.update { it.copy(driveMode = enabled) }
        syncGps()
    }
    fun cycleSpeedScale() {
        val next = when (_state.value.speedScale) { 60 -> 120; 120 -> 180; else -> 60 }
        prefs.speedScale = next
        _state.update { it.copy(speedScale = next) }
    }
    fun setKeepScreenOn(value: Boolean) { prefs.keepScreenOn = value; _state.update { it.copy(keepScreenOn = value) } }
    fun setAutoConnectLast(value: Boolean) { prefs.autoConnectLast = value; _state.update { it.copy(autoConnectLast = value) } }
    fun setHistoryTab(index: Int) { _state.update { it.copy(historyTab = index) } }
    fun selectCell(index: Int?) { _state.update { it.copy(selectedCell = index) } }
    fun toggleNtcDetails() { _state.update { it.copy(showAllNtc = !it.showAllNtc) } }
    fun setMapDark(value: Boolean) { _state.update { it.copy(mapDark = value) } }
    fun setRouteColorByPower(value: Boolean) { _state.update { it.copy(routeColorByPower = value) } }
    fun selectTrack(track: com.sonic934.jbdbms.trip.SavedTrack?) { _state.update { it.copy(selectedTrack = track) } }
    fun selectProtection(timestampMs: Long?) { _state.update { it.copy(selectedProtectionTs = timestampMs) } }
    fun deleteTrack(id: String) {
        trackStore.delete(id)
        _state.update {
            it.copy(
                tracks = trackStore.all(),
                selectedTrack = if (it.selectedTrack?.id == id) null else it.selectedTrack,
                totalDistanceKm = trackStore.totalDistanceKm(),
                notice = "Трек удалён",
            )
        }
    }

    fun switchSavedDevice(delta: Int): Boolean {
        val saved = _state.value.savedDevices
        if (saved.size < 2) return false
        val current = saved.indexOfFirst { it.address == _state.value.deviceAddress }
        val idx = if (current < 0) {
            if (delta >= 0) 0 else saved.lastIndex
        } else {
            (current + delta).mod(saved.size)
        }
        connectSaved(saved[idx])
        _state.update { it.copy(notice = "Переключение на ${saved[idx].customName.ifBlank { saved[idx].bleName }}") }
        return true
    }
    fun setReportCustomer(value: String) { _state.update { it.copy(reportCustomer = value) } }
    fun setReportNote(value: String) { _state.update { it.copy(reportNote = value) } }
    fun setReportComment(value: String) { _state.update { it.copy(reportComment = value) } }

    fun startTrip() {
        if (!_state.value.demoMode && !gps.hasPermission()) {
            _state.update { it.copy(error = "Для записи трека нужно разрешение на геолокацию. Разрешите доступ и нажмите «Старт трека» ещё раз.") }
            syncGps()
            return
        }
        liveTrack.clear()
        tripStartedAt = System.currentTimeMillis()
        _state.update { it.copy(trip = it.trip.copy(running = true), trackPoints = 0, driveMode = true, notice = "Запись трека начата") }
        syncGps()
        if (!_state.value.demoMode) {
            BmsForegroundService.start(getApplication(), liveNotificationText(), location = true)
        }
        logEvent("trip", "Поездка начата")
    }

    fun pauseTrip() { _state.update { it.copy(trip = it.trip.copy(running = false)) } }

    fun stopAndSaveTrip() {
        val trip = _state.value.trip
        val ended = System.currentTimeMillis()
        val duration = ((ended - tripStartedAt) / 1000L).coerceAtLeast(1)
        val saved = com.sonic934.jbdbms.trip.SavedTrack(
            id = "trip-$ended",
            startedAtMs = tripStartedAt,
            endedAtMs = ended,
            distanceKm = trip.distanceKm,
            avgSpeedKmh = trip.avgSpeedKmh,
            maxSpeedKmh = trip.maxSpeedKmh,
            durationSec = duration,
            whPerKm = trip.whPerKm,
            ahPerKm = if (trip.distanceKm > 0.02) (_state.value.session.dischargedAh / trip.distanceKm) else 0.0,
            points = liveTrack.toList(),
        )
        if (saved.points.isNotEmpty() || saved.distanceKm > 0.01) {
            trackStore.save(saved)
            _state.update { it.copy(notice = "Трек сохранён: %.2f км".format(saved.distanceKm)) }
        } else {
            _state.update { it.copy(notice = "Поездка остановлена. Точек GPS мало — трек не сохранён.") }
        }
        _state.update {
            it.copy(
                trip = it.trip.copy(running = false),
                tracks = trackStore.all(),
                totalDistanceKm = trackStore.totalDistanceKm(),
            )
        }
        syncGps()
        syncForegroundService()
        logEvent("trip", "Трек сохранён: %.2f км".format(saved.distanceKm))
    }

    fun resetTrip() {
        liveTrack.clear()
        _state.update { it.copy(trip = TripStats(), trackPoints = 0, notice = "Поездка сброшена") }
        syncGps()
        syncForegroundService()
    }

    fun exportTrackGpx(track: com.sonic934.jbdbms.trip.SavedTrack): File {
        val file = File(getApplication<Application>().cacheDir, "${track.id}.gpx")
        file.writeText(com.sonic934.jbdbms.trip.GpxExport.toGpx(track))
        return file
    }

    fun startCapacityTest() {
        if (!ensureConnected("Замер ёмкости")) return
        val soc = _state.value.basicInfo?.rsocPercent ?: 0
        _state.update {
            it.copy(
                capacity = com.sonic934.jbdbms.capacity.CapacityTestState(running = true, startedAtMs = System.currentTimeMillis(), startSoc = soc),
                notice = "Замер ёмкости запущен. Разряжайте батарею.",
            )
        }
    }

    fun resetCapacityTest() {
        if (_state.value.capacity.running) stopCapacityTest("сброшено")
        _state.update {
            it.copy(
                capacity = com.sonic934.jbdbms.capacity.CapacityTestState(),
                notice = "Счётчик замера сброшен",
            )
        }
    }

    fun stopCapacityTest(reason: String = "остановлено вручную") {
        val cap = _state.value.capacity
        if (!cap.running) return
        val nominal = _state.value.basicInfo?.nominalCapacityAh ?: 0.0
        val result = com.sonic934.jbdbms.capacity.CapacityTestResult(
            timestampMs = System.currentTimeMillis(),
            dischargedAh = cap.dischargedAh,
            dischargedWh = cap.dischargedWh,
            nominalAh = nominal,
            sohPercent = cap.sohPercent(nominal),
            reason = reason,
        )
        capacityStore.add(result)
        _state.update {
            it.copy(
                capacity = cap.copy(running = false),
                capacityHistory = capacityStore.all(),
                notice = "Замер сохранён: %.3f А·ч, SoH %.1f%%".format(result.dischargedAh, result.sohPercent),
            )
        }
    }

    fun clearProtections() {
        protectionStore.clear()
        _state.update { it.copy(protections = emptyList(), selectedProtectionTs = null, notice = "Журнал защит очищен") }
    }

    fun exportProtections(): String = protectionStore.exportText()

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
                            eepromProgress = (index + 1f) / (order.size + 2),
                            eepromMessage = "Чтение регистра 0x%02X (%d/%d)".format(address, index + 1, order.size),
                        )
                    }
                    values[address] = jbd.readEepromRegister(address)
                }
                val bt = runCatching { jbd.readStringRegister(EepromStrings.REG_BT_NAME) }.getOrDefault("")
                val barcode = runCatching { jbd.readStringRegister(EepromStrings.REG_BARCODE) }.getOrDefault("")
                jbd.exitFactoryDiscard()
                _state.update {
                    it.copy(
                        eepromOriginal = values,
                        eepromEdited = values.toMap(),
                        btNameOriginal = bt,
                        btNameEdited = bt,
                        barcodeOriginal = barcode,
                        barcodeEdited = barcode,
                        eepromBusy = false,
                        eepromProgress = 1f,
                        eepromMessage = "Параметры прочитаны: ${values.size}",
                    )
                }
            } catch (e: Exception) {
                runCatching { jbd.exitFactoryDiscard() }
                _state.update { it.copy(eepromBusy = false, error = e.message ?: "Ошибка чтения EEPROM", eepromMessage = "Ошибка чтения") }
            } finally {
                eepromSession = false
                resumePolling()
            }
        }
    }

    fun updateEepromField(address: Int, text: String): String? {
        val def = EepromCatalog.byAddress[address] ?: return "Неизвестный регистр"
        return EepromCatalog.parseEditorValue(def, text).fold(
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

    fun setBtName(value: String) { _state.update { it.copy(btNameEdited = value) } }
    fun setBarcode(value: String) { _state.update { it.copy(barcodeEdited = value) } }

    fun applyPreset(id: String) {
        val preset = EepromPresets.byId(id) ?: return
        val base = _state.value.eepromEdited.ifEmpty { _state.value.eepromOriginal }
        if (base.isEmpty()) {
            _state.update { it.copy(error = "Сначала прочитайте EEPROM или импортируйте JSON") }
            return
        }
        _state.update {
            it.copy(
                eepromEdited = EepromPresets.applyTo(base, preset),
                eepromMessage = "Пресет «${preset.titleRu}» подставлен. Проверьте diff перед записью.",
            )
        }
    }

    fun saveProfile(name: String) {
        if (name.isBlank()) {
            _state.update { it.copy(error = "Введите имя профиля") }
            return
        }
        if (_state.value.eepromEdited.isEmpty()) {
            _state.update { it.copy(error = "Сначала прочитайте EEPROM или импортируйте JSON") }
            return
        }
        profileStore.save(
            EepromProfile(
                name = name.trim(),
                savedAtMs = System.currentTimeMillis(),
                registers = _state.value.eepromEdited,
                btName = _state.value.btNameEdited,
                barcode = _state.value.barcodeEdited,
            ),
        )
        _state.update { it.copy(profiles = profileStore.all(), eepromMessage = "Профиль «$name» сохранён") }
    }

    fun loadProfile(name: String) {
        val profile = profileStore.all().find { it.name == name } ?: return
        _state.update {
            val merged = it.eepromEdited.toMutableMap()
            merged.putAll(profile.registers)
            it.copy(
                eepromEdited = merged,
                btNameEdited = profile.btName.ifBlank { it.btNameEdited },
                barcodeEdited = profile.barcode.ifBlank { it.barcodeEdited },
                eepromMessage = "Профиль «$name» загружен в редактор",
            )
        }
    }

    fun deleteProfile(name: String) {
        profileStore.delete(name)
        _state.update { it.copy(profiles = profileStore.all()) }
    }

    fun currentDiff(): List<EepromDiffItem> {
        val numeric = EepromDiff.compute(_state.value.eepromOriginal, _state.value.eepromEdited).toMutableList()
        if (_state.value.btNameEdited != _state.value.btNameOriginal) {
            numeric += EepromDiffItem(0xA1, "Имя Bluetooth", _state.value.btNameOriginal, _state.value.btNameEdited, "")
        }
        if (_state.value.barcodeEdited != _state.value.barcodeOriginal) {
            numeric += EepromDiffItem(0xA2, "Штрихкод", _state.value.barcodeOriginal, _state.value.barcodeEdited, "")
        }
        return numeric
    }

    fun writeEepromChanges() {
        viewModelScope.launch {
            val jbd = client ?: run {
                showNeedConnection("Запись EEPROM")
                return@launch
            }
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
                    _state.update {
                        it.copy(
                            eepromProgress = (index + 1f) / (diff.size + 2),
                            eepromMessage = "Запись 0x%02X %s".format(item.address, item.titleRu),
                        )
                    }
                    when (item.address) {
                        0xA1 -> jbd.writeStringRegister(0xA1, _state.value.btNameEdited)
                        0xA2 -> jbd.writeStringRegister(0xA2, _state.value.barcodeEdited)
                        else -> {
                            val raw = _state.value.eepromEdited[item.address] ?: return@forEachIndexed
                            jbd.writeEepromRegister(item.address, raw)
                        }
                    }
                }
                jbd.exitFactorySave()
                _state.update { it.copy(eepromMessage = "Повторное чтение для проверки…") }
                jbd.enterFactory()
                val verified = linkedMapOf<Int, Int>()
                EepromCatalog.readOrder.forEach { address -> verified[address] = jbd.readEepromRegister(address) }
                val bt = runCatching { jbd.readStringRegister(0xA1) }.getOrDefault(_state.value.btNameEdited)
                val barcode = runCatching { jbd.readStringRegister(0xA2) }.getOrDefault(_state.value.barcodeEdited)
                jbd.exitFactoryDiscard()
                val mismatches = diff.filter {
                    when (it.address) {
                        0xA1 -> bt != _state.value.btNameEdited
                        0xA2 -> barcode != _state.value.barcodeEdited
                        else -> verified[it.address] != _state.value.eepromEdited[it.address]
                    }
                }
                _state.update {
                    it.copy(
                        eepromOriginal = verified,
                        eepromEdited = verified.toMap(),
                        btNameOriginal = bt,
                        btNameEdited = bt,
                        barcodeOriginal = barcode,
                        barcodeEdited = barcode,
                        eepromBusy = false,
                        eepromProgress = 1f,
                        eepromMessage = if (mismatches.isEmpty()) "Запись подтверждена, параметры совпадают"
                        else "Запись выполнена, но ${mismatches.size} регистров не совпали",
                        error = if (mismatches.isEmpty()) it.error else "Проверка EEPROM: есть расхождения",
                    )
                }
                logEvent("eeprom", "EEPROM записан, изменений: ${diff.size}")
            } catch (e: Exception) {
                runCatching { jbd.exitFactoryDiscard() }
                _state.update { it.copy(eepromBusy = false, error = e.message ?: "Ошибка записи EEPROM") }
            } finally {
                eepromSession = false
                resumePolling()
            }
        }
    }

    fun exportEepromJson(): String {
        val regs = _state.value.eepromEdited.ifEmpty { _state.value.eepromOriginal }
        return EepromJson.export(regs, _state.value.hardware?.model ?: "SP14S004")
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
        if (!ensureConnected("Запись CSV")) return
        recorder.start()
        _state.update { it.copy(recording = true, recordedRows = 0, notice = "Запись CSV начата") }
    }

    fun packetLogText(): String = _state.value.packetLog.joinToString("\n") { entry ->
        val dir = when (entry.direction) {
            com.sonic934.jbdbms.protocol.PacketLogEntry.Direction.TX -> "TX"
            com.sonic934.jbdbms.protocol.PacketLogEntry.Direction.RX -> "RX"
            com.sonic934.jbdbms.protocol.PacketLogEntry.Direction.INFO -> "INF"
        }
        "${entry.timestampMs} $dir ${entry.summary} ${entry.hex}".trim()
    }

    fun stopRecording(): File? {
        recorder.stop()
        val file = File(getApplication<Application>().cacheDir, "jbd-telemetry.csv")
        recorder.writeTo(file)
        _state.update { it.copy(recording = false, recordedRows = recorder.rowCount(), lastCsvPath = file.absolutePath) }
        return file
    }

    fun exportPdf(): File {
        val file = File(getApplication<Application>().cacheDir, "jbd-diagnostic.pdf")
        DiagnosticPdf.write(
            file = file,
            hardware = _state.value.hardware,
            info = _state.value.basicInfo,
            cells = _state.value.cells,
            eeprom = _state.value.eepromEdited.ifEmpty { _state.value.eepromOriginal },
            btName = _state.value.btNameEdited,
            barcode = _state.value.barcodeEdited,
            meta = com.sonic934.jbdbms.pdf.ReportMeta(
                customer = _state.value.reportCustomer,
                assemblyNote = _state.value.reportNote,
                comment = _state.value.reportComment,
                mac = _state.value.deviceAddress,
            ),
            divergence = _state.value.divergenceReport,
        )
        _state.update { it.copy(lastPdfPath = file.absolutePath) }
        return file
    }

    fun clearLog() { _state.update { it.copy(packetLog = emptyList(), notice = "Журнал пакетов очищен") } }
    fun clearHistory() { historyStore.clear(); _state.update { it.copy(history = emptyList()) } }

    fun readUriText(uri: Uri): String =
        getApplication<Application>().contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""

    fun writeUriText(uri: Uri, text: String) {
        getApplication<Application>().contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }

    fun checkUpdates(manual: Boolean = true) {
        viewModelScope.launch {
            _state.update { it.copy(otaBusy = true, otaMessage = "Проверка обновлений…") }
            try {
                val release = ota.fetchLatest(_state.value.githubToken)
                val newer = release.isNewerThan(currentVersionName())
                _state.update {
                    it.copy(
                        otaBusy = false,
                        availableRelease = release,
                        showUpdateDialog = newer,
                        appVersion = currentVersionName(),
                        otaMessage = if (newer) "Доступна версия ${release.tag}" else "Установлена актуальная версия",
                    )
                }
                if (manual && !newer) _state.update { it.copy(otaMessage = "Обновлений нет. Текущая версия ${currentVersionName()}") }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        otaBusy = false,
                        otaMessage = e.message ?: "Не удалось проверить обновления",
                        error = if (manual) e.message else it.error,
                    )
                }
            }
        }
    }

    fun downloadAndInstallUpdate() {
        viewModelScope.launch {
            val release = _state.value.availableRelease ?: return@launch
            _state.update { it.copy(otaBusy = true, otaProgress = 0f, otaMessage = "Скачивание обновления…") }
            try {
                val apk = ota.downloadApk(release, _state.value.githubToken) { progress ->
                    _state.update { it.copy(otaProgress = progress) }
                }
                if (!ota.canInstallPackages()) {
                    _state.update {
                        it.copy(
                            otaBusy = false,
                            pendingInstallApk = apk.absolutePath,
                            showInstallPermissionDialog = false,
                            showUpdateDialog = false,
                            otaMessage = "Нужно разрешение на установку из этого источника",
                            notice = "Разрешите установку из этого источника — после возврата установка продолжится",
                        )
                    }
                    getApplication<Application>().startActivity(ota.installPermissionIntent())
                    return@launch
                }
                launchInstaller(apk)
            } catch (e: Exception) {
                _state.update { it.copy(otaBusy = false, error = e.message ?: "Ошибка загрузки обновления", otaMessage = e.message ?: "Ошибка загрузки") }
            }
        }
    }

    private fun currentVersionName(): String = try {
        val pkg = getApplication<Application>().packageManager.getPackageInfo(getApplication<Application>().packageName, 0)
        pkg.versionName ?: "2.2.2"
    } catch (_: Exception) {
        "2.2.2"
    }

    private fun launchInstaller(apk: File) {
        getApplication<Application>().startActivity(ota.installIntent(apk))
        _state.update {
            it.copy(
                otaBusy = false,
                pendingInstallApk = null,
                showInstallPermissionDialog = false,
                showUpdateDialog = false,
                otaMessage = "Откройте установщик Android",
                notice = "Установщик обновления открыт",
            )
        }
    }

    private fun resumePendingInstall() {
        val path = _state.value.pendingInstallApk ?: return
        if (!ota.canInstallPackages()) return
        val apk = File(path)
        if (!apk.exists() || apk.length() <= 0L) {
            _state.update { it.copy(pendingInstallApk = null, error = "Файл обновления не найден. Скачайте снова.") }
            return
        }
        launchInstaller(apk)
    }

    private fun setMosfets(chargeOn: Boolean, dischargeOn: Boolean) {
        viewModelScope.launch {
            val jbd = client ?: run {
                showNeedConnection("Переключение MOSFET")
                return@launch
            }
            try {
                pausePolling()
                jbd.setMosfet(MosfetMask.fromDesired(chargeOn, dischargeOn))
                delay(180)
                refreshTelemetry()
                val info = _state.value.basicInfo
                if (info != null && (info.fet.chargeEnabled != chargeOn || info.fet.dischargeEnabled != dischargeOn)) {
                    _state.update { it.copy(error = "BMS не подтвердила новое состояние MOSFET") }
                } else {
                    logEvent("mosfet", "MOSFET: CHG ${if (chargeOn) "вкл" else "выкл"}, DSG ${if (dischargeOn) "вкл" else "выкл"}")
                }
            } catch (e: Exception) {
                _state.update { it.copy(error = e.message ?: "Не удалось переключить MOSFET") }
            } finally {
                resumePolling()
            }
        }
    }

    private suspend fun connectInternal(transport: JbdTransport, name: String, address: String, demo: Boolean) {
        userDisconnected = false
        stopScan()
        disconnectInternal("Переподключение")
        _state.update { it.copy(connecting = true, demoMode = demo, deviceName = name, deviceAddress = address, status = "Подключение…", error = null) }
        val jbd = JbdClient(transport) { entry ->
            _state.update { current -> current.copy(packetLog = (current.packetLog + entry).takeLast(400)) }
        }
        try {
            jbd.connect()
            val hardware = runCatching { jbd.readHardware() }.getOrNull()
            this.transport = transport
            this.client = jbd
            if (!demo) prefs.lastAddress = address
            _state.update { it.copy(connected = true, connecting = false, hardware = hardware, status = "Подключено: $name") }
            logEvent("connect", "Подключено: $name")
            if (demo) seedDemoDivergenceIfNeeded()
            refreshTelemetry()
            reloadDivergence()
            syncGps()
            startPolling()
            syncForegroundService()
        } catch (e: Exception) {
            runCatching { jbd.disconnect() }
            _state.update { it.copy(connected = false, connecting = false, error = e.message ?: "Ошибка подключения", status = "Ошибка подключения") }
        }
    }

    private suspend fun disconnectInternal(status: String) {
        pollJob?.cancel()
        pollJob = null
        runCatching { client?.disconnect() }
        client = null
        transport = null
        if (!_state.value.trip.running) {
            gps.stop()
            BmsForegroundService.stop(getApplication())
        } else {
            syncGps()
            syncForegroundService()
        }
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
                        _state.update { it.copy(error = e.message ?: "Потеря телеметрии", status = "Связь потеряна", reconnectBanner = true) }
                        logEvent("disconnect", "Связь потеряна")
                        handleDrop()
                        break
                    }
                }
                delay(_state.value.pollIntervalMs)
            }
        }
    }

    private fun pausePolling() { eepromSession = true }
    private fun resumePolling() { eepromSession = false }

    private suspend fun refreshTelemetry() {
        val jbd = client ?: return
        val info = jbd.readBasicInfo()
        val cells = jbd.readCells(info.cellCount)
        recorder.append(info, cells)
        val now = System.currentTimeMillis()
        recordDivergence(now, info, cells)
        val dt = if (lastSampleMs == 0L) 1.0 else ((now - lastSampleMs) / 1000.0).coerceIn(0.2, 5.0)
        lastSampleMs = now
        val session = _state.value.session.accumulate(info.packVoltageV, info.currentA, info.powerW, cells.deltaMv, dt)
        charts.add(ChartSample(now, info.packVoltageV, info.currentA, info.powerW, cells.deltaMv, info.temperaturesC))
        var cellSession = CellSagEstimator.updateMinMax(_state.value.cellSession, cells.millivolts)
        val ir = CellSagEstimator.updateIr(prevCells, cells.millivolts.toIntArray(), prevCurrent, info.currentA, cellSession.irMilliOhm)
        cellSession = cellSession.copy(irMilliOhm = ir)
        prevCells = cells.millivolts.toIntArray()
        prevCurrent = info.currentA

        val remainingWh = BatteryMath.remainingWh(info.residualCapacityAh, info.packVoltageV)
        val demo = demoTransport
        val rawSpeed = if (demo != null) demo.simulator.demoSpeedKmh else gps.speedKmh
        val speed = if (demo != null) {
            filteredSpeed = com.sonic934.jbdbms.trip.GpsJitterFilter.filteredSpeed(rawSpeed, filteredSpeed)
            filteredSpeed
        } else {
            rawSpeed
        }
        var trip = _state.value.trip
        if (trip.running) {
            trip = if (demo != null) {
                trip.addDemo(speed, dt, info.powerW)
            } else {
                val loc = gps.lastLocation
                if (loc != null) {
                    val step = if (trip.lastLat != null && trip.lastLon != null) {
                        TripStats.haversineKm(trip.lastLat, trip.lastLon, loc.latitude, loc.longitude)
                    } else 0.0
                    if (com.sonic934.jbdbms.trip.GpsJitterFilter.accept(speed, step) || trip.lastLat == null) {
                        trip.addGps(loc.latitude, loc.longitude, speed, dt, info.powerW)
                    } else trip
                } else trip
            }
            val loc = gps.lastLocation
            liveTrack += com.sonic934.jbdbms.trip.TrackPoint(
                timestampMs = now,
                lat = loc?.latitude ?: (55.75 + liveTrack.size * 0.0001),
                lon = loc?.longitude ?: (37.61 + liveTrack.size * 0.0001),
                speedKmh = speed,
                voltageV = info.packVoltageV,
                currentA = info.currentA,
                powerW = info.powerW,
                soc = info.rsocPercent,
            )
        }

        protectionTracker.drainChanged(
            now, info.protections.raw, info.protections.activeRussianLabels(),
            info.packVoltageV, info.currentA, info.rsocPercent, info.temperaturesC, cells.millivolts,
        ).forEach { protectionStore.upsert(it) }

        var capacity = _state.value.capacity
        if (capacity.running) {
            capacity = capacity.accumulate(info.currentA, info.powerW, dt)
            if (info.protections.packUndervoltage || info.protections.cellUndervoltage) {
                _state.update { it.copy(capacity = capacity) }
                stopCapacityTest("отсечка UVP")
                capacity = _state.value.capacity
            }
        }

        val alertEvents = alerts.evaluate(info, cells, _state.value.alertConfig, now)
        alertEvents.forEach { event ->
            logEvent(event.kind, event.messageRu)
            BmsForegroundService.alert(getApplication(), event.messageRu, _state.value.alertConfig.sound, _state.value.alertConfig.vibrate)
        }

        if (!_state.value.demoMode && _state.value.deviceAddress.isNotBlank()) {
            deviceStore.upsert(
                SavedBmsDevice(
                    address = _state.value.deviceAddress,
                    customName = deviceStore.all().find { it.address == _state.value.deviceAddress }?.customName
                        ?: _state.value.deviceName,
                    bleName = _state.value.deviceName,
                    lastSoc = info.rsocPercent,
                    lastVoltageV = info.packVoltageV,
                    lastSeenMs = now,
                ),
            )
        }

        _state.update {
            it.copy(
                basicInfo = info,
                cells = cells,
                recordedRows = recorder.rowCount(),
                status = if (it.demoMode) "Демо-режим активен" else "Телеметрия обновлена",
                session = session,
                chartSamples = charts.window(it.chartWindowMs, now),
                cellSession = cellSession,
                trip = trip,
                speedKmh = speed,
                gpsStatus = if (demo != null) GpsDriveStatus.idle() else gps.status,
                trackPoints = liveTrack.size,
                protections = protectionStore.all(),
                capacity = capacity,
                reconnectBanner = false,
                remainingWh = remainingWh,
                timeToEmpty = BatteryMath.formatDuration(BatteryMath.hoursToEmpty(info.residualCapacityAh, info.currentA)),
                timeToFull = BatteryMath.formatDuration(BatteryMath.hoursToFull(info.residualCapacityAh, info.nominalCapacityAh, info.currentA)),
                savedDevices = deviceStore.all(),
                history = historyStore.all().reversed(),
                appVersion = currentVersionName(),
                divergenceSamples = cellSnapshotStore.load(divergenceKey()),
                divergenceReport = CellDivergenceAnalyzer.analyze(cellSnapshotStore.load(divergenceKey()), now),
            )
        }
        if (_state.value.backgroundService || _state.value.trip.running) {
            BmsForegroundService.update(getApplication(), liveNotificationText())
        }
    }

    fun syncGps() {
        val snapshot = _state.value
        val needLive = !snapshot.demoMode && snapshot.connected && snapshot.driveMode
        val needTrack = !snapshot.demoMode && snapshot.trip.running
        if (needLive || needTrack) {
            gps.start()
        } else {
            gps.stop()
            if (!snapshot.demoMode) {
                _state.update { it.copy(speedKmh = 0.0, gpsStatus = GpsDriveStatus.idle()) }
            }
        }
    }

    private fun syncForegroundService() {
        val app = getApplication<Application>()
        val snapshot = _state.value
        when {
            snapshot.trip.running && !snapshot.demoMode ->
                BmsForegroundService.start(app, liveNotificationText(), location = true)
            snapshot.backgroundService && snapshot.connected ->
                BmsForegroundService.start(app, liveNotificationText(), location = false)
            else -> BmsForegroundService.stop(app)
        }
    }

    override fun onCleared() {
        gps.stop()
        super.onCleared()
    }

    private fun liveNotificationText(): String {
        val info = _state.value.basicInfo ?: return "Нет соединения"
        val temp = info.temperaturesC.firstOrNull()?.let { "%.0f°C".format(it) } ?: "—"
        val delta = _state.value.cells?.deltaMv ?: 0
        return "SOC ${info.rsocPercent}%  %.2f В  %+.1f А  $temp  ΔV ${delta} мВ".format(info.packVoltageV, info.currentA)
    }

    fun exportDivergenceCsv(): String {
        val mac = divergenceKey()
        val samples = cellSnapshotStore.load(mac)
        if (samples.isEmpty()) return ""
        return CellDivergenceCsv.export(mac, samples)
    }

    fun clearDivergence() {
        cellSnapshotStore.clear(divergenceKey())
        reloadDivergence()
        _state.update { it.copy(notice = "Журнал расхождения ячеек очищен") }
    }

    fun openDivergenceHistory() {
        _state.update { it.copy(historyTab = 3, selectedCell = null) }
        reloadDivergence()
    }

    private fun divergenceKey(): String = _state.value.deviceAddress.ifBlank { "unknown" }

    private fun reloadDivergence() {
        val samples = cellSnapshotStore.load(divergenceKey())
        _state.update {
            it.copy(
                divergenceSamples = samples,
                divergenceReport = CellDivergenceAnalyzer.analyze(samples),
            )
        }
    }

    private fun seedDemoDivergenceIfNeeded() {
        val mac = "DEMO:SP14S004"
        if (cellSnapshotStore.load(mac).size >= 20) return
        cellSnapshotStore.replace(mac, DemoDivergenceSeed.snapshots(System.currentTimeMillis()))
    }

    private fun recordDivergence(now: Long, info: BasicInfo, cells: CellVoltages) {
        val mac = divergenceKey()
        if (mac == "unknown" || cells.millivolts.isEmpty()) return
        val snapshot = CellSnapshot(
            timestampMs = now,
            currentA = info.currentA,
            socPercent = info.rsocPercent,
            temperatureC = info.temperaturesC.firstOrNull() ?: 0.0,
            cellsMv = cells.millivolts.toIntArray(),
        )
        CellTelemetryHub.latest = LiveCellTelemetry(mac, snapshot)
        cellSnapshotStore.record(mac, snapshot, now)
    }

    private fun logEvent(kind: String, message: String) {
        historyStore.add(HistoryEvent(System.currentTimeMillis(), kind, message))
    }

    private fun handleDrop() {
        val snapshot = _state.value
        viewModelScope.launch { disconnectInternal("Связь потеряна") }
        if (!userDisconnected && snapshot.autoReconnect && !snapshot.demoMode && snapshot.deviceAddress.isNotBlank()) {
            reconnectJob?.cancel()
            reconnectJob = viewModelScope.launch {
                delay(1500)
                connectInternal(GattTransport(getApplication(), snapshot.deviceAddress), snapshot.deviceName, snapshot.deviceAddress, false)
            }
        } else if (!userDisconnected && snapshot.autoReconnect && snapshot.demoMode) {
            connectDemo()
        }
    }
}
