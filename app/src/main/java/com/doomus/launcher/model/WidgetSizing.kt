package com.doomus.launcher.model

import kotlin.math.ceil

enum class WidgetResizeEdge {
    Left,
    Right,
    Top,
    Bottom,
}

data class WidgetResizeConstraints(
    val minWidthCells: Int = 1,
    val minHeightCells: Int = 1,
    val maxWidthCells: Int = DesktopGridConfig.DEFAULT_COLUMNS,
    val maxHeightCells: Int = DesktopGridConfig.DEFAULT_ROWS,
    val canResizeHorizontal: Boolean = true,
    val canResizeVertical: Boolean = true,
) {
    val isResizable: Boolean
        get() = (canResizeHorizontal && maxWidthCells > minWidthCells) ||
            (canResizeVertical && maxHeightCells > minHeightCells)
}

object WidgetSizing {

    // Android's standard widget spec defines cell n as (70 * n - 30) dp.
    private const val ANDROID_CELL_DP = 70f
    private const val ANDROID_CELL_OFFSET_DP = 30f

    /**
     * Converts a widget dimension in dp to grid cells using Android's standard `70n - 30` formula.
     */
    fun dpToCells(sizeDp: Int, maxCells: Int): Int {
        if (maxCells <= 1) return 1
        if (sizeDp <= 0) return 1
        return ceil(((sizeDp + ANDROID_CELL_OFFSET_DP) / ANDROID_CELL_DP).toDouble())
            .toInt()
            .coerceIn(1, maxCells)
    }

    /**
     * Computes default (widthCells, heightCells) for a widget, preferring API 31+
     * `targetCellWidth`/`targetCellHeight` when positive and falling back to dp dimensions.
     */
    fun defaultSpan(
        minWidthDp: Int,
        minHeightDp: Int,
        targetCellWidth: Int = 0,
        targetCellHeight: Int = 0,
        grid: DesktopGridConfig = DesktopGridConfig(),
    ): Pair<Int, Int> {
        val width = if (targetCellWidth > 0) {
            targetCellWidth.coerceIn(1, grid.columns)
        } else {
            dpToCells(minWidthDp, grid.columns)
        }
        val height = if (targetCellHeight > 0) {
            targetCellHeight.coerceIn(1, grid.rows)
        } else {
            dpToCells(minHeightDp, grid.rows)
        }
        return width to height
    }

    /**
     * Resolves clamped resize bounds for a widget provider on the active [grid].
     */
    fun resolveConstraints(
        minWidthDp: Int,
        minHeightDp: Int,
        minResizeWidthDp: Int,
        minResizeHeightDp: Int,
        maxResizeWidthDp: Int = 0,
        maxResizeHeightDp: Int = 0,
        canResizeHorizontal: Boolean,
        canResizeVertical: Boolean,
        grid: DesktopGridConfig = DesktopGridConfig(),
    ): WidgetResizeConstraints {
        val effectiveMinW = if (minResizeWidthDp > 0) {
            dpToCells(minResizeWidthDp, grid.columns)
        } else {
            dpToCells(minWidthDp, grid.columns)
        }
        val effectiveMinH = if (minResizeHeightDp > 0) {
            dpToCells(minResizeHeightDp, grid.rows)
        } else {
            dpToCells(minHeightDp, grid.rows)
        }
        val effectiveMaxW = if (maxResizeWidthDp > 0) {
            dpToCells(maxResizeWidthDp, grid.columns).coerceAtLeast(effectiveMinW)
        } else {
            grid.columns
        }
        val effectiveMaxH = if (maxResizeHeightDp > 0) {
            dpToCells(maxResizeHeightDp, grid.rows).coerceAtLeast(effectiveMinH)
        } else {
            grid.rows
        }

        return WidgetResizeConstraints(
            minWidthCells = effectiveMinW.coerceIn(1, grid.columns),
            minHeightCells = effectiveMinH.coerceIn(1, grid.rows),
            maxWidthCells = effectiveMaxW.coerceIn(1, grid.columns),
            maxHeightCells = effectiveMaxH.coerceIn(1, grid.rows),
            canResizeHorizontal = canResizeHorizontal,
            canResizeVertical = canResizeVertical,
        )
    }

