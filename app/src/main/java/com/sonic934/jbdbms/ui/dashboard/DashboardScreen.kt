package com.sonic934.jbdbms.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonic934.jbdbms.ui.BmsUiState
import com.sonic934.jbdbms.ui.BmsViewModel

@Composable
fun DashboardScreen(viewModel: BmsViewModel, state: BmsUiState) {
    val info = state.basicInfo
    val cells = state.cells
    var pendingMos by remember { mutableStateOf<Pair<Boolean, Boolean>?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Мониторинг", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(if (state.connected) state.status else "Нет соединения. Подключитесь или включите демо-режим.")

        if (info == null) {
            Card(Modifier.fillMaxWidth()) {
                Text("Ожидание телеметрии…", modifier = Modifier.padding(16.dp))
            }
            return
        }

        if (info.protections.anyActive) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Активные защиты", fontWeight = FontWeight.Bold)
                    info.protections.activeRussianLabels().forEach { Text("• $it") }
                }
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Заряд ${info.rsocPercent}%", fontWeight = FontWeight.SemiBold)
                LinearProgressIndicator(
                    progress = { info.rsocPercent / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(RoundedCornerShape(8.dp)),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Metric("Напряжение", "%.2f В".format(info.packVoltageV))
                    Metric("Ток", "%+.2f А".format(info.currentA))
                    Metric("Мощность", "%+.0f Вт".format(info.powerW))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Metric("Остаток", "%.2f А·ч".format(info.residualCapacityAh))
                    Metric("Номинал", "%.2f А·ч".format(info.nominalCapacityAh))
                    Metric("Циклы", info.cycles.toString())
                }
                Text("Модель: ${state.hardware?.model ?: "—"}   ПО ${info.softwareVersion}")
                Text("Дата производства: ${info.productionDateText}   Ячеек: ${info.cellCount}S")
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MosCard(
                title = "Заряд (CHG)",
                enabled = info.fet.chargeEnabled,
                modifier = Modifier.weight(1f),
                onToggle = { enable ->
                    if (!enable) pendingMos = true to info.fet.dischargeEnabled else viewModel.toggleCharge(true)
                },
            )
            MosCard(
                title = "Разряд (DSG)",
                enabled = info.fet.dischargeEnabled,
                modifier = Modifier.weight(1f),
                onToggle = { enable ->
                    if (!enable) pendingMos = info.fet.chargeEnabled to false else viewModel.toggleDischarge(true)
                },
            )
        }

        if (cells != null && cells.millivolts.isNotEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Напряжения ячеек", fontWeight = FontWeight.SemiBold)
                    Text(
                        "Мин ${cells.minMv} мВ   Макс ${cells.maxMv} мВ   Среднее ${cells.avgMv} мВ   ΔV ${cells.deltaMv} мВ",
                    )
                    CellBars(cells.millivolts, cells.minMv, cells.maxMv, info)
                    cells.millivolts.chunked(2).forEachIndexed { row, pair ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEachIndexed { col, mv ->
                                val index = row * 2 + col
                                val balancing = info.isBalancing(index)
                                val highlight = when (index) {
                                    cells.minIndex -> MaterialTheme.colorScheme.error
                                    cells.maxIndex -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                                Card(Modifier.weight(1f)) {
                                    Column(Modifier.padding(10.dp)) {
                                        Text("Ячейка ${index + 1}", style = MaterialTheme.typography.labelMedium)
                                        Text("$mv мВ", color = highlight, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                                        if (balancing) Text("Балансировка", color = MaterialTheme.colorScheme.tertiary)
                                    }
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        if (info.temperaturesC.isNotEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Датчики температуры NTC", fontWeight = FontWeight.SemiBold)
                    info.temperaturesC.forEachIndexed { index, temp ->
                        Text("NTC ${index + 1}: %.1f °C".format(temp), fontSize = 20.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    pendingMos?.let { (chg, dsg) ->
        val disablingCharge = !chg && (info?.fet?.chargeEnabled == true)
        val disablingDischarge = !dsg && (info?.fet?.dischargeEnabled == true)
        AlertDialog(
            onDismissRequest = { pendingMos = null },
            title = { Text("Подтверждение") },
            text = {
                Text(
                    when {
                        disablingDischarge -> "Отключить MOSFET разряда? Нагрузка будет обесточена."
                        disablingCharge -> "Отключить MOSFET заряда? Заряд батареи остановится."
                        else -> "Изменить состояние силовых ключей?"
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (disablingCharge) viewModel.toggleCharge(false)
                    if (disablingDischarge) viewModel.toggleDischarge(false)
                    pendingMos = null
                }) { Text("Отключить") }
            },
            dismissButton = {
                TextButton(onClick = { pendingMos = null }) { Text("Отмена") }
            },
        )
    }
}

@Composable
private fun Metric(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Text(value, fontWeight = FontWeight.Bold, fontSize = 20.sp)
    }
}

@Composable
private fun MosCard(title: String, enabled: Boolean, modifier: Modifier, onToggle: (Boolean) -> Unit) {
    Card(modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(if (enabled) "Включён" else "Выключен", color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
            Switch(checked = enabled, onCheckedChange = onToggle)
        }
    }
}

@Composable
private fun CellBars(
    cells: List<Int>,
    minMv: Int,
    maxMv: Int,
    info: com.sonic934.jbdbms.protocol.BasicInfo,
) {
    val span = (maxMv - minMv).coerceAtLeast(20)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        cells.forEachIndexed { index, mv ->
            val fraction = ((mv - minMv + 8).toFloat() / (span + 16)).coerceIn(0.15f, 1f)
            val color = when {
                info.isBalancing(index) -> Color(0xFFFFC107)
                mv == minMv -> Color(0xFFE53935)
                mv == maxMv -> Color(0xFF43A047)
                else -> MaterialTheme.colorScheme.primary
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.Bottom,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .width(14.dp)
                        .fillMaxHeight(fraction)
                        .clip(RoundedCornerShape(4.dp))
                        .background(color),
                )
                Text("${index + 1}", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
