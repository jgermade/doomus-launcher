package com.doomus.launcher.ui

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.AnchoredDraggableDefaults
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.doomus.launcher.R
import com.doomus.launcher.data.IconCache
import com.doomus.launcher.model.CellBounds
import com.doomus.launcher.model.ComponentKey
import com.doomus.launcher.model.DragHoverTarget
import com.doomus.launcher.model.DragTargetResolver
import com.doomus.launcher.model.HoverDwellState
import com.doomus.launcher.model.Item
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val PANEL_COLUMNS = 4
private val CLOSED_CONTENT_HEIGHT = 128.dp
private val HALF_CONTENT_HEIGHT = 312.dp
private val GROUP_EXIT_MARGIN = 24.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LauncherScreen(
    controller: LauncherController,
    iconCache: IconCache<ImageBitmap>,
    modifier: Modifier = Modifier,
) {
    val uiState by controller.uiState.collectAsStateWithLifecycle()
    val cacheVersion by iconCache.version.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    val panelState = remember {
        AnchoredDraggableState(initialValue = PanelDetent.Closed)
    }
    val gridState = rememberLazyGridState()
    val flingBehavior = AnchoredDraggableDefaults.flingBehavior(
        state = panelState,
        positionalThreshold = { distance -> distance * 0.35f },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    )

    var dragSession by remember { mutableStateOf<DragSession?>(null) }
    val panelCellBounds = remember { mutableStateMapOf<Int, CellBounds>() }
    val groupCellBounds = remember { mutableStateMapOf<Int, CellBounds>() }
    var groupCardBounds by remember { mutableStateOf(Rect.Zero) }

    val groupExitMarginPx = with(density) { GROUP_EXIT_MARGIN.toPx() }

    // Clear stale cell bounds when item count shrinks.
    LaunchedEffect(uiState.panelItems.size) {
        val validSize = uiState.panelItems.size
        panelCellBounds.keys.filter { it >= validSize }.forEach { panelCellBounds.remove(it) }
    }

    LaunchedEffect(uiState.openGroup?.id, uiState.openGroup?.apps?.size) {
        val validSize = uiState.openGroup?.apps?.size ?: 0
        groupCellBounds.keys.filter { it >= validSize }.forEach { groupCellBounds.remove(it) }
    }

    // Arm grouping or auto-open hovered group after dwelling in the center hit zone.
    LaunchedEffect(
        dragSession?.dwellState?.candidateIndex,
        dragSession?.dwellState?.enteredAtMs,
        uiState.openGroupId,
    ) {
        val session = dragSession ?: return@LaunchedEffect
        val candidateIdx = session.dwellState.candidateIndex ?: return@LaunchedEffect
        if (uiState.openGroupId != null && !session.hideOriginGroupVisual) return@LaunchedEffect

        val remaining = DragTargetResolver.GROUP_HOVER_MS -
            (SystemClock.uptimeMillis() - session.dwellState.enteredAtMs).coerceAtLeast(0L)
        if (remaining > 0L) {
            delay(remaining)
        }

        val latest = dragSession ?: return@LaunchedEffect
        if (latest.dwellState.candidateIndex != candidateIdx) return@LaunchedEffect
        val targetItem = uiState.panelItems.getOrNull(candidateIdx) ?: return@LaunchedEffect

        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        when (targetItem) {
            is Item.App -> {
                dragSession = latest.copy(
                    hoverTarget = DragHoverTarget.GroupCandidate(
                        targetIndex = candidateIdx,
                        isExistingGroup = false,
                        armed = true,
                    ),
                )
            }

            is Item.Group -> {
                dragSession = latest.copy(
                    hoverTarget = DragHoverTarget.GroupCandidate(
                        targetIndex = candidateIdx,
                        isExistingGroup = true,
                        armed = true,
                    ),
                    dwellState = HoverDwellState(),
                    groupDropIndex = targetItem.apps.size,
                )
                controller.openGroup(targetItem.id)
            }
        }
    }

    // Ensure the dock (row 0) is always visible and search/widgets reset when panel closes.
    LaunchedEffect(panelState.currentValue) {
        if (panelState.currentValue == PanelDetent.Closed) {
            if (uiState.searchQuery.isNotEmpty()) {
                controller.setSearchQuery("")
            }
            if (uiState.activeTab != PanelTab.Apps) {
                controller.selectTab(PanelTab.Apps)
            }
            if (gridState.firstVisibleItemIndex != 0 || gridState.firstVisibleItemScrollOffset != 0) {
                gridState.animateScrollToItem(0)
            }
        }
    }

    // Intercept system back press: close group -> clear search -> collapse panel -> stay on home.
    BackHandler(enabled = true) {
        when {
            uiState.openGroupId != null -> controller.closeGroup()
            uiState.searchQuery.isNotEmpty() -> controller.setSearchQuery("")
            panelState.currentValue != PanelDetent.Closed -> {
                scope.launch { panelState.animateTo(PanelDetent.Closed) }
            }
        }
    }

    fun launchWithFeedback(key: ComponentKey) {
        val launched = controller.launchApp(key)
        if (!launched) {
            val label = uiState.appsByKey[key]?.label ?: key.packageName
            scope.launch {
                snackbarHostState.showSnackbar(
                    context.getString(R.string.launch_error, label),
                )
            }
        }
    }

    fun updateDragPointer(delta: Offset) {
        val current = dragSession ?: return
        val nextPos = current.pointerRoot + delta
        val openGroup = uiState.openGroup
        val now = SystemClock.uptimeMillis()

        // Case 1: Dragging inside an open group card (either reordering or about to drop in).
        if (openGroup != null && !current.hideOriginGroupVisual) {
            val exited = groupCardBounds != Rect.Zero && DragTargetResolver.hasExitedBounds(
                left = groupCardBounds.left,
                top = groupCardBounds.top,
                right = groupCardBounds.right,
                bottom = groupCardBounds.bottom,
                x = nextPos.x,
                y = nextPos.y,
                exitMarginPx = groupExitMarginPx,
            )

            if (exited) {
                when (val origin = current.origin) {
                    is DragOrigin.Group -> {
                        // Detach visually without unmounting the pointer host until finger lifts.
                        val (target, nextDwell) = DragTargetResolver.resolve(
                            draggedItem = current.item,
                            draggedIndex = null,
                            items = uiState.panelItems,
                            cells = panelCellBounds.values.toList(),
                            x = nextPos.x,
                            y = nextPos.y,
                            nowMs = now,
                            dwellState = HoverDwellState(),
                        )
                        dragSession = current.copy(
                            origin = DragOrigin.DetachedFromGroup(origin.groupId),
                            pointerRoot = nextPos,
                            hoverTarget = target,
                            dwellState = nextDwell,
                            groupDropIndex = null,
                            hideOriginGroupVisual = true,
                        )
                    }

                    else -> {
                        controller.closeGroup()
                        val (target, nextDwell) = DragTargetResolver.resolve(
                            draggedItem = current.item,
                            draggedIndex = (origin as? DragOrigin.Panel)?.index,
                            items = uiState.panelItems,
                            cells = panelCellBounds.values.toList(),
                            x = nextPos.x,
                            y = nextPos.y,
                            nowMs = now,
                            dwellState = HoverDwellState(),
                        )
                        dragSession = current.copy(
                            pointerRoot = nextPos,
                            hoverTarget = target,
                            dwellState = nextDwell,
                            groupDropIndex = null,
                        )
                    }
                }
            } else {
                val hitGroupCell = groupCellBounds.values.firstOrNull {
                    it.contains(nextPos.x, nextPos.y)
                }
                dragSession = current.copy(
                    pointerRoot = nextPos,
                    groupDropIndex = hitGroupCell?.index ?: openGroup.apps.size,
                )
            }
            return
        }

        // Case 2: Dragging over the main panel grid.
        val draggedIndex = (current.origin as? DragOrigin.Panel)?.index
        val (target, nextDwell) = DragTargetResolver.resolve(
            draggedItem = current.item,
            draggedIndex = draggedIndex,
            items = uiState.panelItems,
            cells = panelCellBounds.values.toList(),
            x = nextPos.x,
            y = nextPos.y,
            nowMs = now,
            dwellState = current.dwellState,
        )
        dragSession = current.copy(
            pointerRoot = nextPos,
            hoverTarget = target,
            dwellState = nextDwell,
        )
    }

    fun finishDrag() {
        val session = dragSession ?: return
        val openGroup = uiState.openGroup
        val draggedApp = session.item as? Item.App

        when (val origin = session.origin) {
            is DragOrigin.Panel -> {
                if (openGroup != null && draggedApp != null) {
                    controller.insertAppIntoGroup(
                        groupId = openGroup.id,
                        appKey = draggedApp.key,
                        insertIndex = session.groupDropIndex,
                    )
                } else {
                    when (val target = session.hoverTarget) {
                        is DragHoverTarget.GroupCandidate -> {
                            if (target.armed) {
                                if (target.isExistingGroup) {
                                    controller.addAppToGroup(origin.index, target.targetIndex)
                                } else {
                                    controller.createGroup(origin.index, target.targetIndex)
                                }
                            } else {
                                // Unarmed center hover falls back to reorder: no accidental groups.
                                controller.movePanelItem(origin.index, target.targetIndex)
                            }
                        }

                        is DragHoverTarget.Reorder -> {
                            controller.movePanelItem(origin.index, target.targetIndex)
                        }

                        DragHoverTarget.None -> Unit
                    }
                }
            }

            is DragOrigin.Group -> {
                val targetIndex = session.groupDropIndex
                if (targetIndex != null && targetIndex != origin.appIndex) {
                    controller.reorderInGroup(origin.groupId, origin.appIndex, targetIndex)
                }
            }

            is DragOrigin.DetachedFromGroup -> {
                if (draggedApp != null) {
                    val target = session.hoverTarget
                    val targetItem = when (target) {
                        is DragHoverTarget.GroupCandidate ->
                            uiState.panelItems.getOrNull(target.targetIndex)
                        is DragHoverTarget.Reorder ->
                            uiState.panelItems.getOrNull(target.targetIndex)
                        DragHoverTarget.None -> null
                    }

                    when {
                        target is DragHoverTarget.GroupCandidate &&
                            target.armed &&
                            targetItem is Item.App -> {
                            controller.moveAppFromGroupToNewGroup(
                                sourceGroupId = origin.sourceGroupId,
                                appKey = draggedApp.key,
                                targetAppKey = targetItem.key,
                            )
                        }

                        target is DragHoverTarget.GroupCandidate &&
                            target.armed &&
                            targetItem is Item.Group -> {
                            controller.moveAppBetweenGroups(
                                sourceGroupId = origin.sourceGroupId,
                                appKey = draggedApp.key,
                                targetGroupId = targetItem.id,
                            )
                        }

                        target is DragHoverTarget.GroupCandidate -> {
                            controller.removeAppFromGroup(
                                groupId = origin.sourceGroupId,
                                appKey = draggedApp.key,
                                insertAtPanelIndex = target.targetIndex,
                            )
                        }

                        target is DragHoverTarget.Reorder -> {
                            controller.removeAppFromGroup(
                                groupId = origin.sourceGroupId,
                                appKey = draggedApp.key,
                                insertAtPanelIndex = target.targetIndex,
                            )
                        }

                        else -> {
                            controller.removeAppFromGroup(
                                groupId = origin.sourceGroupId,
                                appKey = draggedApp.key,
                            )
                        }
                    }
                }
                controller.closeGroup()
            }
        }

        dragSession = null
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
    ) {
        val statusBarTopPx = with(density) {
            WindowInsets.statusBars.asPaddingValues().calculateTopPadding().toPx()
        }
        val navBarBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val navBarBottomPx = with(density) { navBarBottomDp.toPx() }
        val maxHeightPx = with(density) { maxHeight.toPx() }

        val closedHeightPx = with(density) { CLOSED_CONTENT_HEIGHT.toPx() } + navBarBottomPx
        val halfHeightPx = (with(density) { HALF_CONTENT_HEIGHT.toPx() } + navBarBottomPx)
            .coerceAtMost(maxHeightPx * 0.58f)

        val openOffsetPx = statusBarTopPx
        val closedOffsetPx = (maxHeightPx - closedHeightPx).coerceAtLeast(openOffsetPx)
        val halfOffsetPx = (maxHeightPx - halfHeightPx)
            .coerceIn(openOffsetPx, closedOffsetPx)

        val anchors = remember(openOffsetPx, halfOffsetPx, closedOffsetPx) {
            DraggableAnchors {
                PanelDetent.Open at openOffsetPx
                PanelDetent.Half at halfOffsetPx
                PanelDetent.Closed at closedOffsetPx
            }
        }

        SideEffect {
            panelState.updateAnchors(anchors)
        }

        val currentOffset = panelState.offset.takeIf { !it.isNaN() } ?: closedOffsetPx
        val openProgress = if (closedOffsetPx > openOffsetPx) {
            ((closedOffsetPx - currentOffset) / (closedOffsetPx - openOffsetPx)).coerceIn(0f, 1f)
        } else {
            1f
        }
        val isPanelOpen = panelState.targetValue == PanelDetent.Open || openProgress > 0.7f

        // Coordinate vertical scroll between the panel sheet and the inner app grid.
        val nestedScrollConnection = remember(panelState, gridState, openOffsetPx, closedOffsetPx) {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (dragSession != null) return Offset.Zero
                    val deltaY = available.y
                    val offset = panelState.offset.takeIf { !it.isNaN() } ?: closedOffsetPx
                    val gridAtTop = gridState.firstVisibleItemIndex == 0 &&
                        gridState.firstVisibleItemScrollOffset == 0

                    return when {
                        // Swiping up expands the panel before scrolling the grid.
                        deltaY < 0f && offset > openOffsetPx + 0.5f -> {
                            val consumed = panelState.dispatchRawDelta(deltaY)
                            Offset(0f, consumed)
                        }
                        // Swiping down when grid is at top collapses the panel.
                        deltaY > 0f && gridAtTop && offset < closedOffsetPx - 0.5f -> {
                            val consumed = panelState.dispatchRawDelta(deltaY)
                            Offset(0f, consumed)
                        }
                        else -> Offset.Zero
                    }
                }

                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    if (dragSession != null) return Offset.Zero
                    if (available.y > 0f) {
                        val delta = panelState.dispatchRawDelta(available.y)
                        return Offset(0f, delta)
                    }
                    return Offset.Zero
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    if (dragSession != null) return Velocity.Zero
                    val offset = panelState.offset.takeIf { !it.isNaN() } ?: closedOffsetPx
                    val gridAtTop = gridState.firstVisibleItemIndex == 0 &&
                        gridState.firstVisibleItemScrollOffset == 0
                    val shouldFlingPanel =
                        (available.y < 0f && offset > openOffsetPx + 0.5f) ||
                            (available.y > 0f && gridAtTop && offset < closedOffsetPx - 0.5f)

                    if (shouldFlingPanel) {
                        panelState.settle(spring(stiffness = Spring.StiffnessMediumLow))
                        return available
                    }
                    return Velocity.Zero
                }
            }
        }

        // Background scrim intensifies gently as the panel opens over the wallpaper.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.12f + 0.45f * openProgress)),
        )

        // Unified Dock + Drawer panel driven by anchoredDraggable.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(0, currentOffset.roundToInt()) }
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(Color(0xFF14171F).copy(alpha = 0.80f + 0.16f * openProgress))
                .nestedScroll(nestedScrollConnection)
                .anchoredDraggable(
                    state = panelState,
                    orientation = Orientation.Vertical,
                    enabled = dragSession == null,
                    flingBehavior = flingBehavior,
                )
                .padding(bottom = navBarBottomDp),
        ) {
            // Drag handle pill
            val handleDescription = stringResource(R.string.drag_handle_description)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = dragSession == null) {
                        val next = when (panelState.currentValue) {
                            PanelDetent.Closed -> PanelDetent.Open
                            PanelDetent.Half -> PanelDetent.Open
                            PanelDetent.Open -> PanelDetent.Closed
                        }
                        scope.launch { panelState.animateTo(next) }
                    }
                    .padding(top = 10.dp, bottom = 6.dp)
                    .semantics { contentDescription = handleDescription },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color(0x66FFFFFF)),
                )
            }

            // Search bar and Apps/Widgets tabs appear smoothly when the panel is open.
            AnimatedVisibility(
                visible = isPanelOpen,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SearchBar(
                        query = uiState.searchQuery,
                        onQueryChange = controller::setSearchQuery,
                    )
                    PanelTabBar(
                        activeTab = uiState.activeTab,
                        onSelectTab = controller::selectTab,
                    )
                }
            }

            when {
                isPanelOpen && uiState.activeTab == PanelTab.Widgets -> {
                    WidgetsPlaceholder(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                }

                isPanelOpen && uiState.searchQuery.isNotBlank() -> {
                    if (uiState.searchResults.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.no_search_results),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(PANEL_COLUMNS),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(
                                items = uiState.searchResults,
                                key = {
                                    "${it.key.userSerial}/${it.key.packageName}/${it.key.className}"
                                },
                            ) { app ->
                                PanelItemTile(
                                    item = Item.App(app.key),
                                    appsByKey = uiState.appsByKey,
                                    iconCache = iconCache,
                                    cacheVersion = cacheVersion,
                                    isBeingDragged = false,
                                    isReorderTarget = false,
                                    isGroupArmed = false,
                                    modifier = Modifier.clickable {
                                        launchWithFeedback(app.key)
                                    },
                                )
                            }
                        }
                    }
                }

                uiState.panelItems.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.no_apps_found),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                else -> {
                    // Single unified grid: row 0 (first 4 items) is the dock; remaining rows are the drawer.
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(PANEL_COLUMNS),
                        userScrollEnabled = dragSession == null && openProgress > 0.25f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = 4.dp,
                            bottom = 24.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        itemsIndexed(
                            items = uiState.panelItems,
                            key = { _, item ->
                                when (item) {
                                    is Item.App ->
                                        "app:${item.key.userSerial}/${item.key.packageName}/${item.key.className}"
                                    is Item.Group -> "grp:${item.id}"
                                }
                            },
                        ) { index, item ->
                            val isDragged =
                                (dragSession?.origin as? DragOrigin.Panel)?.index == index
                            val hover = dragSession?.hoverTarget
                            val isGroupArmed = hover is DragHoverTarget.GroupCandidate &&
                                hover.targetIndex == index &&
                                hover.armed
                            val isReorderTarget = !isDragged && (
                                (hover is DragHoverTarget.Reorder && hover.targetIndex == index) ||
                                    (hover is DragHoverTarget.GroupCandidate &&
                                        hover.targetIndex == index &&
                                        !hover.armed)
                                )
                            var tileBounds by remember { mutableStateOf(Rect.Zero) }

                            PanelItemTile(
                                item = item,
                                appsByKey = uiState.appsByKey,
                                iconCache = iconCache,
                                cacheVersion = cacheVersion,
                                isBeingDragged = isDragged,
                                isReorderTarget = isReorderTarget,
                                isGroupArmed = isGroupArmed,
                                modifier = Modifier
                                    .onGloballyPositioned { coords ->
                                        val rect = coords.boundsInRoot()
                                        tileBounds = rect
                                        panelCellBounds[index] = CellBounds(
                                            index = index,
                                            left = rect.left,
                                            top = rect.top,
                                            right = rect.right,
                                            bottom = rect.bottom,
                                        )
                                    }
                                    .clickable(enabled = dragSession == null) {
                                        when (item) {
                                            is Item.App -> launchWithFeedback(item.key)
                                            is Item.Group -> controller.openGroup(item.id)
                                        }
                                    }
                                    .pointerInput(item, index) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = { localOffset ->
                                                haptic.performHapticFeedback(
                                                    HapticFeedbackType.LongPress,
                                                )
                                                val rootPos = Offset(
                                                    x = tileBounds.left + localOffset.x,
                                                    y = tileBounds.top + localOffset.y,
                                                )
                                                dragSession = DragSession(
                                                    item = item,
                                                    origin = DragOrigin.Panel(index),
                                                    pointerRoot = rootPos,
                                                    hoverTarget = DragHoverTarget.Reorder(index),
                                                )
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                updateDragPointer(dragAmount)
                                            },
                                            onDragEnd = { finishDrag() },
                                            onDragCancel = {
                                                dragSession = null
                                            },
                                        )
                                    },
                            )
                        }
                    }
                }
            }
        }

        // Open group overlay (supports inline rename, internal reorder, and dragging apps out).
        val openGroup = uiState.openGroup
        if (openGroup != null) {
            GroupOverlay(
                group = openGroup,
                appsByKey = uiState.appsByKey,
                iconCache = iconCache,
                cacheVersion = cacheVersion,
                dragSession = dragSession,
                onCardBoundsChanged = { groupCardBounds = it },
                onCellBoundsChanged = { idx, bounds -> groupCellBounds[idx] = bounds },
                onAppClick = { key ->
                    controller.closeGroup()
                    launchWithFeedback(key)
                },
                onRenameGroup = { newName ->
                    controller.renameGroup(openGroup.id, newName)
                },
                onDismiss = controller::closeGroup,
                onStartGroupAppDrag = { appIndex, appKey, pointerRoot ->
                    dragSession = DragSession(
                        item = Item.App(appKey),
                        origin = DragOrigin.Group(openGroup.id, appIndex),
                        pointerRoot = pointerRoot,
                        groupDropIndex = appIndex,
                    )
                },
                onDragMove = ::updateDragPointer,
                onDragEnd = ::finishDrag,
                onDragCancel = {
                    val wasDetached = dragSession?.hideOriginGroupVisual == true
                    dragSession = null
                    if (wasDetached) controller.closeGroup()
                },
            )
        }

        // Root-level floating preview of the currently dragged item.
        val activeDrag = dragSession
        if (activeDrag != null) {
            val halfPreviewPx = with(density) { 42.dp.toPx() }
            FloatingDragPreview(
                item = activeDrag.item,
                appsByKey = uiState.appsByKey,
                iconCache = iconCache,
                cacheVersion = cacheVersion,
                modifier = Modifier.offset {
                    IntOffset(
                        x = (activeDrag.pointerRoot.x - halfPreviewPx).roundToInt(),
                        y = (activeDrag.pointerRoot.y - halfPreviewPx * 1.3f).roundToInt(),
                    )
                },
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = navBarBottomDp + 16.dp),
        )
    }
}

@Composable
private fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0x28FFFFFF))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = stringResource(R.string.search_placeholder),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (query.isNotEmpty()) {
            Spacer(modifier = Modifier.width(8.dp))
            val clearDescription = stringResource(R.string.clear_search)
            Text(
                text = "✕",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onQueryChange("") }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .semantics { contentDescription = clearDescription },
            )
        }
    }
}

@Composable
private fun PanelTabBar(
    activeTab: PanelTab,
    onSelectTab: (PanelTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x1CFFFFFF))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        PanelTabChip(
            label = stringResource(R.string.tab_apps),
            selected = activeTab == PanelTab.Apps,
            onClick = { onSelectTab(PanelTab.Apps) },
            modifier = Modifier.weight(1f),
        )
        PanelTabChip(
            label = stringResource(R.string.tab_widgets),
            selected = activeTab == PanelTab.Widgets,
            onClick = { onSelectTab(PanelTab.Widgets) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun PanelTabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                else Color.Transparent,
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun WidgetsPlaceholder(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.widgets_placeholder_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.widgets_placeholder_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
