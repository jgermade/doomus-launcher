package com.doomus.launcher.model

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class LauncherModelsTest {

    private val json = Json { encodeDefaults = true }

    @Test
    fun launcherLayout_roundTripsAllItemTypesThroughJson() {
        val dialer = ComponentKey("com.example.dialer", "com.example.dialer.Main", 0L)
        val mail = ComponentKey("com.example.mail", "com.example.mail.Main", 0L)
        val workMail = ComponentKey("com.example.mail", "com.example.mail.Main", 10L)

        val group = Item.Group(
            id = "grp-comms",
            name = "Comms",
            apps = listOf(mail, workMail),
        )

        val original = LauncherLayout(
            pinnedRows = 2,
            pinnedSlots = listOf(
                Item.App(dialer),
                null,
                group,
                null,
                null,
                null,
                null,
                null,
            ),
            drawerGroups = listOf(group),
            panelItems = listOf(
                Item.App(dialer),
                group,
            ),
            desktopItems = listOf(
                DesktopItem.Shortcut(
                    item = Item.App(dialer),
                    placement = Placement(page = 0, x = 0, y = 3, width = 1, height = 1),
                ),
                DesktopItem.Shortcut(
                    item = group,
                    placement = Placement(page = 0, x = 1, y = 3, width = 1, height = 1),
                ),
                DesktopItem.Widget(
                    appWidgetId = 42,
                    placement = Placement(page = 1, x = 0, y = 0, width = 4, height = 2),
                ),
            ),
        )

        val encoded = json.encodeToString(original)
        val decoded = json.decodeFromString<LauncherLayout>(encoded)

        assertEquals(original, decoded)
    }

    @Test
    fun appearanceSettings_clampsBoundsAndRoundTripsThroughJson() {
        val raw = AppearanceSettings(
            gridColumns = 9,
            iconSizeDp = 12,
            labelSizeSp = 40,
            panelBgColor = 0xFF1E2430L,
            panelAlpha = 0.01f,
            overlayBgColor = 0xFF0A1628L,
            overlayAlpha = 2.5f,
            overlayBlurDp = -5f,
        )
        val clamped = raw.clamped()
        assertEquals(AppearanceSettings.MAX_GRID_COLUMNS, clamped.gridColumns)
        assertEquals(AppearanceSettings.MIN_ICON_SIZE_DP, clamped.iconSizeDp)
        assertEquals(AppearanceSettings.MAX_LABEL_SIZE_SP, clamped.labelSizeSp)
        assertEquals(AppearanceSettings.MIN_PANEL_ALPHA, clamped.panelAlpha, 0.001f)
        assertEquals(AppearanceSettings.MAX_OVERLAY_ALPHA, clamped.overlayAlpha, 0.001f)
        assertEquals(AppearanceSettings.MIN_OVERLAY_BLUR_DP, clamped.overlayBlurDp, 0.001f)

        val layout = LauncherLayout(appearance = clamped)
        val decoded = json.decodeFromString<LauncherLayout>(json.encodeToString(layout))
        assertEquals(clamped, decoded.appearance)
    }
}
