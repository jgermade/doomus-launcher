package com.doomus.launcher.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.doomus.launcher.R
import com.doomus.launcher.model.ContextMenuPositioning
import com.doomus.launcher.ui.theme.LocalDoomusColors

data class DesktopContextMenuState(
    val anchorRoot: Offset,
)

object WallpaperPickerHelper {
    fun openWallpaperPicker(context: Context): Boolean {
        val baseIntent = Intent(Intent.ACTION_SET_WALLPAPER)
        val chooser = Intent.createChooser(
            baseIntent,
            context.getString(R.string.desktop_menu_wallpaper_chooser),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(chooser)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        } catch (_: RuntimeException) {
            false
        }
    }
}

@Composable
fun DesktopContextMenuOverlay(
    state: DesktopContextMenuState,
    onAddWidgetClick: () -> Unit,
    onChangeWallpaperClick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val statusBarTopPx = with(density) { WindowInsets.statusBars.asPaddingValues().calculateTopPadding().toPx() }
    val navBarBottomPx = with(density) { WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().toPx() }
    val marginPx = with(density) { 16.dp.toPx() }
    val gapPx = with(density) { 10.dp.toPx() }
    val defaultWidthPx = with(density) { 216.dp.toPx() }
    val defaultHeightPx = with(density) { 108.dp.toPx() }

    var measuredSize by remember { mutableStateOf(IntSize.Zero) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
    ) {
        val screenWidthPx = with(density) { maxWidth.toPx() }
        val screenHeightPx = with(density) { maxHeight.toPx() }
        val popupWidthPx = measuredSize.width.takeIf { it > 0 }?.toFloat() ?: defaultWidthPx
        val popupHeightPx = measuredSize.height.takeIf { it > 0 }?.toFloat() ?: defaultHeightPx

        val offset = ContextMenuPositioning.computeTopLeft(
            anchorCenterX = state.anchorRoot.x,
            anchorTopY = state.anchorRoot.y,
            anchorBottomY = state.anchorRoot.y,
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
            DesktopMenuRow(
                label = stringResource(R.string.desktop_menu_add_widget),
                icon = {
                    WidgetsGridIcon(
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp),
                    )
                },
                onClick = {
                    onDismiss()
                    onAddWidgetClick()
                },
            )
            DesktopMenuRow(
                label = stringResource(R.string.desktop_menu_wallpaper),
                icon = {
                    WallpaperGlyphIcon(
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp),
                    )
                },
                onClick = {
                    onDismiss()
                    onChangeWallpaperClick()
                },
            )
        }
    }
}

@Composable
private fun DesktopMenuRow(
    label: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            icon()
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun WidgetsGridIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = size.minDimension * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val radius = CornerRadius(size.minDimension * 0.12f, size.minDimension * 0.12f)
        val pad = size.minDimension * 0.10f
        val gap = size.minDimension * 0.12f
        val cell = (size.minDimension - pad * 2f - gap) / 2f

        // Top-left wide or square tile + top-right + bottom-left + bottom-right
        drawRoundRect(
            color = color,
            topLeft = Offset(pad, pad),
            size = Size(cell, cell),
            cornerRadius = radius,
            style = stroke,
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(pad + cell + gap, pad),
            size = Size(cell, cell),
            cornerRadius = radius,
            style = stroke,
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(pad, pad + cell + gap),
            size = Size(cell, cell),
            cornerRadius = radius,
            style = stroke,
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(pad + cell + gap, pad + cell + gap),
            size = Size(cell, cell),
            cornerRadius = radius,
            style = stroke,
        )
    }
}

@Composable
private fun WallpaperGlyphIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.11f
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val pad = size.minDimension * 0.10f
        val w = size.width - pad * 2f
        val h = size.height - pad * 2f

        drawRoundRect(
            color = color,
            topLeft = Offset(pad, pad),
            size = Size(w, h),
            cornerRadius = CornerRadius(size.minDimension * 0.14f, size.minDimension * 0.14f),
            style = stroke,
        )
        drawCircle(
            color = color,
            radius = size.minDimension * 0.09f,
            center = Offset(pad + w * 0.30f, pad + h * 0.32f),
        )
        val mountain = Path().apply {
            moveTo(pad + w * 0.12f, pad + h * 0.84f)
            lineTo(pad + w * 0.42f, pad + h * 0.54f)
            lineTo(pad + w * 0.60f, pad + h * 0.70f)
            lineTo(pad + w * 0.76f, pad + h * 0.46f)
            lineTo(pad + w * 0.90f, pad + h * 0.84f)
        }
        drawPath(path = mountain, color = color, style = stroke)
    }
}
