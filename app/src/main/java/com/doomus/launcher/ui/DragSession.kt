package com.doomus.launcher.ui

import androidx.compose.ui.geometry.Offset
import com.doomus.launcher.model.DragHoverTarget
import com.doomus.launcher.model.HoverDwellState
import com.doomus.launcher.model.Item

sealed interface DragOrigin {
    data class Panel(val index: Int) : DragOrigin

    data class Group(
        val groupId: String,
        val appIndex: Int,
    ) : DragOrigin

    data class DetachedFromGroup(
        val sourceGroupId: String,
    ) : DragOrigin
}

data class DragSession(
    val item: Item,
    val origin: DragOrigin,
    val pointerRoot: Offset,
    val hoverTarget: DragHoverTarget = DragHoverTarget.None,
    val dwellState: HoverDwellState = HoverDwellState(),
    val groupDropIndex: Int? = null,
    val hideOriginGroupVisual: Boolean = false,
)
