package com.sonic934.jbdbms.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object BmsColors {
    val OceanTop = Color(0xFF071B34)
    val OceanMid = Color(0xFF0A3352)
    val OceanBottom = Color(0xFF0B5056)
    val Obsidian = Color(0xFF0A0F17)
    val Slate = Color(0xFF131C28)
    val SlateBorder = Color(0xFF1F2D3D)
    val Amber = Color(0xFFF5A623)
    val Emerald = Color(0xFF22C55E)
    val Coral = Color(0xFFEF4444)
    val Blue = Color(0xFF3B82F6)
    val Orange = Color(0xFFF97316)
    val Glass = Color.White.copy(alpha = 0.06f)
    val GlassBorder = Color.White.copy(alpha = 0.16f)
    val NavBar = Color(0xFF0A0F17)

    val OceanBrush = Brush.verticalGradient(listOf(OceanTop, OceanMid, OceanBottom))
}

private val DarkColors = darkColorScheme(
    primary = BmsColors.Amber,
    onPrimary = Color(0xFF1A1204),
    secondary = BmsColors.Emerald,
    tertiary = BmsColors.Blue,
    error = BmsColors.Coral,
    background = BmsColors.Obsidian,
    surface = BmsColors.Slate,
    onBackground = Color(0xFFF4F7FB),
    onSurface = Color(0xFFF4F7FB),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFFD4890A),
    onPrimary = Color.White,
    secondary = Color(0xFF15803D),
    background = Color(0xFFF4F7FB),
    surface = Color.White,
    onBackground = Color(0xFF0A0F17),
    onSurface = Color(0xFF0A0F17),
)

private val AppTypography = Typography(
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 28.sp, fontFamily = FontFamily.SansSerif),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, fontFeatureSettings = "tnum"),
    bodyMedium = TextStyle(fontSize = 14.sp, fontFeatureSettings = "tnum"),
    labelMedium = TextStyle(fontSize = 12.sp, fontFeatureSettings = "tnum"),
)

@Composable
fun JbdBmsTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        content = content,
    )
}
