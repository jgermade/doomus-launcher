package com.doomus.launcher.model

import kotlin.math.hypot
import kotlin.math.roundToInt

data class DesktopGridConfig(
    val columns: Int = DEFAULT_COLUMNS,
    val rows: Int = DEFAULT_ROWS,
) {
    init {
        require(columns > 0) { "columns must be positive" }
        require(rows > 0) { "rows must be positive" }
    }

    companion object {
        const val DEFAULT_COLUMNS = 4
        const val DEFAULT_ROWS = 5
    }
}

object DesktopOperations {

    /**
     * Reconciles persisted [desktopItems] against currently [installedApps] and optional
     * [validWidgetIds].
     * - Removes app shortcuts for uninstalled apps.
     * - Filters group shortcuts to installed apps; dissolves 1-app groups and drops empty ones.
     * - Preserves widgets when [validWidgetIds] is null, or prunes those no longer bound/installed.
     */
    fun reconcileDesktopItems(
        desktopItems: List<DesktopItem>,
        installedApps: List<AppInfo>,
        validWidgetIds: Set<Int>? = null,
    ): List<DesktopItem> {
        val installedKeys = installedApps.mapTo(hashSetOf()) { it.key }
        val result = mutableListOf<DesktopItem>()

        for (desktopItem in desktopItems) {
            when (desktopItem) {
                is DesktopItem.Widget -> {
                    if (validWidgetIds == null || desktopItem.appWidgetId in validWidgetIds) {
                        result += desktopItem
                    }
                }
                is DesktopItem.Shortcut -> {
                    when (val item = desktopItem.item) {
                        is Item.App -> {
                            if (item.key in installedKeys) {
                                result += desktopItem
                            }
                        }

                        is Item.Group -> {
                            val validApps = item.apps.distinct().filter { it in installedKeys }
                            when (validApps.size) {
                                0 -> Unit
                                1 -> result += desktopItem.copy(item = Item.App(validApps.first()))
                                else -> result += desktopItem.copy(item = item.copy(apps = validApps))
                            }
                        }
                    }
                }
            }
        }

        return result
    }

    /**
     * Returns true if [placement] fits within [grid] bounds and does not overlap any existing
     * item on the same page (ignoring [excludeIndex] if provided).
     */
    fun canPlace(
        items: List<DesktopItem>,
        placement: Placement,
        grid: DesktopGridConfig = DesktopGridConfig(),
        excludeIndex: Int? = null,
    ): Boolean {
        if (placement.page < 0) return false
        if (placement.width < 1 || placement.height < 1) return false
        if (placement.x < 0 || placement.y < 0) return false
        if (placement.x + placement.width > grid.columns) return false
        if (placement.y + placement.height > grid.rows) return false

        for (index in items.indices) {
            if (index == excludeIndex) continue
            val existing = items[index].placement
            if (existing.page != placement.page) continue
            if (overlaps(placement, existing)) return false
        }
        return true
    }

    fun overlaps(a: Placement, b: Placement): Boolean =
        a.page == b.page &&
            a.x < b.x + b.width &&
            a.x + a.width > b.x &&
            a.y < b.y + b.height &&
            a.y + a.height > b.y

    /**
     * Finds the nearest collision-free placement on [desired].page matching [desired]'s span.
     * Returns null if no space of that size exists on that page.
     */
    fun findNearestAvailablePlacement(
        items: List<DesktopItem>,
        desired: Placement,
        grid: DesktopGridConfig = DesktopGridConfig(),
        excludeIndex: Int? = null,
    ): Placement? {
        if (desired.page < 0) return null
        if (desired.width < 1 || desired.height < 1) return null
        if (desired.width > grid.columns || desired.height > grid.rows) return null

        val clamped = desired.copy(
            x = desired.x.coerceIn(0, grid.columns - desired.width),
            y = desired.y.coerceIn(0, grid.rows - desired.height),
        )
        if (canPlace(items, clamped, grid, excludeIndex)) {
            return clamped
        }

        var best: Placement? = null
        var bestDistance = Double.MAX_VALUE

        for (y in 0..(grid.rows - clamped.height)) {
            for (x in 0..(grid.columns - clamped.width)) {
                val candidate = clamped.copy(x = x, y = y)
                if (canPlace(items, candidate, grid, excludeIndex)) {
                    val dist = hypot((x - clamped.x).toDouble(), (y - clamped.y).toDouble())
                    if (dist < bestDistance) {
                        bestDistance = dist
                        best = candidate
                    }
                }
            }
        }

        return best
    }

    /**
     * Finds an available placement of size [widthCells] × [heightCells], starting on [preferredPage],
     * then scanning subsequent existing pages, and finally allocating a new trailing page if needed.
     */
    fun findPlacementAcrossPages(
        items: List<DesktopItem>,
        preferredPage: Int,
        widthCells: Int,
        heightCells: Int,
        grid: DesktopGridConfig = DesktopGridConfig(),
    ): Placement {
        val w = widthCells.coerceIn(1, grid.columns)
        val h = heightCells.coerceIn(1, grid.rows)
        val start = preferredPage.coerceAtLeast(0)
        val totalPages = pageCount(items).coerceAtLeast(start + 1)

        val candidatePages = buildList {
            add(start)
            for (p in (start + 1) until totalPages) add(p)
            for (p in 0 until start) add(p)
        }
        for (page in candidatePages) {
            val found = findNearestAvailablePlacement(
                items = items,
                desired = Placement(page = page, x = 0, y = 0, width = w, height = h),
                grid = grid,
            )
            if (found != null) return found
        }
        return Placement(page = totalPages, x = 0, y = 0, width = w, height = h)
    }

