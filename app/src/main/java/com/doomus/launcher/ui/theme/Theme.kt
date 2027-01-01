package com.doomus.launcher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DoomusColorScheme = darkColorScheme(
    primary = Color(0xFF58A6FF),
    onPrimary = Color(0xFF0A1929),
    surface = Color(0xCC16181D),
    onSurface = Color(0xFFE6EDF3),
    surfaceVariant = Color(0x99262A33),
    onSurfaceVariant = Color(0xFFB3BDC9),
    background = Color.Transparent,
    onBackground = Color(0xFFE6EDF3),
)

@Composable
fun DoomusTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DoomusColorScheme,
        content = content,
    )
}
