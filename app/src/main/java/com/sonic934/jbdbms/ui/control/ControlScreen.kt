package com.sonic934.jbdbms.ui.control

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonic934.jbdbms.ui.BmsUiState
import com.sonic934.jbdbms.ui.BmsViewModel
import com.sonic934.jbdbms.ui.components.AmberButton
import com.sonic934.jbdbms.ui.components.ObsidianCard
import com.sonic934.jbdbms.ui.theme.LocalBmsPalette

@Composable
fun ControlScreen(
    viewModel: BmsViewModel,
    state: BmsUiState,
    onReport: () -> Unit,
    onCapacity: () -> Unit,
    onDiag: () -> Unit,
) {
    val palette = LocalBmsPalette.current
    var pending by remember { mutableStateOf<String?>(null) }
    val info = state.basicInfo
    Column(
        Modifier.fillMaxSize().background(palette.background).verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Управление", color = palette.text, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        ObsidianCard(Modifier.fillMaxWidth()) {
            Text("Зарядный ключ", color = palette.text, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(if (info?.fet?.chargeEnabled == true) "Зарядка разрешена" else "Зарядка отключена", color = palette.text, modifier = Modifier.weight(1f))
                Switch(checked = info?.fet?.chargeEnabled == true, onCheckedChange = { enable ->
                    if (!state.connected) viewModel.showNeedConnection("Переключение зарядки")
                    else if (!enable) pending = "chg" else viewModel.toggleCharge(true)
                })
            }
        }
        ObsidianCard(Modifier.fillMaxWidth()) {
            Text("Ключ нагрузки", color = palette.text, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(if (info?.fet?.dischargeEnabled == true) "Нагрузка включена" else "Нагрузка отключена", color = palette.text, modifier = Modifier.weight(1f))
                Switch(checked = info?.fet?.dischargeEnabled == true, onCheckedChange = { enable ->
                    if (!state.connected) viewModel.showNeedConnection("Переключение нагрузки")
                    else if (!enable) pending = "dsg" else viewModel.toggleDischarge(true)
                })
            }
        }
        ToolCard("Замер ёмкости", "Разрядный тест А·ч / Вт·ч и SoH", onCapacity)
        ToolCard("Отчёт по сборке", "PDF для заказчика", onReport)
        ToolCard("Журнал связи и CSV", "Сырые пакеты BLE и запись телеметрии", onDiag)
    }
    pending?.let { kind ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Подтверждение") },
            text = { Text(if (kind == "dsg") "Отключить нагрузку?" else "Отключить зарядку?") },
            confirmButton = {
                TextButton(onClick = {
                    if (kind == "chg") viewModel.toggleCharge(false) else viewModel.toggleDischarge(false)
                    pending = null
                }) { Text("Отключить") }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Отмена") } },
        )
    }
}

@Composable
private fun ToolCard(title: String, subtitle: String, onClick: () -> Unit) {
    val palette = LocalBmsPalette.current
    ObsidianCard(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Text(title, color = palette.text, fontWeight = FontWeight.Bold)
        Text(subtitle, color = palette.muted)
    }
}

@Composable
fun CapacityScreen(viewModel: BmsViewModel, state: BmsUiState, onBack: () -> Unit) {
    val palette = LocalBmsPalette.current
    val cap = state.capacity
    val nominal = state.basicInfo?.nominalCapacityAh ?: 0.0
    Column(Modifier.fillMaxSize().background(palette.background).verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Замер ёмкости", color = palette.text, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("Идёт подсчёт реально отданных А·ч и Вт·ч при разряде.", color = palette.muted)
        ObsidianCard(Modifier.fillMaxWidth()) {
            Text("%.3f А·ч".format(cap.dischargedAh), color = palette.amber, fontSize = 32.sp, fontWeight = FontWeight.Bold)
            Text("%.1f Вт·ч".format(cap.dischargedWh), color = palette.text)
            Text("SoH %.1f %% от номинала %.2f А·ч".format(cap.sohPercent(nominal), nominal), color = palette.emerald)
        }
        if (!state.connected) {
            Text("Нет связи с BMS. Подключитесь или включите демо-режим, иначе замер не получит ток.", color = palette.amber)
            AmberButton("Демо-режим", Modifier.fillMaxWidth(), viewModel::connectDemo)
        }
        AmberButton(if (cap.running) "Стоп" else "Старт замера", Modifier.fillMaxWidth()) {
            if (cap.running) viewModel.stopCapacityTest() else viewModel.startCapacityTest()
        }
        AmberButton("Сбросить счётчик", Modifier.fillMaxWidth(), viewModel::resetCapacityTest)
        AmberButton("Назад", Modifier.fillMaxWidth(), onBack)
        if (state.capacityHistory.isEmpty()) {
            Text("История замеров пока пуста.", color = palette.muted)
        }
        state.capacityHistory.forEach { item ->
            ObsidianCard(Modifier.fillMaxWidth()) {
                Text("%.3f А·ч · %.1f Вт·ч · SoH %.1f%%".format(item.dischargedAh, item.dischargedWh, item.sohPercent), color = palette.text, fontWeight = FontWeight.Bold)
                Text(item.reason, color = palette.muted)
            }
        }
    }
}
