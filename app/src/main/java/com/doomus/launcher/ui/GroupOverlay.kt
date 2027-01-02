package com.doomus.launcher.ui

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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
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
import com.doomus.launcher.model.GroupPopupPositioning
import com.doomus.launcher.model.Item
import com.doomus.launcher.model.PackageUserKey
import com.doomus.launcher.ui.theme.LocalDoomusColors

@Composable
fun GroupOverlay(
    group: Item.Group,
    appsByKey: Map<ComponentKey, AppInfo>,
    iconCache: IconCache<ImageBitmap>,
    cacheVersion: Long,
    dragSession: DragSession?,
    anchorCenterRoot: Offset? = null,
    editable: Boolean = true,
    iconSize: Dp = 50.dp,
    labelSize: TextUnit = 11.sp,
    notificationCounts: Map<PackageUserKey, Int> = emptyMap(),
    showNotificationDots: Boolean = true,
    onCardBoundsChanged: (Rect) -> Unit,
    onCellBoundsChanged: (Int, CellBounds) -> Unit,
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

    val localCellBounds = remember { mutableStateMapOf<Int, CellBounds>() }
    val gridState = rememberLazyGridState()
    var gridBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    var cardSize by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current
    val showTrailingDropSlot = editable &&
        !hiddenForDetach &&
        dragSession != null &&
        dragSession.item is Item.App &&
        dragSession.origin !is DragOrigin.Group

    LaunchedEffect(showTrailingDropSlot, group.id) {
        if (showTrailingDropSlot) {
            gridState.animateScrollToItem(group.apps.size)
        }
    }

    LaunchedEffect(group.id, editable) {
        if (!editable) return@LaunchedEffect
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
            .background(Color(0x66000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    if (currentDragSession == null) {
                        if (currentEditable) {
                            currentOnRenameGroup(nameFieldState.text.toString())
                        }
                        onDismiss()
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

        Column(
            modifier = Modifier
                .offset { IntOffset(popupOffset.x, popupOffset.y) }
                .widthIn(min = 240.dp, max = 312.dp)
                .onSizeChanged { cardSize = it }
                .graphicsLayer { alpha = if (cardSize == IntSize.Zero) 0f else 1f },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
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

            // Rounded folder box containing strictly the group's icons.
            val doomusColors = LocalDoomusColors.current
            Box(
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
                    .padding(16.dp),
            ) {
                // Host long-press drag on the persistent grid container so dragging an app out of
                // the group card (or across grid recompositions) never cancels the pointer stream.
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    state = gridState,
                    userScrollEnabled = dragSession == null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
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
                    contentPadding = PaddingValues(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    itemsIndexed(
                        items = group.apps,
                        key = { _, key -> "${key.userSerial}/${key.packageName}/${key.className}" },
                    ) { index, appKey ->
                        val label = appsByKey[appKey]?.label ?: appKey.packageName
                        val isDraggedFromHere =
                            (dragSession?.origin as? DragOrigin.Group)?.let {
                                it.groupId == group.id && it.appIndex == index
                            } == true
                        val isDropTarget = dragSession != null && dragSession.groupDropIndex == index

                        DisposableEffect(index) {
                            onDispose { localCellBounds.remove(index) }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onGloballyPositioned { coords ->
                                    val rect = coords.boundsInRoot()
                                    val bounds = CellBounds(
                                        index = index,
                                        left = rect.left,
                                        top = rect.top,
                                        right = rect.right,
                                        bottom = rect.bottom,
                                    )
                                    localCellBounds[index] = bounds
                                    onCellBoundsChanged(index, bounds)
                                }
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isDropTarget) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                    } else {
                                        Color.Transparent
                                    },
                                )
                                .graphicsLayer { alpha = if (isDraggedFromHere) 0.25f else 1f }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = {
                                        if (currentDragSession == null) {
                                            onAppClick(appKey)
                                        }
                                    },
                                )
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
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
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = labelSize),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }

                    if (showTrailingDropSlot) {
                        item(key = "trailing_drop_slot") {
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
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (isTrailingActive) {
                                            accentColor.copy(alpha = 0.16f)
                                        } else {
                                            Color.Transparent
                                        },
                                    )
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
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
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = labelSize),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
