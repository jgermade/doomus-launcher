package com.doomus.launcher.ui

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.doomus.launcher.R
import com.doomus.launcher.data.DoomusAppWidgetHostView
import com.doomus.launcher.data.IconCache
import com.doomus.launcher.data.WidgetHostController
import com.doomus.launcher.model.AppInfo
import com.doomus.launcher.model.ComponentKey
import com.doomus.launcher.model.DesktopGridConfig
import com.doomus.launcher.model.DesktopItem
import com.doomus.launcher.model.Item
import com.doomus.launcher.model.PackageUserKey
import com.doomus.launcher.model.Placement

// Vertical spacing added to icon size so desktop & drawer cells keep identical pitch.
private val DESKTOP_CELL_CHROME_HEIGHT = 44.dp
private val DESKTOP_CELL_SPACING = 6.dp

@Composable
fun DesktopWorkspace(
    pagerState: PagerState,
    pageCount: Int,
    desktopItems: List<DesktopItem>,
    desktopGrid: DesktopGridConfig,
    iconSize: Dp = 52.dp,
    labelSize: TextUnit = 12.sp,
    largeGroupsWithoutLabels: Boolean = false,
    appsByKey: Map<ComponentKey, AppInfo>,
    notificationCounts: Map<PackageUserKey, Int> = emptyMap(),
    showNotificationDots: Boolean = true,
    iconCache: IconCache<ImageBitmap>,
    cacheVersion: Long,
    widgetHostController: WidgetHostController,
    resizingWidgetId: Int?,
    dragSession: DragSession?,
    isPanelInteractive: Boolean,
    widgetVisibilityAlpha: Float = 1f,
    isContextMenuOpen: Boolean = false,
    hiddenDesktopGroupIndex: Int? = null,
    onDesktopRowsMeasured: (Int) -> Unit,
    onGridBoundsChanged: (Rect) -> Unit,
    onRemoveZoneBoundsChanged: (Rect) -> Unit,
    onEmptyDesktopTap: () -> Unit = {},
    onEmptyDesktopLongPress: (Offset) -> Unit = {},
    onAppClick: (ComponentKey) -> Unit,
    onGroupClick: (desktopIndex: Int, anchorCenterRoot: Offset) -> Unit,
    onStartDesktopDrag: (desktopIndex: Int, item: Item, widthCells: Int, heightCells: Int, pointerRoot: Offset) -> Unit,
    onStartDesktopWidgetDrag: (
        desktopIndex: Int,
        appWidgetId: Int,
        label: String,
        widthCells: Int,
        heightCells: Int,
        pointerRoot: Offset,
    ) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragMoveAbsolute: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onWidgetDragEnd: (appWidgetId: Int, movedBeyondSlop: Boolean) -> Unit,
    onDragCancel: () -> Unit,
    onResizeWidget: (desktopIndex: Int, newPlacement: Placement) -> Unit,
    onConfigureWidget: (appWidgetId: Int) -> Unit,
    onRemoveWidget: (appWidgetId: Int) -> Unit,
    onDismissWidgetResize: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDesktopDrag = dragSession?.isDesktopDrag == true
    val isRemoveAction = dragSession?.origin is DragOrigin.Desktop
    val showRemoveZone = isDesktopDrag
    val removeZoneHovered = dragSession?.hoveringRemoveZone == true

    val currentOnStartDesktopDrag by rememberUpdatedState(onStartDesktopDrag)
    val currentOnStartDesktopWidgetDrag by rememberUpdatedState(onStartDesktopWidgetDrag)
    val currentOnDragMove by rememberUpdatedState(onDragMove)
    val currentOnDragMoveAbsolute by rememberUpdatedState(onDragMoveAbsolute)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnWidgetDragEnd by rememberUpdatedState(onWidgetDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)
    val currentIsPanelInteractive by rememberUpdatedState(isPanelInteractive)
    val currentOnEmptyDesktopTap by rememberUpdatedState(onEmptyDesktopTap)
    val currentOnEmptyDesktopLongPress by rememberUpdatedState(onEmptyDesktopLongPress)

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (resizingWidgetId != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismissWidgetResize,
                    )
                } else if (!isContextMenuOpen) {
                    Modifier.pointerInput(Unit) {
                        detectTapGestures(
                            onTap = {
                                if (!currentIsPanelInteractive) {
                                    currentOnEmptyDesktopTap()
                                }
                            },
                        )
                    }
                } else {
                    Modifier
                },
            ),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Measure available vertical space to fit whole drawer-sized rows, top-aligned right
            // below the status bar so widgets and shortcuts can sit all the way at the top.
            val rowHeight = iconSize + DESKTOP_CELL_CHROME_HEIGHT
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(start = 12.dp, end = 12.dp, top = 6.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                val measuredRows = (maxHeight / rowHeight).toInt().coerceAtLeast(4)
                SideEffect {
                    onDesktopRowsMeasured(measuredRows)
                }
                val effectiveRows = desktopGrid.rows
                val gridHeight = rowHeight * effectiveRows
                val density = LocalDensity.current
                val dragPageHorizontalPeek by animateDpAsState(
                    targetValue = if (isDesktopDrag) 26.dp else 0.dp,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "desktopDragHorizontalPeek",
                )
                val dragPageTopInset by animateDpAsState(
                    targetValue = if (isDesktopDrag) 52.dp else 0.dp,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "desktopDragTopInset",
                )
                val dragPageBottomInset by animateDpAsState(
                    targetValue = if (isDesktopDrag) 6.dp else 0.dp,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "desktopDragBottomInset",
                )
                val dragPageHorizontalPeekPx = with(density) { dragPageHorizontalPeek.toPx() }
                val dragPageTopInsetPx = with(density) { dragPageTopInset.toPx() }
                val dragPageBottomInsetPx = with(density) { dragPageBottomInset.toPx() }
                var rawPagerBounds by remember { mutableStateOf(Rect.Zero) }
                SideEffect {
                    if (rawPagerBounds != Rect.Zero) {
                        onGridBoundsChanged(
                            Rect(
                                left = rawPagerBounds.left + dragPageHorizontalPeekPx,
                                top = rawPagerBounds.top + dragPageTopInsetPx,
                                right = (rawPagerBounds.right - dragPageHorizontalPeekPx).coerceAtLeast(
                                    rawPagerBounds.left + dragPageHorizontalPeekPx + 1f,
                                ),
                                bottom = (rawPagerBounds.bottom - dragPageBottomInsetPx).coerceAtLeast(
                                    rawPagerBounds.top + dragPageTopInsetPx + 1f,
                                ),
                            ),
                        )
                    }
                }

                // Multi-page cell-based desktop pager sized to exact whole drawer-sized rows so
                // pixelToPlacement and cell rendering align 1:1 with the dock & drawer below.
                // During desktop drags, pages zoom slightly inward and leave clean top room for
                // the "Remove from Desktop" bar while adjacent/new pages peek on the edges.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(gridHeight),
                ) {
                    HorizontalPager(
                        state = pagerState,
                        contentPadding = PaddingValues(horizontal = dragPageHorizontalPeek),
                        pageSpacing = 12.dp,
                        userScrollEnabled = dragSession == null &&
                            !isPanelInteractive &&
                            resizingWidgetId == null &&
                            !isContextMenuOpen,
                        beyondViewportPageCount = if (isDesktopDrag) pageCount.coerceAtLeast(1) else 1,
                        modifier = Modifier
                            .fillMaxSize()
                            .onGloballyPositioned { coords ->
                                rawPagerBounds = coords.boundsInRoot()
                            },
                    ) { pageIndex ->
                        val isTrailingEmptyPage = isDesktopDrag &&
                            pageIndex == pageCount - 1 &&
                            desktopItems.none { it.placement.page == pageIndex }
                        val pageCellHeight = ((gridHeight - dragPageTopInset - dragPageBottomInset) / effectiveRows)
                            .coerceAtLeast(44.dp)
                        DesktopGridPage(
                            pageIndex = pageIndex,
                            desktopItems = desktopItems,
                            desktopGrid = desktopGrid,
                            cellHeight = pageCellHeight,
                            desktopCellSpacing = DESKTOP_CELL_SPACING,
                            iconSize = iconSize,
                            labelSize = labelSize,
                            largeGroupsWithoutLabels = largeGroupsWithoutLabels,
                            appsByKey = appsByKey,
                            notificationCounts = notificationCounts,
                            showNotificationDots = showNotificationDots,
                            iconCache = iconCache,
                            cacheVersion = cacheVersion,
                            widgetHostController = widgetHostController,
                            resizingWidgetId = resizingWidgetId,
                            dragSession = dragSession,
                            isPanelInteractive = isPanelInteractive,
                            widgetVisibilityAlpha = widgetVisibilityAlpha,
                            isContextMenuOpen = isContextMenuOpen,
                            hiddenDesktopGroupIndex = hiddenDesktopGroupIndex,
                            isTrailingEmptyPage = isTrailingEmptyPage,
                            topInset = dragPageTopInset,
                            bottomInset = dragPageBottomInset,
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
                            onStartDesktopWidgetDrag = { idx, widgetId, label, w, h, pos ->
                                currentOnStartDesktopWidgetDrag(idx, widgetId, label, w, h, pos)
                            },
                            onDragMove = { currentOnDragMove(it) },
                            onDragMoveAbsolute = { currentOnDragMoveAbsolute(it) },
                            onDragEnd = { currentOnDragEnd() },
                            onWidgetDragEnd = { widgetId, moved ->
                                currentOnWidgetDragEnd(widgetId, moved)
                            },
                            onDragCancel = { currentOnDragCancel() },
                            onResizeWidget = onResizeWidget,
                            onConfigureWidget = onConfigureWidget,
                            onRemoveWidget = onRemoveWidget,
                            onDismissWidgetResize = onDismissWidgetResize,
                            onEmptyDesktopTap = { currentOnEmptyDesktopTap() },
                            onEmptyDesktopLongPress = { currentOnEmptyDesktopLongPress(it) },
                        )
                    }

                    // Subtle glowing edge bar when holding a dragged item in the page-flip zone.
                    val edgeFlip = dragSession?.edgeFlipDirection
                    if (isDesktopDrag && edgeFlip != null) {
                        val edgeColor = MaterialTheme.colorScheme.primary
                        Box(
                            modifier = Modifier
                                .align(
                                    if (edgeFlip == DragEdge.Left) Alignment.CenterStart else Alignment.CenterEnd,
                                )
                                .padding(top = dragPageTopInset + 18.dp, bottom = dragPageBottomInset + 18.dp)
                                .width(6.dp)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(999.dp))
                                .background(edgeColor.copy(alpha = 0.78f)),
                        )
                    }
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

        // Top action pill overlaid above the zoomed desktop during any desktop drag:
        // "Remove from Desktop" for existing desktop items, "Cancel" when dragging from the drawer/widget picker.
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = showRemoveZone,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                val bgColor by animateColorAsState(
                    targetValue = when {
                        isRemoveAction && removeZoneHovered -> Color(0xE6D93B4E)
                        isRemoveAction -> Color(0xCC2C1A20)
                        removeZoneHovered -> Color(0xE64B5563)
                        else -> Color(0xCC1E2430)
                    },
                    label = "removeZoneBg",
                )
                val borderColor by animateColorAsState(
                    targetValue = when {
                        isRemoveAction && removeZoneHovered -> Color(0xFFFF8A98)
                        isRemoveAction -> Color(0x66FF6B7A)
                        removeZoneHovered -> Color(0xE6CBD5E1)
                        else -> Color(0x55FFFFFF)
                    },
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
                        text = stringResource(
                            if (isRemoveAction) {
                                R.string.desktop_remove_zone
                            } else {
                                R.string.desktop_cancel_zone
                            },
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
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
    iconSize: Dp,
    labelSize: TextUnit,
    largeGroupsWithoutLabels: Boolean = false,
    appsByKey: Map<ComponentKey, AppInfo>,
    notificationCounts: Map<PackageUserKey, Int>,
    showNotificationDots: Boolean,
    iconCache: IconCache<ImageBitmap>,
    cacheVersion: Long,
    widgetHostController: WidgetHostController,
    resizingWidgetId: Int?,
    dragSession: DragSession?,
    isPanelInteractive: Boolean,
    widgetVisibilityAlpha: Float,
    isContextMenuOpen: Boolean,
    hiddenDesktopGroupIndex: Int?,
    isTrailingEmptyPage: Boolean,
    topInset: Dp,
    bottomInset: Dp,
    previewPlacement: Placement?,
    pageFull: Boolean,
    onAppClick: (ComponentKey) -> Unit,
    onGroupClick: (desktopIndex: Int, anchorCenterRoot: Offset) -> Unit,
    onStartDesktopDrag: (desktopIndex: Int, item: Item, widthCells: Int, heightCells: Int, pointerRoot: Offset) -> Unit,
    onStartDesktopWidgetDrag: (
        desktopIndex: Int,
        appWidgetId: Int,
        label: String,
        widthCells: Int,
        heightCells: Int,
        pointerRoot: Offset,
    ) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragMoveAbsolute: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onWidgetDragEnd: (appWidgetId: Int, movedBeyondSlop: Boolean) -> Unit,
    onDragCancel: () -> Unit,
    onResizeWidget: (desktopIndex: Int, newPlacement: Placement) -> Unit,
    onConfigureWidget: (appWidgetId: Int) -> Unit,
    onRemoveWidget: (appWidgetId: Int) -> Unit,
    onDismissWidgetResize: () -> Unit,
    onEmptyDesktopTap: () -> Unit,
    onEmptyDesktopLongPress: (Offset) -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isDesktopDrag = dragSession?.isDesktopDrag == true
    val currentIsPanelInteractive by rememberUpdatedState(isPanelInteractive)
    val currentOnEmptyTap by rememberUpdatedState(onEmptyDesktopTap)
    val currentOnEmptyLongPress by rememberUpdatedState(onEmptyDesktopLongPress)
    var pageCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = topInset, bottom = bottomInset)
            .onGloballyPositioned { pageCoords = it }
            .pointerInput(resizingWidgetId, isContextMenuOpen) {
                if (resizingWidgetId != null || isContextMenuOpen) {
                    return@pointerInput
                }
                detectTapGestures(
                    onTap = {
                        if (!currentIsPanelInteractive) {
                            currentOnEmptyTap()
                        }
                    },
                    onLongPress = { localOffset ->
                        if (currentIsPanelInteractive) return@detectTapGestures
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        val coords = pageCoords
                        val rootPos = if (coords != null && coords.isAttached) {
                            coords.localToRoot(localOffset)
                        } else {
                            localOffset
                        }
                        currentOnEmptyLongPress(rootPos)
                    },
                )
            }
            .then(
                when {
                    pageFull -> Modifier
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0x28000000))
                        .border(2.dp, Color(0x99FF5252), RoundedCornerShape(22.dp))

                    isDesktopDrag -> Modifier
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            if (isTrailingEmptyPage) Color(0x22000000) else Color(0x1C000000),
                        )
                        .border(
                            width = 1.dp,
                            color = if (isTrailingEmptyPage) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            } else {
                                Color(0x38FFFFFF)
                            },
                            shape = RoundedCornerShape(22.dp),
                        )

                    else -> Modifier
                },
            ),
    ) {
        val totalHorizontalSpacing = desktopCellSpacing * (desktopGrid.columns - 1)
        val cellWidth = (maxWidth - totalHorizontalSpacing) / desktopGrid.columns
        val colStep = cellWidth + desktopCellSpacing

        // Subtle grid cell hints while dragging over the desktop or resizing a widget.
        if (isDesktopDrag || resizingWidgetId != null) {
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
        var activeResizingMatch: Pair<Int, DesktopItem.Widget>? = null

        desktopItems.forEachIndexed { globalIndex, desktopItem ->
            val placement = desktopItem.placement
            if (placement.page != pageIndex) return@forEachIndexed

            val isBeingDragged =
                (dragSession?.origin as? DragOrigin.Desktop)?.desktopIndex == globalIndex
            var itemCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
            val itemWidth = cellWidth * placement.width +
                desktopCellSpacing * (placement.width - 1)
            val itemHeight = cellHeight * placement.height

            val isHiddenForOpenGroup = desktopItem is DesktopItem.Shortcut &&
                desktopItem.item is Item.Group &&
                hiddenDesktopGroupIndex == globalIndex
            val boxAlpha = when (desktopItem) {
                is DesktopItem.Shortcut -> when {
                    isHiddenForOpenGroup -> 0f
                    isBeingDragged -> 0.25f
                    else -> 1f
                }
                is DesktopItem.Widget -> 1f
            }

            Box(
                modifier = Modifier
                    .offset(
                        x = colStep * placement.x,
                        y = cellHeight * placement.y,
                    )
                    .width(itemWidth)
                    .height(itemHeight)
                    .alpha(boxAlpha),
                contentAlignment = Alignment.Center,
            ) {
                when (desktopItem) {
                    is DesktopItem.Shortcut -> {
                        val shortcutHasBadge = showNotificationDots && when (val target = desktopItem.item) {
                            is Item.App ->
                                (notificationCounts[PackageUserKey(target.key.packageName, target.key.userSerial)] ?: 0) > 0
                            is Item.Group -> target.apps.any { k ->
                                (notificationCounts[PackageUserKey(k.packageName, k.userSerial)] ?: 0) > 0
                            }
                        }
                        PanelItemTile(
                            item = desktopItem.item,
                            appsByKey = appsByKey,
                            iconCache = iconCache,
                            cacheVersion = cacheVersion,
                            isBeingDragged = false,
                            isReorderTarget = false,
                            isGroupArmed = false,
                            largeGroupsWithoutLabels = largeGroupsWithoutLabels,
                            hasNotification = shortcutHasBadge,
                            iconSize = iconSize,
                            labelSize = labelSize,
                            labelColor = Color.White,
                            labelShadow = true,
                            modifier = Modifier
                                .onGloballyPositioned { coords ->
                                    itemCoords = coords
                                }
                                .clickable(enabled = dragSession == null && resizingWidgetId == null) {
                                    when (val target = desktopItem.item) {
                                        is Item.App -> onAppClick(target.key)
                                        is Item.Group -> {
                                            val center = itemCoords?.takeIf { it.isAttached }
                                                ?.boundsInRoot()?.center ?: Offset.Zero
                                            onGroupClick(globalIndex, center)
                                        }
                                    }
                                }
                                .pointerInput(globalIndex, desktopItem.item, placement, resizingWidgetId) {
                                    if (resizingWidgetId != null) return@pointerInput
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { localOffset ->
                                            haptic.performHapticFeedback(
                                                HapticFeedbackType.LongPress,
                                            )
                                            val coords = itemCoords
                                            val rootPos = if (coords != null && coords.isAttached) {
                                                coords.localToRoot(localOffset)
                                            } else {
                                                localOffset
                                            }
                                            onStartDesktopDrag(
                                                globalIndex,
                                                desktopItem.item,
                                                placement.width,
                                                placement.height,
                                                rootPos,
                                            )
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            val coords = itemCoords
                                            if (coords != null && coords.isAttached) {
                                                onDragMoveAbsolute(coords.localToRoot(change.position))
                                            }
                                        },
                                        onDragEnd = { onDragEnd() },
                                        onDragCancel = { onDragCancel() },
                                    )
                                },
                        )
                    }

                    is DesktopItem.Widget -> {
                        if (resizingWidgetId == desktopItem.appWidgetId) {
                            activeResizingMatch = globalIndex to desktopItem
                        }
                        DesktopWidgetTile(
                            globalIndex = globalIndex,
                            widget = desktopItem,
                            widthDp = itemWidth,
                            heightDp = itemHeight,
                            widgetAlpha = (if (isBeingDragged) 0.25f else 1f) * widgetVisibilityAlpha,
                            widgetHostController = widgetHostController,
                            blockChildTouches = resizingWidgetId != null ||
                                isPanelInteractive ||
                                (dragSession != null && !isBeingDragged),
                            onStartWidgetDrag = onStartDesktopWidgetDrag,
                            onDragMoveAbsolute = onDragMoveAbsolute,
                            onWidgetDragEnd = onWidgetDragEnd,
                            onDragCancel = onDragCancel,
                            fallbackLabel = remember(desktopItem.appWidgetId) {
                                widgetHostController.getProviderInfo(desktopItem.appWidgetId)
                                    ?.loadLabel(context.packageManager)
                                    ?.takeIf { it.isNotBlank() }
                                    ?: context.getString(
                                        R.string.desktop_widget_placeholder,
                                        desktopItem.appWidgetId,
                                    )
                            },
                        )
                    }
                }
            }
        }

        // Render interactive resize frame above the selected widget on this page.
        val resizingMatch = activeResizingMatch
        if (resizingMatch != null) {
            val (globalIndex, widget) = resizingMatch
            val constraints = remember(widget.appWidgetId, desktopGrid) {
                widgetHostController.getResizeConstraints(widget.appWidgetId, desktopGrid)
            }
            val reconfigurable = remember(widget.appWidgetId) {
                widgetHostController.isReconfigurable(widget.appWidgetId)
            }
            WidgetResizeFrame(
                appWidgetId = widget.appWidgetId,
                globalIndex = globalIndex,
                placement = widget.placement,
                desktopItems = desktopItems,
                desktopGrid = desktopGrid,
                constraints = constraints,
                isReconfigurable = reconfigurable,
                cellWidth = cellWidth,
                colStep = colStep,
                cellHeight = cellHeight,
                desktopCellSpacing = desktopCellSpacing,
                onResize = onResizeWidget,
                onConfigure = onConfigureWidget,
                onRemove = onRemoveWidget,
                onDismiss = onDismissWidgetResize,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun DesktopWidgetTile(
    globalIndex: Int,
    widget: DesktopItem.Widget,
    widthDp: Dp,
    heightDp: Dp,
    widgetAlpha: Float,
    widgetHostController: WidgetHostController,
    blockChildTouches: Boolean,
    fallbackLabel: String,
    onStartWidgetDrag: (
        desktopIndex: Int,
        appWidgetId: Int,
        label: String,
        widthCells: Int,
        heightCells: Int,
        pointerRoot: Offset,
    ) -> Unit,
    onDragMoveAbsolute: (Offset) -> Unit,
    onWidgetDragEnd: (appWidgetId: Int, movedBeyondSlop: Boolean) -> Unit,
    onDragCancel: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val currentGlobalIndex by rememberUpdatedState(globalIndex)
    val currentPlacement by rememberUpdatedState(widget.placement)
    val currentOnStartWidgetDrag by rememberUpdatedState(onStartWidgetDrag)
    val currentOnDragMoveAbsolute by rememberUpdatedState(onDragMoveAbsolute)
    val currentOnWidgetDragEnd by rememberUpdatedState(onWidgetDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)

    val hostView = remember(widget.appWidgetId) {
        widgetHostController.getOrCreateHostView(widget.appWidgetId)
    }

    if (hostView == null) {
        var tileCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 3.dp)
                .alpha(widgetAlpha)
                .onGloballyPositioned { coords -> tileCoords = coords }
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0x991C2230))
                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(18.dp))
                .pointerInput(widget.appWidgetId) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { localOffset ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            val coords = tileCoords
                            val rootPos = if (coords != null && coords.isAttached) {
                                coords.localToRoot(localOffset)
                            } else {
                                localOffset
                            }
                            currentOnStartWidgetDrag(
                                currentGlobalIndex,
                                widget.appWidgetId,
                                fallbackLabel,
                                currentPlacement.width,
                                currentPlacement.height,
                                rootPos,
                            )
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val coords = tileCoords
                            if (coords != null && coords.isAttached) {
                                currentOnDragMoveAbsolute(coords.localToRoot(change.position))
                            }
                        },
                        onDragEnd = { currentOnWidgetDragEnd(widget.appWidgetId, true) },
                        onDragCancel = { currentOnDragCancel() },
                    )
                }
                .padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.widget_unavailable),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        return
    }

    val gestureListener = remember(widget.appWidgetId) {
        object : DoomusAppWidgetHostView.GestureListener {
            override fun onLongPressStart(rootX: Float, rootY: Float) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                currentOnStartWidgetDrag(
                    currentGlobalIndex,
                    widget.appWidgetId,
                    fallbackLabel,
                    currentPlacement.width,
                    currentPlacement.height,
                    Offset(rootX, rootY),
                )
            }

            override fun onDragMoveTo(rootX: Float, rootY: Float) {
                currentOnDragMoveAbsolute(Offset(rootX, rootY))
            }

            override fun onDragEnd(movedBeyondSlop: Boolean) {
                currentOnWidgetDragEnd(widget.appWidgetId, movedBeyondSlop)
            }

            override fun onDragCancel() {
                currentOnDragCancel()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(18.dp)),
    ) {
        AndroidView(
            factory = { ctx ->
                FrameLayout(ctx).apply {
                    clipChildren = false
                    clipToPadding = false
                }
            },
            update = { container ->
                if (hostView.parent !== container) {
                    (hostView.parent as? ViewGroup)?.removeView(hostView)
                    container.removeAllViews()
                    container.addView(
                        hostView,
                        FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        ),
                    )
                }
                hostView.gestureListener = gestureListener
                hostView.blockChildTouches = blockChildTouches
                hostView.alpha = widgetAlpha
                hostView.updateWidgetSizeDp(
                    widthDp = widthDp.value,
                    heightDp = (heightDp.value - 6f).coerceAtLeast(1f),
                )
            },
            onRelease = { container ->
                if (hostView.parent === container) {
                    container.removeView(hostView)
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
    }
}
