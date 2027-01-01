package com.doomus.launcher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutBackupTest {

    @Test
    fun encodeAndDecode_preservesShortcutsGroupsSettingsAndPortableWidgets() {
        val alpha = ComponentKey("com.example.alpha", "Main", 0L)
        val beta = ComponentKey("com.example.beta", "Main", 0L)
        val clockProvider = ComponentKey(
            packageName = "com.doomus.launcher",
            className = "com.doomus.launcher.widgets.DoomusMinimalClockWidgetProvider",
            userSerial = 0L,
        )
        val group = Item.Group("g1", "Tools", listOf(alpha, beta), anchorKey = alpha, drawerPosition = 1)
        val widgetPlacement = Placement(0, 1, 0, 2, 1)

        val original = LauncherLayout(
            pinnedRows = 2,
            pinnedSlots = listOf(Item.App(alpha), null, null, null, null, null, null, null),
            drawerGroups = listOf(group),
            desktopItems = listOf(
                DesktopItem.Shortcut(Item.App(beta), Placement(0, 0, 0, 1, 1)),
                DesktopItem.Widget(appWidgetId = 99, placement = widgetPlacement),
            ),
            general = GeneralSettings(
                collapseToDockOnReturn = false,
                showPinnedInDrawer = true,
                tapDesktopToOpenHalf = false,
                showNotificationDots = true,
            ),
            appearance = AppearanceSettings(
                gridColumns = 5,
                iconSizeDp = 48,
                accentColor = 0xFF34D399L,
                iconPackPackage = "com.example.iconpack",
                largeDockWithoutLabels = true,
            ),
            customIcons = mapOf(
                alpha.storageKey() to CustomIconSpec.Monochrome,
                beta.storageKey() to CustomIconSpec.IconPackDrawable("com.example.iconpack", "beta_alt"),
            ),
        )

        val json = LayoutBackup.encode(original) { id ->
            if (id == 99) clockProvider else null
        }
        val decoded = LayoutBackup.decodeBackup(json).getOrThrow()

        assertEquals(2, decoded.layout.pinnedRows)
        assertEquals(original.pinnedSlots, decoded.layout.pinnedSlots)
        assertEquals(original.drawerGroups, decoded.layout.drawerGroups)
        assertEquals(original.general, decoded.layout.general)
        assertEquals(original.appearance, decoded.layout.appearance)
        assertEquals(original.customIcons, decoded.layout.customIcons)
        // Raw widget IDs are omitted from desktopItems and carried in portable `widgets` entries.
        assertEquals(
            listOf(DesktopItem.Shortcut(Item.App(beta), Placement(0, 0, 0, 1, 1))),
            decoded.layout.desktopItems,
        )
        assertEquals(
            listOf(
                WidgetBackupEntry(
                    providerPackage = clockProvider.packageName,
                    providerClass = clockProvider.className,
                    userSerial = 0L,
                    placement = widgetPlacement,
                ),
            ),
            decoded.widgets,
        )
    }

    @Test
    fun decodeBackup_remainsBackwardsCompatibleWithV1BackupsWithoutWidgetsField() {
        val v1Json = """
            {
              "version": 1,
              "layout": {
                "pinnedRows": 2,
                "appearance": { "gridColumns": 5 }
              }
            }
        """.trimIndent()

        val decoded = LayoutBackup.decodeBackup(v1Json).getOrThrow()
        assertEquals(2, decoded.layout.pinnedRows)
        assertEquals(5, decoded.layout.appearance.gridColumns)
        assertTrue(decoded.widgets.isEmpty())
    }

    @Test
    fun decodeForRestore_rejectsEmptyOrMalformedJson() {
        assertTrue(LayoutBackup.decodeForRestore("").isFailure)
        assertTrue(LayoutBackup.decodeForRestore("{not-json").isFailure)
    }
}
