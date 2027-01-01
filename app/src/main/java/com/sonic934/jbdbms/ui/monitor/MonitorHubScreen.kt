package com.sonic934.jbdbms.ui.monitor

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.sonic934.jbdbms.protocol.ProtectionSummary
import com.sonic934.jbdbms.ui.BmsUiState
import com.sonic934.jbdbms.ui.BmsViewModel
import com.sonic934.jbdbms.ui.components.AmberButton
import com.sonic934.jbdbms.ui.components.CellBattery
import com.sonic934.jbdbms.ui.components.CurrentDial
import com.sonic934.jbdbms.ui.components.GlassCard
import com.sonic934.jbdbms.ui.components.Speedometer
import com.sonic934.jbdbms.ui.components.StatCircle
import com.sonic934.jbdbms.ui.components.cellFill
import com.sonic934.jbdbms.ui.theme.LocalBmsPalette
import com.sonic934.jbdbms.ui.trip.TripUiFormat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonitorHubScreen(
    viewModel: BmsViewModel,
    state: BmsUiState,
    onOpenHistory: () -> Unit,
    onOpenConnect: () -> Unit,
    onOpenDivergence: () -> Unit = {},
) {
    val palette = LocalBmsPalette.current
    var pendingMos by remember { mutableStateOf<Pair<Boolean, Boolean>?>(null) }
    var showNtcSheet by remember { mutableStateOf(false) }
    val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        viewModel.refreshPermissions()
        val fine = result[Manifest.permission.ACCESS_FINE_LOCATION] == true
        if (!fine) viewModel.showNotice("Для скорости нужна точная геолокация")
    }
    val trackLocationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        viewModel.refreshPermissions()
        if (result[Manifest.permission.ACCESS_FINE_LOCATION] == true) viewModel.startTrip()
        else viewModel.showNeedConnection("Геолокация отклонена, запись трека")
    }
    Box(Modifier.fillMaxSize().background(palette.oceanBrush)) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Header(state, viewModel, onOpenConnect)
            Segmented(state.driveMode, viewModel::setDriveMode)
            if (state.reconnectBanner) {
                GlassCard(Modifier.fillMaxWidth()) { Text("Связь оборвалась, идёт переподключение…", color = palette.amber) }
            }
            if (!state.connected) {
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Нет соединения с BMS", color = palette.text, fontWeight = FontWeight.Bold)
                        AmberButton("Открыть поиск", Modifier.fillMaxWidth(), onOpenConnect)
                        AmberButton("Демо-режим", Modifier.fillMaxWidth(), viewModel::connectDemo)
                    }
                }
            } else if (state.driveMode) {
                DrivePane(
                    viewModel = viewModel,
                    state = state,
                    requestLocation = {
                        locationLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            ),
                        )
                    },
                    requestTrackLocation = {
                        trackLocationLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            ),
                        )
                    },
                )
            } else {
                MonitorPane(viewModel, state, onOpenHistory, onShowNtc = { showNtcSheet = true }) { pendingMos = it }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    val info = state.basicInfo
    pendingMos?.let { (chg, dsg) ->
        AlertDialog(
            onDismissRequest = { pendingMos = null },
            title = { Text("Подтверждение") },
            text = { Text(if (!dsg) "Отключить нагрузку?" else "Отключить зарядку?") },
            confirmButton = {
                TextButton(onClick = {
                    if (!chg) viewModel.toggleCharge(false)
                    if (!dsg) viewModel.toggleDischarge(false)
                    pendingMos = null
                }) { Text("Отключить") }
            },
            dismissButton = { TextButton(onClick = { pendingMos = null }) { Text("Отмена") } },
        )
    }

    if (showNtcSheet) {
        ModalBottomSheet(
            onDismissRequest = { showNtcSheet = false },
            containerColor = palette.card,
            contentColor = palette.text,
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Датчики температуры", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = palette.text)
                val temps = info?.temperaturesC.orEmpty()
                if (temps.isEmpty()) Text("Нет данных NTC. Подключите BMS или включите демо-режим.", color = palette.muted)
                temps.forEachIndexed { i, t -> Text("NTC ${i + 1}: %.1f °C".format(t).replace('.', ','), color = palette.text) }
            }
        }
    }

    val cellIndex = state.selectedCell
    val cells = state.cells
    if (cellIndex != null && cells != null && cellIndex in cells.millivolts.indices) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.selectCell(null) },
            containerColor = palette.card,
            contentColor = palette.text,
        ) {
            val mv = cells.millivolts[cellIndex]
            val session = state.cellSession
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Ячейка ${cellIndex + 1}", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = palette.text)
                Text("Сейчас: $mv мВ", color = palette.text)
                Text("Отклонение от среднего: %+d мВ".format(mv - cells.avgMv), color = palette.text)
                if (session != null) Text("Сессия: ${session.minMv[cellIndex]}…${session.maxMv[cellIndex]} мВ", color = palette.text)
                val ir = session?.irMilliOhm?.getOrNull(cellIndex)
                Text(if (ir != null && !ir.isNaN()) "Rвн ≈ %.1f мОм".format(ir) else "Rвн: появится при изменении тока", color = palette.text)
                if (info?.isBalancing(cellIndex) == true) Text("Идёт балансировка", color = palette.amber)
                AmberButton("Слежение за расхождением", Modifier.fillMaxWidth(), onOpenDivergence)
            }
        }
    }
}

