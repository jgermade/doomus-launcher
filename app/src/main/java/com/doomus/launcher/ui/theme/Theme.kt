package com.doomus.launcher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import com.doomus.launcher.model.AppearanceSettings

@Composable
fun DoomusTheme(
    accentColor: Color = Color(AppearanceSettings.DEFAULT_ACCENT_COLOR),
    content: @Composable () -> Unit,
) {
    val colorScheme = remember(accentColor) {
        darkColorScheme(
            primary = accentColor,
            onPrimary = Color(0xFF0A1929),
            surface = Color(0xCC16181D),
            onSurface = Color(0xFFE6EDF3),
            surfaceVariant = Color(0x99262A33),
            onSurfaceVariant = Color(0xFFB3BDC9),
            background = Color.Transparent,
            onBackground = Color(0xFFE6EDF3),
        )
    }
    MaterialTheme(
        colorScheme = colorScheme,
        content = content,
    )
}
