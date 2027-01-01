package com.doomus.launcher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetSizingTest {

    private val grid = DesktopGridConfig(columns = 4, rows = 6)

    @Test
    fun dpToCells_followsStandardAndroidFormulaAndClampsToGrid() {
        assertEquals(1, WidgetSizing.dpToCells(40, maxCells = 4))
        assertEquals(2, WidgetSizing.dpToCells(110, maxCells = 4))
        assertEquals(3, WidgetSizing.dpToCells(180, maxCells = 4))
        assertEquals(4, WidgetSizing.dpToCells(250, maxCells = 4))
        assertEquals(4, WidgetSizing.dpToCells(500, maxCells = 4))
        assertEquals(1, WidgetSizing.dpToCells(0, maxCells = 4))
    }

    @Test
    fun defaultSpan_prefersTargetCellsWhenProvidedAndFallsBackToDp() {
        assertEquals(
            3 to 2,
            WidgetSizing.defaultSpan(
                minWidthDp = 40,
                minHeightDp = 40,
                targetCellWidth = 3,
                targetCellHeight = 2,
                grid = grid,
            ),
        )
        assertEquals(
            4 to 2,
            WidgetSizing.defaultSpan(
                minWidthDp = 250,
                minHeightDp = 110,
                targetCellWidth = 0,
                targetCellHeight = 0,
                grid = grid,
            ),
        )
        // Clamps oversized targetCellWidth/Height to grid bounds.
        assertEquals(
            4 to 6,
            WidgetSizing.defaultSpan(
                minWidthDp = 250,
                minHeightDp = 250,
                targetCellWidth = 8,
                targetCellHeight = 10,
                grid = grid,
            ),
        )

        // Built-in Doomus Clock (2x1) and Calendar (1x1) resolve identically on pre-API 31 dp fallback.
        assertEquals(
            2 to 1,
            WidgetSizing.defaultSpan(
                minWidthDp = 110,
                minHeightDp = 40,
                targetCellWidth = 0,
                targetCellHeight = 0,
                grid = grid,
            ),
        )
        assertEquals(
            1 to 1,
            WidgetSizing.defaultSpan(
                minWidthDp = 40,
                minHeightDp = 40,
                targetCellWidth = 0,
                targetCellHeight = 0,
                grid = grid,
            ),
        )
    }

    @Test
    fun resolveConstraints_respectsMinMaxAndResizeModeFlags() {
        val horizontalOnly = WidgetSizing.resolveConstraints(
            minWidthDp = 180,
            minHeightDp = 110,
            minResizeWidthDp = 110,
            minResizeHeightDp = 0,
            maxResizeWidthDp = 250,
            maxResizeHeightDp = 0,
            canResizeHorizontal = true,
            canResizeVertical = false,
            grid = grid,
        )
        assertEquals(2, horizontalOnly.minWidthCells)
        assertEquals(4, horizontalOnly.maxWidthCells)
        assertEquals(2, horizontalOnly.minHeightCells)
        assertEquals(6, horizontalOnly.maxHeightCells)
        assertTrue(horizontalOnly.canResizeHorizontal)
        assertFalse(horizontalOnly.canResizeVertical)
        assertTrue(horizontalOnly.isResizable)

        val fixed = WidgetSizing.resolveConstraints(
            minWidthDp = 110,
            minHeightDp = 110,
            minResizeWidthDp = 0,
            minResizeHeightDp = 0,
            canResizeHorizontal = false,
            canResizeVertical = false,
            grid = grid,
        )
        assertFalse(fixed.isResizable)
    }

    @Test
    fun computeResizedPlacement_expandsAndShrinksAllEdgesRespectingConstraintsAndCollisions() {
        val widget = DesktopItem.Widget(
            appWidgetId = 1,
            placement = Placement(page = 0, x = 1, y = 2, width = 2, height = 2),
        )
        // Blocker to the right at (3, 2) and above at (1, 0)
        val blockerRight = DesktopItem.Shortcut(
            item = Item.App(ComponentKey("com.example.a", "Main", 0L)),
            placement = Placement(page = 0, x = 3, y = 2, width = 1, height = 1),
        )
        val blockerTop = DesktopItem.Shortcut(
            item = Item.App(ComponentKey("com.example.b", "Main", 0L)),
            placement = Placement(page = 0, x = 1, y = 0, width = 1, height = 1),
        )
        val items = listOf(widget, blockerRight, blockerTop)
        val constraints = WidgetResizeConstraints(
            minWidthCells = 1,
            minHeightCells = 1,
            maxWidthCells = 4,
            maxHeightCells = 5,
            canResizeHorizontal = true,
            canResizeVertical = true,
        )

        // Right edge blocked by shortcut at x=3 -> stays at width=2
        assertEquals(
            widget.placement,
            WidgetSizing.computeResizedPlacement(
                startPlacement = widget.placement,
                edge = WidgetResizeEdge.Right,
                deltaCells = 1,
                constraints = constraints,
                items = items,
                excludeIndex = 0,
                grid = grid,
            ),
        )

        // Left edge can expand left to x=0, width=3
        assertEquals(
            Placement(page = 0, x = 0, y = 2, width = 3, height = 2),
            WidgetSizing.computeResizedPlacement(
                startPlacement = widget.placement,
                edge = WidgetResizeEdge.Left,
                deltaCells = -2,
                constraints = constraints,
                items = items,
                excludeIndex = 0,
                grid = grid,
            ),
        )

        // Top edge dragging -2 stops at y=1 (height=3) because blockerTop sits at (1, 0)
        assertEquals(
            Placement(page = 0, x = 1, y = 1, width = 2, height = 3),
            WidgetSizing.computeResizedPlacement(
                startPlacement = widget.placement,
                edge = WidgetResizeEdge.Top,
                deltaCells = -2,
                constraints = constraints,
                items = items,
                excludeIndex = 0,
                grid = grid,
            ),
        )

        // Bottom edge shrinking past minHeightCells=1 clamps at height=1
        assertEquals(
            Placement(page = 0, x = 1, y = 2, width = 2, height = 1),
            WidgetSizing.computeResizedPlacement(
                startPlacement = widget.placement,
                edge = WidgetResizeEdge.Bottom,
                deltaCells = -3,
                constraints = constraints,
                items = items,
                excludeIndex = 0,
                grid = grid,
            ),
        )
    }
}