@Composable
private fun Header(state: BmsUiState, viewModel: BmsViewModel, onOpenConnect: () -> Unit) {
    val palette = LocalBmsPalette.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("<", color = palette.text, fontSize = 22.sp, modifier = Modifier.clickable {
            if (!viewModel.switchSavedDevice(-1)) onOpenConnect()
        }.padding(8.dp))
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                state.hardware?.model ?: state.deviceName.ifBlank { "JBD BMS" },
                color = palette.text,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(state.deviceAddress.ifBlank { "нет связи" }, color = palette.muted, fontSize = 12.sp, maxLines = 1)
        }
        Text(">", color = palette.text, fontSize = 22.sp, modifier = Modifier.clickable {
            if (!viewModel.switchSavedDevice(1)) onOpenConnect()
        }.padding(8.dp))
    }
}

@Composable
private fun Segmented(drive: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Seg("Монитор", !drive, Modifier.weight(1f)) { onChange(false) }
        Seg("Режим поездки", drive, Modifier.weight(1f)) { onChange(true) }
    }
}

@Composable
private fun Seg(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val palette = LocalBmsPalette.current
    Box(
        modifier.clip(RoundedCornerShape(22.dp))
            .background(if (selected) palette.segmentOn else palette.segmentOff)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = palette.text, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) }
}

