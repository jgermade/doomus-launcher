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
}
