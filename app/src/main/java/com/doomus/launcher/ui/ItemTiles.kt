package com.doomus.launcher.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.doomus.launcher.data.IconCache
import com.doomus.launcher.model.AppInfo
import com.doomus.launcher.model.ComponentKey
import com.doomus.launcher.model.Item
import com.doomus.launcher.ui.theme.LocalDoomusColors

@Composable
fun CachedAppIcon(
    key: ComponentKey,
    contentDescription: String?,
    iconCache: IconCache<ImageBitmap>,
    cacheVersion: Long,
    size: Dp = 52.dp,
    modifier: Modifier = Modifier,
) {
    var icon by remember(key, cacheVersion) {
        mutableStateOf(iconCache.getCached(key))
    }

    LaunchedEffect(key, cacheVersion) {
        if (icon == null) {
            icon = iconCache.getOrLoad(key)
        }
    }

    val currentIcon = icon
    if (currentIcon != null) {
        Image(
            bitmap = currentIcon,
            contentDescription = contentDescription,
            modifier = modifier.size(size),
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
    }
}

@Composable
fun GroupIconPreview(
    group: Item.Group,
    iconCache: IconCache<ImageBitmap>,
    cacheVersion: Long,
    size: Dp = 52.dp,
    highlighted: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val doomusColors = LocalDoomusColors.current
    val previewApps = remember(group.apps) { group.apps.take(4) }
    val miniIconSize = ((size - 16.dp) / 2).coerceAtLeast(12.dp)
    val borderColor by animateColorAsState(
        targetValue = if (highlighted) MaterialTheme.colorScheme.primary else doomusColors.groupIconBorder,
        label = "groupBorder",
    )

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(16.dp))
            .background(doomusColors.groupIconBg)
            .border(width = if (highlighted) 2.dp else 1.dp, color = borderColor, shape = RoundedCornerShape(16.dp))
            .padding(6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            for (row in 0..1) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (col in 0..1) {
                        val idx = row * 2 + col
                        val key = previewApps.getOrNull(idx)
                        if (key != null) {
                            CachedAppIcon(
                                key = key,
                                contentDescription = null,
                                iconCache = iconCache,
                                cacheVersion = cacheVersion,
                                size = miniIconSize,
                            )
                        } else {
                            Spacer(modifier = Modifier.size(miniIconSize))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PanelItemTile(
    item: Item,
    appsByKey: Map<ComponentKey, AppInfo>,
    iconCache: IconCache<ImageBitmap>,
    cacheVersion: Long,
    isBeingDragged: Boolean,
    isReorderTarget: Boolean,
    isGroupArmed: Boolean,
    showLabel: Boolean = true,
    largeGroupsWithoutLabels: Boolean = false,
    hasNotification: Boolean = false,
    iconSize: Dp = 52.dp,
    labelSize: TextUnit = 12.sp,
    labelColor: Color = MaterialTheme.colorScheme.onSurface,
    labelShadow: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val doomusColors = LocalDoomusColors.current
    val isLargeGroupNoLabel = largeGroupsWithoutLabels && item is Item.Group
    val effectiveShowLabel = showLabel && !isLargeGroupNoLabel
    val effectiveIconSize = if (isLargeGroupNoLabel && showLabel) {
        (iconSize + 14.dp).coerceAtMost(76.dp)
    } else {
        iconSize
    }
    val scale by animateFloatAsState(
        targetValue = when {
            isGroupArmed -> 1.1f
            isReorderTarget -> 0.94f
            else -> 1f
        },
        label = "tileScale",
    )
    val highlightColor by animateColorAsState(
        targetValue = when {
            isGroupArmed -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
            isReorderTarget -> doomusColors.reorderHighlight
            else -> Color.Transparent
        },
        label = "tileHighlight",
    )
    val label = when (item) {
        is Item.App -> appsByKey[item.key]?.label ?: item.key.packageName
        is Item.Group -> item.name
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isLargeGroupNoLabel && showLabel) {
                    Modifier.heightIn(min = iconSize + 38.dp)
                } else {
                    Modifier
                },
            )
            .alpha(if (isBeingDragged) 0.25f else 1f)
            .clip(RoundedCornerShape(16.dp))
            .background(highlightColor)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .scale(scale)
                .then(
                    if (isGroupArmed) {
                        Modifier
                            .clip(CircleShape)
                            .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                            .padding(4.dp)
                    } else {
                        Modifier
                    },
                ),
        ) {
            when (item) {
                is Item.App -> CachedAppIcon(
                    key = item.key,
                    contentDescription = label,
                    iconCache = iconCache,
                    cacheVersion = cacheVersion,
                    size = iconSize,
                )

                is Item.Group -> GroupIconPreview(
                    group = item,
                    iconCache = iconCache,
                    cacheVersion = cacheVersion,
                    size = effectiveIconSize,
                    highlighted = isGroupArmed,
                )
            }

            if (hasNotification && !isBeingDragged) {
                NotificationDot(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 2.dp, y = (-2).dp),
                )
            }
        }

        if (effectiveShowLabel) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = labelSize,
                    shadow = if (labelShadow) {
                        Shadow(
                            color = Color(0xA6000000),
                            offset = Offset(0f, 1.5f),
                            blurRadius = 4f,
                        )
                    } else {
                        null
                    },
                ),
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun EmptyPinnedSlotTile(
    isDragging: Boolean,
    isDropTarget: Boolean,
    showSubtleOutline: Boolean,
    showLabel: Boolean = true,
    iconSize: Dp = 52.dp,
    labelSize: TextUnit = 12.sp,
    modifier: Modifier = Modifier,
) {
    val doomusColors = LocalDoomusColors.current
    val borderColor by animateColorAsState(
        targetValue = when {
            isDropTarget -> MaterialTheme.colorScheme.primary
            isDragging -> doomusColors.emptySlotBorderDrag
            showSubtleOutline -> doomusColors.emptySlotBorderSubtle
            else -> Color.Transparent
        },
        label = "emptySlotBorder",
    )
    val fillColor by animateColorAsState(
        targetValue = when {
            isDropTarget -> MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
            isDragging -> doomusColors.emptySlotFillDrag
            showSubtleOutline -> doomusColors.emptySlotFillSubtle
            else -> Color.Transparent
        },
        label = "emptySlotFill",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (isDropTarget) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(iconSize)
                .clip(RoundedCornerShape(16.dp))
                .background(fillColor)
                .border(
                    width = if (isDropTarget) 2.dp else 1.dp,
                    color = borderColor,
                    shape = RoundedCornerShape(16.dp),
                ),
        )
        // Reserve identical label height when labels are shown so empty slots align with populated tiles.
        if (showLabel) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "",
                style = MaterialTheme.typography.labelMedium.copy(fontSize = labelSize),
                maxLines = 1,
            )
        }
    }
}

