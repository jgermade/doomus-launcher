package com.doomus.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.doomus.launcher.R
import com.doomus.launcher.model.DesktopGridConfig
import com.doomus.launcher.model.DesktopItem
import com.doomus.launcher.model.Placement
import com.doomus.launcher.model.WidgetResizeConstraints
import com.doomus.launcher.ui.theme.LocalDoomusColors
import com.doomus.launcher.model.WidgetResizeEdge
import com.doomus.launcher.model.WidgetSizing
import kotlin.math.roundToInt

private val HANDLE_VISUAL_SIZE = 18.dp
private val HANDLE_TOUCH_SIZE = 40.dp

@Composable
fun WidgetResizeFrame(
    appWidgetId: Int,
    globalIndex: Int,
    placement: Placement,
    desktopItems: List<DesktopItem>,
    desktopGrid: DesktopGridConfig,
    constraints: WidgetResizeConstraints,
    isReconfigurable: Boolean,
    cellWidth: Dp,
    colStep: Dp,
    cellHeight: Dp,
    desktopCellSpacing: Dp,
    onResize: (index: Int, newPlacement: Placement) -> Unit,
    onConfigure: (appWidgetId: Int) -> Unit,
    onRemove: (appWidgetId: Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val colStepPx = with(density) { colStep.toPx() }.coerceAtLeast(1f)
    val rowStepPx = with(density) { cellHeight.toPx() }.coerceAtLeast(1f)

    val currentPlacement by rememberUpdatedState(placement)
    val currentItems by rememberUpdatedState(desktopItems)
    val currentIndex by rememberUpdatedState(globalIndex)
    val currentOnResize by rememberUpdatedState(onResize)

    val frameX = colStep * placement.x
    val frameY = cellHeight * placement.y
    val frameWidth = cellWidth * placement.width + desktopCellSpacing * (placement.width - 1)
    val frameHeight = cellHeight * placement.height

    val showHorizontalHandles = constraints.canResizeHorizontal &&
        constraints.maxWidthCells > constraints.minWidthCells
    val showVerticalHandles = constraints.canResizeVertical &&
        constraints.maxHeightCells > constraints.minHeightCells

    val handleOffset = HANDLE_TOUCH_SIZE / 2

    Box(modifier = modifier) {
        // Highlighted resize outline around the widget bounds
        Box(
            modifier = Modifier
                .offset(x = frameX, y = frameY)
                .width(frameWidth)
                .height(frameHeight)
                .padding(vertical = 2.dp)
                .clip(RoundedCornerShape(20.dp))
                .border(
                    width = 2.5.dp,
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(20.dp),
                ),
        )

        if (showHorizontalHandles) {
            ResizeHandle(
                edge = WidgetResizeEdge.Left,
                stepPx = colStepPx,
                modifier = Modifier.offset(
                    x = frameX - handleOffset,
                    y = frameY + frameHeight / 2 - handleOffset,
                ),
                onResizeDelta = { start, deltaCells ->
                    val next = WidgetSizing.computeResizedPlacement(
                        startPlacement = start,
                        edge = WidgetResizeEdge.Left,
                        deltaCells = deltaCells,
                        constraints = constraints,
                        items = currentItems,
                        excludeIndex = currentIndex,
                        grid = desktopGrid,
                    )
                    if (next != currentPlacement) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        currentOnResize(currentIndex, next)
                    }
                },
                currentPlacementProvider = { currentPlacement },
            )
            ResizeHandle(
                edge = WidgetResizeEdge.Right,
                stepPx = colStepPx,
                modifier = Modifier.offset(
                    x = frameX + frameWidth - handleOffset,
                    y = frameY + frameHeight / 2 - handleOffset,
                ),
                onResizeDelta = { start, deltaCells ->
                    val next = WidgetSizing.computeResizedPlacement(
                        startPlacement = start,
                        edge = WidgetResizeEdge.Right,
                        deltaCells = deltaCells,
                        constraints = constraints,
                        items = currentItems,
                        excludeIndex = currentIndex,
                        grid = desktopGrid,
                    )
                    if (next != currentPlacement) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        currentOnResize(currentIndex, next)
                    }
                },
                currentPlacementProvider = { currentPlacement },
            )
        }

        if (showVerticalHandles) {
            ResizeHandle(
                edge = WidgetResizeEdge.Top,
                stepPx = rowStepPx,
                modifier = Modifier.offset(
                    x = frameX + frameWidth / 2 - handleOffset,
                    y = frameY - handleOffset,
                ),
                onResizeDelta = { start, deltaCells ->
                    val next = WidgetSizing.computeResizedPlacement(
                        startPlacement = start,
                        edge = WidgetResizeEdge.Top,
                        deltaCells = deltaCells,
                        constraints = constraints,
                        items = currentItems,
                        excludeIndex = currentIndex,
                        grid = desktopGrid,
                    )
                    if (next != currentPlacement) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        currentOnResize(currentIndex, next)
                    }
                },
                currentPlacementProvider = { currentPlacement },
            )
            ResizeHandle(
                edge = WidgetResizeEdge.Bottom,
                stepPx = rowStepPx,
                modifier = Modifier.offset(
                    x = frameX + frameWidth / 2 - handleOffset,
                    y = frameY + frameHeight - handleOffset,
                ),
                onResizeDelta = { start, deltaCells ->
                    val next = WidgetSizing.computeResizedPlacement(
                        startPlacement = start,
                        edge = WidgetResizeEdge.Bottom,
                        deltaCells = deltaCells,
                        constraints = constraints,
                        items = currentItems,
                        excludeIndex = currentIndex,
                        grid = desktopGrid,
                    )
                    if (next != currentPlacement) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        currentOnResize(currentIndex, next)
                    }
                },
                currentPlacementProvider = { currentPlacement },
            )
        }

        // Action bar positioned above the widget (or below if widget touches top row)
        val placeBelow = placement.y == 0 && placement.y + placement.height < desktopGrid.rows
        val barY = if (placeBelow) {
            frameY + frameHeight + 12.dp
        } else {
            (frameY - 46.dp).coerceAtLeast(4.dp)
        }
        val barX = frameX.coerceIn(0.dp, (colStep * (desktopGrid.columns - 2)).coerceAtLeast(0.dp))

        val doomusColors = LocalDoomusColors.current
        Row(
            modifier = Modifier
                .offset(x = barX, y = barY)
                .clip(RoundedCornerShape(18.dp))
                .background(doomusColors.popupBg)
                .border(1.dp, doomusColors.popupBorder, RoundedCornerShape(18.dp))
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isReconfigurable) {
                WidgetActionChip(
                    label = stringResource(R.string.widget_configure_action),
                    tint = MaterialTheme.colorScheme.onSurface,
                    onClick = {
                        onDismiss()
                        onConfigure(appWidgetId)
                    },
                )
            }
            WidgetActionChip(
                label = stringResource(R.string.widget_remove_action),
                tint = doomusColors.danger,
                onClick = {
                    onDismiss()
                    onRemove(appWidgetId)
                },
            )
            WidgetActionChip(
                label = stringResource(R.string.widget_done_action),
                tint = MaterialTheme.colorScheme.primary,
                onClick = onDismiss,
            )
        }
    }
}

@Composable
private fun ResizeHandle(
    edge: WidgetResizeEdge,
    stepPx: Float,
    currentPlacementProvider: () -> Placement,
    onResizeDelta: (startPlacement: Placement, deltaCells: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentProvider by rememberUpdatedState(currentPlacementProvider)
    val currentOnResizeDelta by rememberUpdatedState(onResizeDelta)
    val isHorizontal = edge == WidgetResizeEdge.Left || edge == WidgetResizeEdge.Right

    Box(
        modifier = modifier
            .size(HANDLE_TOUCH_SIZE)
            .pointerInput(edge, stepPx) {
                var startPlacement = currentProvider()
                var accumulatedPx = 0f
                detectDragGestures(
                    onDragStart = {
                        startPlacement = currentProvider()
                        accumulatedPx = 0f
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        accumulatedPx += if (isHorizontal) dragAmount.x else dragAmount.y
                        val deltaCells = (accumulatedPx / stepPx).roundToInt()
                        currentOnResizeDelta(startPlacement, deltaCells)
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(HANDLE_VISUAL_SIZE)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .border(2.5.dp, Color.White, CircleShape),
        )
    }
}

@Composable
private fun WidgetActionChip(
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = tint,
        )
    }
}
