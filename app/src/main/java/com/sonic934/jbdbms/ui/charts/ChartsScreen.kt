package com.sonic934.jbdbms.ui.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sonic934.jbdbms.analytics.ChartSample
import com.sonic934.jbdbms.ui.BmsUiState
import com.sonic934.jbdbms.ui.BmsViewModel

@Composable
fun ChartsScreen(viewModel: BmsViewModel, state: BmsUiState) {
    val samples = state.chartSamples
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Графики", style = MaterialTheme.typography.headlineMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(60_000L to "1 мин", 300_000L to "5 мин", 900_000L to "15 мин").forEach { (ms, label) ->
                FilterChip(selected = state.chartWindowMs == ms, onClick = { viewModel.setChartWindow(ms) }, label = { Text(label) })
            }
        }
        ChartCard("Напряжение пакета, В", samples, MaterialTheme.colorScheme.primary) { it.voltageV.toFloat() }
        ChartCard("Ток, А", samples, MaterialTheme.colorScheme.secondary) { it.currentA.toFloat() }
        ChartCard("Мощность, Вт", samples, MaterialTheme.colorScheme.tertiary) { it.powerW.toFloat() }
        ChartCard("ΔV ячеек, мВ", samples, Color(0xFFFF8A65)) { it.deltaMv.toFloat() }
        ChartCard("NTC 1, °C", samples, Color(0xFF81D4FA)) { it.temperaturesC.getOrNull(0)?.toFloat() ?: 0f }
        if (samples.any { it.temperaturesC.size > 1 }) {
            ChartCard("NTC 2, °C", samples, Color(0xFFCE93D8)) { it.temperaturesC.getOrNull(1)?.toFloat() ?: 0f }
        }
    }
}

@Composable
private fun ChartCard(title: String, samples: List<ChartSample>, color: Color, value: (ChartSample) -> Float) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            val last = samples.lastOrNull()?.let(value)
            if (last != null) Text("%.2f".format(last))
            Canvas(Modifier.fillMaxWidth().height(140.dp).padding(top = 8.dp)) {
                if (samples.size < 2) return@Canvas
                val values = samples.map(value)
                val min = values.min()
                val max = values.max()
                val span = (max - min).takeIf { it > 0.01f } ?: 1f
                val path = Path()
                values.forEachIndexed { i, v ->
                    val x = size.width * i / (values.size - 1).coerceAtLeast(1)
                    val y = size.height - ((v - min) / span) * size.height
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, color, style = Stroke(width = 4f))
                drawLine(Color.Gray.copy(alpha = 0.3f), Offset(0f, size.height), Offset(size.width, size.height), 2f)
            }
        }
    }
}