    /**
     * Adds a [DesktopItem.Widget] onto [desiredPlacement] (or the nearest free slot on that page,
     * falling back to the next page with room if the desired page is full).
     */
    fun addWidget(
        items: List<DesktopItem>,
        appWidgetId: Int,
        desiredPlacement: Placement,
        grid: DesktopGridConfig = DesktopGridConfig(),
    ): List<DesktopItem> {
        if (items.any { it is DesktopItem.Widget && it.appWidgetId == appWidgetId }) return items
        val clamped = desiredPlacement.copy(
            width = desiredPlacement.width.coerceIn(1, grid.columns),
            height = desiredPlacement.height.coerceIn(1, grid.rows),
        )
        val resolved = findNearestAvailablePlacement(items, clamped, grid)
            ?: findPlacementAcrossPages(
                items = items,
                preferredPage = clamped.page,
                widthCells = clamped.width,
                heightCells = clamped.height,
                grid = grid,
            )
        return items + DesktopItem.Widget(appWidgetId = appWidgetId, placement = resolved)
    }

    /**
     * Resizes the desktop item at [index] to [newPlacement] if it fits within [grid] without
     * overlapping any other item.
     */
    fun resizeItem(
        items: List<DesktopItem>,
        index: Int,
        newPlacement: Placement,
        grid: DesktopGridConfig = DesktopGridConfig(),
    ): List<DesktopItem> {
        if (index !in items.indices) return items
        val current = items[index]
        if (current.placement == newPlacement) return items
        if (!canPlace(items, newPlacement, grid, excludeIndex = index)) return items

        val updated = when (current) {
            is DesktopItem.Shortcut -> current.copy(placement = newPlacement)
            is DesktopItem.Widget -> current.copy(placement = newPlacement)
        }
        return items.toMutableList().apply { this[index] = updated }
    }

    /**
     * Adds a [DesktopItem.Shortcut] onto [desiredPlacement] (or the nearest free slot on that
     * page). Returns the original list unchanged if the page has no room.
     */
    fun addShortcut(
        items: List<DesktopItem>,
        item: Item,
        desiredPlacement: Placement,
        grid: DesktopGridConfig = DesktopGridConfig(),
    ): List<DesktopItem> {
        val resolved = findNearestAvailablePlacement(items, desiredPlacement, grid) ?: return items
        return items + DesktopItem.Shortcut(item = item, placement = resolved)
    }

    /**
     * Moves the desktop item at [index] to [desiredPlacement] (preserving its width & height),
     * snapping to the nearest free slot on the target page.
     */
    fun moveItem(
        items: List<DesktopItem>,
        index: Int,
        desiredPlacement: Placement,
        grid: DesktopGridConfig = DesktopGridConfig(),
    ): List<DesktopItem> {
        if (index !in items.indices) return items
        val current = items[index]
        val requested = desiredPlacement.copy(
            width = current.placement.width,
            height = current.placement.height,
        )
        val resolved = findNearestAvailablePlacement(
            items = items,
            desired = requested,
            grid = grid,
            excludeIndex = index,
        ) ?: return items

        if (resolved == current.placement) return items

        val updated = when (current) {
            is DesktopItem.Shortcut -> current.copy(placement = resolved)
            is DesktopItem.Widget -> current.copy(placement = resolved)
        }
        return items.toMutableList().apply { this[index] = updated }
    }

    /**
     * Removes the desktop item at [index].
     */
    fun removeItem(
        items: List<DesktopItem>,
        index: Int,
    ): List<DesktopItem> {
        if (index !in items.indices) return items
        return items.toMutableList().apply { removeAt(index) }
    }

    /**
     * Number of pages to display in the desktop pager.
     * Always at least 1, plus an optional trailing empty page while dragging.
     */
    fun pageCount(
        items: List<DesktopItem>,
        includeTrailingPage: Boolean = false,
    ): Int {
        val occupiedPages = (items.maxOfOrNull { it.placement.page } ?: 0) + 1
        return occupiedPages + if (includeTrailingPage) 1 else 0
    }

    /**
     * Maps a pointer position ([x], [y]) inside the desktop grid rect to a clamped top-left
     * [Placement] on [page] for an item spanning [widthCells] × [heightCells].
     */
    fun pixelToPlacement(
        gridLeft: Float,
        gridTop: Float,
        gridRight: Float,
        gridBottom: Float,
        x: Float,
        y: Float,
        page: Int,
        widthCells: Int = 1,
        heightCells: Int = 1,
        grid: DesktopGridConfig = DesktopGridConfig(),
    ): Placement? {
        val widthPx = gridRight - gridLeft
        val heightPx = gridBottom - gridTop
        if (widthPx <= 0f || heightPx <= 0f) return null
        if (widthCells < 1 || heightCells < 1) return null
        if (widthCells > grid.columns || heightCells > grid.rows) return null

        val cellWidth = widthPx / grid.columns
        val cellHeight = heightPx / grid.rows

        val centerCellX = (x - gridLeft) / cellWidth
        val centerCellY = (y - gridTop) / cellHeight

        val rawX = (centerCellX - widthCells / 2f).roundToInt()
        val rawY = (centerCellY - heightCells / 2f).roundToInt()

        return Placement(
            page = page.coerceAtLeast(0),
            x = rawX.coerceIn(0, grid.columns - widthCells),
            y = rawY.coerceIn(0, grid.rows - heightCells),
            width = widthCells,
            height = heightCells,
        )
    }
}
