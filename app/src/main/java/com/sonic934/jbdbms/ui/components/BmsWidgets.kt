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
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.sonic934.jbdbms.ui.theme.LocalBmsPalette
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun GlassCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val palette = LocalBmsPalette.current
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier
            .wrapContentHeight()
            .clip(shape)
            .background(palette.glass)
            .border(1.dp, palette.glassBorder, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(12.dp),
    ) { content() }
}

@Composable
fun ObsidianCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val palette = LocalBmsPalette.current
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier
            .clip(shape)
            .background(palette.card)
            .border(1.dp, palette.cardBorder, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}

@Composable
fun AmberButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val palette = LocalBmsPalette.current
    Box(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(palette.amber)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = palette.onAmber, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val palette = LocalBmsPalette.current
    Box(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(palette.ghost)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = palette.text, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun BmsOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    singleLine: Boolean = false,
) {
    val palette = LocalBmsPalette.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = label?.let { text -> { Text(text) } },
        supportingText = supportingText,
        isError = isError,
        singleLine = singleLine,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = palette.text,
            unfocusedTextColor = palette.text,
            disabledTextColor = palette.muted,
            errorTextColor = palette.text,
            focusedContainerColor = palette.fieldContainer,
            unfocusedContainerColor = palette.fieldContainer,
            disabledContainerColor = palette.fieldContainer,
            errorContainerColor = palette.fieldContainer,
            cursorColor = palette.amber,
            errorCursorColor = palette.coral,
            focusedBorderColor = palette.fieldBorderFocused,
            unfocusedBorderColor = palette.fieldBorder,
            disabledBorderColor = palette.fieldBorder.copy(alpha = 0.55f),
            errorBorderColor = palette.coral,
            focusedLabelColor = palette.amber,
            unfocusedLabelColor = palette.muted,
            disabledLabelColor = palette.faint,
            errorLabelColor = palette.coral,
            focusedSupportingTextColor = palette.muted,
            unfocusedSupportingTextColor = palette.muted,
            errorSupportingTextColor = palette.coral,
            focusedPlaceholderColor = palette.faint,
            unfocusedPlaceholderColor = palette.faint,
        ),
    )
}

@Composable
fun CurrentDial(currentA: Double, soc: Int, modifier: Modifier = Modifier) {
    val palette = LocalBmsPalette.current
    val animatedSoc by animateFloatAsState(soc / 100f, label = "soc")
    val animatedCurrent by animateFloatAsState(currentA.toFloat(), label = "i")
    val currentColor = when {
        animatedCurrent > 0.05f -> palette.emerald
        animatedCurrent < -0.05f -> palette.cyan
        else -> palette.idleCurrent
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
                    palette.dialTick.copy(alpha = if (i % 6 == 0) 0.55f else 0.22f),
                    Offset(cx + inner * cos(angle).toFloat(), cy + inner * sin(angle).toFloat()),
                    Offset(cx + radius * cos(angle).toFloat(), cy + radius * sin(angle).toFloat()),
                    strokeWidth = if (i % 6 == 0) 3f else 1.6f,
                )
            }
            drawArc(
                color = palette.dialTrack,
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = Offset(18.dp.toPx(), 28.dp.toPx()),
                size = Size(size.width - 36.dp.toPx(), size.height - 36.dp.toPx()),
                style = Stroke(10.dp.toPx(), cap = StrokeCap.Round),
            )
            drawArc(
                color = palette.emerald,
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
            Text("А", color = palette.muted, fontSize = 16.sp)
        }
        Row(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("0%", color = palette.muted, fontSize = 11.sp)
            Text("$soc%", color = palette.emerald, fontWeight = FontWeight.Bold)
            Text("100%", color = palette.muted, fontSize = 11.sp)
        }
    }
}

@Composable
fun Speedometer(speedKmh: Double, scale: Int, soc: Int, onCycleScale: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalBmsPalette.current
    val fraction = (speedKmh / scale).toFloat().coerceIn(0f, 1f)
    val animated by animateFloatAsState(fraction, label = "spd")
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(260.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 14.dp.toPx()
                drawArc(
                    palette.dialTrack,
                    150f,
                    240f,
                    false,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                    topLeft = Offset(20.dp.toPx(), 20.dp.toPx()),
                    size = Size(size.width - 40.dp.toPx(), size.height - 40.dp.toPx()),
                )
                drawArc(
                    palette.amber,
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
                    drawCircle(palette.dialTick.copy(alpha = 0.7f), 3f, Offset(x, y))
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("%.1f".format(speedKmh).replace('.', ','), color = palette.text, fontSize = 52.sp, fontWeight = FontWeight.Bold)
                Text("км/ч", color = palette.muted)
                Text(
                    "GPS · шкала $scale",
                    color = palette.amber,
                    modifier = Modifier.clickable(onClick = onCycleScale).padding(top = 4.dp),
                    fontSize = 12.sp,
                )
            }
            Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("0", color = palette.muted, fontSize = 11.sp)
                Text("${scale / 4}", color = palette.muted, fontSize = 11.sp)
                Text("${scale / 2}", color = palette.text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("${scale * 3 / 4}", color = palette.muted, fontSize = 11.sp)
                Text("$scale", color = palette.muted, fontSize = 11.sp)
            }
        }
        SocArc(soc)
    }
}

@Composable
fun SocArc(soc: Int) {
    val palette = LocalBmsPalette.current
    val animated by animateFloatAsState(soc / 100f, label = "soc2")
    Box(Modifier.fillMaxWidth().height(70.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawArc(
                palette.dialTrack,
                150f,
                240f,
                false,
                style = Stroke(8.dp.toPx(), cap = StrokeCap.Round),
                topLeft = Offset(40.dp.toPx(), 4.dp.toPx()),
                size = Size(size.width - 80.dp.toPx(), size.height + 20.dp.toPx()),
            )
            drawArc(
                palette.emerald,
                150f,
                240f * animated,
                false,
                style = Stroke(8.dp.toPx(), cap = StrokeCap.Round),
                topLeft = Offset(40.dp.toPx(), 4.dp.toPx()),
                size = Size(size.width - 80.dp.toPx(), size.height + 20.dp.toPx()),
            )
        }
        Text("$soc%", color = palette.emerald, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun StatCircle(value: String, label: String, color: Color, onClick: (() -> Unit)? = null) {
    val palette = LocalBmsPalette.current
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
        Text(label, color = palette.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp), maxLines = 2)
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
    val palette = LocalBmsPalette.current
    val fillColor = when {
        min -> Color(0xFFF59E0B)
        max -> palette.emerald
        else -> Color(0xFF34D399)
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.cellRow)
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
                .background(palette.cellTrack)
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
                color = palette.text,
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
                .border(2.dp, if (balancing) palette.amber else palette.cellIdleRing, CircleShape)
                .background(if (balancing) palette.amber.copy(alpha = 0.8f) else Color.Transparent),
        )
    }
}

fun cellFill(mv: Int, uvp: Int, ovp: Int): Float {
    val lo = uvp.coerceAtLeast(2000)
    val hi = ovp.coerceAtLeast(lo + 100)
    return ((mv - lo).toFloat() / (hi - lo)).coerceIn(0f, 1f)
}
