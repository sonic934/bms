package com.sonic934.jbdbms.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Green = Color(0xFF1B8A4A)
private val GreenDark = Color(0xFF3DDC84)
private val Amber = Color(0xFFE0A100)
private val Red = Color(0xFFD32F2F)

private val LightColors = lightColorScheme(
    primary = Green,
    onPrimary = Color.White,
    secondary = Color(0xFF1565C0),
    tertiary = Amber,
    error = Red,
    background = Color(0xFFF4F7F5),
    surface = Color.White,
    onBackground = Color(0xFF102018),
    onSurface = Color(0xFF102018),
)

private val DarkColors = darkColorScheme(
    primary = GreenDark,
    onPrimary = Color(0xFF00391A),
    secondary = Color(0xFF90CAF9),
    tertiary = Color(0xFFFFD54F),
    error = Color(0xFFFF8A80),
    background = Color(0xFF0E1411),
    surface = Color(0xFF17201B),
    onBackground = Color(0xFFE8F5E9),
    onSurface = Color(0xFFE8F5E9),
)

@Composable
fun JbdBmsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
