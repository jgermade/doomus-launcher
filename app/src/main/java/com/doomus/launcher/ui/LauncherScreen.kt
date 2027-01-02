package com.doomus.launcher.ui

import android.app.Activity
import android.appwidget.AppWidgetProviderInfo
import android.os.Build
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.snapTo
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.doomus.launcher.R
import com.doomus.launcher.data.IconCache
import com.doomus.launcher.data.IconPackManager
import com.doomus.launcher.data.NotificationShadeHelper
import com.doomus.launcher.data.WidgetHostController
import com.doomus.launcher.model.CellBounds
import com.doomus.launcher.model.ComponentKey
import com.doomus.launcher.model.DesktopItem
import com.doomus.launcher.model.DesktopOperations
import com.doomus.launcher.model.DragTargetResolver
import com.doomus.launcher.model.Item
import com.doomus.launcher.model.LauncherLayout
import com.doomus.launcher.model.PanelAutoScroll
import com.doomus.launcher.model.PanelSnapDetent
import com.doomus.launcher.model.PanelSnapPhysics
import com.doomus.launcher.model.PinnedPanelOperations
import com.doomus.launcher.model.Placement
import com.doomus.launcher.ui.theme.LocalDoomusColors
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

private val DIVIDER_HEIGHT = 28.dp
private const val DIVIDER_CHARGE_DURATION_MS = 1800L
private val OPEN_TOP_MIN_CLEARANCE = 96.dp
private const val OPEN_TOP_HEIGHT_FRACTION = 0.16f
private val GROUP_EXIT_MARGIN = 4.dp
private val PANEL_AUTOSCROLL_EDGE = 64.dp
private val PANEL_AUTOSCROLL_MAX_SPEED = 780.dp
private val CONTEXT_MENU_DRAG_PROMOTE_SLOP = 24.dp
private val EDGE_FLIP_THRESHOLD = 56.dp
private const val EDGE_FLIP_DELAY_MS = 380L
private val NOTIFICATION_PULL_DOWN_THRESHOLD = 48.dp

