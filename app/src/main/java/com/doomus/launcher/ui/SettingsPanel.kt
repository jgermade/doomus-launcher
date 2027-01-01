package com.doomus.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.doomus.launcher.R
import com.doomus.launcher.model.AppearanceSettings
import kotlin.math.roundToInt

enum class SettingsSection {
    Home,
    Appearance,
}

@Composable
fun SettingsPanel(
    section: SettingsSection,
    appearance: AppearanceSettings,
    listState: LazyListState = rememberLazyListState(),
    onSelectSection: (SettingsSection) -> Unit,
    onUpdateAppearance: ((AppearanceSettings) -> AppearanceSettings) -> Unit,
    onResetAppearance: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (section == SettingsSection.Home) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                SettingsHeaderAction(
                    label = stringResource(R.string.settings_done),
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = onClose,
                )
            } else {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectSection(SettingsSection.Home) }
                        .padding(vertical = 4.dp, horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "←",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.settings_section_appearance),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                SettingsHeaderAction(
                    label = stringResource(R.string.settings_reset),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = onResetAppearance,
                )
            }
        }

        when (section) {
            SettingsSection.Home -> {
                val transparencyPct = ((1f - appearance.panelAlpha) * 100f).roundToInt()
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item(key = "section-appearance") {
                        SettingsSectionCard(
                            title = stringResource(R.string.settings_section_appearance),
                            subtitle = stringResource(
                                R.string.settings_section_appearance_summary,
                                appearance.gridColumns,
                                appearance.iconSizeDp,
                                transparencyPct,
                            ),
                            enabled = true,
                            onClick = { onSelectSection(SettingsSection.Appearance) },
                            icon = { PaletteGlyphIcon(color = MaterialTheme.colorScheme.primary) },
                        )
                    }
                    item(key = "section-icon-packs") {
                        SettingsSectionCard(
                            title = stringResource(R.string.settings_section_icon_packs),
                            subtitle = stringResource(R.string.settings_section_icon_packs_summary),
                            enabled = false,
                            onClick = {},
                            icon = { ShapesGlyphIcon(color = MaterialTheme.colorScheme.onSurfaceVariant) },
                        )
                    }
                    item(key = "section-notifications") {
                        SettingsSectionCard(
                            title = stringResource(R.string.settings_section_notifications),
                            subtitle = stringResource(R.string.settings_section_notifications_summary),
                            enabled = false,
                            onClick = {},
                            icon = { DotGlyphIcon(color = MaterialTheme.colorScheme.onSurfaceVariant) },
                        )
                    }
                    item(key = "section-backup") {
                        SettingsSectionCard(
                            title = stringResource(R.string.settings_section_backup),
                            subtitle = stringResource(R.string.settings_section_backup_summary),
                            enabled = false,
                            onClick = {},
                            icon = { LayersGlyphIcon(color = MaterialTheme.colorScheme.onSurfaceVariant) },
                        )
                    }
                }
            }

            SettingsSection.Appearance -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // 1. Sizes
                    item(key = "appearance-sizes") {
                        SettingsGroupCard(title = stringResource(R.string.appearance_group_sizes)) {
                            // Grid columns selector (4 / 5 / 6)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.appearance_grid_columns),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    for (cols in AppearanceSettings.MIN_GRID_COLUMNS..AppearanceSettings.MAX_GRID_COLUMNS) {
                                        val selected = appearance.gridColumns == cols
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                                                    else Color(0x1FFFFFFF),
                                                )
                                                .border(
                                                    width = 1.dp,
                                                    color = if (selected) MaterialTheme.colorScheme.primary
                                                    else Color.Transparent,
                                                    shape = RoundedCornerShape(10.dp),
                                                )
                                                .clickable {
                                                    onUpdateAppearance { it.copy(gridColumns = cols) }
                                                }
                                                .padding(horizontal = 14.dp, vertical = 6.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = cols.toString(),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (selected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // Icon size slider (40..64 dp)
                            SettingsSliderRow(
                                label = stringResource(R.string.appearance_icon_size),
                                valueText = "${appearance.iconSizeDp} dp",
                                value = appearance.iconSizeDp.toFloat(),
                                valueRange = AppearanceSettings.MIN_ICON_SIZE_DP.toFloat()..
                                    AppearanceSettings.MAX_ICON_SIZE_DP.toFloat(),
                                steps = ((AppearanceSettings.MAX_ICON_SIZE_DP -
                                    AppearanceSettings.MIN_ICON_SIZE_DP) / 2) - 1,
                                onValueChange = { raw ->
                                    val snapped = (raw / 2f).roundToInt() * 2
                                    onUpdateAppearance { it.copy(iconSizeDp = snapped) }
                                },
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            // Label text size slider (10..16 sp)
                            SettingsSliderRow(
                                label = stringResource(R.string.appearance_label_size),
                                valueText = "${appearance.labelSizeSp} sp",
                                value = appearance.labelSizeSp.toFloat(),
                                valueRange = AppearanceSettings.MIN_LABEL_SIZE_SP.toFloat()..
                                    AppearanceSettings.MAX_LABEL_SIZE_SP.toFloat(),
                                steps = (AppearanceSettings.MAX_LABEL_SIZE_SP -
                                    AppearanceSettings.MIN_LABEL_SIZE_SP) - 1,
                                onValueChange = { raw ->
                                    onUpdateAppearance { it.copy(labelSizeSp = raw.roundToInt()) }
                                },
                            )
                        }
                    }

                    // 2. Background colors
                    item(key = "appearance-colors") {
                        SettingsGroupCard(title = stringResource(R.string.appearance_group_colors)) {
                            ColorSwatchRow(
                                label = stringResource(R.string.appearance_drawer_bg),
                                presets = AppearanceSettings.PANEL_COLOR_PRESETS,
                                selectedColor = appearance.panelBgColor,
                                onSelectColor = { color ->
                                    onUpdateAppearance { it.copy(panelBgColor = color) }
                                },
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            ColorSwatchRow(
                                label = stringResource(R.string.appearance_overlay_bg),
                                presets = AppearanceSettings.OVERLAY_COLOR_PRESETS,
                                selectedColor = appearance.overlayBgColor,
                                onSelectColor = { color ->
                                    onUpdateAppearance { it.copy(overlayBgColor = color) }
                                },
                            )
                        }
                    }

                    // 3. Transparency & blur
                    item(key = "appearance-transparency") {
                        SettingsGroupCard(title = stringResource(R.string.appearance_group_transparency)) {
                            val drawerTransparency = (1f - appearance.panelAlpha).coerceIn(0f, 0.85f)
                            SettingsSliderRow(
                                label = stringResource(R.string.appearance_drawer_transparency),
                                valueText = "${(drawerTransparency * 100f).roundToInt()}%",
                                value = drawerTransparency,
                                valueRange = 0f..0.85f,
                                onValueChange = { transp ->
                                    onUpdateAppearance { it.copy(panelAlpha = 1f - transp) }
                                },
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            SettingsSliderRow(
                                label = stringResource(R.string.appearance_overlay_darkness),
                                valueText = "${(appearance.overlayAlpha * 100f).roundToInt()}%",
                                value = appearance.overlayAlpha,
                                valueRange = AppearanceSettings.MIN_OVERLAY_ALPHA..
                                    AppearanceSettings.MAX_OVERLAY_ALPHA,
                                onValueChange = { alpha ->
                                    onUpdateAppearance { it.copy(overlayAlpha = alpha) }
                                },
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            SettingsSliderRow(
                                label = stringResource(R.string.appearance_overlay_blur),
                                valueText = "${appearance.overlayBlurDp.roundToInt()} dp",
                                value = appearance.overlayBlurDp,
                                valueRange = AppearanceSettings.MIN_OVERLAY_BLUR_DP..
                                    AppearanceSettings.MAX_OVERLAY_BLUR_DP,
                                onValueChange = { blur ->
                                    onUpdateAppearance { it.copy(overlayBlurDp = blur) }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsHeaderAction(
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = tint,
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.55f)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0x1EFFFFFF))
            .border(1.dp, Color(0x1CFFFFFF), RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x1EFFFFFF)),
            contentAlignment = Alignment.Center,
        ) {
            icon()
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (enabled) {
            Text(
                text = "›",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0x22FFFFFF))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_soon_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0x1AFFFFFF))
            .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.height(12.dp))
        content()
    }
}

@Composable
private fun SettingsSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = Color(0x33FFFFFF),
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ColorSwatchRow(
    label: String,
    presets: List<Long>,
    selectedColor: Long,
    onSelectColor: (Long) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (preset in presets) {
                val selected = preset == selectedColor
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else Color(0x44FFFFFF),
                            shape = CircleShape,
                        )
                        .padding(3.dp)
                        .clip(CircleShape)
                        .background(Color(preset))
                        .clickable { onSelectColor(preset) },
                )
            }
        }
    }
}

