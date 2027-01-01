package com.doomus.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.doomus.launcher.R
import com.doomus.launcher.data.IconCache
import com.doomus.launcher.model.AppInfo
import com.doomus.launcher.model.CellBounds
import com.doomus.launcher.model.ComponentKey
import com.doomus.launcher.model.Item

@Composable
fun GroupOverlay(
    group: Item.Group,
    appsByKey: Map<ComponentKey, AppInfo>,
    iconCache: IconCache<ImageBitmap>,
    cacheVersion: Long,
    dragSession: DragSession?,
    editable: Boolean = true,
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
    val currentOnStartGroupAppDrag by rememberUpdatedState(onStartGroupAppDrag)
    val currentOnDragMove by rememberUpdatedState(onDragMove)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)
    val currentOnRenameGroup by rememberUpdatedState(onRenameGroup)
    val nameFieldState = rememberTextFieldState(initialText = group.name)

    LaunchedEffect(group.id, editable) {
        if (!editable) return@LaunchedEffect
        snapshotFlow { nameFieldState.text.toString() }.collect { text ->
            if (text.isNotBlank()) {
                currentOnRenameGroup(text)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = if (hiddenForDetach) 0f else 1f }
            .background(Color(0x88000000))
            .then(
                if (dragSession == null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            if (editable) {
                                currentOnRenameGroup(nameFieldState.text.toString())
                            }
                            onDismiss()
                        },
                    )
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .onGloballyPositioned { coords ->
                    onCardBoundsChanged(coords.boundsInRoot())
                }
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0xF01A1E28))
                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(28.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (editable) {
                    BasicTextField(
                        state = nameFieldState,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        textStyle = MaterialTheme.typography.titleMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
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
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0x22FFFFFF))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (nameFieldState.text.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.group_name_placeholder),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                innerTextField()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Text(
                        text = group.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                userScrollEnabled = dragSession == null,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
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
                    var tileBounds by remember { mutableStateOf(Rect.Zero) }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { coords ->
                                val rect = coords.boundsInRoot()
                                tileBounds = rect
                                onCellBoundsChanged(
                                    index,
                                    CellBounds(
                                        index = index,
                                        left = rect.left,
                                        top = rect.top,
                                        right = rect.right,
                                        bottom = rect.bottom,
                                    ),
                                )
                            }
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (isDropTarget) Color(0x3358A6FF) else Color.Transparent,
                            )
                            .graphicsLayer { alpha = if (isDraggedFromHere) 0.25f else 1f }
                            .clickable(enabled = dragSession == null) {
                                onAppClick(appKey)
                            }
                            .then(
                                if (editable) {
                                    Modifier.pointerInput(group.id, appKey, index) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = { localOffset ->
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                val rootPos = Offset(
                                                    x = tileBounds.left + localOffset.x,
                                                    y = tileBounds.top + localOffset.y,
                                                )
                                                currentOnStartGroupAppDrag(index, appKey, rootPos)
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                currentOnDragMove(dragAmount)
                                            },
                                            onDragEnd = { currentOnDragEnd() },
                                            onDragCancel = { currentOnDragCancel() },
                                        )
                                    }
                                } else {
                                    Modifier
                                },
                            )
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CachedAppIcon(
                            key = appKey,
                            contentDescription = label,
                            iconCache = iconCache,
                            cacheVersion = cacheVersion,
                            size = 50.dp,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}
