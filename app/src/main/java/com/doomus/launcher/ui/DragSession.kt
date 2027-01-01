package com.doomus.launcher.ui

import androidx.compose.ui.geometry.Offset
import com.doomus.launcher.model.DragHoverTarget
import com.doomus.launcher.model.HoverDwellState
import com.doomus.launcher.model.Item
import com.doomus.launcher.model.Placement

sealed interface DragOrigin {
    data class Panel(val index: Int) : DragOrigin

    data class Group(
        val groupId: String,
        val appIndex: Int,
    ) : DragOrigin

    data class DetachedFromGroup(
        val sourceGroupId: String,
    ) : DragOrigin

    /**
     * Started in the panel (or detached from a panel group) and transitioned via the
     * "Desktop" drop zone while keeping the pointer down.
     */
    data class PanelToDesktop(
        val sourcePanelIndex: Int? = null,
    ) : DragOrigin

    /**
     * Started by long-pressing an existing item on the desktop grid.
     */
    data class Desktop(
        val desktopIndex: Int,
        val widthCells: Int,
        val heightCells: Int,
    ) : DragOrigin
}

enum class DragEdge {
    Left,
    Right,
}

data class DragSession(
    val item: Item,
    val origin: DragOrigin,
    val pointerRoot: Offset,
    val hoverTarget: DragHoverTarget = DragHoverTarget.None,
    val dwellState: HoverDwellState = HoverDwellState(),
    val groupDropIndex: Int? = null,
    val hideOriginGroupVisual: Boolean = false,
    val hoveringDesktopZone: Boolean = false,
    val hoveringRemoveZone: Boolean = false,
    val desktopPreviewPlacement: Placement? = null,
    val desktopPageFull: Boolean = false,
    val edgeFlipDirection: DragEdge? = null,
) {
    val isDesktopDrag: Boolean
        get() = origin is DragOrigin.Desktop || origin is DragOrigin.PanelToDesktop

    val widthCells: Int
        get() = (origin as? DragOrigin.Desktop)?.widthCells ?: 1

    val heightCells: Int
        get() = (origin as? DragOrigin.Desktop)?.heightCells ?: 1
}
