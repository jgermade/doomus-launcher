package com.doomus.launcher.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.doomus.launcher.R
import com.doomus.launcher.data.IconCache
import com.doomus.launcher.model.AppInfo
import com.doomus.launcher.model.ComponentKey
import com.doomus.launcher.model.DesktopGridConfig
import com.doomus.launcher.model.DesktopItem
import com.doomus.launcher.model.Item
import com.doomus.launcher.model.Placement

// Matches the panel grid pitch (PanelItemTile ~90dp + 6dp spacing) so desktop & drawer cells are identical.
private val DESKTOP_ROW_HEIGHT = 96.dp
private val DESKTOP_CELL_SPACING = 6.dp

@Composable
fun DesktopWorkspace(
    pagerState: PagerState,
    pageCount: Int,
    desktopItems: List<DesktopItem>,
    desktopGrid: DesktopGridConfig,
    appsByKey: Map<ComponentKey, AppInfo>,
    iconCache: IconCache<ImageBitmap>,
    cacheVersion: Long,
    dragSession: DragSession?,
    isPanelInteractive: Boolean,
    onDesktopRowsMeasured: (Int) -> Unit,
    onGridBoundsChanged: (Rect) -> Unit,
    onRemoveZoneBoundsChanged: (Rect) -> Unit,
    onAppClick: (ComponentKey) -> Unit,
    onGroupClick: (desktopIndex: Int, anchorCenterRoot: Offset) -> Unit,
    onStartDesktopDrag: (desktopIndex: Int, item: Item, widthCells: Int, heightCells: Int, pointerRoot: Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDesktopDrag = dragSession?.isDesktopDrag == true
    val showRemoveZone = dragSession?.origin is DragOrigin.Desktop
    val removeZoneHovered = dragSession?.hoveringRemoveZone == true

    val currentOnStartDesktopDrag by rememberUpdatedState(onStartDesktopDrag)
    val currentOnDragMove by rememberUpdatedState(onDragMove)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Top "Remove from Desktop" bar when dragging an existing desktop item.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = showRemoveZone,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                val bgColor by animateColorAsState(
                    targetValue = if (removeZoneHovered) Color(0xE6D93B4E) else Color(0xCC2C1A20),
                    label = "removeZoneBg",
                )
                val borderColor by animateColorAsState(
                    targetValue = if (removeZoneHovered) Color(0xFFFF8A98) else Color(0x66FF6B7A),
                    label = "removeZoneBorder",
                )
                Box(
                    modifier = Modifier
                        .onGloballyPositioned { coords ->
                            onRemoveZoneBoundsChanged(coords.boundsInRoot())
                        }
                        .clip(RoundedCornerShape(22.dp))
                        .background(bgColor)
                        .border(1.dp, borderColor, RoundedCornerShape(22.dp))
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.desktop_remove_zone),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                }
            }
        }

        // Measure available vertical space to fit whole drawer-sized rows (96.dp each).
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            val measuredRows = (maxHeight / DESKTOP_ROW_HEIGHT).toInt().coerceAtLeast(4)
            SideEffect {
                onDesktopRowsMeasured(measuredRows)
            }
            val effectiveRows = desktopGrid.rows
            val gridHeight = DESKTOP_ROW_HEIGHT * effectiveRows

            // Multi-page cell-based desktop pager sized to exact whole drawer-sized rows so
            // pixelToPlacement and cell rendering align 1:1 with the dock & drawer below.
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = dragSession == null && !isPanelInteractive,
                beyondViewportPageCount = if (isDesktopDrag) pageCount.coerceAtLeast(1) else 1,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(gridHeight)
                    .onGloballyPositioned { coords ->
                        onGridBoundsChanged(coords.boundsInRoot())
                    },
            ) { pageIndex ->
                DesktopGridPage(
                    pageIndex = pageIndex,
                    desktopItems = desktopItems,
                    desktopGrid = desktopGrid,
                    cellHeight = DESKTOP_ROW_HEIGHT,
                    desktopCellSpacing = DESKTOP_CELL_SPACING,
                    appsByKey = appsByKey,
                    iconCache = iconCache,
                    cacheVersion = cacheVersion,
                    dragSession = dragSession,
                    previewPlacement = dragSession?.desktopPreviewPlacement?.takeIf {
                        it.page == pageIndex
                    },
                    pageFull = dragSession?.desktopPageFull == true &&
                        pagerState.currentPage == pageIndex,
                    onAppClick = onAppClick,
                    onGroupClick = onGroupClick,
                    onStartDesktopDrag = { idx, item, w, h, pos ->
                        currentOnStartDesktopDrag(idx, item, w, h, pos)
                    },
                    onDragMove = { currentOnDragMove(it) },
                    onDragEnd = { currentOnDragEnd() },
                    onDragCancel = { currentOnDragCancel() },
                )
            }
        }

        // Page indicator dots when there is more than one page.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (pageCount > 1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(pageCount) { index ->
                        val active = index == pagerState.currentPage
                        Box(
                            modifier = Modifier
                                .size(if (active) 7.dp else 5.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) Color(0xE6FFFFFF) else Color(0x55FFFFFF),
                                ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopGridPage(
    pageIndex: Int,
    desktopItems: List<DesktopItem>,
    desktopGrid: DesktopGridConfig,
    cellHeight: Dp,
    desktopCellSpacing: Dp,
    appsByKey: Map<ComponentKey, AppInfo>,
    iconCache: IconCache<ImageBitmap>,
    cacheVersion: Long,
    dragSession: DragSession?,
    previewPlacement: Placement?,
    pageFull: Boolean,
    onAppClick: (ComponentKey) -> Unit,
    onGroupClick: (desktopIndex: Int, anchorCenterRoot: Offset) -> Unit,
    onStartDesktopDrag: (desktopIndex: Int, item: Item, widthCells: Int, heightCells: Int, pointerRoot: Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val isDesktopDrag = dragSession?.isDesktopDrag == true

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (pageFull) {
                    Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .border(2.dp, Color(0x99FF5252), RoundedCornerShape(20.dp))
                } else {
                    Modifier
                },
            ),
    ) {
        val totalHorizontalSpacing = desktopCellSpacing * (desktopGrid.columns - 1)
        val cellWidth = (maxWidth - totalHorizontalSpacing) / desktopGrid.columns
        val colStep = cellWidth + desktopCellSpacing

        // Subtle grid cell hints while dragging over the desktop.
        if (isDesktopDrag) {
            for (row in 0 until desktopGrid.rows) {
                for (col in 0 until desktopGrid.columns) {
                    Box(
                        modifier = Modifier
                            .offset(x = colStep * col, y = cellHeight * row)
                            .width(cellWidth)
                            .height(cellHeight)
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(16.dp)),
                    )
                }
            }
        }

        // Live drop slot preview matching the dragged item's exact cell span.
        if (previewPlacement != null) {
            val previewWidth = cellWidth * previewPlacement.width +
                desktopCellSpacing * (previewPlacement.width - 1)
            Box(
                modifier = Modifier
                    .offset(
                        x = colStep * previewPlacement.x,
                        y = cellHeight * previewPlacement.y,
                    )
                    .width(previewWidth)
                    .height(cellHeight * previewPlacement.height)
                    .padding(vertical = 3.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                    .border(
                        width = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(16.dp),
                    ),
            )
        }

        // Render items belonging to this page at exact drawer-matched cell coordinates & spans.
        desktopItems.forEachIndexed { globalIndex, desktopItem ->
            val placement = desktopItem.placement
            if (placement.page != pageIndex) return@forEachIndexed

            val isBeingDragged =
                (dragSession?.origin as? DragOrigin.Desktop)?.desktopIndex == globalIndex
            var itemBounds by remember { mutableStateOf(Rect.Zero) }
            val itemWidth = cellWidth * placement.width +
                desktopCellSpacing * (placement.width - 1)

            Box(
                modifier = Modifier
                    .offset(
                        x = colStep * placement.x,
                        y = cellHeight * placement.y,
                    )
                    .width(itemWidth)
                    .height(cellHeight * placement.height)
                    .onGloballyPositioned { coords ->
                        itemBounds = coords.boundsInRoot()
                    }
                    .alpha(if (isBeingDragged) 0.25f else 1f),
                contentAlignment = Alignment.Center,
            ) {
                when (desktopItem) {
                    is DesktopItem.Shortcut -> {
                        PanelItemTile(
                            item = desktopItem.item,
                            appsByKey = appsByKey,
                            iconCache = iconCache,
                            cacheVersion = cacheVersion,
                            isBeingDragged = false,
                            isReorderTarget = false,
                            isGroupArmed = false,
                            modifier = Modifier
                                .clickable(enabled = dragSession == null) {
                                    when (val target = desktopItem.item) {
                                        is Item.App -> onAppClick(target.key)
                                        is Item.Group -> onGroupClick(globalIndex, itemBounds.center)
                                    }
                                }
                                .pointerInput(globalIndex, desktopItem.item, placement) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { localOffset ->
                                            haptic.performHapticFeedback(
                                                HapticFeedbackType.LongPress,
                                            )
                                            val rootPos = Offset(
                                                x = itemBounds.left + localOffset.x,
                                                y = itemBounds.top + localOffset.y,
                                            )
                                            onStartDesktopDrag(
                                                globalIndex,
                                                desktopItem.item,
                                                placement.width,
                                                placement.height,
                                                rootPos,
                                            )
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            onDragMove(dragAmount)
                                        },
                                        onDragEnd = { onDragEnd() },
                                        onDragCancel = { onDragCancel() },
                                    )
                                },
                        )
                    }

                    is DesktopItem.Widget -> {
                        val placeholderItem = Item.Group(
                            id = "widget-${desktopItem.appWidgetId}",
                            name = stringResource(
                                R.string.desktop_widget_placeholder,
                                desktopItem.appWidgetId,
                            ),
                            apps = emptyList(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(vertical = 3.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0x991C2230))
                                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(18.dp))
                                .pointerInput(globalIndex, desktopItem.appWidgetId, placement) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { localOffset ->
                                            haptic.performHapticFeedback(
                                                HapticFeedbackType.LongPress,
                                            )
                                            val rootPos = Offset(
                                                x = itemBounds.left + localOffset.x,
                                                y = itemBounds.top + localOffset.y,
                                            )
                                            onStartDesktopDrag(
                                                globalIndex,
                                                placeholderItem,
                                                placement.width,
                                                placement.height,
                                                rootPos,
                                            )
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            onDragMove(dragAmount)
                                        },
                                        onDragEnd = { onDragEnd() },
                                        onDragCancel = { onDragCancel() },
                                    )
                                }
                                .padding(12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.desktop_widget_placeholder,
                                    desktopItem.appWidgetId,
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}
