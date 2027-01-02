package com.doomus.launcher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.doomus.launcher.R
import com.doomus.launcher.data.IconCache
import com.doomus.launcher.model.AppInfo
import com.doomus.launcher.model.CellBounds
import com.doomus.launcher.model.ComponentKey
import com.doomus.launcher.model.GroupGridLayout
import com.doomus.launcher.model.GroupPopupPositioning
import com.doomus.launcher.model.Item
import com.doomus.launcher.model.PackageUserKey
import com.doomus.launcher.ui.theme.LocalDoomusColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val GROUP_EDGE_FLIP_DELAY_MS = 380L

@Composable
fun GroupOverlay(
    group: Item.Group,
    appsByKey: Map<ComponentKey, AppInfo>,
    iconCache: IconCache<ImageBitmap>,
    cacheVersion: Long,
    dragSession: DragSession?,
    anchorCenterRoot: Offset? = null,
    editable: Boolean = true,
    showGroupName: Boolean = true,
    iconSize: Dp = 50.dp,
    labelSize: TextUnit = 11.sp,
    notificationCounts: Map<PackageUserKey, Int> = emptyMap(),
    showNotificationDots: Boolean = true,
    onCardBoundsChanged: (Rect) -> Unit,
    onCellBoundsChanged: (Int, CellBounds) -> Unit,
    onCellBoundsRemoved: (Int) -> Unit = {},
    onAppClick: (ComponentKey) -> Unit,
    onRenameGroup: (String) -> Unit,
    onDismiss: () -> Unit,
    onStartGroupAppDrag: (appIndex: Int, appKey: ComponentKey, pointerRoot: Offset) -> Unit,
    onDragMove: (delta: Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hiddenForDetach = dragSession?.hideOriginGroupVisual == true
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val currentDragSession by rememberUpdatedState(dragSession)
    val currentGroup by rememberUpdatedState(group)
    val currentEditable by rememberUpdatedState(editable)
    val currentOnStartGroupAppDrag by rememberUpdatedState(onStartGroupAppDrag)
    val currentOnDragMove by rememberUpdatedState(onDragMove)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)
    val currentOnRenameGroup by rememberUpdatedState(onRenameGroup)
    val nameFieldState = rememberTextFieldState(initialText = group.name)

    val localCellBounds = remember(group.id) { mutableStateMapOf<Int, CellBounds>() }
    var gridBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    var cardSize by remember(group.id) { mutableStateOf(IntSize.Zero) }
    val openAnim = remember(group.id) { Animatable(0f) }
    var isClosing by remember(group.id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    fun dismissAnimated() {
        if (isClosing) return
        isClosing = true
        if (currentEditable && showGroupName) {
            currentOnRenameGroup(nameFieldState.text.toString())
        }
        scope.launch {
            openAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
            )
            onDismiss()
        }
    }

    val showTrailingDropSlot = editable &&
        !hiddenForDetach &&
        dragSession != null &&
        dragSession.item is Item.App &&
        dragSession.origin !is DragOrigin.Group

    val totalSlots = group.apps.size + if (showTrailingDropSlot) 1 else 0
    val gridSpec = GroupGridLayout.compute(totalSlots)
    val pagerState = rememberPagerState(initialPage = 0) { gridSpec.pageCount }

    // Smooth spring expansion directly from the small group icon once exact card size is known.
    LaunchedEffect(group.id, cardSize != IntSize.Zero) {
        if (cardSize != IntSize.Zero && !isClosing && openAnim.value == 0f) {
            openAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = 460f,
                ),
            )
        }
    }

    // Auto-scroll to the last page when dragging an external app into a multi-page group so the
    // trailing "+" drop slot is immediately visible.
    LaunchedEffect(showTrailingDropSlot, group.id, gridSpec.pageCount) {
        if (showTrailingDropSlot && gridSpec.pageCount > 1) {
            pagerState.animateScrollToPage(gridSpec.pageCount - 1)
        }
    }

    // Keep hit-test bounds scoped strictly to the active page so hidden pages never intercept drags.
    LaunchedEffect(pagerState.currentPage, totalSlots) {
        val activeRange = GroupGridLayout.pageSlotRange(totalSlots, pagerState.currentPage)
        val stale = localCellBounds.keys.filter { it !in activeRange }
        for (idx in stale) {
            localCellBounds.remove(idx)
            onCellBoundsRemoved(idx)
        }
    }

    // Auto-flip group pages while dragging near the left/right edges of a multi-page folder card.
    val edgeMarginPx = with(density) { 32.dp.toPx() }
    val pointerX = dragSession?.pointerRoot?.x
    val groupEdgeDir = when {
        dragSession == null || hiddenForDetach || gridSpec.pageCount <= 1 ||
            gridBoundsInRoot == Rect.Zero || pointerX == null -> 0
        pointerX < gridBoundsInRoot.left + edgeMarginPx && pagerState.currentPage > 0 -> -1
        pointerX > gridBoundsInRoot.right - edgeMarginPx &&
            pagerState.currentPage < gridSpec.pageCount - 1 -> 1
        else -> 0
    }
    LaunchedEffect(groupEdgeDir, gridSpec.pageCount) {
        if (groupEdgeDir == 0) return@LaunchedEffect
        while (true) {
            delay(GROUP_EDGE_FLIP_DELAY_MS)
            val nextPage = pagerState.currentPage + groupEdgeDir
            if (nextPage !in 0 until gridSpec.pageCount) return@LaunchedEffect
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            pagerState.animateScrollToPage(nextPage)
        }
    }

    LaunchedEffect(group.id, editable, showGroupName) {
        if (!editable || !showGroupName) return@LaunchedEffect
        snapshotFlow { nameFieldState.text.toString() }.collect { text ->
            currentOnRenameGroup(text)
        }
    }

    // Keep modifier structure constant regardless of dragSession so starting a drag inside the
    // group card never mutates parent pointer nodes or cancels the active gesture.
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = if (hiddenForDetach) 0f else 1f }
            .background(Color(0x66000000).copy(alpha = 0.40f * openAnim.value.coerceIn(0f, 1f)))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    if (currentDragSession == null) {
                        dismissAnimated()
                    }
                },
            ),
    ) {
        val screenWidthPx = with(density) { maxWidth.toPx() }
        val screenHeightPx = with(density) { maxHeight.toPx() }
        val topInsetPx = with(density) {
            WindowInsets.statusBars.asPaddingValues().calculateTopPadding().toPx()
        }
        val bottomInsetPx = with(density) {
            WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().toPx()
        }
        val marginPx = with(density) { 16.dp.toPx() }

        val cellGapH = 8.dp
        val cellGapV = 10.dp
        val cardPadding = 16.dp
        val cellWidth = (iconSize + 32.dp).coerceIn(76.dp, 96.dp)
        val cellHeight = iconSize + 38.dp
        val targetCardWidth = (
            cellWidth * gridSpec.columns +
                cellGapH * (gridSpec.columns - 1) +
                cardPadding * 2
            ).coerceAtMost(maxWidth - 32.dp)

        val popupOffset = GroupPopupPositioning.computeTopLeft(
            anchorCenterX = anchorCenterRoot?.x,
            anchorCenterY = anchorCenterRoot?.y,
            popupWidthPx = cardSize.width.toFloat(),
            popupHeightPx = cardSize.height.toFloat(),
            screenWidthPx = screenWidthPx,
            screenHeightPx = screenHeightPx,
            topInsetPx = topInsetPx,
            bottomInsetPx = bottomInsetPx,
            marginPx = marginPx,
        )

        val iconSizePx = with(density) { iconSize.toPx() }
        val startScale = if (cardSize.width > 0) {
            (iconSizePx / cardSize.width.toFloat()).coerceIn(0.20f, 0.45f)
        } else {
            0.25f
        }
        val startTx = if (anchorCenterRoot != null && cardSize.width > 0) {
            anchorCenterRoot.x - (popupOffset.x + cardSize.width / 2f)
        } else {
            0f
        }
        val startTy = if (anchorCenterRoot != null && cardSize.height > 0) {
            anchorCenterRoot.y - (popupOffset.y + cardSize.height / 2f)
        } else {
            0f
        }

        Column(
            modifier = Modifier
                .offset { IntOffset(popupOffset.x, popupOffset.y) }
                .width(targetCardWidth)
                .onSizeChanged { cardSize = it }
                .graphicsLayer {
                    val t = openAnim.value
                    val clamped = t.coerceIn(0f, 1f)
                    alpha = if (cardSize == IntSize.Zero) 0f else (clamped * 2.4f).coerceIn(0f, 1f)
                    val scale = startScale + (1f - startScale) * t
                    scaleX = scale
                    scaleY = scale
                    translationX = startTx * (1f - t)
                    translationY = startTy * (1f - t)
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (showGroupName) {
                if (editable) {
                    BasicTextField(
                        state = nameFieldState,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        textStyle = MaterialTheme.typography.titleMedium.copy(
                            color = Color.White,
                            textAlign = TextAlign.Center,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        onKeyboardAction = {
                            currentOnRenameGroup(nameFieldState.text.toString())
                            focusManager.clearFocus()
                        },
                        decorator = { innerTextField ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (nameFieldState.text.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.group_name_placeholder),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White.copy(alpha = 0.45f),
                                    )
                                }
                                innerTextField()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                } else if (group.name.isNotBlank()) {
                    Text(
                        text = group.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }

            // Rounded folder box containing strictly the group's icons (synchronous non-lazy grid
            // inside HorizontalPager so card frame and all icons draw together on frame 1).
            val doomusColors = LocalDoomusColors.current
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { coords ->
                        onCardBoundsChanged(coords.boundsInRoot())
                    }
                    .clip(RoundedCornerShape(26.dp))
                    .background(doomusColors.popupBg)
                    .border(1.dp, doomusColors.popupBorder, RoundedCornerShape(26.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .padding(cardPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { coords ->
                            gridBoundsInRoot = coords.boundsInRoot()
                        }
                        .pointerInput(group.id, editable) {
                            if (!editable) return@pointerInput
                            var activeDrag = false
                            detectDragGesturesAfterLongPress(
                                onDragStart = { localOffset ->
                                    val rootPos = Offset(
                                        x = gridBoundsInRoot.left + localOffset.x,
                                        y = gridBoundsInRoot.top + localOffset.y,
                                    )
                                    val hit = localCellBounds.values.firstOrNull {
                                        it.contains(rootPos.x, rootPos.y)
                                    }
                                    val appKey = hit?.let { currentGroup.apps.getOrNull(it.index) }
                                    if (hit != null && appKey != null) {
                                        activeDrag = true
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        currentOnStartGroupAppDrag(hit.index, appKey, rootPos)
                                    } else {
                                        activeDrag = false
                                    }
                                },
                                onDrag = { change, dragAmount ->
                                    if (!activeDrag) return@detectDragGesturesAfterLongPress
                                    change.consume()
                                    currentOnDragMove(dragAmount)
                                },
                                onDragEnd = {
                                    if (activeDrag) {
                                        activeDrag = false
                                        currentOnDragEnd()
                                    }
                                },
                                onDragCancel = {
                                    if (activeDrag) {
                                        activeDrag = false
                                        currentOnDragCancel()
                                    }
                                },
                            )
                        },
                ) {
                    HorizontalPager(
                        state = pagerState,
                        userScrollEnabled = dragSession == null && gridSpec.pageCount > 1,
                        beyondViewportPageCount = 1,
                        modifier = Modifier.fillMaxWidth(),
                    ) { pageIndex ->
                        val isActivePage = pageIndex == pagerState.currentPage
                        val pageStart = pageIndex * gridSpec.pageCapacity

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(cellGapV),
                        ) {
                            for (row in 0 until gridSpec.rows) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(cellHeight),
                                    horizontalArrangement = Arrangement.spacedBy(cellGapH),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    for (col in 0 until gridSpec.columns) {
                                        val globalSlot = pageStart + row * gridSpec.columns + col
                                        when {
                                            globalSlot < group.apps.size -> {
                                                val appKey = group.apps[globalSlot]
                                                val label = appsByKey[appKey]?.label ?: appKey.packageName
                                                val isDraggedFromHere =
                                                    (dragSession?.origin as? DragOrigin.Group)?.let {
                                                        it.groupId == group.id && it.appIndex == globalSlot
                                                    } == true
                                                val isDropTarget = dragSession != null &&
                                                    dragSession.groupDropIndex == globalSlot

                                                DisposableEffect(globalSlot, isActivePage) {
                                                    onDispose {
                                                        if (isActivePage) {
                                                            localCellBounds.remove(globalSlot)
                                                            onCellBoundsRemoved(globalSlot)
                                                        }
                                                    }
                                                }

                                                Column(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(cellHeight)
                                                        .onGloballyPositioned { coords ->
                                                            if (!isActivePage) return@onGloballyPositioned
                                                            val rect = coords.boundsInRoot()
                                                            val bounds = CellBounds(
                                                                index = globalSlot,
                                                                left = rect.left,
                                                                top = rect.top,
                                                                right = rect.right,
                                                                bottom = rect.bottom,
                                                            )
                                                            localCellBounds[globalSlot] = bounds
                                                            onCellBoundsChanged(globalSlot, bounds)
                                                        }
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(
                                                            if (isDropTarget) {
                                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                                            } else {
                                                                Color.Transparent
                                                            },
                                                        )
                                                        .graphicsLayer {
                                                            alpha = if (isDraggedFromHere) 0.25f else 1f
                                                        }
                                                        .clickable(
                                                            interactionSource = remember {
                                                                MutableInteractionSource()
                                                            },
                                                            indication = null,
                                                            onClick = {
                                                                if (currentDragSession == null) {
                                                                    onAppClick(appKey)
                                                                }
                                                            },
                                                        )
                                                        .padding(vertical = 4.dp, horizontal = 4.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.Center,
                                                ) {
                                                    val hasBadge = showNotificationDots &&
                                                        (notificationCounts[PackageUserKey(appKey.packageName, appKey.userSerial)] ?: 0) > 0
                                                    Box(contentAlignment = Alignment.Center) {
                                                        CachedAppIcon(
                                                            key = appKey,
                                                            contentDescription = label,
                                                            iconCache = iconCache,
                                                            cacheVersion = cacheVersion,
                                                            size = iconSize,
                                                        )
                                                        if (hasBadge && !isDraggedFromHere) {
                                                            NotificationDot(
                                                                modifier = Modifier
                                                                    .align(Alignment.TopEnd)
                                                                    .offset(x = 2.dp, y = (-2).dp),
                                                            )
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.height(6.dp))
                                                    Text(
                                                        text = label,
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontSize = labelSize,
                                                        ),
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        textAlign = TextAlign.Center,
                                                    )
                                                }
                                            }

                                            showTrailingDropSlot && globalSlot == group.apps.size -> {
                                                val isTrailingActive = dragSession?.groupDropIndex == null ||
                                                    dragSession.groupDropIndex == group.apps.size
                                                val accentColor = MaterialTheme.colorScheme.primary
                                                val slotColor = if (isTrailingActive) {
                                                    accentColor
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.42f)
                                                }
                                                Column(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(cellHeight)
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(
                                                            if (isTrailingActive) {
                                                                accentColor.copy(alpha = 0.16f)
                                                            } else {
                                                                Color.Transparent
                                                            },
                                                        )
                                                        .padding(vertical = 4.dp, horizontal = 4.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.Center,
                                                ) {
                                                    Box(
                                                        modifier = Modifier.size(iconSize),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                                            val strokePx = 1.6.dp.toPx()
                                                            val cornerPx = 14.dp.toPx()
                                                            drawRoundRect(
                                                                color = slotColor,
                                                                cornerRadius = CornerRadius(cornerPx, cornerPx),
                                                                style = Stroke(
                                                                    width = strokePx,
                                                                    pathEffect = PathEffect.dashPathEffect(
                                                                        floatArrayOf(6.dp.toPx(), 4.dp.toPx()),
                                                                    ),
                                                                ),
                                                            )
                                                            val arm = size.minDimension * 0.20f
                                                            val cx = size.width / 2f
                                                            val cy = size.height / 2f
                                                            val plusStroke = 2.dp.toPx()
                                                            drawLine(
                                                                color = slotColor,
                                                                start = Offset(cx - arm, cy),
                                                                end = Offset(cx + arm, cy),
                                                                strokeWidth = plusStroke,
                                                                cap = StrokeCap.Round,
                                                            )
                                                            drawLine(
                                                                color = slotColor,
                                                                start = Offset(cx, cy - arm),
                                                                end = Offset(cx, cy + arm),
                                                                strokeWidth = plusStroke,
                                                                cap = StrokeCap.Round,
                                                            )
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.height(6.dp))
                                                    Text(
                                                        text = " ",
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontSize = labelSize,
                                                        ),
                                                        maxLines = 1,
                                                    )
                                                }
                                            }

                                            else -> {
                                                Spacer(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(cellHeight),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (gridSpec.pageCount > 1) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(gridSpec.pageCount) { page ->
                            val selected = page == pagerState.currentPage
                            Box(
                                modifier = Modifier
                                    .size(if (selected) 7.dp else 5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)
                                        },
                                    ),
                            )
                        }
                    }
                }
            }
        }
    }
}
