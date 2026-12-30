package com.sonic934.jbdbms.ui.more

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.navigation.NavHostController
import com.sonic934.jbdbms.alerts.AlertConfig
import com.sonic934.jbdbms.ui.BmsUiState
import com.sonic934.jbdbms.ui.BmsViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MoreScreen(viewModel: BmsViewModel, state: BmsUiState, nav: NavHostController) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Ещё", style = MaterialTheme.typography.headlineMedium)
        NavCard("Подключение и устройства") { nav.navigate("more/connect") }
        NavCard("Диагностика, логи и PDF") { nav.navigate("more/diag") }
        NavCard("О приложении и обновления") { nav.navigate("more/about") }

        Text("Сохранённые батареи", fontWeight = FontWeight.SemiBold)
        if (state.savedDevices.isEmpty()) Text("Пока нет сохранённых устройств.")
        state.savedDevices.forEach { device ->
            var name by remember(device.address, device.customName) { mutableStateOf(device.customName) }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Имя, например Велосипед 13S") }, modifier = Modifier.fillMaxWidth())
                    Text("${device.bleName}  ${device.address}")
                    Text("SOC ${device.lastSoc ?: "—"}%   ${device.lastVoltageV?.let { "%.2f В".format(it) } ?: "—"}")
                    Text(SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(Date(device.lastSeenMs)))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { viewModel.connectSaved(device) }) { Text("Подключить") }
                        OutlinedButton(onClick = { viewModel.renameSaved(device.address, name) }) { Text("Сохранить имя") }
                        OutlinedButton(onClick = { viewModel.forgetSaved(device.address) }) { Text("Забыть") }
                    }
                }
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Фоновый мониторинг", fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Держать BLE в фоне", modifier = Modifier.weight(1f))
                    Switch(checked = state.backgroundService, onCheckedChange = viewModel::setBackgroundService)
                }
                Text("Оповещения", fontWeight = FontWeight.SemiBold)
                AlertSwitch("Включены", state.alertConfig.enabled) { viewModel.setAlertConfig(state.alertConfig.copy(enabled = it)) }
                AlertSwitch("Звук", state.alertConfig.sound) { viewModel.setAlertConfig(state.alertConfig.copy(sound = it)) }
                AlertSwitch("Вибрация", state.alertConfig.vibrate) { viewModel.setAlertConfig(state.alertConfig.copy(vibrate = it)) }
                Text("Порог ΔV: ${state.alertConfig.deltaMvThreshold} мВ")
                Text("Низкий SOC: ${state.alertConfig.lowSocPercent}%")
                Text("Высокая температура: %.0f °C".format(state.alertConfig.highTempC))
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("История событий", fontWeight = FontWeight.SemiBold)
                    OutlinedButton(onClick = viewModel::clearHistory) { Text("Очистить") }
                }
                if (state.history.isEmpty()) Text("Событий пока нет.")
                state.history.take(30).forEach { event ->
                    val time = SimpleDateFormat("dd.MM HH:mm:ss", Locale.getDefault()).format(Date(event.timestampMs))
                    Text("$time  ${event.messageRu}")
                }
            }
        }
    }
}

@Composable
fun AboutScreen(viewModel: BmsViewModel, state: BmsUiState) {
    var token by remember(state.githubToken) { mutableStateOf(state.githubToken) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("О приложении", style = MaterialTheme.typography.headlineMedium)
        Text("JBD BMS ${state.appVersion}")
        Text("Поддержка SP14S004 / SP14S004P14S30A, 7S–14S.")
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Тёмная тема", modifier = Modifier.weight(1f))
            Switch(checked = state.darkThemeOverride != false, onCheckedChange = { viewModel.setDarkTheme(it) })
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Проверять обновления при запуске", modifier = Modifier.weight(1f))
            Switch(checked = state.autoCheckUpdates, onCheckedChange = viewModel::setAutoCheckUpdates)
        }
        OutlinedTextField(
            value = token,
            onValueChange = { token = it },
            label = { Text("GitHub token для закрытого репозитория") },
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedButton(onClick = { viewModel.setGithubToken(token) }) { Text("Сохранить token") }
        Button(onClick = { viewModel.checkUpdates(true) }, enabled = !state.otaBusy) { Text("Проверить обновления") }
        if (state.otaMessage.isNotBlank()) Text(state.otaMessage)
        if (state.availableRelease != null && !state.showUpdateDialog) {
            OutlinedButton(onClick = viewModel::downloadAndInstallUpdate) { Text("Установить ${state.availableRelease.tag}") }
        }
    }
}

@Composable
private fun NavCard(title: String, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Text(title, modifier = Modifier.padding(16.dp), fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun AlertSwitch(label: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}
