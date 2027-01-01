package com.sonic934.jbdbms.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonic934.jbdbms.ui.theme.LocalBmsPalette
import com.sonic934.jbdbms.ui.trip.TripUiFormat
import kotlin.math.cos
import kotlin.math.min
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
fun Speedometer(
    speedKmh: Double,
    scale: Int,
    soc: Int,
    onCycleScale: () -> Unit,
    modifier: Modifier = Modifier,
    remainingRangeKm: Double? = null,
    hasFix: Boolean = true,
    sourceLabel: String? = null,
) {
    val palette = LocalBmsPalette.current
    val fraction = (speedKmh / scale.coerceAtLeast(1)).toFloat().coerceIn(0f, 1f)
    val animated by animateFloatAsState(fraction, label = "spd")
    val labels = SpeedometerGeometry.labels(scale)
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val gaugeSize = maxWidth.coerceAtMost(300.dp)
        val compact = gaugeSize < 250.dp
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(gaugeSize), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = (if (compact) 12.dp else 14.dp).toPx()
                    val inset = 18.dp.toPx()
                    val arcTopLeft = Offset(inset, inset)
                    val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                    drawArc(
                        palette.dialTrack,
                        SpeedometerGeometry.START_ANGLE_DEG,
                        SpeedometerGeometry.SWEEP_DEG,
                        false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(stroke, cap = StrokeCap.Round),
                    )
                    drawArc(
                        palette.amber,
                        SpeedometerGeometry.START_ANGLE_DEG,
                        SpeedometerGeometry.SWEEP_DEG * animated,
                        false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(stroke, cap = StrokeCap.Round),
                    )

                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val arcRadius = min(arcSize.width, arcSize.height) / 2f
                    val tickOuter = arcRadius - stroke / 2f - 3.dp.toPx()
                    val majorInner = tickOuter - 11.dp.toPx()
                    val minorInner = tickOuter - 6.dp.toPx()
                    val minorCount = 20
                    for (i in 0..minorCount) {
                        val major = i % 5 == 0
                        val angle = SpeedometerGeometry.START_ANGLE_DEG + SpeedometerGeometry.SWEEP_DEG * i / minorCount.toFloat()
                        val inner = if (major) majorInner else minorInner
                        val (x1, y1) = SpeedometerGeometry.polar(cx, cy, inner, angle)
                        val (x2, y2) = SpeedometerGeometry.polar(cx, cy, tickOuter, angle)
                        drawLine(
                            palette.dialTick.copy(alpha = if (major) 0.85f else 0.35f),
                            Offset(x1, y1),
                            Offset(x2, y2),
                            strokeWidth = if (major) 3.2f else 1.6f,
                        )
                    }

                    val labelRadius = majorInner - (if (compact) 13.dp else 15.dp).toPx()
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = palette.text.copy(alpha = 0.88f).toArgb()
                        textAlign = Paint.Align.CENTER
                        textSize = (if (compact) 11.sp else 12.sp).toPx()
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    }
                    val metrics = paint.fontMetrics
                    labels.forEachIndexed { index, value ->
                        val angle = SpeedometerGeometry.angleDeg(index)
                        val (x, y) = SpeedometerGeometry.polar(cx, cy, labelRadius, angle)
                        val textY = y - (metrics.ascent + metrics.descent) / 2f
                        drawContext.canvas.nativeCanvas.drawText("$value", x, textY, paint)
                    }
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = if (compact) 40.dp else 52.dp),
                ) {
                    Text(
                        if (hasFix) "%.1f".format(speedKmh).replace('.', ',') else "—",
                        color = palette.text,
                        fontSize = if (compact) 40.sp else 52.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text("км/ч", color = palette.muted)
                    Text(
                        sourceLabel ?: "GPS · шкала $scale",
                        color = palette.amber,
                        modifier = Modifier.clickable(onClick = onCycleScale).padding(top = 4.dp),
                        fontSize = 12.sp,
                    )
                }
            }
            BatteryChargeIndicator(soc = soc, remainingRangeKm = remainingRangeKm)
        }
    }
}

@Composable
fun SocArc(soc: Int, remainingRangeKm: Double? = null) {
    BatteryChargeIndicator(soc = soc, remainingRangeKm = remainingRangeKm)
}

@Composable
fun BatteryChargeIndicator(soc: Int, remainingRangeKm: Double? = null) {
    val palette = LocalBmsPalette.current
    val clamped = soc.coerceIn(0, 100)
    val animated by animateFloatAsState(clamped / 100f, label = "soc2")
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(palette.glass)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BatteryGlyph(fill = animated, color = palette.emerald, track = palette.dialTrack)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Заряд батареи", color = palette.muted, fontSize = 12.sp)
                Text(
                    "Заряд $clamped%",
                    color = palette.emerald,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    maxLines = 1,
                )
            }
        }
        Text(
            TripUiFormat.rangeLabel(remainingRangeKm),
            color = palette.muted,
            fontSize = 12.sp,
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(50))
                .background(palette.dialTrack),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animated.coerceIn(0.02f, 1f))
                    .background(palette.emerald),
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("0%", color = palette.faint, fontSize = 11.sp)
            Text("100%", color = palette.faint, fontSize = 11.sp)
        }
    }
}

@Composable
private fun BatteryGlyph(fill: Float, color: Color, track: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .width(28.dp)
                .height(16.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(track)
                .padding(2.dp),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fill.coerceIn(0.08f, 1f))
                    .clip(RoundedCornerShape(2.dp))
                    .background(color),
            )
        }
        Box(
            Modifier
                .padding(start = 1.dp)
                .width(3.dp)
                .height(8.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(color),
        )
    }
}

@Composable
fun StatCircle(value: String, label: String, color: Color, onClick: (() -> Unit)? = null) {
    val palette = LocalBmsPalette.current
    val wrapped = BadgeText.wrap(value)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(96.dp)) {
        BoxWithConstraints(
            Modifier
                .size(80.dp)
                .clip(CircleShape)
                .background(color)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            val font = BadgeText.fontSp(wrapped, maxWidth.value)
            Text(
                wrapped,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = font.sp,
                lineHeight = (font + 2f).sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Clip,
                modifier = Modifier.padding(horizontal = 8.dp).widthIn(max = 68.dp),
            )
        }
        Text(
            label,
            color = palette.muted,
            fontSize = 11.sp,
            modifier = Modifier.padding(top = 4.dp),
            maxLines = 2,
            textAlign = TextAlign.Center,
        )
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
