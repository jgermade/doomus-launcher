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
    val panelAlpha: Float = DEFAULT_PANEL_ALPHA,
    val overlayBgColor: Long = DEFAULT_OVERLAY_BG_COLOR,
    val overlayAlpha: Float = DEFAULT_OVERLAY_ALPHA,
    val overlayBlurDp: Float = DEFAULT_OVERLAY_BLUR_DP,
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
        const val MIN_PANEL_ALPHA = 0.15f
        const val MAX_PANEL_ALPHA = 1.0f
        const val DEFAULT_PANEL_ALPHA = 0.94f

        const val DEFAULT_OVERLAY_BG_COLOR = 0xFF000000L
        const val MIN_OVERLAY_ALPHA = 0.0f
        const val MAX_OVERLAY_ALPHA = 0.85f
        const val DEFAULT_OVERLAY_ALPHA = 0.56f

        const val MIN_OVERLAY_BLUR_DP = 0f
        const val MAX_OVERLAY_BLUR_DP = 30f
        const val DEFAULT_OVERLAY_BLUR_DP = 18f

        val ACCENT_COLOR_PRESETS: List<Long> = listOf(
            0xFF58A6FFL, // Sky Blue (default)
            0xFF38BDF8L, // Cyan
            0xFF34D399L, // Emerald
            0xFFA78BFAL, // Violet
            0xFFF472B6L, // Rose
            0xFFFB923CL, // Amber
            0xFFF87171L, // Coral Red
            0xFFFACC15L, // Gold
            0xFFE2E8F0L, // Silver White
        )

        val PANEL_COLOR_PRESETS: List<Long> = listOf(
            0xFF14171FL, // Midnight (default)
            0xFF000000L, // Pure Black
            0xFF1E2430L, // Slate Blue
            0xFF0E1A2BL, // Deep Navy
            0xFF12211BL, // Deep Forest
            0xFF211526L, // Deep Plum
            0xFF221E1CL, // Warm Charcoal
            0xFF2A2F3AL, // Graphite
        )

        val OVERLAY_COLOR_PRESETS: List<Long> = listOf(
            0xFF000000L, // Pure Black (default)
            0xFF101522L, // Midnight Blue
            0xFF0A1628L, // Deep Navy
            0xFF1C1C1EL, // Charcoal
            0xFF1F1815L, // Warm Dark
            0xFF1A1424L, // Dark Plum
            0xFF121E1AL, // Dark Forest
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
