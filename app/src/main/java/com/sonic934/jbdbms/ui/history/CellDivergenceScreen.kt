package com.sonic934.jbdbms.ui.history

import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.sonic934.jbdbms.analytics.CellDivergenceAnalyzer
import com.sonic934.jbdbms.analytics.CellDivergenceMath
import com.sonic934.jbdbms.analytics.CellSnapshot
import com.sonic934.jbdbms.analytics.PackRegime
import com.sonic934.jbdbms.ui.BmsUiState
import com.sonic934.jbdbms.ui.BmsViewModel
import com.sonic934.jbdbms.ui.components.AmberButton
import com.sonic934.jbdbms.ui.components.GhostButton
import com.sonic934.jbdbms.ui.components.ObsidianCard
import com.sonic934.jbdbms.ui.theme.LocalBmsPalette
import java.io.File
import kotlin.math.abs

@Composable
fun CellDivergencePane(viewModel: BmsViewModel, state: BmsUiState) {
    val palette = LocalBmsPalette.current
    val context = LocalContext.current
    val samples = state.divergenceSamples
    val report = state.divergenceReport
    var windowDays by remember { mutableIntStateOf(7) }
    var restOnly by remember { mutableStateOf(false) }
    val now = samples.lastOrNull()?.timestampMs ?: System.currentTimeMillis()
    val windowed = remember(samples, windowDays, now) {
        val from = now - windowDays * 24L * 60 * 60 * 1000
        samples.filter { it.timestampMs >= from }
    }
    val windowReport = remember(windowed) { CellDivergenceAnalyzer.analyze(windowed) }
    val cellCount = windowed.maxOfOrNull { it.cellCount } ?: state.cells?.millivolts?.size ?: 0
    var selected by remember(cellCount, windowReport.worstCellIndex) {
        mutableStateOf(
            buildSet {
                windowReport.worstCellIndex?.let { add(it) }
                windowReport.ranks.take(3).forEach { add(it.index) }
                if (isEmpty() && cellCount > 0) add(0)
            },
        )
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Слежение за расхождением ячеек", color = palette.text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text(
            "Снимки пишутся по MAC батареи, пока открыто приложение или работает фоновый сервис. Старые точки прореживаются, чтобы журнал оставался компактным.",
            color = palette.muted,
            fontSize = 13.sp,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(1 to "1д", 7 to "7д", 30 to "30д", 90 to "90д").forEach { (days, label) ->
                Chip(label, windowDays == days) { windowDays = days }
            }
            Chip(if (restOnly) "Только покой" else "Все режимы", restOnly) { restOnly = !restOnly }
        }
        ObsidianCard(Modifier.fillMaxWidth()) {
            Text("Сводка", color = palette.text, fontWeight = FontWeight.Bold)
            Text("Батарея: ${state.deviceAddress.ifBlank { "нет связи" }}", color = palette.muted)
            Text("Снимков: ${windowReport.sampleCount}  ·  покой ${windowReport.restCount}  ·  нагрузка ${windowReport.loadCount}", color = palette.text)
            Text("ΔV сейчас: ${windowReport.latestDeltaMv} мВ", color = palette.text)
            Text(
                "ΔV в покое: ${windowReport.restDeltaMv?.let { "$it мВ" } ?: "мало данных"}",
                color = if ((windowReport.restDeltaMv ?: 0) >= 40) palette.coral else palette.amber,
                fontWeight = FontWeight.SemiBold,
            )
            windowReport.worstCellIndex?.let {
                Text("Сильнее всего уходит группа ${it + 1}", color = palette.coral, fontWeight = FontWeight.Bold)
            }
        }
        MultiChart(
            title = "ΔV, мВ",
            series = listOf(
                ChartSeries("все", palette.orange, windowReport.deltaTrend.map { it.second.toFloat() }),
                ChartSeries("покой", palette.amber, windowReport.restDeltaTrend.map { it.second.toFloat() }),
            ),
        )
        ObsidianCard(Modifier.fillMaxWidth()) {
            Text("Отклонение от среднего, мВ", color = palette.text, fontWeight = FontWeight.SemiBold)
            Text("Нажмите номер группы, чтобы показать или скрыть линию. Худшая подсвечена.", color = palette.muted, fontSize = 12.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                (0 until cellCount).forEach { index ->
                    val on = index in selected
                    val worst = index == windowReport.worstCellIndex
                    Text(
                        "${index + 1}",
                        color = if (on) palette.onAmber else palette.text,
                        fontWeight = if (worst) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier
                            .background(if (on) palette.amber else palette.chipOff, RoundedCornerShape(10.dp))
                            .clickable {
                                selected = if (on) selected - index else selected + index
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
            }
        }
        val deviationSeries = selected.sorted().map { index ->
            val color = cellColor(index, windowReport.worstCellIndex, palette.coral, palette.cyan, palette.emerald, palette.blue, palette.orange)
            val values = CellDivergenceAnalyzer.deviationSeries(windowed, index, restOnly).map { it.second }
            ChartSeries("Г${index + 1}", color, values)
        }
        MultiChart(title = "Отклонение выбранных групп", series = deviationSeries)
        ObsidianCard(Modifier.fillMaxWidth()) {
            Text("Рейтинг групп", color = palette.text, fontWeight = FontWeight.Bold)
            if (windowReport.ranks.isEmpty()) {
                Text("Недостаточно данных для рейтинга.", color = palette.muted)
            }
            windowReport.ranks.forEach { rank ->
                val restText = if (rank.restDeviationMv.isNaN()) "—" else "${CellDivergenceMath.formatMv(rank.restDeviationMv)} мВ"
                val sagText = if (rank.loadSamples == 0) "—" else "${CellDivergenceMath.formatMv(-rank.loadSagMv)} мВ"
                val leakText = if (rank.selfDischargeMvPerDay == 0.0) "—" else "%.1f мВ/сут".format(rank.selfDischargeMvPerDay).replace('.', ',')
                val worst = rank.index == windowReport.worstCellIndex
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(if (worst) palette.coral.copy(alpha = 0.12f) else palette.cellRow, RoundedCornerShape(12.dp))
                        .padding(8.dp),
                ) {
                    Text(
                        "Группа ${rank.index + 1} · ${rank.primaryIssue}",
                        color = if (worst) palette.coral else palette.text,
                        fontWeight = FontWeight.Bold,
                    )
                    Text("Покой к среднему: $restText   просадка: $sagText", color = palette.text, fontSize = 13.sp)
                    Text("Саморазряд: $leakText   точек покоя ${rank.restSamples}, нагрузки ${rank.loadSamples}", color = palette.muted, fontSize = 12.sp)
                }
            }
        }
        ObsidianCard(Modifier.fillMaxWidth()) {
            Text("Подсказки", color = palette.text, fontWeight = FontWeight.Bold)
            windowReport.hints.forEach { hint ->
                Text(
                    hint.textRu,
                    color = when (hint.severity) {
                        2 -> palette.coral
                        1 -> palette.amber
                        else -> palette.text
                    },
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AmberButton("Экспорт CSV", Modifier.weight(1f)) {
                val csv = viewModel.exportDivergenceCsv()
                if (csv.isBlank()) {
                    viewModel.showUserError("Журнал расхождения пуст")
                    return@AmberButton
                }
                val file = File(context.cacheDir, "jbd-cell-divergence.csv")
                file.writeText(csv)
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "text/csv"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(share, "Экспорт расхождения ячеек"))
            }
            GhostButton("Очистить", Modifier.weight(1f), viewModel::clearDivergence)
        }
        if (samples.isEmpty()) {
            Text("Пока нет сохранённых снимков. Подключите BMS или включите демо-режим.", color = palette.muted)
        }
        Text("Последний режим: ${lastRegime(samples)}", color = palette.faint, fontSize = 12.sp)
        // keep report in composition so live analysis stays warm
        if (report.sampleCount == 0 && samples.isNotEmpty()) {
            Text("Пересчёт журнала…", color = palette.faint, fontSize = 11.sp)
        }
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalBmsPalette.current
    Text(
        label,
        color = if (selected) palette.onAmber else palette.text,
        modifier = Modifier
            .background(if (selected) palette.amber else palette.card, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
    )
}

private data class ChartSeries(val label: String, val color: Color, val values: List<Float>)

@Composable
private fun MultiChart(title: String, series: List<ChartSeries>) {
    val palette = LocalBmsPalette.current
    ObsidianCard(Modifier.fillMaxWidth()) {
        Text(title, color = palette.text, fontWeight = FontWeight.SemiBold)
        val all = series.flatMap { it.values }
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            if (all.size < 2) return@Canvas
            val minV = all.min()
            val maxV = all.max()
            val span = (maxV - minV).takeIf { abs(it) > 0.5f } ?: 1f
            series.forEach { item ->
                if (item.values.size < 2) return@forEach
                val path = Path()
                item.values.forEachIndexed { i, v ->
                    val x = size.width * i / (item.values.size - 1)
                    val y = size.height - ((v - minV) / span) * size.height
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, item.color, style = Stroke(3.5f))
            }
            if (minV < 0f && maxV > 0f) {
                val y0 = size.height - ((0f - minV) / span) * size.height
                drawLine(palette.faint, Offset(0f, y0), Offset(size.width, y0), 1.5f)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            series.filter { it.values.isNotEmpty() }.forEach { item ->
                Text(item.label, color = item.color, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (all.size >= 2) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("мин ${all.min().toInt()}", color = palette.faint, fontSize = 11.sp)
                Text("макс ${all.max().toInt()}", color = palette.faint, fontSize = 11.sp)
            }
        }
    }
}

private fun cellColor(index: Int, worst: Int?, coral: Color, cyan: Color, emerald: Color, blue: Color, orange: Color): Color {
    if (index == worst) return coral
    return listOf(cyan, emerald, blue, orange, Color(0xFFA78BFA), Color(0xFFF472B6))[index % 6]
}

private fun lastRegime(samples: List<CellSnapshot>): String {
    val last = samples.lastOrNull() ?: return "нет данных"
    return when (CellDivergenceMath.regime(last.currentA)) {
        PackRegime.REST -> "покой"
        PackRegime.LOAD -> "нагрузка"
        PackRegime.CHARGE -> "заряд"
        PackRegime.OTHER -> "переходный"
    }
}
