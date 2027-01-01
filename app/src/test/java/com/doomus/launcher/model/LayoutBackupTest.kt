package com.doomus.launcher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutBackupTest {

    @Test
    fun encodeAndDecode_preservesShortcutsGroupsAndSettingsWhileStrippingWidgets() {
        val alpha = ComponentKey("com.example.alpha", "Main", 0L)
        val beta = ComponentKey("com.example.beta", "Main", 0L)
        val group = Item.Group("g1", "Tools", listOf(alpha, beta), anchorKey = alpha, drawerPosition = 1)

        val original = LauncherLayout(
            pinnedRows = 2,
            pinnedSlots = listOf(Item.App(alpha), null, null, null, null, null, null, null),
            drawerGroups = listOf(group),
            desktopItems = listOf(
                DesktopItem.Shortcut(Item.App(beta), Placement(0, 0, 0, 1, 1)),
                DesktopItem.Widget(appWidgetId = 99, placement = Placement(0, 1, 0, 2, 1)),
            ),
            general = GeneralSettings(
                collapseToDockOnReturn = false,
                showPinnedInDrawer = true,
                showNotificationDots = true,
            ),
            appearance = AppearanceSettings(
                gridColumns = 5,
                iconSizeDp = 48,
                accentColor = 0xFF34D399L,
                iconPackPackage = "com.example.iconpack",
            ),
        )

        val json = LayoutBackup.encode(original)
        val decoded = LayoutBackup.decodeForRestore(json).getOrThrow()

        assertEquals(2, decoded.pinnedRows)
        assertEquals(original.pinnedSlots, decoded.pinnedSlots)
        assertEquals(original.drawerGroups, decoded.drawerGroups)
        assertEquals(original.general, decoded.general)
        assertEquals(original.appearance, decoded.appearance)
        // Non-portable widgets are stripped cleanly
        assertEquals(
            listOf(DesktopItem.Shortcut(Item.App(beta), Placement(0, 0, 0, 1, 1))),
            decoded.desktopItems,
        )
    }

    @Test
    fun decodeForRestore_rejectsEmptyOrMalformedJson() {
        assertTrue(LayoutBackup.decodeForRestore("").isFailure)
        assertTrue(LayoutBackup.decodeForRestore("{not-json").isFailure)
    }
}