private fun itemStableKey(item: Item): String = when (item) {
    is Item.App -> "app:${item.key.userSerial}/${item.key.packageName}/${item.key.className}"
    is Item.Group -> "grp:${item.id}"
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LauncherScreen(
    controller: LauncherController,
    iconCache: IconCache<ImageBitmap>,
    widgetHostController: WidgetHostController,
    iconPackManager: IconPackManager? = null,
    onRequestAddWidget: (
        providerInfo: AppWidgetProviderInfo,
        desiredPlacement: Placement,
        onError: () -> Unit,
    ) -> Unit,
    onRequestConfigureWidget: (
        appWidgetId: Int,
        onError: () -> Unit,
    ) -> Unit,
    onRequestExportBackup: () -> Unit = {},
    onRequestImportBackup: () -> Unit = {},
    statusMessages: Flow<String> = emptyFlow(),
    homeReturnEvents: Flow<Boolean> = emptyFlow(),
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
    val widgetListState = rememberLazyListState()
    val settingsListState = rememberLazyListState()
    var resizingWidgetId by remember { mutableStateOf<Int?>(null) }
    var pendingScrollToPage by remember { mutableStateOf<Int?>(null) }
    var appContextMenu by remember { mutableStateOf<AppContextMenuState?>(null) }
    var contextMenuFingerDown by remember { mutableStateOf(false) }
    var iconPickerTarget by remember { mutableStateOf<Pair<ComponentKey, String>?>(null) }
    var desktopContextMenu by remember { mutableStateOf<DesktopContextMenuState?>(null) }
    var isSettingsOpen by remember { mutableStateOf(false) }
    var settingsSection by remember { mutableStateOf(SettingsSection.General) }
    var isResizingDivider by remember { mutableStateOf(false) }
    val panelSnapSpec = remember {
        spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 220f,
            visibilityThreshold = 1f,
        )
    }
    val tapPanelSnapSpec = remember {
        spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 420f,
            visibilityThreshold = 1f,
        )
    }
    var targetOverlayDetent by remember { mutableStateOf<PanelDetent?>(null) }
    var panelAnimToken by remember { mutableIntStateOf(0) }
    var panelAnimJob by remember { mutableStateOf<Job?>(null) }

    fun animatePanelTo(
        detent: PanelDetent,
        spec: AnimationSpec<Float> = panelSnapSpec,
    ) {
        val token = ++panelAnimToken
        targetOverlayDetent = detent
        panelAnimJob?.cancel()
        panelAnimJob = scope.launch {
            try {
                panelState.animateTo(detent, spec)
            } finally {
                if (panelAnimToken == token) {
                    targetOverlayDetent = null
                    panelAnimJob = null
                }
            }
        }
    }

    var openAnchorPx by remember { mutableFloatStateOf(0f) }
    var halfAnchorPx by remember { mutableFloatStateOf(0f) }
    var closedAnchorPx by remember { mutableFloatStateOf(0f) }
    var hasHalfAnchor by remember { mutableStateOf(false) }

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
                hasHalfDetent = hasHalfAnchor,
            )
        ) {
            PanelSnapDetent.Open -> PanelDetent.Open
            PanelSnapDetent.Half -> if (hasHalfAnchor) PanelDetent.Half else PanelDetent.Open
            PanelSnapDetent.Closed -> PanelDetent.Closed
        }
    }

    // Inertia-aware snap: stationary release settles gently by zone; release in motion preserves
    // momentum into the next detent (or glides straight to Open/Closed on a fast flick).
    fun settlePanelAfterDrag(initialVelocity: Float) {
        val startOffset = panelState.offset
        if (startOffset.isNaN()) return
        val targetDetent = resolveDetentForRelease(startOffset, initialVelocity)
        val targetOffset = panelState.anchors.positionOf(targetDetent)
        if (targetOffset.isNaN()) return

        val movingTowardTarget = (targetOffset - startOffset) * initialVelocity > 0f
        val effectiveVelocity = if (movingTowardTarget) {
            initialVelocity.coerceIn(-4500f, 4500f)
        } else {
            0f
        }

        val token = ++panelAnimToken
        targetOverlayDetent = targetDetent
        panelAnimJob?.cancel()
        panelAnimJob = scope.launch {
            try {
                panelState.anchoredDrag(targetDetent) { anchorsForDrag, latestTarget ->
                    val dest = anchorsForDrag.positionOf(latestTarget)
                    if (!dest.isNaN()) {
                        animate(
                            initialValue = panelState.offset.takeIf { !it.isNaN() } ?: startOffset,
                            targetValue = dest,
                            initialVelocity = effectiveVelocity,
                            animationSpec = panelSnapSpec,
                        ) { value, velocity ->
                            dragTo(value, velocity)
                        }
                    }
                }
            } finally {
                if (panelAnimToken == token) {
                    targetOverlayDetent = null
                    panelAnimJob = null
                }
            }
        }
    }

    val backgroundDragState = rememberDraggableState { delta ->
        if (!panelState.offset.isNaN()) {
            panelState.dispatchRawDelta(delta)
        }
    }
    val panelSheetDragState = rememberDraggableState { delta ->
        if (!panelState.offset.isNaN()) {
            panelState.dispatchRawDelta(delta)
        }
    }

    var dragSession by remember { mutableStateOf<DragSession?>(null) }
    val pinnedCellBounds = remember { mutableStateMapOf<Int, CellBounds>() }
    val drawerCellBounds = remember { mutableStateMapOf<Int, CellBounds>() }
    val groupCellBounds = remember { mutableStateMapOf<Int, CellBounds>() }
    var dividerCenterYPx by remember { mutableFloatStateOf(0f) }
    var panelGridBounds by remember { mutableStateOf(Rect.Zero) }
    var panelGridCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var groupCardBounds by remember { mutableStateOf(Rect.Zero) }
    var openGroupAnchorRoot by remember { mutableStateOf<Offset?>(null) }
    var desktopGridBounds by remember { mutableStateOf(Rect.Zero) }
    var removeZoneBounds by remember { mutableStateOf(Rect.Zero) }
    var screenWidthPx by remember { mutableFloatStateOf(0f) }
    var currentPanelTopPx by remember { mutableFloatStateOf(0f) }

    val groupExitMarginPx = with(density) { GROUP_EXIT_MARGIN.toPx() }
    val panelAutoScrollEdgePx = with(density) { PANEL_AUTOSCROLL_EDGE.toPx() }
    val panelAutoScrollMaxSpeedPx = with(density) { PANEL_AUTOSCROLL_MAX_SPEED.toPx() }
    val contextMenuDragPromotePx = with(density) { CONTEXT_MENU_DRAG_PROMOTE_SLOP.toPx() }
    val edgeFlipThresholdPx = with(density) { EDGE_FLIP_THRESHOLD.toPx() }
    val notificationPullDownPx = with(density) { NOTIFICATION_PULL_DOWN_THRESHOLD.toPx() }

    val isDesktopDrag = dragSession?.isDesktopDrag == true
    val pageCount = DesktopOperations.pageCount(
        items = uiState.desktopItems,
        includeTrailingPage = isDesktopDrag,
    )
    val pagerState = rememberPagerState(initialPage = 0) { pageCount }

    // Clear stale cell bounds when item counts shrink.
    LaunchedEffect(uiState.pinnedSlots.size) {
        val validSize = uiState.pinnedSlots.size
        pinnedCellBounds.keys.filter { it >= validSize }.forEach { pinnedCellBounds.remove(it) }
    }

    LaunchedEffect(uiState.drawerItems.size) {
        val validSize = uiState.drawerItems.size
        drawerCellBounds.keys.filter { it >= validSize }.forEach { drawerCellBounds.remove(it) }
    }

    LaunchedEffect(uiState.openGroup?.id, uiState.openGroup?.apps?.size) {
        val validSize = uiState.openGroup?.apps?.size ?: 0
        groupCellBounds.keys.filter { it >= validSize }.forEach { groupCellBounds.remove(it) }
    }

    // Arm grouping or auto-open hovered group after dwelling in the center hit zone.
    LaunchedEffect(
        dragSession?.dwellState?.candidate,
        dragSession?.dwellState?.enteredAtMs,
        uiState.openGroupRef,
        dragSession?.isDesktopDrag,
    ) {
        val session = dragSession ?: return@LaunchedEffect
        val candidate = session.dwellState.candidate ?: return@LaunchedEffect
        if (session.isWidgetDrag) return@LaunchedEffect
        if (session.isDesktopDrag && !candidate.isPinned) return@LaunchedEffect
        if (uiState.openGroupRef != null && !session.hideOriginGroupVisual) return@LaunchedEffect

        val remaining = DragTargetResolver.GROUP_HOVER_MS -
            (SystemClock.uptimeMillis() - session.dwellState.enteredAtMs).coerceAtLeast(0L)
        if (remaining > 0L) {
            delay(remaining)
        }

        val latest = dragSession ?: return@LaunchedEffect
        if (latest.isWidgetDrag ||
            (latest.isDesktopDrag && !candidate.isPinned) ||
            latest.dwellState.candidate != candidate
        ) {
            return@LaunchedEffect
        }

        val targetItem = if (candidate.isPinned) {
            uiState.pinnedSlots.getOrNull(candidate.index)
        } else {
            uiState.drawerItems.getOrNull(candidate.index)
        } ?: return@LaunchedEffect

        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        when (targetItem) {
            is Item.App -> {
                val armedTarget = if (candidate.isPinned) {
                    PanelDropTarget.PinnedGroupCandidate(
                        slotIndex = candidate.index,
                        isExistingGroup = false,
                        armed = true,
                    )
                } else {
                    PanelDropTarget.DrawerGroupCandidate(
                        drawerIndex = candidate.index,
                        isExistingGroup = false,
                        armed = true,
                    )
                }
                dragSession = latest.copy(panelTarget = armedTarget)
            }

            is Item.Group -> {
                val armedTarget = if (candidate.isPinned) {
                    PanelDropTarget.PinnedGroupCandidate(
                        slotIndex = candidate.index,
                        isExistingGroup = true,
                        armed = true,
                    )
                } else {
                    PanelDropTarget.DrawerGroupCandidate(
                        drawerIndex = candidate.index,
                        isExistingGroup = true,
                        armed = true,
                    )
                }
                val cell = if (candidate.isPinned) {
                    pinnedCellBounds[candidate.index]
                } else {
                    drawerCellBounds[candidate.index]
                }
                openGroupAnchorRoot = cell?.let {
                    Offset((it.left + it.right) / 2f, (it.top + it.bottom) / 2f)
                }
                dragSession = latest.copy(
                    panelTarget = armedTarget,
                    dwellState = PanelDwellState(),
                    groupDropIndex = targetItem.apps.size,
                )
                controller.openGroup(targetItem.id)
            }
        }
    }

    val currentPageCount by rememberUpdatedState(pageCount)
    val currentDesktopItems by rememberUpdatedState(uiState.desktopItems)
    val currentDesktopGrid by rememberUpdatedState(uiState.desktopGrid)

    // Auto-flip desktop pages when holding a dragged item near the left/right screen edges.
    // Intentionally NOT keyed on pagerState.currentPage or pageCount so crossing the 50% scroll
    // threshold never cancels animateScrollToPage mid-flight.
    LaunchedEffect(dragSession?.edgeFlipDirection, dragSession?.isDesktopDrag) {
        val edge = dragSession?.edgeFlipDirection ?: return@LaunchedEffect
        if (dragSession?.isDesktopDrag != true) return@LaunchedEffect

        while (true) {
            delay(EDGE_FLIP_DELAY_MS)
            val latest = dragSession ?: return@LaunchedEffect
            if (!latest.isDesktopDrag || latest.edgeFlipDirection != edge) return@LaunchedEffect

            val targetPage = when (edge) {
                DragEdge.Left -> pagerState.currentPage - 1
                DragEdge.Right -> pagerState.currentPage + 1
            }
            if (targetPage !in 0 until currentPageCount) return@LaunchedEffect

            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            pagerState.animateScrollToPage(targetPage)

            val afterFlip = dragSession ?: return@LaunchedEffect
            if (!afterFlip.isDesktopDrag) return@LaunchedEffect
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
                grid = currentDesktopGrid,
            )
            val excludeIdx = (afterFlip.origin as? DragOrigin.Desktop)?.desktopIndex
            val resolved = desired?.let {
                DesktopOperations.findNearestAvailablePlacement(
                    items = currentDesktopItems,
                    desired = it,
                    grid = currentDesktopGrid,
                    excludeIndex = excludeIdx,
                )
            }
            val nextEdge = when {
                screenWidthPx <= 0f -> null
                afterFlip.pointerRoot.x < edgeFlipThresholdPx && targetPage > 0 -> DragEdge.Left
                afterFlip.pointerRoot.x > screenWidthPx - edgeFlipThresholdPx &&
                    targetPage < currentPageCount - 1 -> DragEdge.Right
                else -> null
            }
            dragSession = afterFlip.copy(
                desktopPreviewPlacement = resolved,
                desktopPageFull = desired != null && resolved == null,
                edgeFlipDirection = nextEdge,
            )
            if (nextEdge != edge) return@LaunchedEffect
        }
    }

    // Scroll cleanly to a target desktop page once it exists (e.g. after tapping a widget that overflows).
    LaunchedEffect(pendingScrollToPage, pageCount) {
        val target = pendingScrollToPage ?: return@LaunchedEffect
        if (target in 0 until pageCount) {
            pendingScrollToPage = null
            if (pagerState.currentPage != target) {
                pagerState.animateScrollToPage(target)
            }
        }
    }

    // Dismiss widget resize mode whenever the panel opens, a drag starts, or the widget vanishes.
    LaunchedEffect(panelState.targetValue, dragSession != null, uiState.desktopItems) {
        val activeResize = resizingWidgetId ?: return@LaunchedEffect
        val stillPresent = uiState.desktopItems.any {
            it is DesktopItem.Widget && it.appWidgetId == activeResize
        }
        if (!stillPresent || panelState.targetValue != PanelDetent.Closed || dragSession != null) {
            resizingWidgetId = null
        }
    }

    // Prune desktop widgets whose provider was uninstalled or unbound externally.
    LaunchedEffect(uiState.appsByKey.size, uiState.desktopItems) {
        val widgetIds = uiState.desktopItems
            .filterIsInstance<DesktopItem.Widget>()
            .map { it.appWidgetId }
        if (widgetIds.isNotEmpty()) {
            val validIds = widgetHostController.validWidgetIds(widgetIds)
            if (validIds.size < widgetIds.size) {
                controller.pruneInvalidWidgets(validIds)
            }
        }
    }

    // Display backup / activity-level status feedback in the launcher Snackbar.
    LaunchedEffect(statusMessages) {
        statusMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Collapse back to Dock position when returning to the launcher (if enabled in General settings).
    LaunchedEffect(homeReturnEvents) {
        homeReturnEvents.collect { animateReturn ->
            if (!uiState.general.collapseToDockOnReturn) return@collect
            appContextMenu = null
            contextMenuFingerDown = false
            desktopContextMenu = null
            resizingWidgetId = null
            controller.closeGroup()
            if (isSettingsOpen) {
                isSettingsOpen = false
                settingsSection = SettingsSection.General
            }
            if (uiState.isSearchActive || uiState.searchQuery.isNotEmpty()) {
                controller.closeSearch()
            }
            if (uiState.activeTab != PanelTab.Apps) {
                controller.selectTab(PanelTab.Apps)
            }
            if (panelState.currentValue != PanelDetent.Closed ||
                panelState.targetValue != PanelDetent.Closed
            ) {
                if (animateReturn) {
                    animatePanelTo(PanelDetent.Closed, tapPanelSnapSpec)
                } else {
                    panelAnimToken++
                    panelAnimJob?.cancel()
                    panelAnimJob = null
                    targetOverlayDetent = null
                    panelState.snapTo(PanelDetent.Closed)
                }
            }
        }
    }

    // Reset dock scroll, search, settings, and tab once the panel is closed AND no drag is active.
    LaunchedEffect(panelState.currentValue, dragSession == null) {
        if (panelState.currentValue == PanelDetent.Closed && dragSession == null) {
            if (isSettingsOpen) {
                isSettingsOpen = false
                settingsSection = SettingsSection.General
            }
            if (uiState.isSearchActive || uiState.searchQuery.isNotEmpty()) {
                controller.closeSearch()
            }
            if (uiState.activeTab != PanelTab.Apps) {
                controller.selectTab(PanelTab.Apps)
            }
            if (uiState.activeProfile != AppProfileFilter.Personal) {
                controller.resetProfileToPersonal()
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

    // Dismiss contextual menu if the panel closes, tab changes, or a group opens.
    LaunchedEffect(uiState.activeTab, uiState.openGroupRef, panelState.currentValue) {
        if (uiState.activeTab != PanelTab.Apps || uiState.openGroupRef != null) {
            appContextMenu = null
            contextMenuFingerDown = false
        }
    }

    // Dismiss desktop context menu whenever the panel opens, a drag starts, or resize activates.
    LaunchedEffect(panelState.targetValue, dragSession != null, resizingWidgetId != null) {
        if (panelState.targetValue != PanelDetent.Closed ||
            dragSession != null ||
            resizingWidgetId != null
        ) {
            desktopContextMenu = null
        }
    }

    // Intercept system back press: context menus -> settings -> resize -> group -> search -> collapse panel -> page 0.
    BackHandler(enabled = true) {
        when {
            desktopContextMenu != null -> desktopContextMenu = null
            appContextMenu != null -> {
                appContextMenu = null
                contextMenuFingerDown = false
            }
            isSettingsOpen -> {
                isSettingsOpen = false
            }
            resizingWidgetId != null -> resizingWidgetId = null
            uiState.openGroupRef != null -> controller.closeGroup()
            uiState.isSearchActive || uiState.searchQuery.isNotEmpty() -> controller.closeSearch()
            panelState.currentValue != PanelDetent.Closed || targetOverlayDetent != null -> {
                animatePanelTo(PanelDetent.Closed, tapPanelSnapSpec)
            }
            pagerState.currentPage != 0 -> {
                scope.launch { pagerState.animateScrollToPage(0) }
            }
        }
    }

    fun showWidgetErrorSnackbar() {
        scope.launch {
            snackbarHostState.showSnackbar(context.getString(R.string.widget_add_error))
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

    fun resolveEdgeDirection(x: Float): DragEdge? {
        if (screenWidthPx <= 0f) return null
        val dragPageCount = DesktopOperations.pageCount(
            items = uiState.desktopItems,
            includeTrailingPage = true,
        )
        return when {
            x < edgeFlipThresholdPx && pagerState.currentPage > 0 -> DragEdge.Left
            x > screenWidthPx - edgeFlipThresholdPx && pagerState.currentPage < dragPageCount - 1 ->
                DragEdge.Right
            else -> null
        }
    }

    fun resolvePanelTarget(
        session: DragSession,
        x: Float,
        y: Float,
        nowMs: Long,
    ): Pair<PanelDropTarget, PanelDwellState> {
        val originPinnedSlot = (session.origin as? DragOrigin.Pinned)?.slotIndex
        val originDrawerKey = (session.origin as? DragOrigin.Drawer)?.itemKey

        // 1. Check pinned slots (including empty null slots!).
        val hitPinned = pinnedCellBounds.values.firstOrNull {
            it.contains(x, y) && (panelGridBounds == Rect.Zero || y in panelGridBounds.top..panelGridBounds.bottom)
        }
        if (hitPinned != null && hitPinned.index in uiState.pinnedSlots.indices) {
            val slotIdx = hitPinned.index
            val existing = uiState.pinnedSlots[slotIdx]
            if (slotIdx == originPinnedSlot || existing == null) {
                return PanelDropTarget.PinnedSlot(slotIdx) to PanelDwellState()
            }
            val canGroup = session.item is Item.App && hitPinned.isInGroupCore(x, y)
            if (!canGroup) {
                return PanelDropTarget.PinnedSlot(slotIdx) to PanelDwellState()
            }
            val key = PanelDwellKey(isPinned = true, index = slotIdx)
            val nextDwell = if (session.dwellState.candidate == key) {
                session.dwellState
            } else {
                PanelDwellState(candidate = key, enteredAtMs = nowMs)
            }
            val armed = (nowMs - nextDwell.enteredAtMs).coerceAtLeast(0L) >= DragTargetResolver.GROUP_HOVER_MS
            return PanelDropTarget.PinnedGroupCandidate(
                slotIndex = slotIdx,
                isExistingGroup = existing is Item.Group,
                armed = armed,
            ) to nextDwell
        }

        // 2. Check alphabetical drawer items below the divider.
        val hitDrawer = drawerCellBounds.values.firstOrNull {
            it.contains(x, y) && (panelGridBounds == Rect.Zero || y in panelGridBounds.top..panelGridBounds.bottom)
        }
        if (hitDrawer != null && hitDrawer.index in uiState.drawerItems.indices) {
            val drawerIdx = hitDrawer.index
            val targetItem = uiState.drawerItems[drawerIdx]
            val isSelf = originDrawerKey != null && itemStableKey(targetItem) == originDrawerKey
            if (session.item is Item.Group) {
                return if (isSelf) {
                    PanelDropTarget.None to PanelDwellState()
                } else {
                    PanelDropTarget.DrawerSlot(drawerIdx) to PanelDwellState()
                }
            }
            if (!isSelf && session.item is Item.App && hitDrawer.isInGroupCore(x, y)) {
                val key = PanelDwellKey(isPinned = false, index = drawerIdx)
                val nextDwell = if (session.dwellState.candidate == key) {
                    session.dwellState
                } else {
                    PanelDwellState(candidate = key, enteredAtMs = nowMs)
                }
                val armed = (nowMs - nextDwell.enteredAtMs).coerceAtLeast(0L) >= DragTargetResolver.GROUP_HOVER_MS
                return PanelDropTarget.DrawerGroupCandidate(
                    drawerIndex = drawerIdx,
                    isExistingGroup = targetItem is Item.Group,
                    armed = armed,
                ) to nextDwell
            }
            val target = if (session.origin is DragOrigin.Pinned) {
                PanelDropTarget.UnpinToDrawer
            } else {
                PanelDropTarget.None
            }
            return target to PanelDwellState()
        }

        // 3. Below the divider line (empty space in drawer) -> unpin if coming from a pinned slot.
        if (session.origin is DragOrigin.Pinned && dividerCenterYPx > 0f && y > dividerCenterYPx) {
            return PanelDropTarget.UnpinToDrawer to PanelDwellState()
        }

        return PanelDropTarget.None to PanelDwellState()
    }

    fun resolveDockTargetForDesktopDrag(
        session: DragSession,
        x: Float,
        y: Float,
        nowMs: Long,
    ): Pair<PanelDropTarget, PanelDwellState> {
        if (session.isWidgetDrag) return PanelDropTarget.None to PanelDwellState()
        val dockCols = uiState.appearance.gridColumns
        val dockCells = pinnedCellBounds.values.filter { it.index in 0 until dockCols }
        if (dockCells.isEmpty()) return PanelDropTarget.None to PanelDwellState()

        val overDockBand = currentPanelTopPx > 0f && y >= currentPanelTopPx
        val directHit = dockCells.firstOrNull { it.contains(x, y) }
        val hitCell = directHit ?: if (overDockBand) {
            dockCells.minByOrNull { kotlin.math.abs((it.left + it.right) / 2f - x) }
        } else {
            null
        } ?: return PanelDropTarget.None to PanelDwellState()

        val slotIdx = hitCell.index
        if (slotIdx !in uiState.pinnedSlots.indices) {
            return PanelDropTarget.None to PanelDwellState()
        }
        val sourcePinnedSlot = (session.origin as? DragOrigin.PanelToDesktop)?.sourcePinnedSlot
        val existing = uiState.pinnedSlots[slotIdx]
        if (slotIdx == sourcePinnedSlot || existing == null) {
            return PanelDropTarget.PinnedSlot(slotIdx) to PanelDwellState()
        }
        val canGroup = session.item is Item.App && directHit != null && hitCell.isInGroupCore(x, y)
        if (!canGroup) {
            return PanelDropTarget.PinnedSlot(slotIdx) to PanelDwellState()
        }
        val key = PanelDwellKey(isPinned = true, index = slotIdx)
        val nextDwell = if (session.dwellState.candidate == key) {
            session.dwellState
        } else {
            PanelDwellState(candidate = key, enteredAtMs = nowMs)
        }
        val armed = (nowMs - nextDwell.enteredAtMs).coerceAtLeast(0L) >= DragTargetResolver.GROUP_HOVER_MS
        return PanelDropTarget.PinnedGroupCandidate(
            slotIndex = slotIdx,
            isExistingGroup = existing is Item.Group,
            armed = armed,
        ) to nextDwell
    }

    fun transitionDragToDesktop(current: DragSession, nextPos: Offset) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        val sourcePinned = (current.origin as? DragOrigin.Pinned)?.slotIndex
        val sourceDrawer = (current.origin as? DragOrigin.Drawer)?.itemKey
        val sourceGroupId = (current.origin as? DragOrigin.DetachedFromGroup)?.sourceGroupId
        val (preview, full) = computeDesktopPreview(
            pointerRoot = nextPos,
            widthCells = 1,
            heightCells = 1,
            excludeIndex = null,
        )
        dragSession = current.copy(
            origin = DragOrigin.PanelToDesktop(
                sourcePinnedSlot = sourcePinned,
                sourceDrawerKey = sourceDrawer,
                sourceGroupId = sourceGroupId,
            ),
            pointerRoot = nextPos,
            panelTarget = PanelDropTarget.None,
            dwellState = PanelDwellState(),
            groupDropIndex = null,
            desktopPreviewPlacement = preview,
            desktopPageFull = full,
            edgeFlipDirection = resolveEdgeDirection(nextPos.x),
        )
        if (panelState.targetValue != PanelDetent.Closed) {
            scope.launch {
                if (gridState.firstVisibleItemIndex != 0 || gridState.firstVisibleItemScrollOffset != 0) {
                    gridState.scrollToItem(0)
                }
                panelState.animateTo(PanelDetent.Closed, panelSnapSpec)
            }
        }
    }

    fun updateDragPointerToRoot(nextPos: Offset) {
        val current = dragSession ?: return
        val openGroup = uiState.openGroup
        val now = SystemClock.uptimeMillis()

        // Case 0: Active drag on the Desktop (also allows returning apps/groups down into the Dock).
        if (current.isDesktopDrag) {
            val (dockTarget, dockDwell) = resolveDockTargetForDesktopDrag(
                session = current,
                x = nextPos.x,
                y = nextPos.y,
                nowMs = now,
            )
            if (dockTarget != PanelDropTarget.None) {
                dragSession = current.copy(
                    pointerRoot = nextPos,
                    panelTarget = dockTarget,
                    dwellState = dockDwell,
                    hoveringRemoveZone = false,
                    desktopPreviewPlacement = null,
                    desktopPageFull = false,
                    edgeFlipDirection = null,
                )
                return
            }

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
                panelTarget = PanelDropTarget.None,
                dwellState = PanelDwellState(),
                hoveringRemoveZone = overRemove,
                desktopPreviewPlacement = preview,
                desktopPageFull = full,
                edgeFlipDirection = if (overRemove) null else resolveEdgeDirection(nextPos.x),
            )
            return
        }

        // Case 1: Dragging inside an open group card.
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
                        val detached = current.copy(
                            origin = DragOrigin.DetachedFromGroup(origin.groupId),
                            pointerRoot = nextPos,
                            groupDropIndex = null,
                            hideOriginGroupVisual = true,
                            dwellState = PanelDwellState(),
                        )
                        val (target, nextDwell) = resolvePanelTarget(detached, nextPos.x, nextPos.y, now)
                        dragSession = detached.copy(panelTarget = target, dwellState = nextDwell)
                    }

                    else -> {
                        controller.closeGroup()
                        val updated = current.copy(
                            pointerRoot = nextPos,
                            groupDropIndex = null,
                            dwellState = PanelDwellState(),
                        )
                        val (target, nextDwell) = resolvePanelTarget(updated, nextPos.x, nextPos.y, now)
                        dragSession = updated.copy(panelTarget = target, dwellState = nextDwell)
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

        // Case 3: Dragging over pinned slots or alphabetical drawer.
        val (target, nextDwell) = resolvePanelTarget(current, nextPos.x, nextPos.y, now)
        dragSession = current.copy(
            pointerRoot = nextPos,
            panelTarget = target,
            dwellState = nextDwell,
        )
    }

    fun updateDragPointer(delta: Offset) {
        val current = dragSession ?: return
        updateDragPointerToRoot(current.pointerRoot + delta)
    }

    // Auto-scroll the panel grid smoothly when dragging near its top or bottom edge so items
    // hidden above (like the dock/pinned slots) or below scroll into view without cancelling drag.
    val isPanelAutoScrollActive = dragSession != null &&
        !isDesktopDrag &&
        (uiState.openGroupRef == null || dragSession?.hideOriginGroupVisual == true)
    LaunchedEffect(isPanelAutoScrollActive) {
        if (!isPanelAutoScrollActive) return@LaunchedEffect
        var lastFrameNanos = 0L
        while (true) {
            val frameNanos = withFrameNanos { it }
            val dtSec = if (lastFrameNanos == 0L) 0f else {
                ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            }
            lastFrameNanos = frameNanos

            val active = dragSession ?: break
            if (active.isDesktopDrag) break
            if (panelGridBounds == Rect.Zero || dtSec <= 0f) continue

            val velocity = PanelAutoScroll.computeVelocityPxPerSec(
                pointerY = active.pointerRoot.y,
                gridTop = panelGridBounds.top,
                gridBottom = panelGridBounds.bottom,
                edgeZonePx = panelAutoScrollEdgePx,
                maxSpeedPxPerSec = panelAutoScrollMaxSpeedPx,
                canScrollBackward = gridState.canScrollBackward,
                canScrollForward = gridState.canScrollForward,
            )
            if (velocity != 0f) {
                val scrolled = gridState.scrollBy(velocity * dtSec)
                if (scrolled != 0f) {
                    val now = SystemClock.uptimeMillis()
                    val (target, nextDwell) = resolvePanelTarget(
                        session = active,
                        x = active.pointerRoot.x,
                        y = active.pointerRoot.y,
                        nowMs = now,
                    )
                    dragSession = active.copy(panelTarget = target, dwellState = nextDwell)
                }
            }
        }
    }

    fun finishDrag() {
        val session = dragSession ?: return
        val openGroup = uiState.openGroup
        val draggedApp = session.item as? Item.App

        when (val origin = session.origin) {
            is DragOrigin.PanelToDesktop -> {
                when (val target = session.panelTarget) {
                    is PanelDropTarget.PinnedGroupCandidate -> {
                        when {
                            origin.sourceGroupId != null && draggedApp != null -> {
                                if (target.armed) {
                                    controller.moveAppFromGroupToPinnedGroup(
                                        sourceGroupId = origin.sourceGroupId,
                                        appKey = draggedApp.key,
                                        targetPinnedSlot = target.slotIndex,
                                    )
                                } else {
                                    controller.removeAppFromGroup(
                                        groupId = origin.sourceGroupId,
                                        appKey = draggedApp.key,
                                        targetPinnedSlot = target.slotIndex,
                                    )
                                }
                            }

                            origin.sourcePinnedSlot != null -> {
                                if (target.armed && draggedApp != null) {
                                    controller.groupIntoPinnedSlot(
                                        draggedApp = draggedApp,
                                        fromPinnedSlot = origin.sourcePinnedSlot,
                                        targetSlot = target.slotIndex,
                                    )
                                } else {
                                    controller.moveOrSwapPinned(
                                        fromSlot = origin.sourcePinnedSlot,
                                        toSlot = target.slotIndex,
                                    )
                                }
                            }

                            else -> {
                                if (target.armed && draggedApp != null) {
                                    controller.groupIntoPinnedSlot(
                                        draggedApp = draggedApp,
                                        fromPinnedSlot = null,
                                        targetSlot = target.slotIndex,
                                    )
                                } else {
                                    controller.pinDrawerItemToSlot(session.item, target.slotIndex)
                                }
                            }
                        }
                    }

                    is PanelDropTarget.PinnedSlot -> {
                        when {
                            origin.sourceGroupId != null && draggedApp != null -> {
                                controller.removeAppFromGroup(
                                    groupId = origin.sourceGroupId,
                                    appKey = draggedApp.key,
                                    targetPinnedSlot = target.slotIndex,
                                )
                            }

                            origin.sourcePinnedSlot != null -> {
                                controller.moveOrSwapPinned(
                                    fromSlot = origin.sourcePinnedSlot,
                                    toSlot = target.slotIndex,
                                )
                            }

                            else -> {
                                controller.pinDrawerItemToSlot(session.item, target.slotIndex)
                            }
                        }
                    }

                    else -> {
                        val placement = session.desktopPreviewPlacement
                        if (placement != null) {
                            controller.addDesktopShortcut(session.item, placement)
                        }
                    }
                }
                if (session.hideOriginGroupVisual) {
                    controller.closeGroup()
                }
            }

            is DragOrigin.WidgetPickerToDesktop -> {
                val placement = session.desktopPreviewPlacement
                if (placement != null) {
                    onRequestAddWidget(origin.providerInfo, placement, ::showWidgetErrorSnackbar)
                }
            }

            is DragOrigin.Desktop -> {
                val dockTarget = session.panelTarget
                when {
                    !session.isWidgetDrag && dockTarget is PanelDropTarget.PinnedGroupCandidate -> {
                        if (dockTarget.armed && draggedApp != null) {
                            controller.groupIntoPinnedSlot(
                                draggedApp = draggedApp,
                                fromPinnedSlot = null,
                                targetSlot = dockTarget.slotIndex,
                            )
                        } else {
                            controller.pinDrawerItemToSlot(session.item, dockTarget.slotIndex)
                        }
                    }

                    !session.isWidgetDrag && dockTarget is PanelDropTarget.PinnedSlot -> {
                        controller.pinDrawerItemToSlot(session.item, dockTarget.slotIndex)
                    }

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

            is DragOrigin.Pinned -> {
                if (openGroup != null && draggedApp != null) {
                    controller.insertAppIntoGroup(
                        groupId = openGroup.id,
                        appKey = draggedApp.key,
                        fromPinnedSlot = origin.slotIndex,
                        insertIndex = session.groupDropIndex,
                    )
                } else {
                    when (val target = session.panelTarget) {
                        is PanelDropTarget.PinnedGroupCandidate -> {
                            if (target.armed && draggedApp != null) {
                                controller.groupIntoPinnedSlot(
                                    draggedApp = draggedApp,
                                    fromPinnedSlot = origin.slotIndex,
                                    targetSlot = target.slotIndex,
                                )
                            } else {
                                controller.moveOrSwapPinned(origin.slotIndex, target.slotIndex)
                            }
                        }

                        is PanelDropTarget.PinnedSlot -> {
                            controller.moveOrSwapPinned(origin.slotIndex, target.slotIndex)
                        }

                        is PanelDropTarget.DrawerGroupCandidate -> {
                            val drawerTarget = uiState.drawerItems.getOrNull(target.drawerIndex)
                            if (target.armed && draggedApp != null && drawerTarget != null) {
                                controller.groupIntoDrawerItem(
                                    draggedApp = draggedApp,
                                    fromPinnedSlot = origin.slotIndex,
                                    targetItem = drawerTarget,
                                )
                            } else {
                                controller.unpinSlot(origin.slotIndex)
                            }
                        }

                        is PanelDropTarget.DrawerSlot -> {
                            controller.unpinSlotToDrawerIndex(origin.slotIndex, target.drawerIndex)
                        }

                        PanelDropTarget.UnpinToDrawer -> {
                            controller.unpinSlot(origin.slotIndex)
                        }

                        PanelDropTarget.None -> Unit
                    }
                }
            }

            is DragOrigin.Drawer -> {
                if (openGroup != null && draggedApp != null) {
                    controller.insertAppIntoGroup(
                        groupId = openGroup.id,
                        appKey = draggedApp.key,
                        fromPinnedSlot = null,
                        insertIndex = session.groupDropIndex,
                    )
                } else {
                    when (val target = session.panelTarget) {
                        is PanelDropTarget.PinnedGroupCandidate -> {
                            if (target.armed && draggedApp != null) {
                                controller.groupIntoPinnedSlot(
                                    draggedApp = draggedApp,
                                    fromPinnedSlot = null,
                                    targetSlot = target.slotIndex,
                                )
                            } else {
                                controller.pinDrawerItemToSlot(session.item, target.slotIndex)
                            }
                        }

                        is PanelDropTarget.PinnedSlot -> {
                            controller.pinDrawerItemToSlot(session.item, target.slotIndex)
                        }

                        is PanelDropTarget.DrawerSlot -> {
                            val draggedGroup = session.item as? Item.Group
                            if (draggedGroup != null) {
                                controller.moveDrawerGroup(draggedGroup.id, target.drawerIndex)
                            }
                        }

                        is PanelDropTarget.DrawerGroupCandidate -> {
                            val drawerTarget = uiState.drawerItems.getOrNull(target.drawerIndex)
                            if (target.armed && draggedApp != null && drawerTarget != null) {
                                controller.groupIntoDrawerItem(
                                    draggedApp = draggedApp,
                                    fromPinnedSlot = null,
                                    targetItem = drawerTarget,
                                )
                            }
                        }

                        PanelDropTarget.UnpinToDrawer,
                        PanelDropTarget.None,
                        -> Unit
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
                    when (val target = session.panelTarget) {
                        is PanelDropTarget.PinnedGroupCandidate -> {
                            if (target.armed) {
                                controller.moveAppFromGroupToPinnedGroup(
                                    sourceGroupId = origin.sourceGroupId,
                                    appKey = draggedApp.key,
                                    targetPinnedSlot = target.slotIndex,
                                )
                            } else {
                                controller.removeAppFromGroup(
                                    groupId = origin.sourceGroupId,
                                    appKey = draggedApp.key,
                                    targetPinnedSlot = target.slotIndex,
                                )
                            }
                        }

                        is PanelDropTarget.PinnedSlot -> {
                            controller.removeAppFromGroup(
                                groupId = origin.sourceGroupId,
                                appKey = draggedApp.key,
                                targetPinnedSlot = target.slotIndex,
                            )
                        }

                        is PanelDropTarget.DrawerGroupCandidate -> {
                            val drawerTarget = uiState.drawerItems.getOrNull(target.drawerIndex)
                            if (target.armed && drawerTarget != null) {
                                controller.moveAppFromGroupToDrawerGroup(
                                    sourceGroupId = origin.sourceGroupId,
                                    appKey = draggedApp.key,
                                    targetItem = drawerTarget,
                                )
                            } else {
                                controller.removeAppFromGroup(
                                    groupId = origin.sourceGroupId,
                                    appKey = draggedApp.key,
                                    targetPinnedSlot = null,
                                )
                            }
                        }

                        is PanelDropTarget.DrawerSlot,
                        PanelDropTarget.UnpinToDrawer,
                        PanelDropTarget.None,
                        -> {
                            controller.removeAppFromGroup(
                                groupId = origin.sourceGroupId,
                                appKey = draggedApp.key,
                                targetPinnedSlot = null,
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
        val appearance = uiState.appearance
        val panelColumns = appearance.gridColumns
        val iconSizeDp = appearance.iconSizeDp.dp
        val labelSizeSp = appearance.labelSizeSp.sp
        val dockLargeNoLabels = appearance.largeDockWithoutLabels
        val dockIconSizeDp = if (dockLargeNoLabels) {
            (iconSizeDp + 10.dp).coerceAtMost(72.dp)
        } else {
            iconSizeDp
        }
        val dockShowLabel = !dockLargeNoLabels
        val rowStepHeightDp = iconSizeDp + 44.dp
        val dockRowHeightDp = if (dockLargeNoLabels) dockIconSizeDp + 26.dp else rowStepHeightDp
        val closedContentHeightDp = dockRowHeightDp + 22.dp

        val statusBarTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val statusBarTopPx = with(density) { statusBarTopDp.toPx() }
        val navBarBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val navBarBottomPx = with(density) { navBarBottomDp.toPx() }
        val maxHeightPx = with(density) { maxHeight.toPx() }
        val maxWidthPx = with(density) { maxWidth.toPx() }

        val closedHeightPx = with(density) { closedContentHeightDp.toPx() } + navBarBottomPx

        // Leave breathing space at the top when Open, but expand all the way to the status bar
        // during Search mode so results have maximum room above the keyboard.
        val defaultOpenOffsetPx = maxOf(
            statusBarTopPx + with(density) { OPEN_TOP_MIN_CLEARANCE.toPx() },
            maxHeightPx * OPEN_TOP_HEIGHT_FRACTION,
        ).coerceAtMost((maxHeightPx - closedHeightPx).coerceAtLeast(0f))
        val targetOpenOffsetPx = if (uiState.isSearchActive && !isSettingsOpen) {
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

        // Half detent height tracks pinnedRows dynamically (only active when pinnedRows >= 2).
        val extraPinnedRows = (uiState.pinnedRows - 1).coerceAtLeast(0)
        val desiredHalfHeightPx = with(density) {
            (20.dp + 4.dp + dockRowHeightDp + (rowStepHeightDp * extraPinnedRows) + DIVIDER_HEIGHT + 8.dp).toPx()
        } + navBarBottomPx
        val halfOffsetPx = (maxHeightPx - desiredHalfHeightPx)
            .coerceIn(openOffsetPx + with(density) { 48.dp.toPx() }, closedOffsetPx)
        val enableHalfDetent = uiState.hasHalfDetent && (closedOffsetPx - halfOffsetPx) > with(density) { 40.dp.toPx() }
        val panelSheetHeightDp = with(density) { (maxHeightPx - openOffsetPx).toDp() }

        val anchors = remember(openOffsetPx, halfOffsetPx, closedOffsetPx, enableHalfDetent) {
            DraggableAnchors {
                PanelDetent.Open at openOffsetPx
                if (enableHalfDetent) {
                    PanelDetent.Half at halfOffsetPx
                }
                PanelDetent.Closed at closedOffsetPx
            }
        }

        val currentOffset = panelState.offset.takeIf { !it.isNaN() } ?: closedOffsetPx
        SideEffect {
            panelState.updateAnchors(anchors)
            openAnchorPx = openOffsetPx
            halfAnchorPx = halfOffsetPx
            closedAnchorPx = closedOffsetPx
            hasHalfAnchor = enableHalfDetent
            screenWidthPx = maxWidthPx
            currentPanelTopPx = currentOffset
        }

        val openProgress = if (closedOffsetPx > openOffsetPx) {
            ((closedOffsetPx - currentOffset) / (closedOffsetPx - openOffsetPx)).coerceIn(0f, 1f)
        } else {
            1f
        }

        val isPanelOpen = panelState.targetValue == PanelDetent.Open || openProgress > 0.7f

        // Visibility curves:
        // - Row 0 (dock): always visible.
        // - Pinned rows 1..N-1 + divider: fade in smoothly as panel leaves Closed toward Half.
        // - Alphabetical drawer below divider: hidden in Closed & Half (when Half enabled), fading in toward Open.
        val pinnedExtraAlpha = ((closedOffsetPx - currentOffset) / with(density) { 56.dp.toPx() })
            .coerceIn(0f, 1f)
        val dividerAlpha = ((closedOffsetPx - currentOffset) / with(density) { 44.dp.toPx() })
            .coerceIn(0f, 1f)
        val alphabeticalDrawerAlpha = if (enableHalfDetent) {
            ((halfOffsetPx - currentOffset) / with(density) { 72.dp.toPx() }).coerceIn(0f, 1f)
        } else {
            ((openProgress - 0.03f) / 0.15f).coerceIn(0f, 1f)
        }

        val showDesktopDropZone = dragSession != null &&
            !isDesktopDrag &&
            (openProgress > 0.15f) &&
            (uiState.openGroupRef == null || dragSession?.hideOriginGroupVisual == true)

        // Single unified progress driving dark scrim, desktop icon blur, and wallpaper blur in 1:1
        // sync, ramping from 0% at Closed (dock) to 100% at Open.
        val overlayProgress = maxOf(
            openProgress,
            if (showDesktopDropZone) 1f else 0f,
        ).coerceIn(0f, 1f)

        // Synchronously update window behind-blur radius on Android 12+ (API 31+) in lockstep with
        // the overlay scrim. Quantized in 4px steps so fast inertia flings never flood IPC while
        // respecting the user's configured blur strength.
        val maxWallpaperBlurPx = (appearance.overlayBlurDp * 3.55f).roundToInt().coerceIn(0, 108)
        val targetWallpaperBlurPx = when {
            maxWallpaperBlurPx <= 0 || overlayProgress <= 0.01f -> 0
            overlayProgress >= 0.99f -> maxWallpaperBlurPx
            else -> ((maxWallpaperBlurPx * overlayProgress) / 4f).roundToInt() * 4
        }
        var lastAppliedBlurPx by remember { mutableIntStateOf(-1) }
        val activity = context as? Activity
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && activity != null) {
            SideEffect {
                if (targetWallpaperBlurPx != lastAppliedBlurPx) {
                    lastAppliedBlurPx = targetWallpaperBlurPx
                    val window = activity.window
                    // Copy into a fresh LayoutParams instance so Window.setAttributes() sees the
                    // BLUR_BEHIND_RADIUS_CHANGED diff instead of comparing against itself.
                    val lp = WindowManager.LayoutParams().apply {
                        copyFrom(window.attributes)
                        blurBehindRadius = targetWallpaperBlurPx
                        if (targetWallpaperBlurPx > 0) {
                            flags = flags or
                                WindowManager.LayoutParams.FLAG_BLUR_BEHIND or
                                WindowManager.LayoutParams.FLAG_DIM_BEHIND
                            // SurfaceFlinger culls the behind-blur Dim Layer as invisible when its
                            // alpha is 0; a minimal non-zero dimAmount keeps the layer active while
                            // our Compose scrim controls the user's overlay color and opacity.
                            dimAmount = 0.01f
                        } else {
                            flags = flags and
                                WindowManager.LayoutParams.FLAG_BLUR_BEHIND.inv() and
                                WindowManager.LayoutParams.FLAG_DIM_BEHIND.inv()
                            dimAmount = 0f
                        }
                    }
                    window.attributes = lp
                    window.setBackgroundBlurRadius(targetWallpaperBlurPx)
                }
            }
            DisposableEffect(activity) {
                onDispose {
                    val window = activity.window
                    val lp = WindowManager.LayoutParams().apply {
                        copyFrom(window.attributes)
                        blurBehindRadius = 0
                        dimAmount = 0f
                        flags = flags and
                            WindowManager.LayoutParams.FLAG_BLUR_BEHIND.inv() and
                            WindowManager.LayoutParams.FLAG_DIM_BEHIND.inv()
                    }
                    window.attributes = lp
                    window.setBackgroundBlurRadius(0)
                }
            }
        }

        // Coordinate vertical scroll between the panel sheet and the active inner list/grid.
        val currentActiveTab by rememberUpdatedState(uiState.activeTab)
        val currentSettingsOpen by rememberUpdatedState(isSettingsOpen)
        val nestedScrollConnection = remember(
            panelState,
            gridState,
            widgetListState,
            settingsListState,
            openOffsetPx,
            halfOffsetPx,
            closedOffsetPx,
            enableHalfDetent,
        ) {
            fun isInnerScrollAtTop(): Boolean = when {
                currentSettingsOpen ->
                    settingsListState.firstVisibleItemIndex == 0 &&
                        settingsListState.firstVisibleItemScrollOffset == 0
                currentActiveTab == PanelTab.Widgets ->
                    widgetListState.firstVisibleItemIndex == 0 &&
                        widgetListState.firstVisibleItemScrollOffset == 0
                else ->
                    gridState.firstVisibleItemIndex == 0 &&
                        gridState.firstVisibleItemScrollOffset == 0
            }

            suspend fun settlePanelToDetent(offset: Float, velocityY: Float) {
                val targetDetent = resolveDetentForRelease(offset, velocityY)
                val targetOffset = panelState.anchors.positionOf(targetDetent)
                if (!targetOffset.isNaN()) {
                    val movingTowardTarget = (targetOffset - offset) * velocityY > 0f
                    val effectiveVelocity = if (movingTowardTarget) {
                        velocityY.coerceIn(-4500f, 4500f)
                    } else {
                        0f
                    }
                    val token = ++panelAnimToken
                    targetOverlayDetent = targetDetent
                    try {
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
                    } finally {
                        if (panelAnimToken == token) {
                            targetOverlayDetent = null
                        }
                    }
                }
            }

            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    // Only direct finger drags may pull the panel; residual list fling inertia
                    // (NestedScrollSource.SideEffect) stops cleanly at the top of the list.
                    if (dragSession != null || source != NestedScrollSource.UserInput) {
                        return Offset.Zero
                    }
                    val deltaY = available.y
                    val offset = panelState.offset.takeIf { !it.isNaN() } ?: closedOffsetPx
                    val listAtTop = isInnerScrollAtTop()

                    return when {
                        deltaY < 0f && offset > openOffsetPx + 0.5f -> {
                            panelAnimJob?.cancel()
                            panelAnimJob = null
                            targetOverlayDetent = null
                            val consumed = panelState.dispatchRawDelta(deltaY)
                            Offset(0f, consumed)
                        }
                        deltaY > 0f && listAtTop && offset < closedOffsetPx - 0.5f -> {
                            panelAnimJob?.cancel()
                            panelAnimJob = null
                            targetOverlayDetent = null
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
                    if (dragSession != null || source != NestedScrollSource.UserInput) {
                        return Offset.Zero
                    }
                    if (available.y > 0f) {
                        val delta = panelState.dispatchRawDelta(available.y)
                        return Offset(0f, delta)
                    }
                    return Offset.Zero
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    if (dragSession != null) return Velocity.Zero
                    val offset = panelState.offset.takeIf { !it.isNaN() } ?: closedOffsetPx
                    val listAtTop = isInnerScrollAtTop()
                    val panelMovedBetweenAnchors = !PanelSnapPhysics.isRestingAtAnchor(
                        offsetPx = offset,
                        openOffsetPx = openOffsetPx,
                        halfOffsetPx = halfOffsetPx,
                        closedOffsetPx = closedOffsetPx,
                        hasHalfDetent = enableHalfDetent,
                    )
                    val shouldSettlePanel =
                        panelMovedBetweenAnchors ||
                            (available.y < 0f && offset > openOffsetPx + 0.5f) ||
                            (available.y > 0f && listAtTop && offset < closedOffsetPx - 0.5f)

                    if (shouldSettlePanel) {
                        settlePanelToDetent(offset, available.y)
                        return available
                    }
                    return Velocity.Zero
                }

                override suspend fun onPostFling(
                    consumed: Velocity,
                    available: Velocity,
                ): Velocity {
                    if (dragSession != null) return Velocity.Zero
                    val offset = panelState.offset.takeIf { !it.isNaN() } ?: return Velocity.Zero
                    val settled = PanelSnapPhysics.isRestingAtAnchor(
                        offsetPx = offset,
                        openOffsetPx = openOffsetPx,
                        halfOffsetPx = halfOffsetPx,
                        closedOffsetPx = closedOffsetPx,
                        hasHalfDetent = enableHalfDetent,
                    )
                    if (!settled) {
                        settlePanelToDetent(offset, available.y)
                        return available
                    }
                    return Velocity.Zero
                }
            }
        }

        // Layer 1 + 2: Persistent background container holding a single never-unmounting vertical
        // anchoredDraggable so fast inertia flings never cancel mid-animation.
        val canPullDownNotifications by rememberUpdatedState(
            dragSession == null &&
                appContextMenu == null &&
                desktopContextMenu == null &&
                uiState.openGroupRef == null &&
                resizingWidgetId == null &&
                panelState.currentValue == PanelDetent.Closed &&
                openProgress < 0.02f,
        )
        val doomusColors = LocalDoomusColors.current
        val overlayAlpha = (appearance.overlayAlpha * overlayProgress) +
            (if (showDesktopDropZone) 0.08f else 0f)
        val overlayBgColor = Color(appearance.overlayBgColor)
        val isLightOverlay = overlayBgColor.luminance() > 0.5f && appearance.overlayAlpha >= 0.25f
        val overlayTextColor = Color(appearance.overlayTextColor).copy(alpha = 0.92f)
        val overlayBlurRadius = appearance.overlayBlurDp.dp * overlayProgress
        val effectivePanelDetent = targetOverlayDetent ?: panelState.currentValue
        val isPanelExpanded = effectivePanelDetent != PanelDetent.Closed

        Box(
            modifier = Modifier
                .fillMaxSize()
                .draggable(
                    state = backgroundDragState,
                    orientation = Orientation.Vertical,
                    enabled = dragSession == null &&
                        appContextMenu == null &&
                        desktopContextMenu == null &&
                        uiState.openGroupRef == null &&
                        resizingWidgetId == null,
                    startDragImmediately = false,
                    onDragStarted = {
                        panelAnimJob?.cancel()
                        panelAnimJob = null
                        targetOverlayDetent = null
                    },
                    onDragStopped = { velocity ->
                        settlePanelAfterDrag(velocity)
                    },
                ),
        ) {
            DesktopWorkspace(
                pagerState = pagerState,
                pageCount = pageCount,
                desktopItems = uiState.desktopItems,
                desktopGrid = uiState.desktopGrid,
                iconSize = iconSizeDp,
                labelSize = labelSizeSp,
                largeGroupsWithoutLabels = appearance.largeGroupsWithoutLabels,
                appsByKey = uiState.appsByKey,
                notificationCounts = uiState.notificationCounts,
                showNotificationDots = uiState.general.showNotificationDots,
                iconCache = iconCache,
                cacheVersion = cacheVersion,
                widgetHostController = widgetHostController,
                resizingWidgetId = resizingWidgetId,
                dragSession = dragSession,
                isPanelInteractive = isPanelExpanded,
                widgetVisibilityAlpha = (1f - openProgress).coerceIn(0f, 1f),
                isContextMenuOpen = desktopContextMenu != null,
                hiddenDesktopGroupIndex = (uiState.openGroupRef as? OpenGroupRef.DesktopGroup)?.desktopIndex
                    ?.takeIf { dragSession?.hideOriginGroupVisual != true },
                onDesktopRowsMeasured = controller::setDesktopRows,
                onGridBoundsChanged = { desktopGridBounds = it },
                onRemoveZoneBoundsChanged = { removeZoneBounds = it },
                onEmptyDesktopTap = {
                    if (uiState.general.tapDesktopToOpenHalf &&
                        enableHalfDetent &&
                        !isPanelExpanded &&
                        dragSession == null &&
                        appContextMenu == null &&
                        desktopContextMenu == null &&
                        uiState.openGroupRef == null &&
                        resizingWidgetId == null
                    ) {
                        animatePanelTo(PanelDetent.Half, tapPanelSnapSpec)
                    }
                },
                onEmptyDesktopLongPress = { rootPos ->
                    if (dragSession == null && !isPanelExpanded && openProgress < 0.05f) {
                        desktopContextMenu = DesktopContextMenuState(anchorRoot = rootPos)
                    }
                },
                onAppClick = ::launchWithFeedback,
                onGroupClick = { desktopIndex, anchorCenter ->
                    openGroupAnchorRoot = anchorCenter
                    controller.openDesktopGroup(desktopIndex)
                },
                onStartDesktopDrag = { desktopIndex, item, widthCells, heightCells, pointerRoot ->
                    resizingWidgetId = null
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
                onStartDesktopWidgetDrag = { desktopIndex, appWidgetId, label, widthCells, heightCells, pointerRoot ->
                    resizingWidgetId = null
                    val (preview, full) = computeDesktopPreview(
                        pointerRoot = pointerRoot,
                        widthCells = widthCells,
                        heightCells = heightCells,
                        excludeIndex = desktopIndex,
                    )
                    dragSession = DragSession(
                        item = Item.Group("widget-$appWidgetId", label, emptyList()),
                        origin = DragOrigin.Desktop(
                            desktopIndex = desktopIndex,
                            widthCells = widthCells,
                            heightCells = heightCells,
                            appWidgetId = appWidgetId,
                            label = label,
                        ),
                        pointerRoot = pointerRoot,
                        desktopPreviewPlacement = preview,
                        desktopPageFull = full,
                    )
                },
                onDragMove = ::updateDragPointer,
                onDragMoveAbsolute = ::updateDragPointerToRoot,
                onDragEnd = ::finishDrag,
                onWidgetDragEnd = { appWidgetId, movedBeyondSlop ->
                    if (!movedBeyondSlop) {
                        dragSession = null
                        resizingWidgetId = appWidgetId
                    } else {
                        finishDrag()
                    }
                },
                onDragCancel = { dragSession = null },
                onResizeWidget = controller::resizeDesktopWidget,
                onConfigureWidget = { appWidgetId ->
                    onRequestConfigureWidget(appWidgetId, ::showWidgetErrorSnackbar)
                },
                onRemoveWidget = { appWidgetId ->
                    resizingWidgetId = null
                    controller.removeDesktopWidgetById(appWidgetId)
                },
                onDismissWidgetResize = { resizingWidgetId = null },
                modifier = Modifier
                    .fillMaxSize()
                    .blur(radius = overlayBlurRadius)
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
                        bottom = closedContentHeightDp + navBarBottomDp,
                    ),
            )

            // Always-mounted visual scrim tied 1:1 to overlayProgress and user appearance color/opacity.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(overlayBgColor.copy(alpha = overlayAlpha)),
            )

            // Tap-to-close hit target whenever the panel is open or in the intermediate (Half) detent.
            if (dragSession == null &&
                uiState.openGroupRef == null &&
                isPanelExpanded
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                animatePanelTo(PanelDetent.Closed, tapPanelSnapSpec)
                            },
                        ),
                )
            }
        }

        // Top space above the open drawer: either "Move to Desktop" cue during drag, or the
        // fixed top action bar (pure fade-in, no vertical shift):
        // Left: [ Hamburger/Back ] [ Widgets ]   |   Right: [ Work Profile ] [ Search ]
        val topSpaceHeightDp = with(density) {
            (currentOffset - statusBarTopPx).coerceAtLeast(0f).toDp()
        }
        val fixedTopSpaceDp = with(density) {
            (defaultOpenOffsetPx - statusBarTopPx).coerceAtLeast(0f).toDp()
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
                    color = overlayTextColor,
                )
            }
        } else if (
            !uiState.isSearchActive &&
            dragSession == null &&
            uiState.openGroupRef == null &&
            fixedTopSpaceDp > 40.dp &&
            openProgress > 0.6f
        ) {
            val topBarAlpha = ((openProgress - 0.6f) / 0.35f).coerceIn(0f, 1f)
            val menuDesc = stringResource(
                if (isSettingsOpen) R.string.settings_close_description
                else R.string.settings_open_description,
            )
            val widgetsDesc = stringResource(R.string.tab_widgets)
            val workDesc = stringResource(R.string.toggle_work_profile)
            val searchDesc = stringResource(R.string.tab_search)
            val widgetsActive = !isSettingsOpen && uiState.activeTab == PanelTab.Widgets
            val workActive = !isSettingsOpen &&
                uiState.activeTab == PanelTab.Apps &&
                uiState.activeProfile == AppProfileFilter.Work

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = statusBarTopDp, start = 16.dp, end = 16.dp)
                    .height(fixedTopSpaceDp)
                    .alpha(topBarAlpha),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Left: Hamburger/Back + Widgets
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TopBarActionButton(
                        active = isSettingsOpen,
                        lightSurface = isLightOverlay,
                        contentDescription = menuDesc,
                        onClick = {
                            appContextMenu = null
                            contextMenuFingerDown = false
                            isSettingsOpen = !isSettingsOpen
                        },
                    ) {
                        SettingsGearIcon(
                            isSettingsOpen = isSettingsOpen,
                            color = overlayTextColor,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    TopBarActionButton(
                        active = widgetsActive,
                        lightSurface = isLightOverlay,
                        contentDescription = widgetsDesc,
                        onClick = {
                            appContextMenu = null
                            contextMenuFingerDown = false
                            if (isSettingsOpen) {
                                isSettingsOpen = false
                                controller.selectTab(PanelTab.Widgets)
                            } else {
                                val nextTab = if (uiState.activeTab == PanelTab.Widgets) {
                                    PanelTab.Apps
                                } else {
                                    PanelTab.Widgets
                                }
                                controller.selectTab(nextTab)
                            }
                        },
                    ) {
                        WidgetsGridIcon(
                            color = if (widgetsActive) MaterialTheme.colorScheme.primary
                            else overlayTextColor,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }

                // Right: Work profile (if present) + Search
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (uiState.hasWorkProfile) {
                        TopBarActionButton(
                            active = workActive,
                            lightSurface = isLightOverlay,
                            contentDescription = workDesc,
                            onClick = {
                                appContextMenu = null
                                contextMenuFingerDown = false
                                isSettingsOpen = false
                                controller.toggleWorkProfile()
                            },
                        ) {
                            WorkProfileBriefcaseIcon(
                                color = if (workActive) MaterialTheme.colorScheme.primary
                                else overlayTextColor,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }

                    TopBarActionButton(
                        active = false,
                        lightSurface = isLightOverlay,
                        contentDescription = searchDesc,
                        onClick = {
                            appContextMenu = null
                            contextMenuFingerDown = false
                            isSettingsOpen = false
                            controller.openSearch()
                        },
                    ) {
                        SearchMagnifierIcon(
                            color = overlayTextColor,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
        }

        // Layer 3: Unified panel sheet; slides horizontally into Settings (including bottom bar).
        val panelBgColor = Color(appearance.panelBgColor)
        val panelBgAlpha = (appearance.panelAlpha * (0.88f + 0.12f * openProgress)).coerceIn(0.10f, 1f)
        val isDesktopAppDrag = isDesktopDrag && dragSession?.isWidgetDrag == false
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(panelSheetHeightDp)
                .offset { IntOffset(0, currentOffset.roundToInt()) }
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(panelBgColor.copy(alpha = panelBgAlpha))
                .nestedScroll(nestedScrollConnection)
                .draggable(
                    state = panelSheetDragState,
                    orientation = Orientation.Vertical,
                    enabled = dragSession == null && appContextMenu == null && !isResizingDivider,
                    startDragImmediately = false,
                    onDragStarted = {
                        panelAnimJob?.cancel()
                        panelAnimJob = null
                        targetOverlayDetent = null
                    },
                    onDragStopped = { velocity ->
                        settlePanelAfterDrag(velocity)
                    },
                )
                .padding(bottom = navBarBottomDp),
        ) {
            // Drag handle pill (shared across main drawer and Settings slide)
            val handleDescription = stringResource(R.string.drag_handle_description)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = dragSession == null) {
                        val next = when (effectivePanelDetent) {
                            PanelDetent.Closed -> PanelDetent.Open
                            PanelDetent.Half -> PanelDetent.Open
                            PanelDetent.Open -> PanelDetent.Closed
                        }
                        animatePanelTo(next, tapPanelSnapSpec)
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
                        .background(doomusColors.handle),
                )
            }

            AnimatedContent(
                targetState = isSettingsOpen,
                transitionSpec = {
                    val slideSpec = spring<IntOffset>(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = 380f,
                    )
                    if (targetState) {
                        // Entering Settings: slide in from right, push drawer out to left
                        (slideInHorizontally(animationSpec = slideSpec) { it } + fadeIn()) togetherWith
                            (slideOutHorizontally(animationSpec = slideSpec) { -it } + fadeOut())
                    } else {
                        // Returning to Drawer: slide drawer in from left, push Settings out to right
                        (slideInHorizontally(animationSpec = slideSpec) { -it } + fadeIn()) togetherWith
                            (slideOutHorizontally(animationSpec = slideSpec) { it } + fadeOut())
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                label = "drawerSettingsSlide",
            ) { showSettings ->
                if (showSettings) {
                    SettingsPanel(
                        section = settingsSection,
                        general = uiState.general,
                        appearance = appearance,
                        iconPackManager = iconPackManager,
                        listState = settingsListState,
                        onSelectSection = { settingsSection = it },
                        onUpdateGeneral = controller::updateGeneralSettings,
                        onUpdateAppearance = controller::updateAppearance,
                        onResetAppearance = controller::resetAppearance,
                        onExportBackup = onRequestExportBackup,
                        onImportBackup = onRequestImportBackup,
                        onClose = { isSettingsOpen = false },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {

            val isDraggingFromWidgetPicker =
                dragSession?.origin is DragOrigin.WidgetPickerToDesktop
            when {
                (isPanelOpen || isDraggingFromWidgetPicker) && uiState.activeTab == PanelTab.Widgets -> {
                    WidgetPicker(
                        widgetHostController = widgetHostController,
                        appsByKey = uiState.appsByKey,
                        desktopGrid = uiState.desktopGrid,
                        iconCache = iconCache,
                        cacheVersion = cacheVersion,
                        isDraggingWidget = isDraggingFromWidgetPicker,
                        listState = widgetListState,
                        onTapWidget = { widgetItem ->
                            val targetPlacement = DesktopOperations.findPlacementAcrossPages(
                                items = uiState.desktopItems,
                                preferredPage = pagerState.currentPage,
                                widthCells = widgetItem.defaultWidthCells,
                                heightCells = widgetItem.defaultHeightCells,
                                grid = uiState.desktopGrid,
                            )
                            pendingScrollToPage = targetPlacement.page
                            scope.launch {
                                panelState.animateTo(PanelDetent.Closed, panelSnapSpec)
                            }
                            onRequestAddWidget(
                                widgetItem.providerInfo,
                                targetPlacement,
                                ::showWidgetErrorSnackbar,
                            )
                        },
                        onStartWidgetDrag = { widgetItem, rootPos ->
                            val (preview, full) = computeDesktopPreview(
                                pointerRoot = rootPos,
                                widthCells = widgetItem.defaultWidthCells,
                                heightCells = widgetItem.defaultHeightCells,
                                excludeIndex = null,
                            )
                            dragSession = DragSession(
                                item = Item.Group(
                                    id = "picker-${widgetItem.stableId}",
                                    name = widgetItem.label,
                                    apps = emptyList(),
                                ),
                                origin = DragOrigin.WidgetPickerToDesktop(
                                    providerInfo = widgetItem.providerInfo,
                                    label = widgetItem.label,
                                    widthCells = widgetItem.defaultWidthCells,
                                    heightCells = widgetItem.defaultHeightCells,
                                ),
                                pointerRoot = rootPos,
                                desktopPreviewPlacement = preview,
                                desktopPageFull = full,
                                edgeFlipDirection = resolveEdgeDirection(rootPos.x),
                            )
                            scope.launch {
                                panelState.animateTo(PanelDetent.Closed, panelSnapSpec)
                            }
                        },
                        onDragMoveAbsolute = ::updateDragPointerToRoot,
                        onDragEnd = ::finishDrag,
                        onDragCancel = { dragSession = null },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .alpha(if (isDraggingFromWidgetPicker && !isPanelOpen) 0f else 1f),
                    )
                }

                isPanelOpen && (uiState.isSearchActive || uiState.searchQuery.isNotBlank()) -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .imePadding(),
                    ) {
                        DrawerSearchBar(
                            isSearchActive = uiState.isSearchActive,
                            onSearchQueryChange = controller::setSearchQuery,
                            onCloseSearch = controller::closeSearch,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                        )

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
                                columns = GridCells.Fixed(panelColumns),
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
                                    var searchTileBounds by remember { mutableStateOf(Rect.Zero) }
                                    PanelItemTile(
                                        item = Item.App(app.key),
                                        appsByKey = uiState.appsByKey,
                                        iconCache = iconCache,
                                        cacheVersion = cacheVersion,
                                        isBeingDragged = false,
                                        isReorderTarget = false,
                                        isGroupArmed = false,
                                        hasNotification = uiState.hasNotification(Item.App(app.key)),
                                        iconSize = iconSizeDp,
                                        labelSize = labelSizeSp,
                                        modifier = Modifier
                                            .onGloballyPositioned { coords ->
                                                searchTileBounds = coords.boundsInRoot()
                                            }
                                            .combinedClickable(
                                                onClick = { launchWithFeedback(app.key) },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    appContextMenu = AppContextMenuState(
                                                        key = app.key,
                                                        label = app.label,
                                                        anchorCenterX = searchTileBounds.center.x,
                                                        anchorTopY = searchTileBounds.top,
                                                        anchorBottomY = searchTileBounds.bottom,
                                                        location = AppMenuLocation.Search,
                                                    )
                                                    contextMenuFingerDown = false
                                                },
                                            ),
                                    )
                                }
                            }
                        }
                    }
                }

                else -> {
                    // Single unified grid:
                    // 1) Pinned manual-order zone (with empty slots; row 0 = Dock; all rows = Half)
                    // 2) Draggable horizontal divider (resizes pinnedRows 1..4)
                    // 3) Alphabetical drawer (all remaining apps + drawer groups)
                    //
                    // Long-press drag is hosted on this persistent LazyVerticalGrid container (not
                    // individual tiles) so auto-scrolling the initiating tile off-screen never
                    // disposes the pointerInput scope or cancels the drag.
                    val isDraggingInPanel = dragSession != null && !isDesktopDrag
                    val panelTarget = dragSession?.panelTarget ?: PanelDropTarget.None
                    val isDraggingPinnedInPanel = isDraggingInPanel &&
                        dragSession?.origin is DragOrigin.Pinned &&
                        alphabeticalDrawerAlpha > 0.2f
                    val isHoveringDrawerToUnpin = isDraggingPinnedInPanel && (
                        panelTarget == PanelDropTarget.UnpinToDrawer ||
                            panelTarget is PanelDropTarget.DrawerSlot ||
                            (panelTarget is PanelDropTarget.DrawerGroupCandidate && !panelTarget.armed)
                        )
                    val unpinDrawerHighlight by animateFloatAsState(
                        targetValue = when {
                            isHoveringDrawerToUnpin -> 1f
                            isDraggingPinnedInPanel -> 0.32f
                            else -> 0f
                        },
                        animationSpec = tween(durationMillis = 160),
                        label = "unpinDrawerHighlight",
                    )
                    val unpinHighlightAccent = MaterialTheme.colorScheme.primary
                    val currentPinnedExtraAlpha by rememberUpdatedState(pinnedExtraAlpha)
                    val currentAlphabeticalAlpha by rememberUpdatedState(alphabeticalDrawerAlpha)
                    val currentPanelColumns by rememberUpdatedState(panelColumns)

                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(panelColumns),
                        userScrollEnabled = dragSession == null &&
                            (appContextMenu == null || contextMenuFingerDown) &&
                            !isResizingDivider &&
                            openProgress > 0.25f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .drawBehind {
                                if (unpinDrawerHighlight > 0.01f &&
                                    panelGridBounds != Rect.Zero &&
                                    dividerCenterYPx > 0f
                                ) {
                                    val horizontalInset = 6.dp.toPx()
                                    val topOffset = if (gridState.firstVisibleItemIndex > uiState.pinnedSlots.size) {
                                        4.dp.toPx()
                                    } else {
                                        (dividerCenterYPx - panelGridBounds.top + 10.dp.toPx())
                                            .coerceIn(0f, size.height)
                                    }
                                    val boxHeight = (size.height - topOffset - 6.dp.toPx()).coerceAtLeast(0f)
                                    val boxWidth = (size.width - horizontalInset * 2f).coerceAtLeast(0f)
                                    if (boxWidth > 0f && boxHeight > 0f) {
                                        val corner = CornerRadius(20.dp.toPx(), 20.dp.toPx())
                                        drawRoundRect(
                                            color = unpinHighlightAccent.copy(alpha = 0.14f * unpinDrawerHighlight),
                                            topLeft = Offset(horizontalInset, topOffset),
                                            size = Size(boxWidth, boxHeight),
                                            cornerRadius = corner,
                                        )
                                        drawRoundRect(
                                            color = unpinHighlightAccent.copy(alpha = 0.58f * unpinDrawerHighlight),
                                            topLeft = Offset(horizontalInset, topOffset),
                                            size = Size(boxWidth, boxHeight),
                                            cornerRadius = corner,
                                            style = Stroke(width = 1.5.dp.toPx()),
                                        )
                                    }
                                }
                            }
                            .onGloballyPositioned { coords ->
                                panelGridCoords = coords
                                panelGridBounds = coords.boundsInRoot()
                            }
                            .pointerInput(Unit) {
                                var activeGridDrag = false
                                var pendingDrag: DragSession? = null
                                var pendingAccumulated = Offset.Zero
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { localOffset ->
                                        val rootPos = Offset(
                                            x = panelGridBounds.left + localOffset.x,
                                            y = panelGridBounds.top + localOffset.y,
                                        )
                                        val hitPinned = pinnedCellBounds.values.firstOrNull {
                                            it.contains(rootPos.x, rootPos.y)
                                        }
                                        if (hitPinned != null) {
                                            val slotIdx = hitPinned.index
                                            val slotInteractive =
                                                slotIdx < currentPanelColumns || currentPinnedExtraAlpha > 0.2f
                                            val slotItem = uiState.pinnedSlots.getOrNull(slotIdx)
                                            if (slotInteractive && slotItem != null) {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                val session = DragSession(
                                                    item = slotItem,
                                                    origin = DragOrigin.Pinned(slotIdx),
                                                    pointerRoot = rootPos,
                                                    panelTarget = PanelDropTarget.PinnedSlot(slotIdx),
                                                )
                                                if (slotItem is Item.App) {
                                                    pendingDrag = session
                                                    pendingAccumulated = Offset.Zero
                                                    activeGridDrag = false
                                                    val appLabel = uiState.appsByKey[slotItem.key]?.label
                                                        ?: slotItem.key.packageName
                                                    appContextMenu = AppContextMenuState(
                                                        key = slotItem.key,
                                                        label = appLabel,
                                                        anchorCenterX = (hitPinned.left + hitPinned.right) / 2f,
                                                        anchorTopY = hitPinned.top,
                                                        anchorBottomY = hitPinned.bottom,
                                                        location = AppMenuLocation.Pinned,
                                                        pinnedSlotIndex = slotIdx,
                                                    )
                                                    contextMenuFingerDown = true
                                                } else {
                                                    appContextMenu = null
                                                    contextMenuFingerDown = false
                                                    pendingDrag = null
                                                    activeGridDrag = true
                                                    dragSession = session
                                                }
                                                return@detectDragGesturesAfterLongPress
                                            }
                                        }

                                        val hitDrawer = drawerCellBounds.values.firstOrNull {
                                            it.contains(rootPos.x, rootPos.y)
                                        }
                                        if (hitDrawer != null && currentAlphabeticalAlpha > 0.2f) {
                                            val drawerItem = uiState.drawerItems.getOrNull(hitDrawer.index)
                                            if (drawerItem != null) {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                val session = DragSession(
                                                    item = drawerItem,
                                                    origin = DragOrigin.Drawer(itemStableKey(drawerItem)),
                                                    pointerRoot = rootPos,
                                                )
                                                if (drawerItem is Item.App) {
                                                    pendingDrag = session
                                                    pendingAccumulated = Offset.Zero
                                                    activeGridDrag = false
                                                    val appLabel = uiState.appsByKey[drawerItem.key]?.label
                                                        ?: drawerItem.key.packageName
                                                    appContextMenu = AppContextMenuState(
                                                        key = drawerItem.key,
                                                        label = appLabel,
                                                        anchorCenterX = (hitDrawer.left + hitDrawer.right) / 2f,
                                                        anchorTopY = hitDrawer.top,
                                                        anchorBottomY = hitDrawer.bottom,
                                                        location = AppMenuLocation.Drawer,
                                                    )
                                                    contextMenuFingerDown = true
                                                } else {
                                                    appContextMenu = null
                                                    contextMenuFingerDown = false
                                                    pendingDrag = null
                                                    activeGridDrag = true
                                                    dragSession = session
                                                }
                                                return@detectDragGesturesAfterLongPress
                                            }
                                        }
                                        pendingDrag = null
                                        activeGridDrag = false
                                    },
                                    onDrag = { change, dragAmount ->
                                        val queued = pendingDrag
                                        val coords = panelGridCoords
                                        val liveRootPos = if (coords != null && coords.isAttached) {
                                            coords.localToRoot(change.position)
                                        } else {
                                            null
                                        }
                                        if (queued != null) {
                                            change.consume()
                                            pendingAccumulated += dragAmount
                                            if (pendingAccumulated.getDistance() >= contextMenuDragPromotePx) {
                                                appContextMenu = null
                                                contextMenuFingerDown = false
                                                dragSession = queued
                                                pendingDrag = null
                                                activeGridDrag = true
                                                val delta = pendingAccumulated
                                                pendingAccumulated = Offset.Zero
                                                if (liveRootPos != null) {
                                                    updateDragPointerToRoot(liveRootPos)
                                                } else {
                                                    updateDragPointer(delta)
                                                }
                                            }
                                            return@detectDragGesturesAfterLongPress
                                        }
                                        if (!activeGridDrag) return@detectDragGesturesAfterLongPress
                                        change.consume()
                                        if (liveRootPos != null) {
                                            updateDragPointerToRoot(liveRootPos)
                                        } else {
                                            updateDragPointer(dragAmount)
                                        }
                                    },
                                    onDragEnd = {
                                        if (pendingDrag != null) {
                                            pendingDrag = null
                                            pendingAccumulated = Offset.Zero
                                            contextMenuFingerDown = false
                                        } else if (activeGridDrag) {
                                            activeGridDrag = false
                                            finishDrag()
                                        }
                                    },
                                    onDragCancel = {
                                        if (pendingDrag != null) {
                                            pendingDrag = null
                                            pendingAccumulated = Offset.Zero
                                            contextMenuFingerDown = false
                                        }
                                        if (activeGridDrag) {
                                            activeGridDrag = false
                                            dragSession = null
                                        }
                                    },
                                )
                            },
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = 4.dp,
                            bottom = 16.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        // Section 1: Pinned slots (row 0 = Dock, rows 0..pinnedRows-1 = Half)
                        itemsIndexed(
                            items = uiState.pinnedSlots,
                            key = { slotIndex, _ -> "pinned-slot-$slotIndex" },
                        ) { slotIndex, slotItem ->
                            val isDockRow = slotIndex < panelColumns
                            val slotAlpha = if (isDockRow) 1f else pinnedExtraAlpha
                            val slotInteractive = isDockRow || pinnedExtraAlpha > 0.2f

                            DisposableEffect(slotIndex) {
                                onDispose { pinnedCellBounds.remove(slotIndex) }
                            }

                            val slotAcceptsDropVisual = isDraggingInPanel ||
                                (isDockRow && isDesktopAppDrag)
                            val isDropTarget = slotAcceptsDropVisual && (
                                (panelTarget is PanelDropTarget.PinnedSlot && panelTarget.slotIndex == slotIndex) ||
                                    (panelTarget is PanelDropTarget.PinnedGroupCandidate &&
                                        panelTarget.slotIndex == slotIndex &&
                                        !panelTarget.armed)
                                )
                            val isGroupArmed = slotAcceptsDropVisual &&
                                panelTarget is PanelDropTarget.PinnedGroupCandidate &&
                                panelTarget.slotIndex == slotIndex &&
                                panelTarget.armed

                            val tileIconSize = if (isDockRow) dockIconSizeDp else iconSizeDp
                            val tileShowLabel = if (isDockRow) dockShowLabel else true

                            if (slotItem == null) {
                                EmptyPinnedSlotTile(
                                    isDragging = slotAcceptsDropVisual,
                                    isDropTarget = isDropTarget,
                                    showSubtleOutline = false,
                                    showLabel = tileShowLabel,
                                    iconSize = tileIconSize,
                                    labelSize = labelSizeSp,
                                    modifier = Modifier
                                        .alpha(slotAlpha)
                                        .onGloballyPositioned { coords ->
                                            val rect = coords.boundsInRoot()
                                            pinnedCellBounds[slotIndex] = CellBounds(
                                                index = slotIndex,
                                                left = rect.left,
                                                top = rect.top,
                                                right = rect.right,
                                                bottom = rect.bottom,
                                            )
                                        },
                                )
                            } else {
                                val isDragged = when (val origin = dragSession?.origin) {
                                    is DragOrigin.Pinned -> origin.slotIndex == slotIndex
                                    is DragOrigin.PanelToDesktop -> origin.sourcePinnedSlot == slotIndex
                                    else -> false
                                }

                                val isOpenGroupOrigin = slotItem is Item.Group &&
                                    uiState.openGroupId == slotItem.id &&
                                    dragSession?.hideOriginGroupVisual != true
                                PanelItemTile(
                                    item = slotItem,
                                    appsByKey = uiState.appsByKey,
                                    iconCache = iconCache,
                                    cacheVersion = cacheVersion,
                                    isBeingDragged = isDragged,
                                    isReorderTarget = !isDragged && isDropTarget,
                                    isGroupArmed = isGroupArmed,
                                    showLabel = tileShowLabel,
                                    largeGroupsWithoutLabels = appearance.largeGroupsWithoutLabels,
                                    hasNotification = uiState.hasNotification(slotItem),
                                    iconSize = tileIconSize,
                                    labelSize = labelSizeSp,
                                    modifier = Modifier
                                        .alpha(if (isOpenGroupOrigin) 0f else slotAlpha)
                                        .onGloballyPositioned { coords ->
                                            val rect = coords.boundsInRoot()
                                            pinnedCellBounds[slotIndex] = CellBounds(
                                                index = slotIndex,
                                                left = rect.left,
                                                top = rect.top,
                                                right = rect.right,
                                                bottom = rect.bottom,
                                            )
                                        }
                                        .clickable(
                                            enabled = dragSession == null &&
                                                appContextMenu == null &&
                                                slotInteractive,
                                        ) {
                                            if (dragSession != null || appContextMenu != null) return@clickable
                                            when (slotItem) {
                                                is Item.App -> launchWithFeedback(slotItem.key)
                                                is Item.Group -> {
                                                    val cell = pinnedCellBounds[slotIndex]
                                                    openGroupAnchorRoot = cell?.let {
                                                        Offset((it.left + it.right) / 2f, (it.top + it.bottom) / 2f)
                                                    }
                                                    controller.openGroup(slotItem.id)
                                                }
                                            }
                                        },
                                )
                            }
                        }

                        // Section 2: Hold-to-charge draggable horizontal divider (resizes pinnedRows 1..4)
                        item(
                            key = "pinned-divider",
                            span = { GridItemSpan(panelColumns) },
                        ) {
                            DraggablePinnedDivider(
                                pinnedRows = uiState.pinnedRows,
                                rowStepHeight = rowStepHeightDp,
                                enabled = dragSession == null && openProgress > 0.25f,
                                highlightUnpin = isHoveringDrawerToUnpin,
                                onResizeRows = controller::setPinnedRows,
                                onResizingChanged = { isResizingDivider = it },
                                onCenterYChanged = { dividerCenterYPx = it },
                                modifier = Modifier.alpha(dividerAlpha),
                            )
                        }

                        // Section 3: Alphabetical drawer below the divider
                        if (uiState.drawerItems.isEmpty() && uiState.pinnedSlots.all { it == null }) {
                            item(
                                key = "empty-apps",
                                span = { GridItemSpan(panelColumns) },
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 48.dp)
                                        .alpha(alphabeticalDrawerAlpha),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(R.string.no_apps_found),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        } else {
                            itemsIndexed(
                                items = uiState.drawerItems,
                                key = { _, item -> "drawer:${itemStableKey(item)}" },
                            ) { drawerIndex, item ->
                                val stableKey = itemStableKey(item)
                                val drawerInteractive = alphabeticalDrawerAlpha > 0.2f
                                val isDragged = when (val origin = dragSession?.origin) {
                                    is DragOrigin.Drawer -> origin.itemKey == stableKey
                                    is DragOrigin.PanelToDesktop -> origin.sourceDrawerKey == stableKey
                                    else -> false
                                }
                                val isReorderTarget = isDraggingInPanel &&
                                    !isDragged &&
                                    panelTarget is PanelDropTarget.DrawerSlot &&
                                    panelTarget.drawerIndex == drawerIndex
                                val isGroupArmed = isDraggingInPanel &&
                                    panelTarget is PanelDropTarget.DrawerGroupCandidate &&
                                    panelTarget.drawerIndex == drawerIndex &&
                                    panelTarget.armed

                                DisposableEffect(drawerIndex) {
                                    onDispose { drawerCellBounds.remove(drawerIndex) }
                                }

                                val isOpenGroupOrigin = item is Item.Group &&
                                    uiState.openGroupId == item.id &&
                                    dragSession?.hideOriginGroupVisual != true
                                PanelItemTile(
                                    item = item,
                                    appsByKey = uiState.appsByKey,
                                    iconCache = iconCache,
                                    cacheVersion = cacheVersion,
                                    isBeingDragged = isDragged,
                                    isReorderTarget = isReorderTarget,
                                    isGroupArmed = isGroupArmed,
                                    showLabel = true,
                                    largeGroupsWithoutLabels = appearance.largeGroupsWithoutLabels,
                                    hasNotification = uiState.hasNotification(item),
                                    iconSize = iconSizeDp,
                                    labelSize = labelSizeSp,
                                    modifier = Modifier
                                        .alpha(if (isOpenGroupOrigin) 0f else alphabeticalDrawerAlpha)
                                        .onGloballyPositioned { coords ->
                                            val rect = coords.boundsInRoot()
                                            drawerCellBounds[drawerIndex] = CellBounds(
                                                index = drawerIndex,
                                                left = rect.left,
                                                top = rect.top,
                                                right = rect.right,
                                                bottom = rect.bottom,
                                            )
                                        }
                                        .clickable(
                                            enabled = dragSession == null &&
                                                appContextMenu == null &&
                                                drawerInteractive,
                                        ) {
                                            if (dragSession != null || appContextMenu != null) return@clickable
                                            when (item) {
                                                is Item.App -> launchWithFeedback(item.key)
                                                is Item.Group -> {
                                                    val cell = drawerCellBounds[drawerIndex]
                                                    openGroupAnchorRoot = cell?.let {
                                                        Offset((it.left + it.right) / 2f, (it.top + it.bottom) / 2f)
                                                    }
                                                    controller.openGroup(item.id)
                                                }
                                            }
                                        },
                                )
                            }
                        }
                    }
                }
            }
                    }
                }
            }
        }

        // Layer 4: Open group overlay anchored directly over the tapped/hovered group icon.
        val openGroup = uiState.openGroup
        if (openGroup != null) {
            val isOpenGroupInDock = uiState.openGroupRef is OpenGroupRef.PanelGroup &&
                uiState.pinnedSlots
                    .take(panelColumns)
                    .any { it is Item.Group && it.id == openGroup.id }
            val showOpenGroupName = !appearance.largeGroupsWithoutLabels &&
                !(appearance.largeDockWithoutLabels && isOpenGroupInDock)
            val anchorGroupIconSize = when {
                isOpenGroupInDock && appearance.largeDockWithoutLabels -> dockIconSizeDp
                appearance.largeGroupsWithoutLabels -> (iconSizeDp + 14.dp).coerceAtMost(76.dp)
                else -> iconSizeDp
            }
            GroupOverlay(
                group = openGroup,
                appsByKey = uiState.appsByKey,
                iconCache = iconCache,
                cacheVersion = cacheVersion,
                dragSession = dragSession,
                anchorCenterRoot = openGroupAnchorRoot,
                anchorIconSize = anchorGroupIconSize,
                editable = uiState.isOpenGroupEditable,
                showGroupName = showOpenGroupName,
                iconSize = iconSizeDp,
                labelSize = labelSizeSp,
                notificationCounts = uiState.notificationCounts,
                showNotificationDots = uiState.general.showNotificationDots,
                onCardBoundsChanged = { groupCardBounds = it },
                onCellBoundsChanged = { idx, bounds -> groupCellBounds[idx] = bounds },
                onCellBoundsRemoved = { idx -> groupCellBounds.remove(idx) },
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

        // Layer 4b: App contextual menu anchored above/below the long-pressed app icon.
        val menuState = appContextMenu
        if (menuState != null) {
            AppContextMenuOverlay(
                state = menuState,
                isFingerDown = contextMenuFingerDown,
                canPinToDock = controller.firstFreePinnedSlot() != null,
                iconCache = iconCache,
                cacheVersion = cacheVersion,
                canUninstallProvider = controller::canUninstall,
                loadShortcutsProvider = controller::loadAppShortcuts,
                onShortcutClick = { shortcut ->
                    if (!controller.launchAppShortcut(shortcut)) {
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                context.getString(R.string.launch_error, shortcut.label),
                            )
                        }
                    }
                },
                onAppInfoClick = controller::openAppInfo,
                onChangeIconClick = if (iconPackManager != null) {
                    { key ->
                        iconPickerTarget = key to menuState.label
                    }
                } else {
                    null
                },
                onPinToDockClick = { key -> controller.pinToFirstFreeSlot(Item.App(key)) },
                onUnpinClick = controller::unpinSlot,
                onAddToDesktopClick = { key ->
                    val targetPlacement = DesktopOperations.findPlacementAcrossPages(
                        items = uiState.desktopItems,
                        preferredPage = pagerState.currentPage,
                        widthCells = 1,
                        heightCells = 1,
                        grid = uiState.desktopGrid,
                    )
                    pendingScrollToPage = targetPlacement.page
                    controller.addDesktopShortcut(Item.App(key), targetPlacement)
                    scope.launch { panelState.animateTo(PanelDetent.Closed, panelSnapSpec) }
                },
                onUninstallClick = controller::uninstallApp,
                onDismiss = {
                    appContextMenu = null
                    contextMenuFingerDown = false
                },
            )
        }

        // Layer 4b2: Per-app icon picker dialog opened from the app context menu.
        val activeIconPicker = iconPickerTarget
        if (activeIconPicker != null && iconPackManager != null) {
            val (pickerKey, pickerLabel) = activeIconPicker
            AppIconPickerDialog(
                appKey = pickerKey,
                appLabel = pickerLabel,
                currentSpec = uiState.customIcons[pickerKey.storageKey()],
                accentColorArgb = uiState.appearance.accentColor.toInt(),
                iconPackManager = iconPackManager,
                onSelectIcon = { spec ->
                    controller.setCustomIcon(pickerKey, spec)
                    iconPickerTarget = null
                },
                onDismiss = { iconPickerTarget = null },
            )
        }

        // Layer 4c: Desktop contextual menu on empty-space long-press (Add widget, Change wallpaper).
        val desktopMenu = desktopContextMenu
        if (desktopMenu != null) {
            DesktopContextMenuOverlay(
                state = desktopMenu,
                onAddWidgetClick = {
                    isSettingsOpen = false
                    controller.selectTab(PanelTab.Widgets)
                    scope.launch { panelState.animateTo(PanelDetent.Open, panelSnapSpec) }
                },
                onChangeWallpaperClick = {
                    if (!WallpaperPickerHelper.openWallpaperPicker(context)) {
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                context.getString(R.string.desktop_menu_wallpaper_error),
                            )
                        }
                    }
                },
                onDismiss = { desktopContextMenu = null },
            )
        }

        // Layer 5: Root-level floating preview of the currently dragged item.
        val activeDrag = dragSession
        if (activeDrag != null) {
            val halfPreviewPx = with(density) { 42.dp.toPx() }
            if (activeDrag.isWidgetDrag) {
                FloatingWidgetDragPreview(
                    label = activeDrag.widgetDragLabel
                        ?: stringResource(R.string.widgets_placeholder_title),
                    widthCells = activeDrag.widthCells,
                    heightCells = activeDrag.heightCells,
                    modifier = Modifier.offset {
                        IntOffset(
                            x = (activeDrag.pointerRoot.x - halfPreviewPx * 1.3f).roundToInt(),
                            y = (activeDrag.pointerRoot.y - halfPreviewPx * 1.1f).roundToInt(),
                        )
                    },
                )
            } else {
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
private fun DraggablePinnedDivider(
    pinnedRows: Int,
    rowStepHeight: Dp,
    enabled: Boolean,
    highlightUnpin: Boolean,
    onResizeRows: (Int) -> Unit,
    onResizingChanged: (Boolean) -> Unit,
    onCenterYChanged: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val stepPx = with(density) { rowStepHeight.toPx() }
    val currentRows by rememberUpdatedState(pinnedRows)
    val currentOnResizeRows by rememberUpdatedState(onResizeRows)
    val currentOnResizingChanged by rememberUpdatedState(onResizingChanged)
    var dividerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    var chargeProgress by remember { mutableFloatStateOf(0f) }
    var touchOriginFrac by remember { mutableFloatStateOf(0.5f) }
    var isDraggingDivider by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { currentOnResizingChanged(false) }
    }

    val doomusColors = LocalDoomusColors.current
    val accentColor = MaterialTheme.colorScheme.primary
    val baseLineColor = if (highlightUnpin) {
        accentColor.copy(alpha = 0.7f)
    } else {
        doomusColors.divider
    }
    val description = stringResource(R.string.divider_drag_description)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(DIVIDER_HEIGHT)
            .onGloballyPositioned { coords ->
                dividerCoords = coords
                val rect = coords.boundsInRoot()
                onCenterYChanged((rect.top + rect.bottom) / 2f)
            }
            .semantics { contentDescription = description }
            .pointerInput(enabled, stepPx) {
                if (!enabled) return@pointerInput
                val touchSlop = viewConfiguration.touchSlop
                coroutineScope {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val widthPx = size.width.toFloat().coerceAtLeast(1f)
                        touchOriginFrac = (down.position.x / widthPx).coerceIn(0f, 1f)
                        chargeProgress = 0f

                        var unlocked = false
                        var accumulatedY = 0f
                        var lastRootY = dividerCoords?.takeIf { it.isAttached }
                            ?.localToRoot(down.position)?.y ?: down.position.y

                        val chargeJob: Job = launch {
                            val startMs = SystemClock.uptimeMillis()
                            while (true) {
                                val elapsed = (SystemClock.uptimeMillis() - startMs)
                                    .coerceAtLeast(0L)
                                val frac = (elapsed.toFloat() / DIVIDER_CHARGE_DURATION_MS)
                                    .coerceIn(0f, 1f)
                                chargeProgress = frac
                                if (frac >= 1f) {
                                    unlocked = true
                                    isDraggingDivider = true
                                    currentOnResizingChanged(true)
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    break
                                }
                                delay(16L)
                            }
                        }

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: break
                                if (!change.pressed) break

                                val coords = dividerCoords
                                val rootPos = if (coords != null && coords.isAttached) {
                                    coords.localToRoot(change.position)
                                } else {
                                    change.position
                                }

                                if (!unlocked) {
                                    val moved = hypot(
                                        change.position.x - down.position.x,
                                        change.position.y - down.position.y,
                                    )
                                    if (moved > touchSlop) {
                                        // User is scrolling the drawer; cancel divider charge cleanly.
                                        break
                                    }
                                    lastRootY = rootPos.y
                                } else {
                                    change.consume()
                                    val dy = rootPos.y - lastRootY
                                    lastRootY = rootPos.y
                                    accumulatedY += dy
                                    val rowDelta = (accumulatedY / stepPx).toInt()
                                    if (rowDelta != 0) {
                                        val nextRows = (currentRows + rowDelta).coerceIn(
                                            LauncherLayout.MIN_PINNED_ROWS,
                                            LauncherLayout.MAX_PINNED_ROWS,
                                        )
                                        if (nextRows != currentRows) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            currentOnResizeRows(nextRows)
                                        }
                                        accumulatedY -= rowDelta * stepPx
                                    }
                                }
                            }
                        } finally {
                            chargeJob.cancel()
                            chargeProgress = 0f
                            if (isDraggingDivider) {
                                isDraggingDivider = false
                                currentOnResizingChanged(false)
                            }
                        }
                    }
                }
            }
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp),
        ) {
            val midY = size.height / 2f
            val baseStroke = 1.dp.toPx()
            drawLine(
                color = baseLineColor,
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = baseStroke,
                cap = StrokeCap.Round,
            )

            val fill = if (isDraggingDivider) 1f else chargeProgress
            if (fill > 0.005f) {
                val originX = size.width * touchOriginFrac
                val leftX = originX * (1f - fill)
                val rightX = originX + (size.width - originX) * fill
                val activeStroke = if (isDraggingDivider) 2.5.dp.toPx() else 2.dp.toPx()
                drawLine(
                    color = accentColor,
                    start = Offset(leftX, midY),
                    end = Offset(rightX, midY),
                    strokeWidth = activeStroke,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

@Composable
private fun TopBarActionButton(
    active: Boolean,
    lightSurface: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val inactiveBg = if (lightSurface) Color(0x99FFFFFF) else Color(0x28FFFFFF)
    val inactiveBorder = if (lightSurface) Color(0x240F172A) else Color(0x33FFFFFF)
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(
                if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                else inactiveBg,
            )
            .border(
                width = 1.dp,
                color = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                else inactiveBorder,
                shape = CircleShape,
            )
            .clickable(onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun DrawerSearchBar(
    isSearchActive: Boolean,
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

    Row(
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(LocalDoomusColors.current.searchBarBg)
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SearchMagnifierIcon(
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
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
private fun WorkProfileBriefcaseIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.12f
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        val bodyTop = size.height * 0.30f
        val bodyHeight = size.height * 0.56f
        val bodyLeft = size.width * 0.10f
        val bodyWidth = size.width * 0.80f

        drawRoundRect(
            color = color,
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodyWidth, bodyHeight),
            cornerRadius = CornerRadius(size.minDimension * 0.14f, size.minDimension * 0.14f),
            style = stroke,
        )
        // Top handle
        val handleLeft = size.width * 0.34f
        val handleWidth = size.width * 0.32f
        val handleTop = size.height * 0.14f
        drawRoundRect(
            color = color,
            topLeft = Offset(handleLeft, handleTop),
            size = Size(handleWidth, bodyTop - handleTop),
            cornerRadius = CornerRadius(size.minDimension * 0.08f, size.minDimension * 0.08f),
            style = stroke,
        )
        // Center clasp line
        val claspY = bodyTop + bodyHeight * 0.42f
        drawLine(
            color = color,
            start = Offset(bodyLeft + strokeWidth * 0.5f, claspY),
            end = Offset(bodyLeft + bodyWidth - strokeWidth * 0.5f, claspY),
            strokeWidth = strokeWidth * 0.85f,
            cap = StrokeCap.Round,
        )
    }
}