@Composable
fun FloatingDragPreview(
    item: Item,
    appsByKey: Map<ComponentKey, AppInfo>,
    iconCache: IconCache<ImageBitmap>,
    cacheVersion: Long,
    modifier: Modifier = Modifier,
) {
    val doomusColors = LocalDoomusColors.current
    val label = when (item) {
        is Item.App -> appsByKey[item.key]?.label ?: item.key.packageName
        is Item.Group -> item.name
    }
    Column(
        modifier = modifier
            .scale(1.12f)
            .clip(RoundedCornerShape(18.dp))
            .background(doomusColors.dragGhostBg)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when (item) {
            is Item.App -> CachedAppIcon(
                key = item.key,
                contentDescription = label,
                iconCache = iconCache,
                cacheVersion = cacheVersion,
                size = 56.dp,
            )

            is Item.Group -> GroupIconPreview(
                group = item,
                iconCache = iconCache,
                cacheVersion = cacheVersion,
                size = 56.dp,
            )
        }
        if (label.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun FloatingWidgetDragPreview(
    label: String,
    widthCells: Int,
    heightCells: Int,
    modifier: Modifier = Modifier,
) {
    val doomusColors = LocalDoomusColors.current
    Column(
        modifier = modifier
            .scale(1.06f)
            .clip(RoundedCornerShape(18.dp))
            .background(doomusColors.widgetDragGhostBg)
            .border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "$widthCells × $heightCells",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
fun NotificationDot(
    modifier: Modifier = Modifier,
) {
    val doomusColors = LocalDoomusColors.current
    Box(
        modifier = modifier
            .size(11.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .border(1.5.dp, doomusColors.notificationDotBorder, CircleShape),
    )
}