@Composable
private fun MonitorPane(
    viewModel: BmsViewModel,
    state: BmsUiState,
    onOpenHistory: () -> Unit,
    onShowNtc: () -> Unit,
    onMos: (Pair<Boolean, Boolean>) -> Unit,
) {
    val palette = LocalBmsPalette.current
    val info = state.basicInfo ?: return
    val cells = state.cells
    CurrentDial(info.currentA, info.rsocPercent)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        val temp = info.temperaturesC.firstOrNull()
        StatCircle(temp?.let { "%.1f".format(it).replace('.', ',') } ?: "—", "Температура (°C)", palette.blue, onShowNtc)
        StatCircle(if (info.currentA < -0.05) state.timeToEmpty else if (info.currentA > 0.05) state.timeToFull else "—", "Осталось времени", palette.orange)
        StatCircle("%.1f".format(info.packVoltageV).replace('.', ','), "Общее напряжение (В)", palette.emerald)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Mini("Оставшийся", "%.2f А·ч".format(info.residualCapacityAh).replace('.', ','), Modifier.weight(1f))
        Mini("Мощность", "%.0f Вт".format(info.powerW), Modifier.weight(1f))
        Mini("Диапазон", if (cells != null) "%.2f~%.2f В".format(cells.minMv / 1000.0, cells.maxMv / 1000.0).replace('.', ',') else "—", Modifier.weight(1f))
        Mini("Разброс", if (cells != null) "%.3f В".format(cells.deltaMv / 1000.0).replace('.', ',') else "—", Modifier.weight(1f))
    }
    GlassCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Зарядка", color = palette.text)
            Switch(checked = info.fet.chargeEnabled, onCheckedChange = { enable ->
                if (!enable) onMos(true to info.fet.dischargeEnabled) else viewModel.toggleCharge(true)
            })
            Text("Нагрузка", color = palette.text)
            Switch(checked = info.fet.dischargeEnabled, onCheckedChange = { enable ->
                if (!enable) onMos(info.fet.chargeEnabled to false) else viewModel.toggleDischarge(true)
            })
        }
    }
    GlassCard(Modifier.fillMaxWidth().wrapContentHeight(), onClick = onOpenHistory) {
        Row(
            Modifier.fillMaxWidth().wrapContentHeight(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = 10.dp)) {
                Text("Защита", color = palette.muted, fontSize = 12.sp)
                val labels = ProtectionSummary.labels(
                    info.protections,
                    info.fet.chargeEnabled,
                    info.fet.dischargeEnabled,
                )
                Text(
                    if (labels.isEmpty()) ProtectionSummary.NONE else labels.joinToString(),
                    color = if (labels.isEmpty()) palette.emerald else palette.coral,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("Балансировка", color = palette.muted, fontSize = 12.sp)
                val balancing = cells?.millivolts?.indices?.any { info.isBalancing(it) } == true
                Text(if (balancing) "включена" else "отключена", color = if (balancing) palette.amber else palette.text)
            }
        }
    }
    GlassCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Stat("Напряжение", "%.2f В".format(info.packVoltageV).replace('.', ','))
                Stat("Ток", "%.2f А".format(info.currentA).replace('.', ','))
                Stat("Мощность", "%.2f Вт".format(info.powerW).replace('.', ','))
                Stat("Макс. ячейка", cells?.let { "%.3f В".format(it.maxMv / 1000.0).replace('.', ',') } ?: "—")
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Stat("Мин. ячейка", cells?.let { "%.3f В".format(it.minMv / 1000.0).replace('.', ',') } ?: "—")
                Stat("Разброс", cells?.let { "%.3f В".format(it.deltaMv / 1000.0).replace('.', ',') } ?: "—")
                Stat("Среднее", cells?.let { "%.3f В".format(it.avgMv / 1000.0).replace('.', ',') } ?: "—")
                Stat("Циклы", info.cycles.toString())
            }
        }
    }
    if (cells != null) {
        val uvp = state.eepromEdited[0x26] ?: 2800
        val ovp = state.eepromEdited[0x24] ?: 4250
        cells.millivolts.chunked(2).forEachIndexed { row, pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEachIndexed { col, mv ->
                    val index = row * 2 + col
                    Box(Modifier.weight(1f)) {
                        CellBattery(
                            index = index + 1,
                            voltageMv = mv,
                            fill = cellFill(mv, uvp, ovp),
                            min = index == cells.minIndex,
                            max = index == cells.maxIndex,
                            balancing = info.isBalancing(index),
                            onClick = { viewModel.selectCell(index) },
                        )
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DrivePane(
    viewModel: BmsViewModel,
    state: BmsUiState,
    requestLocation: () -> Unit,
    requestTrackLocation: () -> Unit,
) {
    val palette = LocalBmsPalette.current
    val info = state.basicInfo
    val context = LocalContext.current
    val fineGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    LaunchedEffect(state.connected, state.demoMode, state.driveMode, fineGranted) {
        if (state.connected && !state.demoMode && state.driveMode) {
            if (!fineGranted) requestLocation()
            else viewModel.syncGps()
        }
    }
    val gps = state.gpsStatus
    val hasFix = state.demoMode || gps.hasFix
    Speedometer(
        speedKmh = state.speedKmh,
        scale = state.speedScale,
        soc = info?.rsocPercent ?: 0,
        onCycleScale = viewModel::cycleSpeedScale,
        remainingRangeKm = state.trip.remainingRangeKm(state.remainingWh),
        hasFix = hasFix,
        sourceLabel = if (state.demoMode) "Демо · шкала ${state.speedScale}" else "${gps.messageRu.ifBlank { "GPS" }} · шкала ${state.speedScale}",
    )
    GlassCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Поездка", color = palette.text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(
                    if (state.trip.running) "● Запись трека · ${state.trackPoints} т." else "трек не пишется",
                    color = if (state.trip.running) palette.amber else palette.faint,
                )
            }
            if (state.demoMode) {
                Text("Демо · шкала ${state.speedScale}", color = palette.muted)
            } else {
                Text(gps.messageRu.ifBlank { "Поиск GPS…" }, color = palette.muted)
                if (gps.canOpenLocationSettings) {
                    AmberButton("Открыть настройки геолокации", Modifier.fillMaxWidth()) {
                        context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }
                if (gps.needsPrecisePermission) {
                    AmberButton("Разрешить точную геолокацию", Modifier.fillMaxWidth()) {
                        requestLocation()
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                .setData(Uri.fromParts("package", context.packageName, null))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                }
            }
            if (info != null) {
                Text("Батарея %.1f В · %+.1f А · %+.0f Вт".format(info.packVoltageV, info.currentA, info.powerW).replace('.', ','), color = palette.text)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Stat("Пробег поездки", "%.2f км".format(state.trip.distanceKm).replace('.', ','))
                Stat("Общий пробег", "%.1f км".format(state.totalDistanceKm + state.trip.distanceKm).replace('.', ','))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Stat("Средняя скорость", "%.1f км/ч".format(state.trip.avgSpeedKmh).replace('.', ','))
                Stat("Макс. скорость", "%.1f км/ч".format(state.trip.maxSpeedKmh).replace('.', ','))
            }
            val seconds = state.trip.movingSeconds.toInt()
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Stat("Время в пути", "%d мин %d с".format(seconds / 60, seconds % 60))
                Stat("Запас хода", state.trip.remainingRangeKm(state.remainingWh)?.let { "%.1f км".format(it).replace('.', ',') } ?: "—")
            }
            val range = state.trip.remainingRangeKm(state.remainingWh)
            val eta = if (range != null && state.trip.avgSpeedKmh > 1) range / state.trip.avgSpeedKmh else null
            Text("Оценка времени: ${eta?.let { "%.1f ч".format(it).replace('.', ',') } ?: "—"}", color = palette.text)
            Text(
                TripUiFormat.consumptionLine(state.trip, state.session.dischargedAh, state.speedKmh),
                color = palette.muted,
                fontSize = 12.sp,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AmberButton(if (state.trip.running) "Стоп · сохранить" else "Старт трека", Modifier.weight(1f)) {
                    if (state.trip.running) {
                        viewModel.stopAndSaveTrip()
                    } else if (!state.demoMode && !state.connected) {
                        viewModel.showNeedConnection("Запись трека")
                    } else if (!state.demoMode) {
                        if (fineGranted) viewModel.startTrip() else requestTrackLocation()
                    } else {
                        viewModel.startTrip()
                    }
                }
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(palette.ghost).clickable(onClick = viewModel::resetTrip).padding(12.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("Сбросить", color = palette.text) }
            }
        }
    }
}

@Composable
private fun Mini(label: String, value: String, modifier: Modifier) {
    val palette = LocalBmsPalette.current
    GlassCard(modifier) {
        Column {
            Text(label, color = palette.faint, fontSize = 10.sp)
            Text(value, color = palette.text, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun Stat(label: String, value: String) {
    val palette = LocalBmsPalette.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = palette.text, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
        Text(label, color = palette.faint, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
