package com.doomus.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.doomus.launcher.R
import com.doomus.launcher.data.IconCache
import com.doomus.launcher.model.AppShortcutItem
import com.doomus.launcher.model.ComponentKey
import com.doomus.launcher.model.ContextMenuPositioning
import com.doomus.launcher.ui.theme.LocalDoomusColors

enum class AppMenuLocation {
    Pinned,
    Drawer,
    Search,
}

data class AppContextMenuState(
    val key: ComponentKey,
    val label: String,
    val anchorCenterX: Float,
    val anchorTopY: Float,
    val anchorBottomY: Float,
    val location: AppMenuLocation,
    val pinnedSlotIndex: Int? = null,
)

@Composable
fun AppContextMenuOverlay(
    state: AppContextMenuState,
    isFingerDown: Boolean,
    canPinToDock: Boolean,
    iconCache: IconCache<ImageBitmap>,
    cacheVersion: Long,
    canUninstallProvider: (ComponentKey) -> Boolean,
    loadShortcutsProvider: suspend (ComponentKey) -> List<AppShortcutItem>,
    onShortcutClick: (AppShortcutItem) -> Unit,
    onAppInfoClick: (ComponentKey) -> Unit,
    onChangeIconClick: ((ComponentKey) -> Unit)? = null,
    onPinToDockClick: (ComponentKey) -> Unit,
    onUnpinClick: (slotIndex: Int) -> Unit,
    onAddToDesktopClick: (ComponentKey) -> Unit,
    onUninstallClick: (ComponentKey) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val statusBarTopPx = with(density) { WindowInsets.statusBars.asPaddingValues().calculateTopPadding().toPx() }
    val navBarBottomPx = with(density) { WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().toPx() }
    val marginPx = with(density) { 12.dp.toPx() }
    val gapPx = with(density) { 8.dp.toPx() }
    val defaultWidthPx = with(density) { 216.dp.toPx() }
    val defaultHeightPx = with(density) { 196.dp.toPx() }

    val canUninstall = remember(state.key) { canUninstallProvider(state.key) }
    var shortcuts by remember(state.key) { mutableStateOf<List<AppShortcutItem>>(emptyList()) }
    var measuredSize by remember(state.key) { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(state.key) {
        shortcuts = loadShortcutsProvider(state.key)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (!isFingerDown) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    )
                } else {
                    Modifier
                },
            ),
    ) {
        val screenWidthPx = with(density) { maxWidth.toPx() }
        val screenHeightPx = with(density) { maxHeight.toPx() }
        val popupWidthPx = measuredSize.width.takeIf { it > 0 }?.toFloat() ?: defaultWidthPx
        val popupHeightPx = measuredSize.height.takeIf { it > 0 }?.toFloat() ?: defaultHeightPx

        val offset = ContextMenuPositioning.computeTopLeft(
            anchorCenterX = state.anchorCenterX,
            anchorTopY = state.anchorTopY,
            anchorBottomY = state.anchorBottomY,
            popupWidthPx = popupWidthPx,
            popupHeightPx = popupHeightPx,
            screenWidthPx = screenWidthPx,
            screenHeightPx = screenHeightPx,
            topInsetPx = statusBarTopPx,
            bottomInsetPx = navBarBottomPx,
            marginPx = marginPx,
            gapPx = gapPx,
        )

        val doomusColors = LocalDoomusColors.current
        Column(
            modifier = Modifier
                .offset { IntOffset(offset.x, offset.y) }
                .width(216.dp)
                .onSizeChanged { measuredSize = it }
                .shadow(elevation = 16.dp, shape = RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                .background(doomusColors.popupBg)
                .border(1.dp, doomusColors.popupBorder, RoundedCornerShape(20.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(vertical = 8.dp),
        ) {
            // App header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CachedAppIcon(
                    key = state.key,
                    contentDescription = state.label,
                    iconCache = iconCache,
                    cacheVersion = cacheVersion,
                    size = 24.dp,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = state.label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            ContextMenuDivider()

            // Native Android dynamic/static app shortcuts (when available)
            if (shortcuts.isNotEmpty()) {
                for (shortcut in shortcuts) {
                    ContextMenuRow(
                        label = shortcut.label,
                        tint = MaterialTheme.colorScheme.onSurface,
                        icon = { ShortcutArrowIcon(color = MaterialTheme.colorScheme.primary) },
                        onClick = {
                            onDismiss()
                            onShortcutClick(shortcut)
                        },
                    )
                }
                ContextMenuDivider()
            }

            // Core launcher actions
            ContextMenuRow(
                label = stringResource(R.string.context_menu_app_info),
                tint = MaterialTheme.colorScheme.onSurface,
                icon = { InfoGlyphIcon(color = MaterialTheme.colorScheme.onSurfaceVariant) },
                onClick = {
                    onDismiss()
                    onAppInfoClick(state.key)
                },
            )

            if (onChangeIconClick != null) {
                ContextMenuRow(
                    label = stringResource(R.string.context_menu_change_icon),
                    tint = MaterialTheme.colorScheme.onSurface,
                    icon = { IconEditGlyphIcon(color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    onClick = {
                        onDismiss()
                        onChangeIconClick(state.key)
                    },
                )
            }

            if (state.location == AppMenuLocation.Pinned && state.pinnedSlotIndex != null) {
                ContextMenuRow(
                    label = stringResource(R.string.context_menu_unpin),
                    tint = MaterialTheme.colorScheme.onSurface,
                    icon = { PinGlyphIcon(color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    onClick = {
                        onDismiss()
                        onUnpinClick(state.pinnedSlotIndex)
                    },
                )
            } else if (state.location != AppMenuLocation.Pinned && canPinToDock) {
                ContextMenuRow(
                    label = stringResource(R.string.context_menu_pin_to_dock),
                    tint = MaterialTheme.colorScheme.onSurface,
                    icon = { PinGlyphIcon(color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    onClick = {
                        onDismiss()
                        onPinToDockClick(state.key)
                    },
                )
            }

            ContextMenuRow(
                label = stringResource(R.string.context_menu_add_to_desktop),
                tint = MaterialTheme.colorScheme.onSurface,
                icon = { DesktopGlyphIcon(color = MaterialTheme.colorScheme.onSurfaceVariant) },
                onClick = {
                    onDismiss()
                    onAddToDesktopClick(state.key)
                },
            )

            if (canUninstall) {
                ContextMenuRow(
                    label = stringResource(R.string.context_menu_uninstall),
                    tint = doomusColors.danger,
                    icon = { TrashGlyphIcon(color = doomusColors.danger) },
                    onClick = {
                        onDismiss()
                        onUninstallClick(state.key)
                    },
                )
            }
        }
    }
}

@Composable
private fun ContextMenuDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .height(1.dp)
            .background(LocalDoomusColors.current.subtleBorder),
    )
}

@Composable
private fun IconEditGlyphIcon(color: Color) {
    Canvas(modifier = Modifier.size(16.dp)) {
        val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
        val r = size.minDimension * 0.42f
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        drawCircle(
            color = color,
            radius = r,
            center = Offset(cx, cy),
            style = stroke,
        )
        drawCircle(
            color = color,
            radius = 1.6.dp.toPx(),
            center = Offset(cx - r * 0.36f, cy - r * 0.24f),
        )
        drawCircle(
            color = color,
            radius = 1.6.dp.toPx(),
            center = Offset(cx + r * 0.32f, cy - r * 0.28f),
        )
        drawCircle(
            color = color,
            radius = 1.6.dp.toPx(),
            center = Offset(cx - r * 0.22f, cy + r * 0.32f),
        )
    }
}

@Composable
private fun ContextMenuRow(
    label: String,
    tint: Color,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(18.dp),
            contentAlignment = Alignment.Center,
        ) {
            icon()
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun InfoGlyphIcon(color: Color) {
    Canvas(modifier = Modifier.size(16.dp)) {
        val stroke = Stroke(width = size.minDimension * 0.11f, cap = StrokeCap.Round)
        drawCircle(color = color, radius = size.minDimension * 0.44f, style = stroke)
        drawCircle(
            color = color,
            radius = size.minDimension * 0.06f,
            center = Offset(size.width * 0.5f, size.height * 0.30f),
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.5f, size.height * 0.45f),
            end = Offset(size.width * 0.5f, size.height * 0.72f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun PinGlyphIcon(color: Color) {
    Canvas(modifier = Modifier.size(16.dp)) {
        val stroke = Stroke(width = size.minDimension * 0.11f, cap = StrokeCap.Round)
        drawLine(
            color = color,
            start = Offset(size.width * 0.30f, size.height * 0.22f),
            end = Offset(size.width * 0.70f, size.height * 0.22f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.36f, size.height * 0.22f),
            end = Offset(size.width * 0.26f, size.height * 0.58f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.64f, size.height * 0.22f),
            end = Offset(size.width * 0.74f, size.height * 0.58f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.22f, size.height * 0.58f),
            end = Offset(size.width * 0.78f, size.height * 0.58f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.50f, size.height * 0.58f),
            end = Offset(size.width * 0.50f, size.height * 0.88f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun DesktopGlyphIcon(color: Color) {
    Canvas(modifier = Modifier.size(16.dp)) {
        val stroke = Stroke(width = size.minDimension * 0.11f, cap = StrokeCap.Round)
        val pad = size.minDimension * 0.14f
        drawRect(
            color = color,
            topLeft = Offset(pad, pad),
            size = androidx.compose.ui.geometry.Size(size.width - pad * 2, size.height - pad * 2),
            style = stroke,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.50f, size.height * 0.34f),
            end = Offset(size.width * 0.50f, size.height * 0.66f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.34f, size.height * 0.50f),
            end = Offset(size.width * 0.66f, size.height * 0.50f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun TrashGlyphIcon(color: Color) {
    Canvas(modifier = Modifier.size(16.dp)) {
        val stroke = Stroke(width = size.minDimension * 0.11f, cap = StrokeCap.Round)
        drawLine(
            color = color,
            start = Offset(size.width * 0.18f, size.height * 0.28f),
            end = Offset(size.width * 0.82f, size.height * 0.28f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.38f, size.height * 0.16f),
            end = Offset(size.width * 0.62f, size.height * 0.16f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.28f, size.height * 0.28f),
            end = Offset(size.width * 0.34f, size.height * 0.84f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.72f, size.height * 0.28f),
            end = Offset(size.width * 0.66f, size.height * 0.84f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.34f, size.height * 0.84f),
            end = Offset(size.width * 0.66f, size.height * 0.84f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun ShortcutArrowIcon(color: Color) {
    Canvas(modifier = Modifier.size(14.dp)) {
        val stroke = Stroke(width = size.minDimension * 0.14f, cap = StrokeCap.Round)
        drawLine(
            color = color,
            start = Offset(size.width * 0.24f, size.height * 0.50f),
            end = Offset(size.width * 0.76f, size.height * 0.50f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.52f, size.height * 0.26f),
            end = Offset(size.width * 0.76f, size.height * 0.50f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.52f, size.height * 0.74f),
            end = Offset(size.width * 0.76f, size.height * 0.50f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
    }
}
