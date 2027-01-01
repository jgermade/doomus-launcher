package com.doomus.launcher.model

data class CellBounds(
    val index: Int,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top

    fun contains(x: Float, y: Float): Boolean =
        x in left..right && y in top..bottom

    /**
     * Inner hit zone where sustained hover arms grouping or opens a group.
     * Kept intentionally narrower than the full cell so dragging past or between apps
     * reliably triggers reordering without accidental groups.
     */
    fun isInGroupCore(
        x: Float,
        y: Float,
        widthFraction: Float = GROUP_CORE_WIDTH_FRACTION,
        heightFraction: Float = GROUP_CORE_HEIGHT_FRACTION,
    ): Boolean {
        if (width <= 0f || height <= 0f) return false
        val marginX = width * ((1f - widthFraction) / 2f)
        val marginY = height * ((1f - heightFraction) / 2f)
        return x in (left + marginX)..(right - marginX) &&
            y in (top + marginY)..(bottom - marginY)
    }

    companion object {
        const val GROUP_CORE_WIDTH_FRACTION = 0.48f
        const val GROUP_CORE_HEIGHT_FRACTION = 0.54f
    }
}

sealed interface DragHoverTarget {
    data object None : DragHoverTarget

    data class Reorder(val targetIndex: Int) : DragHoverTarget

    data class GroupCandidate(
        val targetIndex: Int,
        val isExistingGroup: Boolean,
        val armed: Boolean,
    ) : DragHoverTarget
}

data class HoverDwellState(
    val candidateIndex: Int? = null,
    val enteredAtMs: Long = 0L,
)

object DragTargetResolver {

    /**
     * Dwell duration required inside a cell's center zone before grouping/opening arms.
     */
    const val GROUP_HOVER_MS = 320L

    /**
     * Resolves what action a dragged item at pointer ([x], [y]) is targeting at [nowMs],
     * updating [dwellState] to enforce the dwell threshold before grouping arms.
     */
    fun resolve(
        draggedItem: Item,
        draggedIndex: Int?,
        items: List<Item>,
        cells: List<CellBounds>,
        x: Float,
        y: Float,
        nowMs: Long,
        dwellState: HoverDwellState,
    ): Pair<DragHoverTarget, HoverDwellState> {
        val hitCell = cells.firstOrNull { it.contains(x, y) }
            ?: return DragHoverTarget.None to HoverDwellState()

        val targetIndex = hitCell.index
        if (targetIndex !in items.indices) {
            return DragHoverTarget.None to HoverDwellState()
        }

        if (targetIndex == draggedIndex) {
            return DragHoverTarget.Reorder(targetIndex) to HoverDwellState()
        }

        val targetItem = items[targetIndex]
        val canGroup = draggedItem is Item.App && hitCell.isInGroupCore(x, y)

        if (!canGroup) {
            return DragHoverTarget.Reorder(targetIndex) to HoverDwellState()
        }

        val nextDwell = if (dwellState.candidateIndex == targetIndex) {
            dwellState
        } else {
            HoverDwellState(candidateIndex = targetIndex, enteredAtMs = nowMs)
        }

        val elapsed = (nowMs - nextDwell.enteredAtMs).coerceAtLeast(0L)
        val armed = elapsed >= GROUP_HOVER_MS
        return DragHoverTarget.GroupCandidate(
            targetIndex = targetIndex,
            isExistingGroup = targetItem is Item.Group,
            armed = armed,
        ) to nextDwell
    }

    /**
     * Computes whether a pointer has left a container rect by at least [exitMarginPx],
     * used to detach an app being dragged out of an open group card.
     */
    fun hasExitedBounds(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        x: Float,
        y: Float,
        exitMarginPx: Float,
    ): Boolean =
        x < left - exitMarginPx ||
            x > right + exitMarginPx ||
            y < top - exitMarginPx ||
            y > bottom + exitMarginPx
}
