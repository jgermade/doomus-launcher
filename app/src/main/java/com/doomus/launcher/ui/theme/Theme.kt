package com.doomus.launcher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.doomus.launcher.model.AppearanceSettings

@Immutable
data class DoomusColors(
    val isDark: Boolean,
    val cardBg: Color,
    val cardBorder: Color,
    val subtleBg: Color,
    val subtleBorder: Color,
    val pillBg: Color,
    val pillBorder: Color,
    val chipUnselectedBg: Color,
    val badgeBg: Color,
    val divider: Color,
    val handle: Color,
    val popupBg: Color,
    val popupBorder: Color,
    val groupIconBg: Color,
    val groupIconBorder: Color,
    val reorderHighlight: Color,
    val emptySlotBorderDrag: Color,
    val emptySlotFillDrag: Color,
    val emptySlotBorderSubtle: Color,
    val emptySlotFillSubtle: Color,
    val dragGhostBg: Color,
    val widgetDragGhostBg: Color,
    val searchBarBg: Color,
    val widgetCardInnerBg: Color,
    val widgetPreviewBg: Color,
    val switchUncheckedTrack: Color,
    val switchUncheckedBorder: Color,
    val sliderInactiveTrack: Color,
    val swatchUnselectedBorder: Color,
    val danger: Color,
    val notificationDotBorder: Color,
)

private val DarkDoomusColors = DoomusColors(
    isDark = true,
    cardBg = Color(0x1AFFFFFF),
    cardBorder = Color(0x18FFFFFF),
    subtleBg = Color(0x14FFFFFF),
    subtleBorder = Color(0x1CFFFFFF),
    pillBg = Color(0x28FFFFFF),
    pillBorder = Color(0x1FFFFFFF),
    chipUnselectedBg = Color(0x1FFFFFFF),
    badgeBg = Color(0x26FFFFFF),
    divider = Color(0x33FFFFFF),
    handle = Color(0x66FFFFFF),
    popupBg = Color(0xF5191E29),
    popupBorder = Color(0x2EFFFFFF),
    groupIconBg = Color(0x55283040),
    groupIconBorder = Color(0x33FFFFFF),
    reorderHighlight = Color(0x26FFFFFF),
    emptySlotBorderDrag = Color(0x44FFFFFF),
    emptySlotFillDrag = Color(0x12FFFFFF),
    emptySlotBorderSubtle = Color(0x1CFFFFFF),
    emptySlotFillSubtle = Color(0x08FFFFFF),
    dragGhostBg = Color(0xB316181D),
    widgetDragGhostBg = Color(0xCC182030),
    searchBarBg = Color(0x24FFFFFF),
    widgetCardInnerBg = Color(0x28141820),
    widgetPreviewBg = Color(0x18FFFFFF),
    switchUncheckedTrack = Color(0x33FFFFFF),
    switchUncheckedBorder = Color(0x44FFFFFF),
    sliderInactiveTrack = Color(0x33FFFFFF),
    swatchUnselectedBorder = Color(0x44FFFFFF),
    danger = Color(0xFFFF7A85),
    notificationDotBorder = Color(0xFF14171F),
)

private val LightDoomusColors = DoomusColors(
    isDark = false,
    cardBg = Color(0x140F172A),
    cardBorder = Color(0x180F172A),
    subtleBg = Color(0x0E0F172A),
    subtleBorder = Color(0x1A0F172A),
    pillBg = Color(0x180F172A),
    pillBorder = Color(0x1F0F172A),
    chipUnselectedBg = Color(0x160F172A),
    badgeBg = Color(0x1A0F172A),
    divider = Color(0x260F172A),
    handle = Color(0x4D0F172A),
    popupBg = Color(0xF7F8FAFC),
    popupBorder = Color(0x220F172A),
    groupIconBg = Color(0x240F172A),
    groupIconBorder = Color(0x290F172A),
    reorderHighlight = Color(0x180F172A),
    emptySlotBorderDrag = Color(0x420F172A),
    emptySlotFillDrag = Color(0x100F172A),
    emptySlotBorderSubtle = Color(0x1A0F172A),
    emptySlotFillSubtle = Color(0x080F172A),
    dragGhostBg = Color(0xD9F8FAFC),
    widgetDragGhostBg = Color(0xE6EEF2F8),
    searchBarBg = Color(0x160F172A),
    widgetCardInnerBg = Color(0xAAFFFFFF),
    widgetPreviewBg = Color(0x120F172A),
    switchUncheckedTrack = Color(0x260F172A),
    switchUncheckedBorder = Color(0x380F172A),
    sliderInactiveTrack = Color(0x260F172A),
    swatchUnselectedBorder = Color(0x380F172A),
    danger = Color(0xFFDC2626),
    notificationDotBorder = Color(0xFFF4F6FA),
)

val LocalDoomusColors = staticCompositionLocalOf { DarkDoomusColors }

@Composable
fun DoomusTheme(
    accentColor: Color = Color(AppearanceSettings.DEFAULT_ACCENT_COLOR),
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = remember(accentColor, darkTheme) {
        if (darkTheme) {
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
        } else {
            lightColorScheme(
                primary = accentColor,
                onPrimary = Color.White,
                surface = Color(0xEEF4F6FA),
                onSurface = Color(0xFF141821),
                surfaceVariant = Color(0xFFE2E8F0),
                onSurfaceVariant = Color(0xFF525D70),
                background = Color.Transparent,
                onBackground = Color(0xFF141821),
            )
        }
    }
    val doomusColors = if (darkTheme) DarkDoomusColors else LightDoomusColors

    CompositionLocalProvider(LocalDoomusColors provides doomusColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content,
        )
    }
}