    /**
     * Computes the furthest valid, collision-free [Placement] when dragging [edge] by [deltaCells]
     * from [startPlacement]. Steps one cell at a time so a widget never jumps over a blocking item.
     */
    fun computeResizedPlacement(
        startPlacement: Placement,
        edge: WidgetResizeEdge,
        deltaCells: Int,
        constraints: WidgetResizeConstraints,
        items: List<DesktopItem>,
        excludeIndex: Int,
        grid: DesktopGridConfig = DesktopGridConfig(),
    ): Placement {
        if (deltaCells == 0) return startPlacement

        val minW = constraints.minWidthCells.coerceIn(1, grid.columns)
        val maxW = constraints.maxWidthCells.coerceIn(minW, grid.columns)
        val minH = constraints.minHeightCells.coerceIn(1, grid.rows)
        val maxH = constraints.maxHeightCells.coerceIn(minH, grid.rows)

        return when (edge) {
            WidgetResizeEdge.Right -> {
                if (!constraints.canResizeHorizontal) return startPlacement
                val maxAllowedWidth = maxW.coerceAtMost(grid.columns - startPlacement.x)
                val targetWidth = (startPlacement.width + deltaCells).coerceIn(minW, maxAllowedWidth)
                stepPlacement(startPlacement, targetWidth - startPlacement.width, items, excludeIndex, grid) { p, step ->
                    p.copy(width = p.width + step)
                }
            }

            WidgetResizeEdge.Left -> {
                if (!constraints.canResizeHorizontal) return startPlacement
                val rightEdge = startPlacement.x + startPlacement.width
                val minX = (rightEdge - maxW).coerceAtLeast(0)
                val maxX = (rightEdge - minW).coerceAtLeast(minX)
                val targetX = (startPlacement.x + deltaCells).coerceIn(minX, maxX)
                stepPlacement(startPlacement, targetX - startPlacement.x, items, excludeIndex, grid) { p, step ->
                    p.copy(x = p.x + step, width = p.width - step)
                }
            }

            WidgetResizeEdge.Bottom -> {
                if (!constraints.canResizeVertical) return startPlacement
                val maxAllowedHeight = maxH.coerceAtMost(grid.rows - startPlacement.y)
                val targetHeight = (startPlacement.height + deltaCells).coerceIn(minH, maxAllowedHeight)
                stepPlacement(startPlacement, targetHeight - startPlacement.height, items, excludeIndex, grid) { p, step ->
                    p.copy(height = p.height + step)
                }
            }

            WidgetResizeEdge.Top -> {
                if (!constraints.canResizeVertical) return startPlacement
                val bottomEdge = startPlacement.y + startPlacement.height
                val minY = (bottomEdge - maxH).coerceAtLeast(0)
                val maxY = (bottomEdge - minH).coerceAtLeast(minY)
                val targetY = (startPlacement.y + deltaCells).coerceIn(minY, maxY)
                stepPlacement(startPlacement, targetY - startPlacement.y, items, excludeIndex, grid) { p, step ->
                    p.copy(y = p.y + step, height = p.height - step)
                }
            }
        }
    }

    private fun stepPlacement(
        start: Placement,
        totalDelta: Int,
        items: List<DesktopItem>,
        excludeIndex: Int,
        grid: DesktopGridConfig,
        advance: (Placement, Int) -> Placement,
    ): Placement {
        if (totalDelta == 0) return start
        val step = if (totalDelta > 0) 1 else -1
        var current = start
        val steps = kotlin.math.abs(totalDelta)
        repeat(steps) {
            val next = advance(current, step)
            if (!DesktopOperations.canPlace(items, next, grid, excludeIndex)) {
                return current
            }
            current = next
        }
        return current
    }
}
