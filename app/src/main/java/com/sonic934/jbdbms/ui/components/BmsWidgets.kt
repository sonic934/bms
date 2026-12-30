package com.sonic934.jbdbms.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonic934.jbdbms.ui.theme.BmsColors
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun GlassCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier
            .clip(shape)
            .background(BmsColors.Glass)
            .border(1.dp, BmsColors.GlassBorder, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(12.dp),
    ) { content() }
}

@Composable
fun ObsidianCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier
            .clip(shape)
            .background(BmsColors.Slate)
            .border(1.dp, BmsColors.SlateBorder, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}

@Composable
fun AmberButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(BmsColors.Amber)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color(0xFF1A1204), fontWeight = FontWeight.Bold)
    }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color.White, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun CurrentDial(currentA: Double, soc: Int, modifier: Modifier = Modifier) {
    val animatedSoc by animateFloatAsState(soc / 100f, label = "soc")
    val animatedCurrent by animateFloatAsState(currentA.toFloat(), label = "i")
    val currentColor = when {
        animatedCurrent > 0.05f -> BmsColors.Emerald
        animatedCurrent < -0.05f -> Color(0xFF67E8F9)
        else -> Color.White
    }
    Box(modifier.size(250.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width / 2
            val cy = size.height / 2
            val radius = size.minDimension / 2 - 8.dp.toPx()
            for (i in 0 until 72) {
                val angle = Math.toRadians((-90 + i * 5).toDouble())
                val inner = radius - if (i % 6 == 0) 16.dp.toPx() else 8.dp.toPx()
                drawLine(
                    Color.White.copy(alpha = if (i % 6 == 0) 0.55f else 0.22f),
                    Offset(cx + inner * cos(angle).toFloat(), cy + inner * sin(angle).toFloat()),
                    Offset(cx + radius * cos(angle).toFloat(), cy + radius * sin(angle).toFloat()),
                    strokeWidth = if (i % 6 == 0) 3f else 1.6f,
                )
            }
            drawArc(
                color = Color.White.copy(alpha = 0.12f),
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = Offset(18.dp.toPx(), 28.dp.toPx()),
                size = Size(size.width - 36.dp.toPx(), size.height - 36.dp.toPx()),
                style = Stroke(10.dp.toPx(), cap = StrokeCap.Round),
            )
            drawArc(
                color = BmsColors.Emerald,
                startAngle = 140f,
                sweepAngle = 260f * animatedSoc,
                useCenter = false,
                topLeft = Offset(18.dp.toPx(), 28.dp.toPx()),
                size = Size(size.width - 36.dp.toPx(), size.height - 36.dp.toPx()),
                style = Stroke(10.dp.toPx(), cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("%.2f".format(animatedCurrent).replace('.', ','), color = currentColor, fontSize = 48.sp, fontWeight = FontWeight.Bold, style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"))
            Text("А", color = Color.White.copy(alpha = 0.8f), fontSize = 16.sp)
        }
        Row(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("0%", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
            Text("$soc%", color = BmsColors.Emerald, fontWeight = FontWeight.Bold)
            Text("100%", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
        }
    }
}

@Composable
fun Speedometer(speedKmh: Double, scale: Int, soc: Int, onCycleScale: () -> Unit, modifier: Modifier = Modifier) {
    val fraction = (speedKmh / scale).toFloat().coerceIn(0f, 1f)
    val animated by animateFloatAsState(fraction, label = "spd")
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(260.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 14.dp.toPx()
                drawArc(
                    Color.White.copy(alpha = 0.12f),
                    150f,
                    240f,
                    false,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                    topLeft = Offset(20.dp.toPx(), 20.dp.toPx()),
                    size = Size(size.width - 40.dp.toPx(), size.height - 40.dp.toPx()),
                )
                drawArc(
                    BmsColors.Amber,
                    150f,
                    240f * animated,
                    false,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                    topLeft = Offset(20.dp.toPx(), 20.dp.toPx()),
                    size = Size(size.width - 40.dp.toPx(), size.height - 40.dp.toPx()),
                )
                val labels = listOf(0, scale / 4, scale / 2, scale * 3 / 4, scale)
                labels.forEachIndexed { index, _ ->
                    val angle = Math.toRadians((150 + 240.0 * index / 4.0))
                    val r = size.minDimension / 2 - 8.dp.toPx()
                    val x = size.width / 2 + r * cos(angle).toFloat()
                    val y = size.height / 2 + r * sin(angle).toFloat()
                    drawCircle(Color.White.copy(alpha = 0.7f), 3f, Offset(x, y))
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("%.1f".format(speedKmh).replace('.', ','), color = Color.White, fontSize = 52.sp, fontWeight = FontWeight.Bold)
                Text("км/ч", color = Color.White.copy(alpha = 0.8f))
                Text(
                    "GPS · шкала $scale",
                    color = BmsColors.Amber,
                    modifier = Modifier.clickable(onClick = onCycleScale).padding(top = 4.dp),
                    fontSize = 12.sp,
                )
            }
            Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("0", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
                Text("${scale / 4}", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
                Text("${scale / 2}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("${scale * 3 / 4}", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
                Text("$scale", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
            }
        }
        SocArc(soc)
    }
}

@Composable
fun SocArc(soc: Int) {
    val animated by animateFloatAsState(soc / 100f, label = "soc2")
    Box(Modifier.fillMaxWidth().height(70.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawArc(
                Color.White.copy(alpha = 0.12f),
                150f,
                240f,
                false,
                style = Stroke(8.dp.toPx(), cap = StrokeCap.Round),
                topLeft = Offset(40.dp.toPx(), 4.dp.toPx()),
                size = Size(size.width - 80.dp.toPx(), size.height + 20.dp.toPx()),
            )
            drawArc(
                BmsColors.Emerald,
                150f,
                240f * animated,
                false,
                style = Stroke(8.dp.toPx(), cap = StrokeCap.Round),
                topLeft = Offset(40.dp.toPx(), 4.dp.toPx()),
                size = Size(size.width - 80.dp.toPx(), size.height + 20.dp.toPx()),
            )
        }
        Text("$soc%", color = BmsColors.Emerald, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun StatCircle(value: String, label: String, color: Color, onClick: (() -> Unit)? = null) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(96.dp)) {
        Box(
            Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(color)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Text(value, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        Text(label, color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp), maxLines = 2)
    }
}

@Composable
fun CellBattery(
    index: Int,
    voltageMv: Int,
    fill: Float,
    min: Boolean,
    max: Boolean,
    balancing: Boolean,
    onClick: () -> Unit,
) {
    val fillColor = when {
        min -> Color(0xFFF59E0B)
        max -> BmsColors.Emerald
        else -> Color(0xFF34D399)
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .clickable(onClick = onClick)
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(fillColor),
            contentAlignment = Alignment.Center,
        ) { Text("$index", color = Color(0xFF052E16), fontWeight = FontWeight.Bold, fontSize = 11.sp) }
        Spacer(Modifier.width(6.dp))
        Box(
            Modifier
                .weight(1f)
                .height(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF0B1F24))
                .border(1.dp, fillColor.copy(alpha = 0.7f), RoundedCornerShape(8.dp)),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fill.coerceIn(0.08f, 1f))
                    .background(fillColor.copy(alpha = 0.85f)),
            )
            Text(
                "%.3f В".format(voltageMv / 1000.0).replace('.', ','),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center),
                fontSize = 13.sp,
            )
        }
        Spacer(Modifier.width(4.dp))
        Box(Modifier.width(6.dp).height(12.dp).clip(RoundedCornerShape(2.dp)).background(fillColor))
        Spacer(Modifier.width(6.dp))
        Box(
            Modifier
                .size(16.dp)
                .clip(CircleShape)
                .border(2.dp, if (balancing) BmsColors.Amber else Color.White.copy(alpha = 0.45f), CircleShape)
                .background(if (balancing) BmsColors.Amber.copy(alpha = 0.8f) else Color.Transparent),
        )
    }
}

fun cellFill(mv: Int, uvp: Int, ovp: Int): Float {
    val lo = uvp.coerceAtLeast(2000)
    val hi = ovp.coerceAtLeast(lo + 100)
    return ((mv - lo).toFloat() / (hi - lo)).coerceIn(0f, 1f)
}
