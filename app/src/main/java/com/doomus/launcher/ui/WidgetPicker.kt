package com.doomus.launcher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.doomus.launcher.R
import com.doomus.launcher.data.AppWidgetGroup
import com.doomus.launcher.data.IconCache
import com.doomus.launcher.data.WidgetHostController
import com.doomus.launcher.data.WidgetProviderItem
import com.doomus.launcher.model.AppInfo
import com.doomus.launcher.model.ComponentKey
import com.doomus.launcher.model.DesktopGridConfig
import com.doomus.launcher.ui.theme.LocalDoomusColors

@Composable
fun WidgetPicker(
    widgetHostController: WidgetHostController,
    appsByKey: Map<ComponentKey, AppInfo>,
    desktopGrid: DesktopGridConfig,
    iconCache: IconCache<ImageBitmap>,
    cacheVersion: Long,
    isDraggingWidget: Boolean,
    listState: LazyListState = rememberLazyListState(),
    onTapWidget: (WidgetProviderItem) -> Unit,
    onStartWidgetDrag: (WidgetProviderItem, Offset) -> Unit,
    onDragMoveAbsolute: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var widgetGroups by remember { mutableStateOf<List<AppWidgetGroup>?>(null) }
    val expandedGroups = remember { mutableStateMapOf<String, Boolean>() }
    val filterState = rememberTextFieldState()
    var filterQuery by remember { mutableStateOf("") }

    LaunchedEffect(filterState) {
        snapshotFlow { filterState.text.toString() }.collect { text ->
            filterQuery = text
        }
    }

    LaunchedEffect(appsByKey.size, desktopGrid) {
        widgetGroups = widgetHostController.loadAvailableWidgets(appsByKey, desktopGrid)
    }

    val filteredGroups = remember(widgetGroups, filterQuery) {
        val all = widgetGroups ?: return@remember null
        val q = filterQuery.trim().lowercase()
        if (q.isEmpty()) {
            all
        } else {
            all.mapNotNull { group ->
                if (group.appLabel.lowercase().contains(q)) {
                    group
                } else {
                    val matchingWidgets = group.widgets.filter { widget ->
                        widget.label.lowercase().contains(q) ||
                            (widget.description?.lowercase()?.contains(q) == true)
                    }
                    if (matchingWidgets.isEmpty()) null else group.copy(widgets = matchingWidgets)
                }
            }
        }
    }

    val doomusColors = LocalDoomusColors.current
    Column(modifier = modifier.fillMaxSize()) {
        // Inline widget filter bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .height(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(doomusColors.searchBarBg)
                .border(1.dp, doomusColors.pillBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicTextField(
                    state = filterState,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    decorator = { innerTextField ->
                        Box(modifier = Modifier.fillMaxWidth()) {
                            if (filterState.text.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.widgets_search_placeholder),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            innerTextField()
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
                if (filterState.text.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "✕",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { filterState.clearText() }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                    )
                }
            }
        }

        when {
            filteredGroups == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.widgets_loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            filteredGroups.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (filterQuery.isBlank()) {
                            stringResource(R.string.widgets_empty)
                        } else {
                            stringResource(R.string.widgets_no_results)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            else -> {
                LazyColumn(
                    state = listState,
                    userScrollEnabled = !isDraggingWidget,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = 16.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(
                        items = filteredGroups,
                        key = { it.stableId },
                    ) { group ->
                        val isExpanded = filterQuery.isNotBlank() ||
                            (expandedGroups[group.stableId] ?: group.isOwnApp)
                        AppWidgetGroupCard(
                            group = group,
                            expanded = isExpanded,
                            widgetHostController = widgetHostController,
                            iconCache = iconCache,
                            cacheVersion = cacheVersion,
                            onToggleExpand = {
                                expandedGroups[group.stableId] = !isExpanded
                            },
                            onTapWidget = onTapWidget,
                            onStartWidgetDrag = onStartWidgetDrag,
                            onDragMoveAbsolute = onDragMoveAbsolute,
                            onDragEnd = onDragEnd,
                            onDragCancel = onDragCancel,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppWidgetGroupCard(
    group: AppWidgetGroup,
    expanded: Boolean,
    widgetHostController: WidgetHostController,
    iconCache: IconCache<ImageBitmap>,
    cacheVersion: Long,
    onToggleExpand: () -> Unit,
    onTapWidget: (WidgetProviderItem) -> Unit,
    onStartWidgetDrag: (WidgetProviderItem, Offset) -> Unit,
    onDragMoveAbsolute: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
) {
    val doomusColors = LocalDoomusColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(doomusColors.cardBg)
            .border(1.dp, doomusColors.cardBorder, RoundedCornerShape(18.dp)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (group.appKey != null) {
                CachedAppIcon(
                    key = group.appKey,
                    contentDescription = group.appLabel,
                    iconCache = iconCache,
                    cacheVersion = cacheVersion,
                    size = 32.dp,
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (group.isOwnApp) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                            else MaterialTheme.colorScheme.surfaceVariant,
                        )
                        .border(
                            width = 1.dp,
                            color = if (group.isOwnApp) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                            else Color.Transparent,
                            shape = RoundedCornerShape(10.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = group.appLabel.firstOrNull()?.uppercaseChar()?.toString().orEmpty(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (group.isOwnApp) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = group.appLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(doomusColors.badgeBg)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = group.widgets.size.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = if (expanded) "▴" else "▾",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                for (widget in group.widgets) {
                    WidgetProviderCard(
                        item = widget,
                        widgetHostController = widgetHostController,
                        onTap = { onTapWidget(widget) },
                        onStartDrag = { rootPos -> onStartWidgetDrag(widget, rootPos) },
                        onDragMoveAbsolute = onDragMoveAbsolute,
                        onDragEnd = onDragEnd,
                        onDragCancel = onDragCancel,
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetProviderCard(
    item: WidgetProviderItem,
    widgetHostController: WidgetHostController,
    onTap: () -> Unit,
    onStartDrag: (Offset) -> Unit,
    onDragMoveAbsolute: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val densityDpi = context.resources.displayMetrics.densityDpi

    var previewBitmap by remember(item.stableId) { mutableStateOf<ImageBitmap?>(null) }
    var cardCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val currentOnStartDrag by rememberUpdatedState(onStartDrag)
    val currentOnDragMoveAbsolute by rememberUpdatedState(onDragMoveAbsolute)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)

    LaunchedEffect(item.stableId, densityDpi) {
        previewBitmap = widgetHostController.loadPreviewBitmap(item, densityDpi)
    }

    val doomusColors = LocalDoomusColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                cardCoords = coords
            }
            .clip(RoundedCornerShape(14.dp))
            .background(doomusColors.widgetCardInnerBg)
            .border(1.dp, doomusColors.subtleBorder, RoundedCornerShape(14.dp))
            .pointerInput(item.stableId) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { localOffset ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        val coords = cardCoords
                        val rootPos = if (coords != null && coords.isAttached) {
                            coords.localToRoot(localOffset)
                        } else {
                            localOffset
                        }
                        currentOnStartDrag(rootPos)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val coords = cardCoords
                        if (coords != null && coords.isAttached) {
                            // Convert live pointer position to root coordinates so collapsing the
                            // panel underneath never injects false vertical deltas.
                            currentOnDragMoveAbsolute(coords.localToRoot(change.position))
                        }
                    },
                    onDragEnd = { currentOnDragEnd() },
                    onDragCancel = { currentOnDragCancel() },
                )
            }
            .clickable(onClick = onTap)
            .padding(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = item.label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            ) {
                Text(
                    text = stringResource(
                        R.string.widget_span_label,
                        item.defaultWidthCells,
                        item.defaultHeightCells,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        if (!item.description.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = item.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        val preview = previewBitmap
        if (preview != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp, max = 112.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(doomusColors.widgetPreviewBg)
                    .padding(8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = preview,
                    contentDescription = item.label,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.heightIn(max = 96.dp),
                )
            }
        }
    }
}
