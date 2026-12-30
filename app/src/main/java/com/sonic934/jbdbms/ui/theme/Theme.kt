package com.sonic934.jbdbms.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

data class BmsPalette(
    val dark: Boolean,
    val oceanTop: Color,
    val oceanMid: Color,
    val oceanBottom: Color,
    val background: Color,
    val card: Color,
    val cardBorder: Color,
    val glass: Color,
    val glassBorder: Color,
    val text: Color,
    val muted: Color,
    val faint: Color,
    val amber: Color,
    val emerald: Color,
    val coral: Color,
    val blue: Color,
    val orange: Color,
    val navBar: Color,
    val navSelected: Color,
    val navIdle: Color,
    val chipOff: Color,
    val onAmber: Color,
    val dialTick: Color,
    val dialTrack: Color,
    val idleCurrent: Color,
    val cellTrack: Color,
    val cellRow: Color,
    val cellIdleRing: Color,
    val mapBg: Color,
    val mapScale: Color,
    val segmentOn: Color,
    val segmentOff: Color,
    val ghost: Color,
    val cyan: Color,
    val fieldBorder: Color,
    val fieldBorderFocused: Color,
    val fieldContainer: Color,
) {
    val oceanBrush: Brush get() = Brush.verticalGradient(listOf(oceanTop, oceanMid, oceanBottom))
    val lightSystemBars: Boolean get() = !dark
}

object BmsPalettes {
    val Dark = BmsPalette(
        dark = true,
        oceanTop = Color(0xFF071B34),
        oceanMid = Color(0xFF0A3352),
        oceanBottom = Color(0xFF0B5056),
        background = Color(0xFF0A0F17),
        card = Color(0xFF131C28),
        cardBorder = Color(0xFF1F2D3D),
        glass = Color.White.copy(alpha = 0.06f),
        glassBorder = Color.White.copy(alpha = 0.16f),
        text = Color(0xFFF4F7FB),
        muted = Color.White.copy(alpha = 0.70f),
        faint = Color.White.copy(alpha = 0.55f),
        amber = Color(0xFFF5A623),
        emerald = Color(0xFF22C55E),
        coral = Color(0xFFEF4444),
        blue = Color(0xFF3B82F6),
        orange = Color(0xFFF97316),
        navBar = Color(0xFF0A0F17),
        navSelected = Color.White,
        navIdle = Color.White.copy(alpha = 0.45f),
        chipOff = Color(0xFF1F2D3D),
        onAmber = Color(0xFF1A1204),
        dialTick = Color.White,
        dialTrack = Color.White.copy(alpha = 0.12f),
        idleCurrent = Color.White,
        cellTrack = Color(0xFF0B1F24),
        cellRow = Color.White.copy(alpha = 0.05f),
        cellIdleRing = Color.White.copy(alpha = 0.45f),
        mapBg = Color(0xFF0B1220),
        mapScale = Color.White,
        segmentOn = Color.White.copy(alpha = 0.16f),
        segmentOff = Color.White.copy(alpha = 0.05f),
        ghost = Color.White.copy(alpha = 0.08f),
        cyan = Color(0xFF67E8F9),
        fieldBorder = Color(0xFF6B7C90),
        fieldBorderFocused = Color(0xFFF5A623),
        fieldContainer = Color(0xFF0A0F17),
    )

    val Light = BmsPalette(
        dark = false,
        oceanTop = Color(0xFFE7F4FC),
        oceanMid = Color(0xFFD4EAF6),
        oceanBottom = Color(0xFFC5E4EA),
        background = Color(0xFFF4F6F9),
        card = Color(0xFFFFFFFF),
        cardBorder = Color(0xFFDCE3EC),
        glass = Color.White.copy(alpha = 0.78f),
        glassBorder = Color(0xFFDCE3EC),
        text = Color(0xFF0F172A),
        muted = Color(0xFF334155),
        faint = Color(0xFF64748B),
        amber = Color(0xFFE59400),
        emerald = Color(0xFF15803D),
        coral = Color(0xFFDC2626),
        blue = Color(0xFF2563EB),
        orange = Color(0xFFEA580C),
        navBar = Color(0xFFFFFFFF),
        navSelected = Color(0xFF0F172A),
        navIdle = Color(0xFF64748B),
        chipOff = Color(0xFFE2E8F0),
        onAmber = Color(0xFF1A1204),
        dialTick = Color(0xFF0F172A),
        dialTrack = Color(0xFF0F172A).copy(alpha = 0.12f),
        idleCurrent = Color(0xFF0F172A),
        cellTrack = Color(0xFFE8EEF4),
        cellRow = Color.White.copy(alpha = 0.82f),
        cellIdleRing = Color(0xFF94A3B8),
        mapBg = Color(0xFFE8EEF4),
        mapScale = Color(0xFF0F172A),
        segmentOn = Color.White.copy(alpha = 0.88f),
        segmentOff = Color.White.copy(alpha = 0.42f),
        ghost = Color(0xFF0F172A).copy(alpha = 0.08f),
        cyan = Color(0xFF0E7490),
        fieldBorder = Color(0xFF64748B),
        fieldBorderFocused = Color(0xFFE59400),
        fieldContainer = Color(0xFFFFFFFF),
    )

    fun of(dark: Boolean): BmsPalette = if (dark) Dark else Light
}

val LocalBmsPalette = staticCompositionLocalOf { BmsPalettes.Dark }

@Composable
fun bmsPalette(): BmsPalette = LocalBmsPalette.current

private val DarkColors = darkColorScheme(
    primary = BmsPalettes.Dark.amber,
    onPrimary = BmsPalettes.Dark.onAmber,
    secondary = BmsPalettes.Dark.emerald,
    tertiary = BmsPalettes.Dark.blue,
    error = BmsPalettes.Dark.coral,
    background = BmsPalettes.Dark.background,
    surface = BmsPalettes.Dark.card,
    onBackground = BmsPalettes.Dark.text,
    onSurface = BmsPalettes.Dark.text,
    surfaceVariant = BmsPalettes.Dark.card,
    onSurfaceVariant = BmsPalettes.Dark.muted,
    outline = BmsPalettes.Dark.fieldBorder,
)

private val LightColors = lightColorScheme(
    primary = BmsPalettes.Light.amber,
    onPrimary = BmsPalettes.Light.onAmber,
    secondary = BmsPalettes.Light.emerald,
    tertiary = BmsPalettes.Light.blue,
    error = BmsPalettes.Light.coral,
    background = BmsPalettes.Light.background,
    surface = BmsPalettes.Light.card,
    onBackground = BmsPalettes.Light.text,
    onSurface = BmsPalettes.Light.text,
    surfaceVariant = Color(0xFFEFF3F8),
    onSurfaceVariant = BmsPalettes.Light.muted,
    outline = BmsPalettes.Light.fieldBorder,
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
    val palette = BmsPalettes.of(darkTheme)
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = palette.lightSystemBars
                isAppearanceLightNavigationBars = palette.lightSystemBars
            }
        }
    }
    CompositionLocalProvider(LocalBmsPalette provides palette) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = AppTypography,
            content = content,
        )
    }
}
