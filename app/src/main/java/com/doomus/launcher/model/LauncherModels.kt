package com.doomus.launcher.model

import kotlinx.serialization.Serializable

@Serializable
data class ComponentKey(
    val packageName: String,
    val className: String,
    val userSerial: Long,
)

@Serializable
sealed interface Item {
    @Serializable
    data class App(val key: ComponentKey) : Item

    @Serializable
    data class Group(
        val id: String,
        val name: String,
        val apps: List<ComponentKey>,
        val anchorKey: ComponentKey? = null,
        val drawerPosition: Int? = null,
    ) : Item
}

@Serializable
data class Placement(
    val page: Int,
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
)

@Serializable
sealed interface DesktopItem {
    val placement: Placement

    @Serializable
    data class Shortcut(
        val item: Item,
        override val placement: Placement,
    ) : DesktopItem

    @Serializable
    data class Widget(
        val appWidgetId: Int,
        override val placement: Placement,
    ) : DesktopItem
}

@Serializable
data class GeneralSettings(
    val collapseToDockOnReturn: Boolean = true,
    val showPinnedInDrawer: Boolean = false,
    val tapDesktopToOpenHalf: Boolean = true,
    val showNotificationDots: Boolean = true,
)

@Serializable
data class AppearanceSettings(
    val gridColumns: Int = DEFAULT_GRID_COLUMNS,
    val iconSizeDp: Int = DEFAULT_ICON_SIZE_DP,
    val labelSizeSp: Int = DEFAULT_LABEL_SIZE_SP,
    val accentColor: Long = DEFAULT_ACCENT_COLOR,
    val panelBgColor: Long = DEFAULT_PANEL_BG_COLOR,
    val panelTextColor: Long = DEFAULT_PANEL_TEXT_COLOR,
    val panelAlpha: Float = DEFAULT_PANEL_ALPHA,
    val overlayBgColor: Long = DEFAULT_OVERLAY_BG_COLOR,
    val overlayTextColor: Long = DEFAULT_OVERLAY_TEXT_COLOR,
    val overlayAlpha: Float = DEFAULT_OVERLAY_ALPHA,
    val overlayBlurDp: Float = DEFAULT_OVERLAY_BLUR_DP,
    val widgetBgColor: Long = DEFAULT_WIDGET_BG_COLOR,
    val widgetTextColor: Long = DEFAULT_WIDGET_TEXT_COLOR,
    val iconPackPackage: String? = null,
    val largeDockWithoutLabels: Boolean = false,
) {
    fun clamped(): AppearanceSettings = copy(
        gridColumns = gridColumns.coerceIn(MIN_GRID_COLUMNS, MAX_GRID_COLUMNS),
        iconSizeDp = iconSizeDp.coerceIn(MIN_ICON_SIZE_DP, MAX_ICON_SIZE_DP),
        labelSizeSp = labelSizeSp.coerceIn(MIN_LABEL_SIZE_SP, MAX_LABEL_SIZE_SP),
        panelAlpha = panelAlpha.coerceIn(MIN_PANEL_ALPHA, MAX_PANEL_ALPHA),
        overlayAlpha = overlayAlpha.coerceIn(MIN_OVERLAY_ALPHA, MAX_OVERLAY_ALPHA),
        overlayBlurDp = overlayBlurDp.coerceIn(MIN_OVERLAY_BLUR_DP, MAX_OVERLAY_BLUR_DP),
        iconPackPackage = iconPackPackage?.takeIf { it.isNotBlank() },
    )

    fun withPanelBgColor(color: Long): AppearanceSettings {
        val bgLight = isLightColor(color)
        val textLight = isLightColor(panelTextColor)
        val adjustedText = if (bgLight == textLight) {
            if (bgLight) DEFAULT_DARK_TEXT_COLOR else DEFAULT_PANEL_TEXT_COLOR
        } else {
            panelTextColor
        }
        return copy(panelBgColor = color, panelTextColor = adjustedText)
    }

    fun withOverlayBgColor(color: Long): AppearanceSettings {
        val bgLight = isLightColor(color)
        val textLight = isLightColor(overlayTextColor)
        val adjustedText = if (bgLight == textLight) {
            if (bgLight) DEFAULT_DARK_TEXT_COLOR else DEFAULT_OVERLAY_TEXT_COLOR
        } else {
            overlayTextColor
        }
        return copy(overlayBgColor = color, overlayTextColor = adjustedText)
    }

    fun withWidgetBgColor(color: Long): AppearanceSettings {
        val alpha = ((color ushr 24) and 0xFFL).toInt()
        if (alpha == 0) {
            return copy(widgetBgColor = color)
        }
        val bgLight = isLightColor(color)
        val textLight = isLightColor(widgetTextColor)
        val adjustedText = if (bgLight == textLight) {
            if (bgLight) DEFAULT_DARK_TEXT_COLOR else DEFAULT_WIDGET_TEXT_COLOR
        } else {
            widgetTextColor
        }
        return copy(widgetBgColor = color, widgetTextColor = adjustedText)
    }

    companion object {
        const val MIN_GRID_COLUMNS = 4
        const val MAX_GRID_COLUMNS = 6
        const val DEFAULT_GRID_COLUMNS = 4

        const val MIN_ICON_SIZE_DP = 40
        const val MAX_ICON_SIZE_DP = 64
        const val DEFAULT_ICON_SIZE_DP = 52

        const val MIN_LABEL_SIZE_SP = 10
        const val MAX_LABEL_SIZE_SP = 16
        const val DEFAULT_LABEL_SIZE_SP = 12

        const val DEFAULT_ACCENT_COLOR = 0xFF58A6FFL

        const val DEFAULT_PANEL_BG_COLOR = 0xFF14171FL
        const val DEFAULT_PANEL_TEXT_COLOR = 0xFFE6EDF3L
        const val DEFAULT_DARK_TEXT_COLOR = 0xFF141821L
        const val MIN_PANEL_ALPHA = 0.15f
        const val MAX_PANEL_ALPHA = 1.0f
        const val DEFAULT_PANEL_ALPHA = 0.94f

        const val DEFAULT_OVERLAY_BG_COLOR = 0xFF000000L
        const val DEFAULT_OVERLAY_TEXT_COLOR = 0xFFEBEFF5L
        const val MIN_OVERLAY_ALPHA = 0.0f
        const val MAX_OVERLAY_ALPHA = 0.85f
        const val DEFAULT_OVERLAY_ALPHA = 0.56f

        const val DEFAULT_WIDGET_BG_COLOR = 0xCC161B24L
        const val DEFAULT_WIDGET_TEXT_COLOR = 0xFFF5F7FAL
        const val TRANSPARENT_COLOR = 0x00000000L

        const val MIN_OVERLAY_BLUR_DP = 0f
        const val MAX_OVERLAY_BLUR_DP = 30f
        const val DEFAULT_OVERLAY_BLUR_DP = 18f

        fun isLightColor(argb: Long): Boolean {
            val r = ((argb ushr 16) and 0xFFL) / 255.0
            val g = ((argb ushr 8) and 0xFFL) / 255.0
            val b = (argb and 0xFFL) / 255.0
            val luminance = 0.2126 * r + 0.7152 * g + 0.0722 * b
            return luminance > 0.55
        }

        val ACCENT_COLOR_PRESETS: List<Long> = listOf(
            0xFF58A6FFL, // Sky Blue (default)
            0xFF2563EBL, // Royal Blue
            0xFF38BDF8L, // Cyan
            0xFF34D399L, // Emerald
            0xFFA78BFAL, // Violet
            0xFFF472B6L, // Rose
            0xFFFB923CL, // Amber
            0xFFF87171L, // Coral Red
            0xFFFACC15L, // Gold
            0xFFE2E8F0L, // Silver White
            0xFF334155L, // Deep Slate
        )

        val PANEL_COLOR_PRESETS: List<Long> = listOf(
            // Dark surfaces
            0xFF14171FL, // Midnight (default)
            0xFF000000L, // Pure Black
            0xFF1E2430L, // Slate Blue
            0xFF0E1A2BL, // Deep Navy
            0xFF12211BL, // Deep Forest
            0xFF211526L, // Deep Plum
            0xFF221E1CL, // Warm Charcoal
            // Light surfaces
            0xFFF4F6FAL, // Frost White
            0xFFFFFFFFL, // Pure White
            0xFFE8EEF7L, // Ice Blue
            0xFFF6F1E9L, // Warm Sand
            0xFFEBF5EFL, // Mint Mist
            0xFFF3ECF8L, // Soft Lavender
            0xFFE5E9F0L, // Cool Silver
        )

        val OVERLAY_COLOR_PRESETS: List<Long> = listOf(
            // Dark overlays
            0xFF000000L, // Pure Black (default)
            0xFF101522L, // Midnight Blue
            0xFF0A1628L, // Deep Navy
            0xFF1C1C1EL, // Charcoal
            0xFF1F1815L, // Warm Dark
            0xFF1A1424L, // Dark Plum
            // Light overlays
            0xFFF0F4FAL, // Daylight Frost
            0xFFFFFFFFL, // Pure White Frost
            0xFFE4ECF7L, // Sky Frost
            0xFFF5EFE6L, // Warm Frost
            0xFFEAF3EDL, // Mint Frost
        )

        val WIDGET_BG_COLOR_PRESETS: List<Long> = listOf(
            TRANSPARENT_COLOR, // Transparent
            0xCC161B24L, // Frosted Dark (default)
            0xCC000000L, // Translucent Black
            0xCC0E1A2BL, // Frosted Navy
            0xFF14171FL, // Solid Midnight
            0xE6F4F6FAL, // Frosted White
            0xF5FFFFFFL, // Pure White
            0xE6E4ECF7L, // Frosted Ice Blue
            0xE6F6F1E9L, // Frosted Warm Sand
        )

        val TEXT_COLOR_PRESETS: List<Long> = listOf(
            0xFFE6EDF3L, // Soft White (default drawer)
            0xFFFFFFFFL, // Pure White
            0xFFB3BDC9L, // Muted Silver
            0xFFF5EFE6L, // Warm Cream
            0xFF141821L, // Deep Charcoal
            0xFF000000L, // Pure Black
            0xFF334155L, // Slate Gray
            0xFF0F2544L, // Deep Navy
        )
    }
}

@Serializable
data class LauncherLayout(
    val pinnedRows: Int = DEFAULT_PINNED_ROWS,
    val pinnedSlots: List<Item?> = emptyList(),
    val drawerGroups: List<Item.Group> = emptyList(),
    val panelItems: List<Item> = emptyList(),
    val desktopItems: List<DesktopItem> = emptyList(),
    val general: GeneralSettings = GeneralSettings(),
    val appearance: AppearanceSettings = AppearanceSettings(),
) {
    companion object {
        const val DEFAULT_PINNED_ROWS = 1
        const val MIN_PINNED_ROWS = 1
        const val MAX_PINNED_ROWS = 4
    }
}

data class AppInfo(
    val key: ComponentKey,
    val label: String,
)
