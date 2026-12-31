package com.sonic934.jbdbms.ui.more

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonic934.jbdbms.ui.BmsUiState
import com.sonic934.jbdbms.ui.BmsViewModel
import com.sonic934.jbdbms.ui.components.AmberButton
import com.sonic934.jbdbms.ui.components.BmsOutlinedTextField
import com.sonic934.jbdbms.ui.components.ObsidianCard
import com.sonic934.jbdbms.ui.theme.LocalBmsPalette

@Composable
fun MoreScreen(viewModel: BmsViewModel, state: BmsUiState, onConnect: () -> Unit) {
    val palette = LocalBmsPalette.current
    var token by remember(state.githubToken) { mutableStateOf(state.githubToken) }
    Column(
        Modifier.fillMaxSize().background(palette.background).verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Ещё", color = palette.text, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        ObsidianCard(Modifier.fillMaxWidth()) {
            Text("Подключённая плата", color = palette.muted)
            Text(state.hardware?.model ?: state.deviceName.ifBlank { "нет связи" }, color = palette.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(state.deviceAddress.ifBlank { "—" }, color = palette.muted)
            Text("Плата: ${state.hardware?.model ?: "—"}", color = palette.text)
            Text("Прошивка: ${state.basicInfo?.softwareVersion ?: "—"}", color = palette.text)
            AmberButton("Сменить / найти BMS", Modifier.fillMaxWidth(), onConnect)
            AmberButton(if (state.demoMode) "Перезапустить демо-режим" else "Включить демо-режим", Modifier.fillMaxWidth(), viewModel::connectDemo)
        }
        ObsidianCard(Modifier.fillMaxWidth()) {
            Text("Обновления", color = palette.text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("Версия ${state.appVersion}", color = palette.text)
            Text(state.otaMessage.ifBlank { "Проверка GitHub Releases sonic934/bms" }, color = palette.muted)
            if (state.otaBusy) LinearProgressIndicator(progress = { state.otaProgress }, modifier = Modifier.fillMaxWidth(), color = palette.amber)
            AmberButton("Проверить обновления", Modifier.fillMaxWidth()) { viewModel.checkUpdates(true) }
            val release = state.availableRelease
            if (release != null && release.isNewerThan(state.appVersion)) {
                AmberButton("Установить ${release.tag}", Modifier.fillMaxWidth(), viewModel::downloadAndInstallUpdate)
            }
            BmsOutlinedTextField(token, { token = it }, label = "GitHub token для закрытого репозитория", modifier = Modifier.fillMaxWidth())
            AmberButton("Сохранить token", Modifier.fillMaxWidth()) { viewModel.setGithubToken(token) }
        }
        ObsidianCard(Modifier.fillMaxWidth()) {
            Text("Режим поездки", color = palette.text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(if (state.driveMode) "Сейчас режим поездки, в центре скорость." else "Сейчас обычный монитор, в центре ток.", color = palette.muted)
            AmberButton(if (state.driveMode) "Вернуться к монитору" else "Включить поездку", Modifier.fillMaxWidth()) {
                viewModel.setDriveMode(!state.driveMode)
            }
            Text("Шкала скорости", color = palette.text)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(60, 120, 180).forEach { scale ->
                    val selected = state.speedScale == scale
                    Text(
                        "$scale",
                        color = if (selected) palette.onAmber else palette.text,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(if (selected) palette.amber else palette.chipOff).clickable {
                            viewModel.setSpeedScale(scale)
                        }.padding(horizontal = 18.dp, vertical = 10.dp),
                    )
                }
            }
        }
        ObsidianCard(Modifier.fillMaxWidth()) {
            Text("Уведомления", color = palette.text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("Повтор только после того, как событие пропадёт и появится снова. Пока приложение живо и опрашивает плату.", color = palette.muted)
            ToggleRow("Защиты BMS", state.alertConfig.protectionEnabled) { viewModel.setAlertConfig(state.alertConfig.copy(protectionEnabled = it, enabled = true)) }
            ToggleRow("Разброс ячеек", state.alertConfig.deltaEnabled) { viewModel.setAlertConfig(state.alertConfig.copy(deltaEnabled = it, enabled = true)) }
            ToggleRow("Разброс в покое", state.alertConfig.restDeltaEnabled) { viewModel.setAlertConfig(state.alertConfig.copy(restDeltaEnabled = it, enabled = true)) }
            Text("Порог ΔV в покое: ${state.alertConfig.restDeltaMvThreshold} мВ", color = palette.muted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(25 to "25 мВ", 40 to "40 мВ", 60 to "60 мВ").forEach { (mv, label) ->
                    val selected = state.alertConfig.restDeltaMvThreshold == mv
                    Text(
                        label,
                        color = if (selected) palette.onAmber else palette.text,
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(if (selected) palette.amber else palette.chipOff).clickable {
                            viewModel.setAlertConfig(state.alertConfig.copy(restDeltaMvThreshold = mv, restDeltaEnabled = true, enabled = true))
                        }.padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(30 to "0,030 В", 50 to "0,050 В", 80 to "0,080 В").forEach { (mv, label) ->
                    val selected = state.alertConfig.deltaMvThreshold == mv
                    Text(
                        label,
                        color = if (selected) palette.onAmber else palette.text,
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(if (selected) palette.amber else palette.chipOff).clickable {
                            viewModel.setAlertConfig(state.alertConfig.copy(deltaMvThreshold = mv))
                        }.padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }
            }
            var customDelta by remember(state.alertConfig.deltaMvThreshold) { mutableStateOf(state.alertConfig.deltaMvThreshold.toString()) }
            BmsOutlinedTextField(
                customDelta,
                { customDelta = it.filter { ch -> ch.isDigit() }.take(4) },
                label = "Свой порог разброса, мВ",
                modifier = Modifier.fillMaxWidth(),
            )
            AmberButton("Применить порог", Modifier.fillMaxWidth()) {
                val mv = customDelta.toIntOrNull()
                if (mv == null || mv < 5 || mv > 500) {
                    viewModel.showUserError("Порог должен быть от 5 до 500 мВ")
                } else {
                    viewModel.setAlertConfig(state.alertConfig.copy(deltaMvThreshold = mv, deltaEnabled = true, enabled = true))
                }
            }
            ToggleRow("Низкий заряд", state.alertConfig.socEnabled) { viewModel.setAlertConfig(state.alertConfig.copy(socEnabled = it, enabled = true)) }
            ToggleRow("Высокая температура", state.alertConfig.tempEnabled) { viewModel.setAlertConfig(state.alertConfig.copy(tempEnabled = it, enabled = true)) }
        }
        ObsidianCard(Modifier.fillMaxWidth()) {
            Text("Связь и экран", color = palette.text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            ToggleRow("Автоподключение к последней BMS", state.autoConnectLast, viewModel::setAutoConnectLast)
            ToggleRow("Автопереподключение при обрыве", state.autoReconnect, viewModel::setAutoReconnect)
            ToggleRow("Фоновый сервис", state.backgroundService, viewModel::setBackgroundService)
            ToggleRow("Не гасить экран в поездке", state.keepScreenOn, viewModel::setKeepScreenOn)
            ToggleRow("Тёмная тема", state.darkThemeOverride != false) { viewModel.setDarkTheme(it) }
            AmberButton(if (state.connected) "Отключить" else "Нет активного соединения", Modifier.fillMaxWidth()) {
                if (state.connected) viewModel.disconnect()
                else viewModel.showNeedConnection("Отключение")
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val palette = LocalBmsPalette.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = palette.text, modifier = Modifier.weight(1f))
        Text(
            if (checked) "Вкл" else "Выкл",
            color = if (checked) palette.onAmber else palette.text,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(if (checked) palette.amber else palette.chipOff).clickable { onChange(!checked) }.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}
