package com.doomus.launcher.model

/**
 * Deterministic grid geometry and pagination for an open group popup.
 * Prioritizes square proportions over elongated rectangles and paginates horizontally beyond 3x3:
 * - 1..2 items -> 2 cols x 1 row (1 page)
 * - 3 items    -> 2 cols x 2 rows (square, 1 page)
 * - 4..6 items -> 3 cols x 2 rows (1 page)
 * - 7..9 items -> 3 cols x 3 rows (square, 1 page)
 * - 10+ items  -> 3 cols x 3 rows across ceil(count / 9) horizontal pages
 */
data class GroupGridSpec(
    val columns: Int,
    val rows: Int,
    val pageCount: Int,
) {
    val pageCapacity: Int
        get() = columns * rows
}

object GroupGridLayout {

    const val MAX_COLUMNS = 3
    const val MAX_ROWS = 3
    const val MAX_ITEMS_PER_PAGE = MAX_COLUMNS * MAX_ROWS

    fun compute(totalSlots: Int): GroupGridSpec {
        val count = totalSlots.coerceAtLeast(1)
        return when {
            count <= 2 -> GroupGridSpec(columns = 2, rows = 1, pageCount = 1)
            count == 3 -> GroupGridSpec(columns = 2, rows = 2, pageCount = 1)
            count <= 6 -> GroupGridSpec(columns = 3, rows = 2, pageCount = 1)
            count <= MAX_ITEMS_PER_PAGE -> GroupGridSpec(columns = 3, rows = 3, pageCount = 1)
            else -> GroupGridSpec(
                columns = MAX_COLUMNS,
                rows = MAX_ROWS,
                pageCount = (count + MAX_ITEMS_PER_PAGE - 1) / MAX_ITEMS_PER_PAGE,
            )
        }
    }

    /**
     * Returns the inclusive start and exclusive end slot indices belonging to [pageIndex].
     */
    fun pageSlotRange(totalSlots: Int, pageIndex: Int): IntRange {
        val spec = compute(totalSlots)
        val clampedPage = pageIndex.coerceIn(0, spec.pageCount - 1)
        val start = clampedPage * spec.pageCapacity
        val endExclusive = (start + spec.pageCapacity).coerceAtMost(totalSlots)
        return start until endExclusive
    }
}
