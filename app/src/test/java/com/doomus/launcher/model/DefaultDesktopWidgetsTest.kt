package com.doomus.launcher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultDesktopWidgetsTest {

    @Test
    fun `initialEntries places calendar top-left and minimal clock top-right`() {
        val entries = DefaultDesktopWidgets.initialEntries(
            packageName = "com.doomus.launcher",
            columns = 4,
            userSerial = 0L,
        )

        assertEquals(2, entries.size)
        val calendar = entries[0]
        val clock = entries[1]

        assertEquals("com.doomus.launcher", calendar.providerPackage)
        assertEquals(DefaultDesktopWidgets.CALENDAR_PROVIDER_CLASS, calendar.providerClass)
        assertEquals(Placement(page = 0, x = 0, y = 0, width = 1, height = 1), calendar.placement)

        assertEquals("com.doomus.launcher", clock.providerPackage)
        assertEquals(DefaultDesktopWidgets.MINIMAL_CLOCK_PROVIDER_CLASS, clock.providerClass)
        assertEquals(Placement(page = 0, x = 2, y = 0, width = 2, height = 1), clock.placement)
        assertFalse(DesktopOperations.overlaps(calendar.placement, clock.placement))
    }

    @Test
    fun `initialEntries aligns minimal clock to top-right on wider grids`() {
        val entries5 = DefaultDesktopWidgets.initialEntries("com.doomus.launcher", columns = 5)
        assertEquals(Placement(page = 0, x = 0, y = 0, width = 1, height = 1), entries5[0].placement)
        assertEquals(Placement(page = 0, x = 3, y = 0, width = 2, height = 1), entries5[1].placement)

        val entries6 = DefaultDesktopWidgets.initialEntries("com.doomus.launcher", columns = 6)
        assertEquals(Placement(page = 0, x = 0, y = 0, width = 1, height = 1), entries6[0].placement)
        assertEquals(Placement(page = 0, x = 4, y = 0, width = 2, height = 1), entries6[1].placement)
    }

    @Test
    fun `shouldSeedInitialWidgets returns true only on fresh empty layout`() {
        assertTrue(
            DefaultDesktopWidgets.shouldSeedInitialWidgets(
                alreadySeeded = false,
                layout = LauncherLayout(),
            ),
        )
        assertFalse(
            DefaultDesktopWidgets.shouldSeedInitialWidgets(
                alreadySeeded = true,
                layout = LauncherLayout(),
            ),
        )
    }

    @Test
    fun `shouldSeedInitialWidgets skips existing customized layouts`() {
        val sampleKey = ComponentKey("com.example.app", "MainActivity", 0L)
        val withPinned = LauncherLayout(pinnedSlots = listOf(Item.App(sampleKey)))
        val withDesktop = LauncherLayout(
            desktopItems = listOf(
                DesktopItem.Widget(
                    appWidgetId = 7,
                    placement = Placement(0, 0, 0, 2, 1),
                ),
            ),
        )
        val withGroup = LauncherLayout(
            drawerGroups = listOf(Item.Group("g1", "Tools", listOf(sampleKey))),
        )

        assertFalse(DefaultDesktopWidgets.shouldSeedInitialWidgets(false, withPinned))
        assertFalse(DefaultDesktopWidgets.shouldSeedInitialWidgets(false, withDesktop))
        assertFalse(DefaultDesktopWidgets.shouldSeedInitialWidgets(false, withGroup))
    }
}
