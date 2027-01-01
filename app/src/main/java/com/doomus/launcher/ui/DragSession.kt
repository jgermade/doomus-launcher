package com.doomus.launcher.ui

import android.appwidget.AppWidgetProviderInfo
import androidx.compose.ui.geometry.Offset
import com.doomus.launcher.model.Item
import com.doomus.launcher.model.Placement

sealed interface DragOrigin {
    data class Pinned(val slotIndex: Int) : DragOrigin

    data class Drawer(val itemKey: String) : DragOrigin

    data class Group(
        val groupId: String,
        val appIndex: Int,
    ) : DragOrigin

    data class DetachedFromGroup(
        val sourceGroupId: String,
    ) : DragOrigin

    /**
     * Started in the panel (pinned, drawer, or detached from a group) and transitioned via the
     * top "Move to Desktop" zone while keeping the pointer down.
     */
    data class PanelToDesktop(
        val sourcePinnedSlot: Int? = null,
        val sourceDrawerKey: String? = null,
        val sourceGroupId: String? = null,
    ) : DragOrigin

    /**
     * Started by long-pressing a widget card inside the Widgets tab of the panel.
     */
    data class WidgetPickerToDesktop(
        val providerInfo: AppWidgetProviderInfo,
        val label: String,
        val widthCells: Int,
        val heightCells: Int,
    ) : DragOrigin

    /**
     * Started by long-pressing an existing item on the desktop grid.
     */
    data class Desktop(
        val desktopIndex: Int,
        val widthCells: Int,
        val heightCells: Int,
        val appWidgetId: Int? = null,
        val label: String? = null,
    ) : DragOrigin
}

sealed interface PanelDropTarget {
    data object None : PanelDropTarget

    data class PinnedSlot(val slotIndex: Int) : PanelDropTarget

    /**
     * Target slot inside the alphabetical drawer when repositioning an [Item.Group].
     */
    data class DrawerSlot(val drawerIndex: Int) : PanelDropTarget

    data class PinnedGroupCandidate(
        val slotIndex: Int,
        val isExistingGroup: Boolean,
        val armed: Boolean,
    ) : PanelDropTarget

    data class DrawerGroupCandidate(
        val drawerIndex: Int,
        val isExistingGroup: Boolean,
        val armed: Boolean,
    ) : PanelDropTarget

    /**
     * Dragging a pinned item below the divider unpins it back to the alphabetical drawer.
     */
    data object UnpinToDrawer : PanelDropTarget
}

data class PanelDwellKey(
    val isPinned: Boolean,
    val index: Int,
)

data class PanelDwellState(
    val candidate: PanelDwellKey? = null,
    val enteredAtMs: Long = 0L,
)

enum class DragEdge {
    Left,
    Right,
}

data class DragSession(
    val item: Item,
    val origin: DragOrigin,
    val pointerRoot: Offset,
    val panelTarget: PanelDropTarget = PanelDropTarget.None,
    val dwellState: PanelDwellState = PanelDwellState(),
    val groupDropIndex: Int? = null,
    val hideOriginGroupVisual: Boolean = false,
    val hoveringRemoveZone: Boolean = false,
    val desktopPreviewPlacement: Placement? = null,
    val desktopPageFull: Boolean = false,
    val edgeFlipDirection: DragEdge? = null,
) {
    val isDesktopDrag: Boolean
        get() = origin is DragOrigin.Desktop ||
            origin is DragOrigin.PanelToDesktop ||
            origin is DragOrigin.WidgetPickerToDesktop

    val isWidgetDrag: Boolean
        get() = origin is DragOrigin.WidgetPickerToDesktop ||
            (origin is DragOrigin.Desktop && origin.appWidgetId != null)

    val widthCells: Int
        get() = when (origin) {
            is DragOrigin.Desktop -> origin.widthCells
            is DragOrigin.WidgetPickerToDesktop -> origin.widthCells
            else -> 1
        }

    val heightCells: Int
        get() = when (origin) {
            is DragOrigin.Desktop -> origin.heightCells
            is DragOrigin.WidgetPickerToDesktop -> origin.heightCells
            else -> 1
        }

    val widgetDragLabel: String?
        get() = when (origin) {
            is DragOrigin.WidgetPickerToDesktop -> origin.label
            is DragOrigin.Desktop -> origin.label
            else -> null
        }
}
