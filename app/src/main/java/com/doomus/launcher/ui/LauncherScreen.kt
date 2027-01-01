package com.doomus.launcher.ui

import android.app.Activity
import android.os.Build
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.TargetedFlingBehavior
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.doomus.launcher.data.NotificationShadeHelper
import com.doomus.launcher.model.CellBounds
import com.doomus.launcher.model.ComponentKey
import com.doomus.launcher.model.DesktopOperations
import com.doomus.launcher.model.DragHoverTarget
import com.doomus.launcher.model.DragTargetResolver
import com.doomus.launcher.model.HoverDwellState
import com.doomus.launcher.model.Item
import com.doomus.launcher.model.PanelSnapDetent
import com.doomus.launcher.model.PanelSnapPhysics
import com.doomus.launcher.model.Placement
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val PANEL_COLUMNS = 4
private val CLOSED_CONTENT_HEIGHT = 118.dp
private val HALF_CONTENT_HEIGHT = 312.dp
private val OPEN_TOP_MIN_CLEARANCE = 96.dp
private const val OPEN_TOP_HEIGHT_FRACTION = 0.16f
private val GROUP_EXIT_MARGIN = 24.dp
private val EDGE_FLIP_THRESHOLD = 36.dp
private const val EDGE_FLIP_DELAY_MS = 450L
private val NOTIFICATION_PULL_DOWN_THRESHOLD = 48.dp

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
    val panelSnapSpec = remember {
        spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 220f,
        )
    }
    var openAnchorPx by remember { mutableFloatStateOf(0f) }
    var halfAnchorPx by remember { mutableFloatStateOf(0f) }
    var closedAnchorPx by remember { mutableFloatStateOf(0f) }

    fun resolveDetentForRelease(offset: Float, velocity: Float): PanelDetent {
        val startDetent = when (panelState.currentValue) {
            PanelDetent.Open -> PanelSnapDetent.Open
            PanelDetent.Half -> PanelSnapDetent.Half
            PanelDetent.Closed -> PanelSnapDetent.Closed
        }
        return when (
            PanelSnapPhysics.resolveTargetDetent(
                startDetent = startDetent,
                currentOffsetPx = offset,
                velocityPxPerSec = velocity,
                openOffsetPx = openAnchorPx,
                halfOffsetPx = halfAnchorPx,
                closedOffsetPx = closedAnchorPx,
                density = density.density,
            )
        ) {
            PanelSnapDetent.Open -> PanelDetent.Open
            PanelSnapDetent.Half -> PanelDetent.Half
            PanelSnapDetent.Closed -> PanelDetent.Closed
        }
    }

    // Inertia-aware snap: stationary release settles gently to closest detent; release in motion
    // preserves finger momentum into the next detent (or glides straight to Open/Closed on a fast flick).
    val flingBehavior = remember(panelState, panelSnapSpec) {
        object : TargetedFlingBehavior {
            override suspend fun ScrollScope.performFling(
                initialVelocity: Float,
                onRemainingDistanceUpdated: (Float) -> Unit,
            ): Float {
                val startOffset = panelState.offset
                if (startOffset.isNaN()) return 0f
                val targetDetent = resolveDetentForRelease(startOffset, initialVelocity)
                val targetOffset = panelState.anchors.positionOf(targetDetent)
                if (targetOffset.isNaN()) return 0f

                // Preserve release momentum only when it moves toward the chosen target.
                val movingTowardTarget = (targetOffset - startOffset) * initialVelocity > 0f
                val effectiveVelocity = if (movingTowardTarget) {
                    initialVelocity.coerceIn(-4500f, 4500f)
                } else {
                    0f
                }

                var previous = startOffset
                animate(
                    initialValue = startOffset,
                    targetValue = targetOffset,
                    initialVelocity = effectiveVelocity,
                    animationSpec = panelSnapSpec,
                ) { value, _ ->
                    val delta = value - previous
                    previous = value
                    scrollBy(delta)
                    onRemainingDistanceUpdated(targetOffset - value)
                }
                return 0f
            }
        }
    }

    var dragSession by remember { mutableStateOf<DragSession?>(null) }
    val panelCellBounds = remember { mutableStateMapOf<Int, CellBounds>() }
    val groupCellBounds = remember { mutableStateMapOf<Int, CellBounds>() }
    var groupCardBounds by remember { mutableStateOf(Rect.Zero) }
    var desktopGridBounds by remember { mutableStateOf(Rect.Zero) }
    var removeZoneBounds by remember { mutableStateOf(Rect.Zero) }
    var screenWidthPx by remember { mutableFloatStateOf(0f) }
    var currentPanelTopPx by remember { mutableFloatStateOf(0f) }

    val groupExitMarginPx = with(density) { GROUP_EXIT_MARGIN.toPx() }
    val edgeFlipThresholdPx = with(density) { EDGE_FLIP_THRESHOLD.toPx() }
    val notificationPullDownPx = with(density) { NOTIFICATION_PULL_DOWN_THRESHOLD.toPx() }

    val isDesktopDrag = dragSession?.isDesktopDrag == true
    val pageCount = DesktopOperations.pageCount(
        items = uiState.desktopItems,
        includeTrailingPage = isDesktopDrag,
    )
    val pagerState = rememberPagerState(initialPage = 0) { pageCount }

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
        uiState.openGroupRef,
        dragSession?.isDesktopDrag,
    ) {
        val session = dragSession ?: return@LaunchedEffect
        if (session.isDesktopDrag) return@LaunchedEffect
        val candidateIdx = session.dwellState.candidateIndex ?: return@LaunchedEffect
        if (uiState.openGroupRef != null && !session.hideOriginGroupVisual) return@LaunchedEffect

        val remaining = DragTargetResolver.GROUP_HOVER_MS -
            (SystemClock.uptimeMillis() - session.dwellState.enteredAtMs).coerceAtLeast(0L)
        if (remaining > 0L) {
            delay(remaining)
        }

        val latest = dragSession ?: return@LaunchedEffect
        if (latest.isDesktopDrag || latest.dwellState.candidateIndex != candidateIdx) {
            return@LaunchedEffect
        }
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

    // Auto-flip desktop pages when holding a dragged item near the left/right screen edges.
    LaunchedEffect(dragSession?.edgeFlipDirection, pagerState.currentPage, pageCount) {
        val session = dragSession ?: return@LaunchedEffect
        val edge = session.edgeFlipDirection ?: return@LaunchedEffect
        if (!session.isDesktopDrag) return@LaunchedEffect

        val targetPage = when (edge) {
            DragEdge.Left -> pagerState.currentPage - 1
            DragEdge.Right -> pagerState.currentPage + 1
        }
        if (targetPage !in 0 until pageCount) return@LaunchedEffect

        delay(EDGE_FLIP_DELAY_MS)
        val latest = dragSession ?: return@LaunchedEffect
        if (latest.edgeFlipDirection != edge) return@LaunchedEffect

        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        pagerState.animateScrollToPage(targetPage)

        // Refresh drop preview on the newly selected page.
        val afterFlip = dragSession ?: return@LaunchedEffect
        val desired = DesktopOperations.pixelToPlacement(
            gridLeft = desktopGridBounds.left,
            gridTop = desktopGridBounds.top,
            gridRight = desktopGridBounds.right,
            gridBottom = desktopGridBounds.bottom,
            x = afterFlip.pointerRoot.x,
            y = afterFlip.pointerRoot.y,
            page = targetPage,
            widthCells = afterFlip.widthCells,
            heightCells = afterFlip.heightCells,
            grid = uiState.desktopGrid,
        )
        val excludeIdx = (afterFlip.origin as? DragOrigin.Desktop)?.desktopIndex
        val resolved = desired?.let {
            DesktopOperations.findNearestAvailablePlacement(
                items = uiState.desktopItems,
                desired = it,
                grid = uiState.desktopGrid,
                excludeIndex = excludeIdx,
            )
        }
        dragSession = afterFlip.copy(
            desktopPreviewPlacement = resolved,
            desktopPageFull = desired != null && resolved == null,
        )
    }

    // Reset dock scroll, search, and tab once the panel is closed AND no drag is active.
    // Deferring until dragSession == null keeps the initiating tile mounted during panel->desktop drags.
    LaunchedEffect(panelState.currentValue, dragSession == null) {
        if (panelState.currentValue == PanelDetent.Closed && dragSession == null) {
            if (uiState.isSearchActive || uiState.searchQuery.isNotEmpty()) {
                controller.closeSearch()
            }
            if (uiState.activeTab != PanelTab.Apps) {
                controller.selectTab(PanelTab.Apps)
            }
            if (gridState.firstVisibleItemIndex != 0 || gridState.firstVisibleItemScrollOffset != 0) {
                gridState.animateScrollToItem(0)
            }
        }
    }

    // Close search automatically if the user dismisses the soft keyboard after it was shown.
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0
    var sawImeVisibleDuringSearch by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.isSearchActive, isImeVisible) {
        when {
            !uiState.isSearchActive -> sawImeVisibleDuringSearch = false
            isImeVisible -> sawImeVisibleDuringSearch = true
            sawImeVisibleDuringSearch -> {
                sawImeVisibleDuringSearch = false
                controller.closeSearch()
            }
        }
    }

    // Intercept system back press: close group -> close search -> collapse panel -> page 0 -> stay on home.
    BackHandler(enabled = true) {
        when {
            uiState.openGroupRef != null -> controller.closeGroup()
            uiState.isSearchActive || uiState.searchQuery.isNotEmpty() -> controller.closeSearch()
            panelState.currentValue != PanelDetent.Closed -> {
                scope.launch { panelState.animateTo(PanelDetent.Closed) }
            }
            pagerState.currentPage != 0 -> {
                scope.launch { pagerState.animateScrollToPage(0) }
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

    fun computeDesktopPreview(
        pointerRoot: Offset,
        widthCells: Int,
        heightCells: Int,
        excludeIndex: Int?,
    ): Pair<Placement?, Boolean> {
        val desired = DesktopOperations.pixelToPlacement(
            gridLeft = desktopGridBounds.left,
            gridTop = desktopGridBounds.top,
            gridRight = desktopGridBounds.right,
            gridBottom = desktopGridBounds.bottom,
            x = pointerRoot.x,
            y = pointerRoot.y,
            page = pagerState.currentPage,
            widthCells = widthCells,
            heightCells = heightCells,
            grid = uiState.desktopGrid,
        ) ?: return null to false

        val resolved = DesktopOperations.findNearestAvailablePlacement(
            items = uiState.desktopItems,
            desired = desired,
            grid = uiState.desktopGrid,
            excludeIndex = excludeIndex,
        )
        return resolved to (resolved == null)
    }

    fun resolveEdgeDirection(x: Float): DragEdge? = when {
        screenWidthPx <= 0f -> null
        x < edgeFlipThresholdPx && pagerState.currentPage > 0 -> DragEdge.Left
        x > screenWidthPx - edgeFlipThresholdPx && pagerState.currentPage < pageCount - 1 ->
            DragEdge.Right
        else -> null
    }

    fun transitionDragToDesktop(current: DragSession, nextPos: Offset) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        val sourcePanelIndex = (current.origin as? DragOrigin.Panel)?.index
        val (preview, full) = computeDesktopPreview(
            pointerRoot = nextPos,
            widthCells = 1,
            heightCells = 1,
            excludeIndex = null,
        )
        dragSession = current.copy(
            origin = DragOrigin.PanelToDesktop(sourcePanelIndex),
            pointerRoot = nextPos,
            hoverTarget = DragHoverTarget.None,
            dwellState = HoverDwellState(),
            groupDropIndex = null,
            hoveringDesktopZone = false,
            desktopPreviewPlacement = preview,
            desktopPageFull = full,
            edgeFlipDirection = resolveEdgeDirection(nextPos.x),
        )
        if (panelState.targetValue != PanelDetent.Closed) {
            scope.launch { panelState.animateTo(PanelDetent.Closed) }
        }
    }

    fun updateDragPointer(delta: Offset) {
        val current = dragSession ?: return
        val nextPos = current.pointerRoot + delta
        val openGroup = uiState.openGroup
        val now = SystemClock.uptimeMillis()

        // Case 0: Active drag on the Desktop (either existing desktop item or transitioned from panel).
        if (current.isDesktopDrag) {
            val isExistingDesktop = current.origin is DragOrigin.Desktop
            val overRemove = isExistingDesktop &&
                removeZoneBounds != Rect.Zero &&
                removeZoneBounds.contains(nextPos)
            val excludeIdx = (current.origin as? DragOrigin.Desktop)?.desktopIndex
            val (preview, full) = if (overRemove) {
                null to false
            } else {
                computeDesktopPreview(
                    pointerRoot = nextPos,
                    widthCells = current.widthCells,
                    heightCells = current.heightCells,
                    excludeIndex = excludeIdx,
                )
            }
            dragSession = current.copy(
                pointerRoot = nextPos,
                hoveringRemoveZone = overRemove,
                desktopPreviewPlacement = preview,
                desktopPageFull = full,
                edgeFlipDirection = if (overRemove) null else resolveEdgeDirection(nextPos.x),
            )
            return
        }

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

        // Case 2: Check "Desktop" transition zone (dragging above the top edge of the panel).
        val enteredDesktopZone = currentPanelTopPx > 0f && nextPos.y < currentPanelTopPx
        if (enteredDesktopZone) {
            transitionDragToDesktop(current, nextPos)
            return
        }

        // Case 3: Dragging over the main panel grid.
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
            is DragOrigin.PanelToDesktop -> {
                val placement = session.desktopPreviewPlacement
                if (placement != null) {
                    controller.addDesktopShortcut(session.item, placement)
                }
                if (session.hideOriginGroupVisual) {
                    controller.closeGroup()
                }
            }

            is DragOrigin.Desktop -> {
                when {
                    session.hoveringRemoveZone -> {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        controller.removeDesktopItem(origin.desktopIndex)
                    }

                    session.desktopPreviewPlacement != null -> {
                        controller.moveDesktopItem(
                            index = origin.desktopIndex,
                            desiredPlacement = session.desktopPreviewPlacement,
                        )
                    }
                }
            }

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
        val statusBarTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val statusBarTopPx = with(density) { statusBarTopDp.toPx() }
        val navBarBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val navBarBottomPx = with(density) { navBarBottomDp.toPx() }
        val maxHeightPx = with(density) { maxHeight.toPx() }
        val maxWidthPx = with(density) { maxWidth.toPx() }

        val closedHeightPx = with(density) { CLOSED_CONTENT_HEIGHT.toPx() } + navBarBottomPx
        val halfHeightPx = (with(density) { HALF_CONTENT_HEIGHT.toPx() } + navBarBottomPx)
            .coerceAtMost(maxHeightPx * 0.56f)

        // Leave breathing space at the top when Open, but expand all the way to the status bar
        // during Search mode so results have maximum room above the keyboard.
        val defaultOpenOffsetPx = maxOf(
            statusBarTopPx + with(density) { OPEN_TOP_MIN_CLEARANCE.toPx() },
            maxHeightPx * OPEN_TOP_HEIGHT_FRACTION,
        ).coerceAtMost((maxHeightPx - closedHeightPx).coerceAtLeast(0f))
        val targetOpenOffsetPx = if (uiState.isSearchActive) {
            statusBarTopPx
        } else {
            defaultOpenOffsetPx
        }
        val openOffsetPx by animateFloatAsState(
            targetValue = targetOpenOffsetPx,
            animationSpec = panelSnapSpec,
            label = "openOffset",
        )
        val closedOffsetPx = (maxHeightPx - closedHeightPx).coerceAtLeast(openOffsetPx)
        val halfOffsetPx = (maxHeightPx - halfHeightPx)
            .coerceIn(openOffsetPx, closedOffsetPx)
        val panelSheetHeightDp = with(density) { (maxHeightPx - openOffsetPx).toDp() }

        val anchors = remember(openOffsetPx, halfOffsetPx, closedOffsetPx) {
            DraggableAnchors {
                PanelDetent.Open at openOffsetPx
                PanelDetent.Half at halfOffsetPx
                PanelDetent.Closed at closedOffsetPx
            }
        }

        val currentOffset = panelState.offset.takeIf { !it.isNaN() } ?: closedOffsetPx
        SideEffect {
            panelState.updateAnchors(anchors)
            openAnchorPx = openOffsetPx
            halfAnchorPx = halfOffsetPx
            closedAnchorPx = closedOffsetPx
            screenWidthPx = maxWidthPx
            currentPanelTopPx = currentOffset
        }

        val openProgress = if (closedOffsetPx > openOffsetPx) {
            ((closedOffsetPx - currentOffset) / (closedOffsetPx - openOffsetPx)).coerceIn(0f, 1f)
        } else {
            1f
        }
        // Ramps 0f -> 1f progressively from Closed (dock) to Half, staying at 1f through Open.
        val halfProgress = if (closedOffsetPx > halfOffsetPx) {
            ((closedOffsetPx - currentOffset) / (closedOffsetPx - halfOffsetPx)).coerceIn(0f, 1f)
        } else {
            openProgress
        }
        val isPanelOpen = panelState.targetValue == PanelDetent.Open || openProgress > 0.7f
        val drawerRowsAlpha = ((openProgress - 0.03f) / 0.15f).coerceIn(0f, 1f)
        val showDesktopDropZone = dragSession != null &&
            !isDesktopDrag &&
            (openProgress > 0.15f) &&
            (uiState.openGroupRef == null || dragSession?.hideOriginGroupVisual == true)

        // Single unified progress driving dark scrim, desktop icon blur, and wallpaper blur in 1:1 sync.
        val overlayProgress = maxOf(
            halfProgress,
            if (showDesktopDropZone) 1f else 0f,
        ).coerceIn(0f, 1f)

        // Synchronously update window behind-blur radius on Android 12+ (API 31+) in lockstep with
        // the overlay scrim. Quantized in 4px steps (with exact 0 and 64 endpoints) so fast inertia
        // flings never flood WindowManager IPC while remaining visually smooth.
        val targetWallpaperBlurPx = when {
            overlayProgress <= 0.01f -> 0
            overlayProgress >= 0.99f -> 64
            else -> ((64f * overlayProgress) / 4f).roundToInt() * 4
        }
        var lastAppliedBlurPx by remember { mutableIntStateOf(-1) }
        val activity = context as? Activity
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && activity != null) {
            SideEffect {
                if (targetWallpaperBlurPx != lastAppliedBlurPx) {
                    lastAppliedBlurPx = targetWallpaperBlurPx
                    val window = activity.window
                    val attrs = window.attributes
                    attrs.flags = attrs.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                    attrs.blurBehindRadius = targetWallpaperBlurPx
                    window.attributes = attrs
                }
            }
            DisposableEffect(activity) {
                onDispose {
                    val window = activity.window
                    val attrs = window.attributes
                    attrs.blurBehindRadius = 0
                    window.attributes = attrs
                }
            }
        }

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
                        deltaY < 0f && offset > openOffsetPx + 0.5f -> {
                            val consumed = panelState.dispatchRawDelta(deltaY)
                            Offset(0f, consumed)
                        }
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
                    val panelMovedBetweenAnchors =
                        offset > openOffsetPx + 0.5f && offset < closedOffsetPx - 0.5f
                    val shouldSettlePanel =
                        panelMovedBetweenAnchors ||
                            (available.y < 0f && offset > openOffsetPx + 0.5f) ||
                            (available.y > 0f && gridAtTop && offset < closedOffsetPx - 0.5f)

                    if (shouldSettlePanel) {
                        val targetDetent = resolveDetentForRelease(offset, available.y)
                        val targetOffset = panelState.anchors.positionOf(targetDetent)
                        if (!targetOffset.isNaN()) {
                            val movingTowardTarget = (targetOffset - offset) * available.y > 0f
                            val effectiveVelocity = if (movingTowardTarget) {
                                available.y.coerceIn(-4500f, 4500f)
                            } else {
                                0f
                            }
                            panelState.anchoredDrag(targetDetent) { anchorsForDrag, latestTarget ->
                                val dest = anchorsForDrag.positionOf(latestTarget)
                                if (!dest.isNaN()) {
                                    animate(
                                        initialValue = panelState.offset.takeIf { !it.isNaN() } ?: offset,
                                        targetValue = dest,
                                        initialVelocity = effectiveVelocity,
                                        animationSpec = panelSnapSpec,
                                    ) { value, velocity ->
                                        dragTo(value, velocity)
                                    }
                                }
                            }
                        }
                        return available
                    }
                    return Velocity.Zero
                }
            }
        }

        // Layer 1 + 2: Persistent background container holding a single never-unmounting vertical
        // anchoredDraggable so fast inertia flings from either the desktop or the dimmed overlay
        // never cancel mid-animation.
        val canPullDownNotifications by rememberUpdatedState(
            dragSession == null &&
                uiState.openGroupRef == null &&
                panelState.currentValue == PanelDetent.Closed &&
                openProgress < 0.02f,
        )
        val overlayAlpha = (0.56f * overlayProgress) + (if (showDesktopDropZone) 0.08f else 0f)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .anchoredDraggable(
                    state = panelState,
                    orientation = Orientation.Vertical,
                    enabled = dragSession == null && uiState.openGroupRef == null,
                    flingBehavior = flingBehavior,
                ),
        ) {
            DesktopWorkspace(
                pagerState = pagerState,
                pageCount = pageCount,
                desktopItems = uiState.desktopItems,
                desktopGrid = uiState.desktopGrid,
                appsByKey = uiState.appsByKey,
                iconCache = iconCache,
                cacheVersion = cacheVersion,
                dragSession = dragSession,
                isPanelInteractive = openProgress > 0.1f,
                onGridBoundsChanged = { desktopGridBounds = it },
                onRemoveZoneBoundsChanged = { removeZoneBounds = it },
                onAppClick = ::launchWithFeedback,
                onGroupClick = controller::openDesktopGroup,
                onStartDesktopDrag = { desktopIndex, item, widthCells, heightCells, pointerRoot ->
                    val (preview, full) = computeDesktopPreview(
                        pointerRoot = pointerRoot,
                        widthCells = widthCells,
                        heightCells = heightCells,
                        excludeIndex = desktopIndex,
                    )
                    dragSession = DragSession(
                        item = item,
                        origin = DragOrigin.Desktop(
                            desktopIndex = desktopIndex,
                            widthCells = widthCells,
                            heightCells = heightCells,
                        ),
                        pointerRoot = pointerRoot,
                        desktopPreviewPlacement = preview,
                        desktopPageFull = full,
                    )
                },
                onDragMove = ::updateDragPointer,
                onDragEnd = ::finishDrag,
                onDragCancel = { dragSession = null },
                modifier = Modifier
                    .fillMaxSize()
                    .blur(radius = 18.dp * overlayProgress)
                    .pointerInput(notificationPullDownPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (!canPullDownNotifications) return@awaitEachGesture
                            val startPos = down.position
                            var triggered = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                if (!canPullDownNotifications) break
                                val dx = change.position.x - startPos.x
                                val dy = change.position.y - startPos.y
                                if (!triggered && NotificationShadeHelper.isPullDownGesture(dx, dy, notificationPullDownPx)) {
                                    triggered = true
                                    NotificationShadeHelper.expand(context)
                                }
                            }
                        }
                    }
                    .padding(
                        top = statusBarTopDp,
                        bottom = CLOSED_CONTENT_HEIGHT + navBarBottomDp,
                    ),
            )

            // Always-mounted visual scrim tied 1:1 to overlayProgress (never mounts/unmounts mid-fling).
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = overlayAlpha)),
            )

            // Tap-to-close hit target only in the visible top area when settled open/half.
            if (dragSession == null &&
                uiState.openGroupRef == null &&
                panelState.currentValue != PanelDetent.Closed &&
                !panelState.isAnimationRunning &&
                openProgress > 0.25f
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                scope.launch { panelState.animateTo(PanelDetent.Closed, panelSnapSpec) }
                            },
                        ),
                )
            }
        }

        // Plain-text "Move to Desktop" cue floating on the dimmed overlay directly above the panel.
        val topSpaceHeightDp = with(density) {
            (currentOffset - statusBarTopPx).coerceAtLeast(0f).toDp()
        }
        if (showDesktopDropZone && topSpaceHeightDp > 24.dp) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = statusBarTopDp)
                    .height(topSpaceHeightDp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.desktop_drop_zone),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.92f),
                )
            }
        }

        // Layer 2: Unified Dock + Drawer panel driven by anchoredDraggable.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(panelSheetHeightDp)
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

            when {
                isPanelOpen && uiState.activeTab == PanelTab.Widgets -> {
                    WidgetsPlaceholder(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                }

                isPanelOpen && (uiState.isSearchActive || uiState.searchQuery.isNotBlank()) -> {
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
                            bottom = 16.dp,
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
                            val isDragged = when (val origin = dragSession?.origin) {
                                is DragOrigin.Panel -> origin.index == index
                                is DragOrigin.PanelToDesktop -> origin.sourcePanelIndex == index
                                else -> false
                            }
                            val hover = dragSession?.hoverTarget
                            val isGroupArmed = !isDesktopDrag &&
                                hover is DragHoverTarget.GroupCandidate &&
                                hover.targetIndex == index &&
                                hover.armed
                            val isReorderTarget = !isDesktopDrag && !isDragged && (
                                (hover is DragHoverTarget.Reorder && hover.targetIndex == index) ||
                                    (hover is DragHoverTarget.GroupCandidate &&
                                        hover.targetIndex == index &&
                                        !hover.armed)
                                )
                            var tileBounds by remember { mutableStateOf(Rect.Zero) }
                            val isDockRow = index < PANEL_COLUMNS
                            val rowAlpha = if (isDockRow) 1f else drawerRowsAlpha
                            val rowInteractive = isDockRow || openProgress > 0.08f

                            PanelItemTile(
                                item = item,
                                appsByKey = uiState.appsByKey,
                                iconCache = iconCache,
                                cacheVersion = cacheVersion,
                                isBeingDragged = isDragged,
                                isReorderTarget = isReorderTarget,
                                isGroupArmed = isGroupArmed,
                                showLabel = true,
                                modifier = Modifier
                                    .alpha(rowAlpha)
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
                                    .clickable(enabled = dragSession == null && rowInteractive) {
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

            // Bottom menu (Apps, Widgets, Search) pinned to the reachable bottom edge of the open panel.
            AnimatedVisibility(
                visible = isPanelOpen,
                enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom),
            ) {
                PanelBottomMenu(
                    activeTab = uiState.activeTab,
                    isSearchActive = uiState.isSearchActive,
                    onSelectTab = controller::selectTab,
                    onOpenSearch = controller::openSearch,
                    onSearchQueryChange = controller::setSearchQuery,
                    onCloseSearch = controller::closeSearch,
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (dragSession != null) 0.35f else 1f)
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }

        // Layer 3: Open group overlay (supports panel groups and desktop group shortcuts).
        val openGroup = uiState.openGroup
        if (openGroup != null) {
            GroupOverlay(
                group = openGroup,
                appsByKey = uiState.appsByKey,
                iconCache = iconCache,
                cacheVersion = cacheVersion,
                dragSession = dragSession,
                editable = uiState.isOpenGroupEditable,
                onCardBoundsChanged = { groupCardBounds = it },
                onCellBoundsChanged = { idx, bounds -> groupCellBounds[idx] = bounds },
                onAppClick = { key ->
                    controller.closeGroup()
                    launchWithFeedback(key)
                },
                onRenameGroup = { newName ->
                    if (uiState.isOpenGroupEditable) {
                        controller.renameGroup(openGroup.id, newName)
                    }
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

        // Layer 4: Root-level floating preview of the currently dragged item.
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
private fun PanelBottomMenu(
    activeTab: PanelTab,
    isSearchActive: Boolean,
    onSelectTab: (PanelTab) -> Unit,
    onOpenSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onCloseSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    val searchFieldState = rememberTextFieldState()
    val currentOnSearchQueryChange by rememberUpdatedState(onSearchQueryChange)

    LaunchedEffect(searchFieldState, isSearchActive) {
        if (!isSearchActive) {
            if (searchFieldState.text.isNotEmpty()) {
                searchFieldState.clearText()
            }
            return@LaunchedEffect
        }
        snapshotFlow { searchFieldState.text.toString() }.collect { text ->
            currentOnSearchQueryChange(text)
        }
    }

    LaunchedEffect(isSearchActive) {
        if (isSearchActive) {
            focusRequester.requestFocus()
        }
    }

    val containerBorderColor = if (isSearchActive) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    } else {
        Color(0x1FFFFFFF)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0x28FFFFFF))
            .border(1.dp, containerBorderColor, RoundedCornerShape(18.dp))
            .padding(4.dp),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = isSearchActive,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "bottomMenuMode",
        ) { searching ->
            if (searching) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SearchMagnifierIcon(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.width(18.dp).height(18.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    BasicTextField(
                        state = searchFieldState,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        decorator = { innerTextField ->
                            Box(modifier = Modifier.fillMaxWidth()) {
                                if (searchFieldState.text.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.search_placeholder),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                innerTextField()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focusRequester),
                    )

                    Spacer(modifier = Modifier.width(8.dp))
                    val hasText = searchFieldState.text.isNotEmpty()
                    val closeDescription = if (hasText) {
                        stringResource(R.string.clear_search)
                    } else {
                        stringResource(R.string.close_search)
                    }
                    Text(
                        text = "✕",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                if (hasText) {
                                    searchFieldState.clearText()
                                } else {
                                    onCloseSearch()
                                }
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .semantics { contentDescription = closeDescription },
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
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
                    val searchDescription = stringResource(R.string.tab_search)
                    Box(
                        modifier = Modifier
                            .width(44.dp)
                            .height(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onOpenSearch)
                            .semantics { contentDescription = searchDescription },
                        contentAlignment = Alignment.Center,
                    ) {
                        SearchMagnifierIcon(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(18.dp).height(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchMagnifierIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = size.minDimension * 0.13f, cap = StrokeCap.Round)
        val radius = size.minDimension * 0.34f
        val center = Offset(size.width * 0.42f, size.height * 0.42f)
        drawCircle(
            color = color,
            radius = radius,
            center = center,
            style = stroke,
        )
        val handleStart = Offset(
            x = center.x + radius * 0.72f,
            y = center.y + radius * 0.72f,
        )
        val handleEnd = Offset(
            x = size.width * 0.88f,
            y = size.height * 0.88f,
        )
        drawLine(
            color = color,
            start = handleStart,
            end = handleEnd,
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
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
