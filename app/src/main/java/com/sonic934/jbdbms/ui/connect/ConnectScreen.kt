package com.sonic934.jbdbms.ui.connect

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sonic934.jbdbms.ble.BlePermissions
import com.sonic934.jbdbms.ui.BmsUiState
import com.sonic934.jbdbms.ui.BmsViewModel
import com.sonic934.jbdbms.ui.theme.LocalBmsPalette

@Composable
fun ConnectScreen(viewModel: BmsViewModel, state: BmsUiState, onBack: () -> Unit) {
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        viewModel.refreshPermissions()
    }

    val devices = if (state.filterJbdOnly) state.devices.filter { it.looksLikeJbd } else state.devices

    val palette = LocalBmsPalette.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("JBD BMS", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Jiabaida SP14S004 · Bluetooth LE", style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = onBack, modifier = Modifier.padding(top = 8.dp)) { Text("Назад") }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Состояние: ${state.status}", fontWeight = FontWeight.SemiBold)
                    if (state.connected) {
                        Text("${state.deviceName}  ${state.deviceAddress}")
                        OutlinedButton(onClick = viewModel::disconnect) { Text("Отключиться") }
                    }
                    if (!state.permissionsGranted) {
                        Text("Для поиска BMS нужны разрешения Bluetooth.")
                        Button(onClick = { permissionLauncher.launch(BlePermissions.startup()) }) {
                            Text("Выдать разрешения")
                        }
                    }
                    if (!state.bluetoothEnabled) {
                        Text("Bluetooth выключен. Включите его в системных настройках.")
                    }
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                        Text(
                            "На Android 8–11 для сканирования BLE требуется доступ к геолокации.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
        if (state.savedDevices.isNotEmpty()) {
            item { Text("Сохранённые батареи", style = MaterialTheme.typography.titleMedium) }
            items(state.savedDevices, key = { "saved-${it.address}" }) { device ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.connectSaved(device) },
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(device.customName.ifBlank { device.bleName }, fontWeight = FontWeight.SemiBold)
                        Text(device.address)
                        val soc = device.lastSoc?.let { "SOC $it%" } ?: ""
                        Text("Нажмите, чтобы подключиться $soc")
                    }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("Только JBD / Все устройства", modifier = Modifier.weight(1f))
                        Switch(checked = state.filterJbdOnly, onCheckedChange = viewModel::setFilterJbdOnly)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("Автопереподключение", modifier = Modifier.weight(1f))
                        Switch(checked = state.autoReconnect, onCheckedChange = viewModel::setAutoReconnect)
                    }
                    Text("Интервал опроса")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = state.pollIntervalMs == 1000L,
                            onClick = { viewModel.setPollInterval(1000L) },
                            label = { Text("1 с") },
                        )
                        FilterChip(
                            selected = state.pollIntervalMs == 2000L,
                            onClick = { viewModel.setPollInterval(2000L) },
                            label = { Text("2 с") },
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (!state.permissionsGranted) {
                                    permissionLauncher.launch(BlePermissions.startup())
                                } else if (state.scanning) {
                                    viewModel.stopScan()
                                } else {
                                    viewModel.startScan()
                                }
                            },
                            enabled = !state.connecting,
                        ) {
                            Text(if (state.scanning) "Остановить поиск" else "Искать устройства")
                        }
                        OutlinedButton(onClick = viewModel::connectDemo, enabled = !state.connecting) {
                            Text("Демо-режим")
                        }
                    }
                    Text(
                        "Демо-режим имитирует SP14S004 13S: телеметрию, балансировку, MOSFET и EEPROM.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        item {
            Text("Найденные устройства", style = MaterialTheme.typography.titleMedium)
        }
        if (devices.isEmpty()) {
            item { Text(if (state.scanning) "Идёт поиск…" else "Список пуст. Запустите поиск.") }
        }
        items(devices, key = { it.address }) { device ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { viewModel.connectDevice(device) },
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(device.name, fontWeight = FontWeight.SemiBold)
                    Text("${device.address}   RSSI ${device.rssi} дБм")
                    if (device.looksLikeJbd) Text("Похоже на JBD / Xiaoxiang", color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}
