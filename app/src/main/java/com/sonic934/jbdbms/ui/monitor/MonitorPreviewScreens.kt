package com.sonic934.jbdbms.ui.monitor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonic934.jbdbms.analytics.TripStats
import com.sonic934.jbdbms.ui.components.AmberButton
import com.sonic934.jbdbms.ui.components.GlassCard
import com.sonic934.jbdbms.ui.components.Speedometer
import com.sonic934.jbdbms.ui.components.StatCircle
import com.sonic934.jbdbms.ui.theme.JbdBmsTheme
import com.sonic934.jbdbms.ui.theme.LocalBmsPalette
import com.sonic934.jbdbms.ui.trip.TripUiFormat

@Composable
fun DrivingPreviewScreen(
    speedKmh: Double = 16.5,
    scale: Int = 60,
    soc: Int = 62,
    remainingRangeKm: Double? = null,
    trip: TripStats = TripStats(),
    dischargedAh: Double = 0.0,
) {
    JbdBmsTheme(darkTheme = true) {
        val palette = LocalBmsPalette.current
        Column(
            Modifier.fillMaxSize().background(palette.oceanBrush).padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("SP14S004-13S", color = palette.text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("DEMO:SP14S004", color = palette.muted, fontSize = 12.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PreviewSeg("Монитор", selected = false, Modifier.weight(1f))
                PreviewSeg("Режим поездки", selected = true, Modifier.weight(1f))
            }
            Speedometer(
                speedKmh = speedKmh,
                scale = scale,
                soc = soc,
                onCycleScale = {},
                remainingRangeKm = remainingRangeKm,
            )
            GlassCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Поездка", color = palette.text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("трек не пишется", color = palette.faint)
                    }
                    Text("Демо · шкала $scale", color = palette.muted)
                    Text("Батарея 48,0 В · -2,2 А · -106 Вт", color = palette.text)
                    Text(
                        TripUiFormat.consumptionLine(trip, dischargedAh, speedKmh),
                        color = palette.muted,
                        fontSize = 12.sp,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AmberButton("Старт трека", Modifier.weight(1f)) {}
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(palette.ghost).padding(12.dp),
                            contentAlignment = Alignment.Center,
                        ) { Text("Сбросить", color = palette.text) }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
fun MonitorBadgesPreview(
    temperature: String = "24,8",
    remaining: String = "8 ч 27 мин",
    voltage: String = "48,0",
) {
    JbdBmsTheme(darkTheme = true) {
        val palette = LocalBmsPalette.current
        Column(
            Modifier.fillMaxSize().background(palette.oceanBrush).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Монитор", color = palette.text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                StatCircle(temperature, "Температура (°C)", palette.blue)
                StatCircle(remaining, "Осталось времени", palette.orange)
                StatCircle(voltage, "Общее напряжение (В)", palette.emerald)
            }
        }
    }
}

@Composable
private fun PreviewSeg(text: String, selected: Boolean, modifier: Modifier) {
    val palette = LocalBmsPalette.current
    Box(
        modifier.clip(RoundedCornerShape(22.dp))
            .background(if (selected) palette.segmentOn else palette.segmentOff)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = palette.text, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) }
}
