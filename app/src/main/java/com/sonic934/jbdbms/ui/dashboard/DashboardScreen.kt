package com.sonic934.jbdbms.ui.dashboard

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonic934.jbdbms.ui.BmsUiState
import com.sonic934.jbdbms.ui.BmsViewModel
import kotlin.math.abs

@Composable
fun DashboardScreen(viewModel: BmsViewModel, state: BmsUiState) {
    val info = state.basicInfo
    val cells = state.cells
    var pendingMos by remember { mutableStateOf<Pair<Boolean, Boolean>?>(null) }

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Монитор", style = MaterialTheme.typography.headlineMedium)
        StatusPill(if (state.connected) state.status else "Нет соединения")

        if (info == null) {
            Card(Modifier.fillMaxWidth()) { Text("Ожидание телеметрии…", modifier = Modifier.padding(16.dp)) }
            return
        }

        if (info.protections.anyActive) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Активные защиты", fontWeight = FontWeight.Bold)
                    info.protections.activeRussianLabels().forEach { Text("• $it") }
                }
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                SocGauge(info.rsocPercent)
                Spacer(Modifier.width(16.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("%.2f В".format(info.packVoltageV), fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Text("%+.2f А    %+.0f Вт".format(info.currentA, info.powerW), fontSize = 18.sp)
                    Text("%.2f / %.2f А·ч".format(info.residualCapacityAh, info.nominalCapacityAh))
                    Text("%.0f Вт·ч осталось".format(state.remainingWh))
                    Text("До разряда: ${state.timeToEmpty}")
                    Text("До полного: ${state.timeToFull}")
                }
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Модель: ${state.hardware?.model ?: "—"}   ПО ${info.softwareVersion}")
                Text("Дата: ${info.productionDateText}   ${info.cellCount}S   циклы ${info.cycles}")
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MosCard("Заряд (CHG)", info.fet.chargeEnabled, Modifier.weight(1f)) { enable ->
                if (!enable) pendingMos = true to info.fet.dischargeEnabled else viewModel.toggleCharge(true)
            }
            MosCard("Разряд (DSG)", info.fet.dischargeEnabled, Modifier.weight(1f)) { enable ->
                if (!enable) pendingMos = info.fet.chargeEnabled to false else viewModel.toggleDischarge(true)
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Сессия", fontWeight = FontWeight.SemiBold)
                    OutlinedButton(onClick = viewModel::resetSession) { Text("Сброс") }
                }
                Text("Заряд %.3f А·ч / %.1f Вт·ч".format(state.session.chargedAh, state.session.chargedWh))
                Text("Разряд %.3f А·ч / %.1f Вт·ч".format(state.session.dischargedAh, state.session.dischargedWh))
                Text("Пик заряд %.2f А   пик разряд %.2f А".format(state.session.peakChargeA, state.session.peakDischargeA))
                Text("Пик мощности %.0f Вт   макс ΔV ${state.session.maxDeltaMv} мВ".format(state.session.peakPowerW))
                if (state.session.minPackV.isFinite()) {
                    Text("U пакета %.2f…%.2f В".format(state.session.minPackV, state.session.maxPackV))
                }
            }
        }

        if (cells != null && cells.millivolts.isNotEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Ячейки", fontWeight = FontWeight.SemiBold)
                    Text("Мин ${cells.minMv}  Макс ${cells.maxMv}  Среднее ${cells.avgMv}  ΔV ${cells.deltaMv} мВ")
                    CellBars(cells.millivolts, cells.minMv, cells.maxMv, info)
                    cells.millivolts.forEachIndexed { index, mv ->
                        val session = state.cellSession
                        val avgDev = mv - cells.avgMv
                        val ir = session?.irMilliOhm?.getOrNull(index)
                        val health = when {
                            abs(avgDev) > 40 -> MaterialTheme.colorScheme.error
                            abs(avgDev) > 20 -> MaterialTheme.colorScheme.tertiary
                            else -> MaterialTheme.colorScheme.primary
                        }
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(10.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Ячейка ${index + 1}", fontWeight = FontWeight.SemiBold)
                                    Text("$mv мВ", color = health, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                                }
                                Text("Отклонение %+d мВ".format(avgDev))
                                if (session != null) {
                                    Text("Сессия ${session.minMv[index]}…${session.maxMv[index]} мВ")
                                }
                                if (ir != null && !ir.isNaN()) Text("Оценка Rвн %.1f мОм".format(ir))
                                if (info.isBalancing(index)) Text("Балансировка", color = MaterialTheme.colorScheme.tertiary)
                            }
                        }
                    }
                }
            }
        }

        if (info.temperaturesC.isNotEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("NTC", fontWeight = FontWeight.SemiBold)
                    info.temperaturesC.forEachIndexed { i, t -> Text("NTC ${i + 1}: %.1f °C".format(t), fontSize = 20.sp) }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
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
            dismissButton = { TextButton(onClick = { pendingMos = null }) { Text("Отмена") } },
        )
    }
}

@Composable
private fun StatusPill(text: String) {
    Text(
        text,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surface).padding(horizontal = 12.dp, vertical = 6.dp),
        style = MaterialTheme.typography.labelMedium,
    )
}

@Composable
private fun SocGauge(soc: Int) {
    val animated by animateFloatAsState(soc / 100f, label = "soc")
    val color = MaterialTheme.colorScheme.primary
    Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawArc(Color.Gray.copy(alpha = 0.25f), -90f, 360f, false, style = Stroke(14.dp.toPx(), cap = StrokeCap.Round))
            drawArc(color, -90f, 360f * animated, false, style = Stroke(14.dp.toPx(), cap = StrokeCap.Round))
        }
        Text("$soc%", fontWeight = FontWeight.Bold, fontSize = 22.sp)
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
private fun CellBars(cells: List<Int>, minMv: Int, maxMv: Int, info: com.sonic934.jbdbms.protocol.BasicInfo) {
    val span = (maxMv - minMv).coerceAtLeast(20)
    Row(Modifier.fillMaxWidth().height(110.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
        cells.forEachIndexed { index, mv ->
            val fraction = ((mv - minMv + 8).toFloat() / (span + 16)).coerceIn(0.15f, 1f)
            val color = when {
                info.isBalancing(index) -> Color(0xFFFFC107)
                mv == minMv -> Color(0xFFE53935)
                mv == maxMv -> Color(0xFF43A047)
                else -> MaterialTheme.colorScheme.primary
            }
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.width(12.dp).fillMaxHeight(fraction).clip(RoundedCornerShape(4.dp)).background(color))
                Text("${index + 1}", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