@Composable
fun HamburgerMenuIcon(
    isSettingsOpen: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.11f
        if (isSettingsOpen) {
            val pad = size.minDimension * 0.22f
            drawLine(
                color = color,
                start = Offset(pad, pad),
                end = Offset(size.width - pad, size.height - pad),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = color,
                start = Offset(size.width - pad, pad),
                end = Offset(pad, size.height - pad),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
        } else {
            val left = size.width * 0.16f
            val right = size.width * 0.84f
            for (yFrac in listOf(0.26f, 0.50f, 0.74f)) {
                val y = size.height * yFrac
                drawLine(
                    color = color,
                    start = Offset(left, y),
                    end = Offset(right, y),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

@Composable
private fun PaletteGlyphIcon(color: Color) {
    Canvas(modifier = Modifier.size(20.dp)) {
        val stroke = Stroke(width = size.minDimension * 0.10f, cap = StrokeCap.Round)
        drawCircle(color = color, radius = size.minDimension * 0.42f, style = stroke)
        drawCircle(color = color, radius = size.minDimension * 0.08f, center = Offset(size.width * 0.36f, size.height * 0.40f))
        drawCircle(color = color, radius = size.minDimension * 0.08f, center = Offset(size.width * 0.62f, size.height * 0.36f))
        drawCircle(color = color, radius = size.minDimension * 0.08f, center = Offset(size.width * 0.58f, size.height * 0.62f))
    }
}

@Composable
private fun ShapesGlyphIcon(color: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val stroke = Stroke(width = size.minDimension * 0.11f, cap = StrokeCap.Round)
        drawRect(
            color = color,
            topLeft = Offset(size.width * 0.15f, size.height * 0.15f),
            size = androidx.compose.ui.geometry.Size(size.width * 0.32f, size.height * 0.32f),
            style = stroke,
        )
        drawCircle(
            color = color,
            radius = size.minDimension * 0.18f,
            center = Offset(size.width * 0.70f, size.height * 0.70f),
            style = stroke,
        )
    }
}

@Composable
private fun DotGlyphIcon(color: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val stroke = Stroke(width = size.minDimension * 0.11f, cap = StrokeCap.Round)
        drawCircle(color = color, radius = size.minDimension * 0.38f, style = stroke)
        drawCircle(
            color = color,
            radius = size.minDimension * 0.14f,
            center = Offset(size.width * 0.76f, size.height * 0.24f),
        )
    }
}

@Composable
private fun LayersGlyphIcon(color: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val strokeWidth = size.minDimension * 0.11f
        for (yFrac in listOf(0.28f, 0.52f, 0.76f)) {
            drawLine(
                color = color,
                start = Offset(size.width * 0.18f, size.height * yFrac),
                end = Offset(size.width * 0.82f, size.height * yFrac),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
        }
    }
}
