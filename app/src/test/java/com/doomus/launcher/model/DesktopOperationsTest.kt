package com.doomus.launcher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopOperationsTest {

    private val grid = DesktopGridConfig(columns = 4, rows = 5)

    private fun key(name: String) = ComponentKey("com.example.$name", "Main", 0L)

    private fun info(name: String, label: String) = AppInfo(key(name), label)

    @Test
    fun canPlace_enforcesBoundsAndVariableSizeCollisionsAcrossPages() {
        val widget = DesktopItem.Widget(
            appWidgetId = 7,
            placement = Placement(page = 0, x = 1, y = 1, width = 2, height = 2),
        )
        val items = listOf<DesktopItem>(widget)

        // Overlapping widget footprint (1..2, 1..2) on page 0 -> rejected
        assertFalse(DesktopOperations.canPlace(items, Placement(0, 2, 2, 1, 1), grid))
        assertFalse(DesktopOperations.canPlace(items, Placement(0, 0, 0, 2, 2), grid))

        // Out of grid bounds -> rejected
        assertFalse(DesktopOperations.canPlace(items, Placement(0, 3, 0, 2, 1), grid))
        assertFalse(DesktopOperations.canPlace(items, Placement(0, 0, 4, 1, 2), grid))

        // Adjacent non-overlapping slot on page 0 -> allowed
        assertTrue(DesktopOperations.canPlace(items, Placement(0, 3, 1, 1, 2), grid))

        // Same coordinates on page 1 -> allowed
        assertTrue(DesktopOperations.canPlace(items, Placement(1, 1, 1, 2, 2), grid))

        // Moving widget onto overlapping self footprint via excludeIndex -> allowed
        assertTrue(
            DesktopOperations.canPlace(
                items = items,
                placement = Placement(0, 2, 1, 2, 2),
                grid = grid,
                excludeIndex = 0,
            ),
        )
    }

    @Test
    fun findNearestAvailablePlacement_snapsToClosestFreeCellOrReturnsNullWhenFull() {
        val occupied = listOf<DesktopItem>(
            DesktopItem.Shortcut(Item.App(key("a")), Placement(0, 1, 1, 1, 1)),
        )

        val resolved = DesktopOperations.findNearestAvailablePlacement(
            items = occupied,
            desired = Placement(0, 1, 1, 1, 1),
            grid = grid,
        )
        assertEquals(Placement(0, 1, 0, 1, 1), resolved)

        // Fill a tiny 2x1 grid completely -> no space available
        val tinyGrid = DesktopGridConfig(columns = 2, rows = 1)
        val fullItems = listOf<DesktopItem>(
            DesktopItem.Shortcut(Item.App(key("a")), Placement(0, 0, 0, 1, 1)),
            DesktopItem.Shortcut(Item.App(key("b")), Placement(0, 1, 0, 1, 1)),
        )
        assertNull(
            DesktopOperations.findNearestAvailablePlacement(
                items = fullItems,
                desired = Placement(0, 0, 0, 1, 1),
                grid = tinyGrid,
            ),
        )
    }

    @Test
    fun addMoveAndRemove_preservesVariableSizesAndSupportsMultiPageMoves() {
        val widget = DesktopItem.Widget(
            appWidgetId = 10,
            placement = Placement(page = 0, x = 0, y = 0, width = 4, height = 2),
        )
        val withShortcut = DesktopOperations.addShortcut(
            items = listOf(widget),
            item = Item.App(key("camera")),
            desiredPlacement = Placement(page = 0, x = 0, y = 0, width = 1, height = 1),
            grid = grid,
        )
        // Snapped below the 4x2 widget at y = 2.
        assertEquals(2, withShortcut.size)
        assertEquals(Placement(0, 0, 2, 1, 1), withShortcut[1].placement)

        // Move the 4x2 widget to page 1; width & height must be preserved even if caller passes 1x1.
        val movedWidget = DesktopOperations.moveItem(
            items = withShortcut,
            index = 0,
            desiredPlacement = Placement(page = 1, x = 0, y = 1, width = 1, height = 1),
            grid = grid,
        )
        assertEquals(Placement(1, 0, 1, 4, 2), movedWidget[0].placement)
        assertEquals(2, DesktopOperations.pageCount(movedWidget))
        assertEquals(3, DesktopOperations.pageCount(movedWidget, includeTrailingPage = true))

        // Remove shortcut
        val afterRemove = DesktopOperations.removeItem(movedWidget, index = 1)
        assertEquals(1, afterRemove.size)
        assertTrue(afterRemove.first() is DesktopItem.Widget)
    }

    @Test
    fun reconcileDesktopItems_prunesUninstalledDissolvesSingleAppGroupsAndKeepsWidgets() {
        val a = info("a", "Alpha")
        val b = info("b", "Beta")
        val gone = key("gone")

        val items = listOf(
            DesktopItem.Shortcut(Item.App(a.key), Placement(0, 0, 0, 1, 1)),
            DesktopItem.Shortcut(Item.App(gone), Placement(0, 1, 0, 1, 1)),
            DesktopItem.Shortcut(
                Item.Group("g1", "Dissolve", listOf(b.key, gone)),
                Placement(0, 2, 0, 1, 1),
            ),
            DesktopItem.Shortcut(
                Item.Group("g2", "Empty", listOf(gone)),
                Placement(0, 3, 0, 1, 1),
            ),
            DesktopItem.Widget(appWidgetId = 99, placement = Placement(1, 0, 0, 4, 2)),
        )

        val reconciled = DesktopOperations.reconcileDesktopItems(items, listOf(a, b))
        assertEquals(
            listOf(
                DesktopItem.Shortcut(Item.App(a.key), Placement(0, 0, 0, 1, 1)),
                DesktopItem.Shortcut(Item.App(b.key), Placement(0, 2, 0, 1, 1)),
                DesktopItem.Widget(appWidgetId = 99, placement = Placement(1, 0, 0, 4, 2)),
            ),
            reconciled,
        )
    }

    @Test
    fun pixelToPlacement_mapsAndClampsCoordinatesForSingleAndMultiCellItems() {
        // 400x500 grid -> each cell is 100x100
        val single = DesktopOperations.pixelToPlacement(
            gridLeft = 0f,
            gridTop = 0f,
            gridRight = 400f,
            gridBottom = 500f,
            x = 250f,
            y = 350f,
            page = 1,
            widthCells = 1,
            heightCells = 1,
            grid = grid,
        )
        assertEquals(Placement(page = 1, x = 2, y = 3, width = 1, height = 1), single)

        // 2x2 item dragged near bottom-right corner clamps cleanly to (2, 3)
        val multi = DesktopOperations.pixelToPlacement(
            gridLeft = 0f,
            gridTop = 0f,
            gridRight = 400f,
            gridBottom = 500f,
            x = 395f,
            y = 495f,
            page = 0,
            widthCells = 2,
            heightCells = 2,
            grid = grid,
        )
        assertEquals(Placement(page = 0, x = 2, y = 3, width = 2, height = 2), multi)
    }

    @Test
    fun addWidgetAndResizeItem_handlesOverflowAcrossPagesAndCollisionChecks() {
        val fullPageZero = listOf<DesktopItem>(
            DesktopItem.Widget(appWidgetId = 1, placement = Placement(0, 0, 0, 4, 5)),
        )

        // Page 0 is completely full -> addWidget overflows cleanly onto page 1.
        val withSecond = DesktopOperations.addWidget(
            items = fullPageZero,
            appWidgetId = 2,
            desiredPlacement = Placement(0, 0, 0, 2, 2),
            grid = grid,
        )
        assertEquals(2, withSecond.size)
        assertEquals(Placement(1, 0, 0, 2, 2), withSecond[1].placement)

        // Resize widget 2 from 2x2 to 3x2 -> allowed.
        val resized = DesktopOperations.resizeItem(
            items = withSecond,
            index = 1,
            newPlacement = Placement(1, 0, 0, 3, 2),
            grid = grid,
        )
        assertEquals(Placement(1, 0, 0, 3, 2), resized[1].placement)

        // Reconcile with validWidgetIds drops orphaned widget #2 while keeping #1.
        val pruned = DesktopOperations.reconcileDesktopItems(
            desktopItems = resized,
            installedApps = emptyList(),
            validWidgetIds = setOf(1),
        )
        assertEquals(listOf(fullPageZero.first()), pruned)
    }
}
