package com.doomus.launcher.ui

import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.doomus.launcher.R
import com.doomus.launcher.data.IconPackInfo
import com.doomus.launcher.data.IconPackManager
import com.doomus.launcher.model.AppearanceSettings
import com.doomus.launcher.model.GeneralSettings
import com.doomus.launcher.ui.theme.LocalDoomusColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class SettingsSection {
    General,
    Appearance,
}

@Composable
fun SettingsPanel(
    section: SettingsSection,
    general: GeneralSettings,
    appearance: AppearanceSettings,
    iconPackManager: IconPackManager? = null,
    listState: LazyListState = rememberLazyListState(),
    onSelectSection: (SettingsSection) -> Unit,
    onUpdateGeneral: ((GeneralSettings) -> GeneralSettings) -> Unit,
    onUpdateAppearance: ((AppearanceSettings) -> AppearanceSettings) -> Unit,
    onResetAppearance: () -> Unit,
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val appVersionLabel = remember(context) {
        runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0),
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            val name = info.versionName ?: "0.0.0"
            "v$name (${info.longVersionCode})"
        }.getOrDefault("")
    }
    var installedIconPacks by remember { mutableStateOf<List<IconPackInfo>>(emptyList()) }
    LaunchedEffect(iconPackManager, section) {
        if (iconPackManager != null && section == SettingsSection.Appearance) {
            installedIconPacks = iconPackManager.loadInstalledIconPacks()
        }
    }
    Column(modifier = modifier.fillMaxSize()) {
        // Section header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(
                    when (section) {
                        SettingsSection.General -> R.string.settings_tab_general
                        SettingsSection.Appearance -> R.string.settings_tab_appearance
                    },
                ),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (section == SettingsSection.Appearance) {
                SettingsHeaderAction(
                    label = stringResource(R.string.settings_reset),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = onResetAppearance,
                )
            }
        }

        // Scrollable section content
        when (section) {
            SettingsSection.General -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = 16.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "general-behavior") {
                        SettingsGroupCard(title = stringResource(R.string.settings_group_behavior)) {
                            SettingsToggleRow(
                                title = stringResource(R.string.settings_return_to_dock_title),
                                subtitle = stringResource(R.string.settings_return_to_dock_summary),
                                checked = general.collapseToDockOnReturn,
                                onCheckedChange = { checked ->
                                    onUpdateGeneral { it.copy(collapseToDockOnReturn = checked) }
                                },
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp)
                                    .height(1.dp)
                                    .background(LocalDoomusColors.current.subtleBorder),
                            )

                            SettingsToggleRow(
                                title = stringResource(R.string.settings_show_pinned_in_drawer_title),
                                subtitle = stringResource(R.string.settings_show_pinned_in_drawer_summary),
                                checked = general.showPinnedInDrawer,
                                onCheckedChange = { checked ->
                                    onUpdateGeneral { it.copy(showPinnedInDrawer = checked) }
                                },
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp)
                                    .height(1.dp)
                                    .background(LocalDoomusColors.current.subtleBorder),
                            )

                            SettingsToggleRow(
                                title = stringResource(R.string.settings_tap_desktop_half_title),
                                subtitle = stringResource(R.string.settings_tap_desktop_half_summary),
                                checked = general.tapDesktopToOpenHalf,
                                onCheckedChange = { checked ->
                                    onUpdateGeneral { it.copy(tapDesktopToOpenHalf = checked) }
                                },
                            )
                        }
                    }

                    item(key = "general-backup") {
                        SettingsGroupCard(title = stringResource(R.string.settings_group_backup)) {
                            Text(
                                text = stringResource(R.string.settings_backup_description),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
                                        .border(
                                            1.dp,
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                                            RoundedCornerShape(12.dp),
                                        )
                                        .clickable(onClick = onExportBackup)
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(R.string.settings_backup_export),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(LocalDoomusColors.current.chipUnselectedBg)
                                        .border(1.dp, LocalDoomusColors.current.divider, RoundedCornerShape(12.dp))
                                        .clickable(onClick = onImportBackup)
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(R.string.settings_backup_import),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }

                    if (appVersionLabel.isNotBlank()) {
                        item(key = "general-about") {
                            SettingsGroupCard(title = stringResource(R.string.settings_group_about)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = stringResource(R.string.settings_version_label),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = appVersionLabel,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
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
                        bottom = 16.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // 1. Sizes
                    item(key = "appearance-sizes") {
                        SettingsGroupCard(title = stringResource(R.string.appearance_group_sizes)) {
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
                                    val doomusColors = LocalDoomusColors.current
                                    for (cols in AppearanceSettings.MIN_GRID_COLUMNS..AppearanceSettings.MAX_GRID_COLUMNS) {
                                        val selected = appearance.gridColumns == cols
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                                                    else doomusColors.chipUnselectedBg,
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

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp)
                                    .height(1.dp)
                                    .background(LocalDoomusColors.current.subtleBorder),
                            )

                            SettingsToggleRow(
                                title = stringResource(R.string.appearance_large_dock_title),
                                subtitle = stringResource(R.string.appearance_large_dock_summary),
                                checked = appearance.largeDockWithoutLabels,
                                onCheckedChange = { checked ->
                                    onUpdateAppearance { it.copy(largeDockWithoutLabels = checked) }
                                },
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp)
                                    .height(1.dp)
                                    .background(LocalDoomusColors.current.subtleBorder),
                            )

                            SettingsToggleRow(
                                title = stringResource(R.string.appearance_large_groups_title),
                                subtitle = stringResource(R.string.appearance_large_groups_summary),
                                checked = appearance.largeGroupsWithoutLabels,
                                onCheckedChange = { checked ->
                                    onUpdateAppearance { it.copy(largeGroupsWithoutLabels = checked) }
                                },
                            )
                        }
                    }

                    // 2. Icon pack selector
                    item(key = "appearance-icon-pack") {
                        SettingsGroupCard(title = stringResource(R.string.appearance_group_icon_pack)) {
                            IconPackOptionRow(
                                label = stringResource(R.string.appearance_icon_pack_default),
                                selected = appearance.iconPackPackage == null,
                                iconBitmap = null,
                                onClick = {
                                    onUpdateAppearance { it.copy(iconPackPackage = null) }
                                },
                            )
                            for (pack in installedIconPacks) {
                                Spacer(modifier = Modifier.height(8.dp))
                                var preview by remember(pack.packageName) {
                                    mutableStateOf<ImageBitmap?>(null)
                                }
                                LaunchedEffect(pack.packageName, iconPackManager) {
                                    preview = iconPackManager?.loadPackPreviewIcon(pack.packageName)
                                }
                                IconPackOptionRow(
                                    label = pack.label,
                                    selected = appearance.iconPackPackage == pack.packageName,
                                    iconBitmap = preview,
                                    onClick = {
                                        onUpdateAppearance { it.copy(iconPackPackage = pack.packageName) }
                                    },
                                )
                            }
                            if (installedIconPacks.isEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = stringResource(R.string.appearance_icon_pack_empty_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    // 3. Colors (accent + drawer, overlay & widget background/text)
                    item(key = "appearance-colors") {
                        SettingsGroupCard(title = stringResource(R.string.appearance_group_colors)) {
                            ColorSwatchRow(
                                label = stringResource(R.string.appearance_accent_color),
                                presets = AppearanceSettings.ACCENT_COLOR_PRESETS,
                                selectedColor = appearance.accentColor,
                                onSelectColor = { color ->
                                    onUpdateAppearance { it.copy(accentColor = color) }
                                },
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            ColorSwatchRow(
                                label = stringResource(R.string.appearance_drawer_bg),
                                presets = AppearanceSettings.PANEL_COLOR_PRESETS,
                                selectedColor = appearance.panelBgColor,
                                onSelectColor = { color ->
                                    onUpdateAppearance { it.withPanelBgColor(color) }
                                },
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            ColorSwatchRow(
                                label = stringResource(R.string.appearance_drawer_text),
                                presets = AppearanceSettings.TEXT_COLOR_PRESETS,
                                selectedColor = appearance.panelTextColor,
                                onSelectColor = { color ->
                                    onUpdateAppearance { it.copy(panelTextColor = color) }
                                },
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            ColorSwatchRow(
                                label = stringResource(R.string.appearance_overlay_bg),
                                presets = AppearanceSettings.OVERLAY_COLOR_PRESETS,
                                selectedColor = appearance.overlayBgColor,
                                onSelectColor = { color ->
                                    onUpdateAppearance { it.withOverlayBgColor(color) }
                                },
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            ColorSwatchRow(
                                label = stringResource(R.string.appearance_overlay_text),
                                presets = AppearanceSettings.TEXT_COLOR_PRESETS,
                                selectedColor = appearance.overlayTextColor,
                                onSelectColor = { color ->
                                    onUpdateAppearance { it.copy(overlayTextColor = color) }
                                },
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            ColorSwatchRow(
                                label = stringResource(R.string.appearance_widget_bg),
                                presets = AppearanceSettings.WIDGET_BG_COLOR_PRESETS,
                                selectedColor = appearance.widgetBgColor,
                                allowAlpha = true,
                                onSelectColor = { color ->
                                    onUpdateAppearance { it.withWidgetBgColor(color) }
                                },
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            ColorSwatchRow(
                                label = stringResource(R.string.appearance_widget_text),
                                presets = AppearanceSettings.TEXT_COLOR_PRESETS,
                                selectedColor = appearance.widgetTextColor,
                                onSelectColor = { color ->
                                    onUpdateAppearance { it.copy(widgetTextColor = color) }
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

        // Dedicated Settings bottom menu bar (slides horizontally together with Settings content).
        SettingsBottomMenu(
            activeSection = section,
            onSelectSection = onSelectSection,
            onBackToDrawer = onClose,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun SettingsBottomMenu(
    activeSection: SettingsSection,
    onSelectSection: (SettingsSection) -> Unit,
    onBackToDrawer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val doomusColors = LocalDoomusColors.current
    val backDescription = stringResource(R.string.settings_back_to_drawer)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(doomusColors.pillBg)
            .border(1.dp, doomusColors.pillBorder, RoundedCornerShape(18.dp))
            .padding(4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(44.dp)
                    .height(40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onBackToDrawer)
                    .semantics { contentDescription = backDescription },
                contentAlignment = Alignment.Center,
            ) {
                BackArrowGlyphIcon(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }

            SettingsBottomTabChip(
                label = stringResource(R.string.settings_tab_general),
                selected = activeSection == SettingsSection.General,
                onClick = { onSelectSection(SettingsSection.General) },
                modifier = Modifier.weight(1f),
            )

            SettingsBottomTabChip(
                label = stringResource(R.string.settings_tab_appearance),
                selected = activeSection == SettingsSection.Appearance,
                onClick = { onSelectSection(SettingsSection.Appearance) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SettingsBottomTabChip(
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
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        val doomusColors = LocalDoomusColors.current
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                uncheckedTrackColor = doomusColors.switchUncheckedTrack,
                uncheckedBorderColor = doomusColors.switchUncheckedBorder,
            ),
        )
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
private fun IconPackOptionRow(
    label: String,
    selected: Boolean,
    iconBitmap: ImageBitmap?,
    onClick: () -> Unit,
) {
    val doomusColors = LocalDoomusColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                else doomusColors.subtleBg,
            )
            .border(
                width = 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary
                else doomusColors.subtleBorder,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (iconBitmap != null) {
            Image(
                bitmap = iconBitmap,
                contentDescription = label,
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp)),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(doomusColors.badgeBg),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label.firstOrNull()?.uppercaseChar()?.toString().orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Text(
                text = "✓",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    content: @Composable () -> Unit,
) {
    val doomusColors = LocalDoomusColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(doomusColors.cardBg)
            .border(1.dp, doomusColors.cardBorder, RoundedCornerShape(18.dp))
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
        val doomusColors = LocalDoomusColors.current
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = doomusColors.sliderInactiveTrack,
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
    allowAlpha: Boolean = false,
    onSelectColor: (Long) -> Unit,
) {
    var showPicker by remember { mutableStateOf(false) }
    val isCustomSelected = selectedColor !in presets
    val pickerDescription = stringResource(R.string.color_picker_description)
    val rainbowColors = remember {
        listOf(
            Color(0xFFFF4D4D),
            Color(0xFFFFC145),
            Color(0xFF4ADE80),
            Color(0xFF38BDF8),
            Color(0xFFA78BFA),
            Color(0xFFF472B6),
            Color(0xFFFF4D4D),
        )
    }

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
            val doomusColors = LocalDoomusColors.current
            for (preset in presets) {
                val selected = preset == selectedColor
                val isTransparent = ((preset ushr 24) and 0xFFL) == 0L
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else doomusColors.swatchUnselectedBorder,
                            shape = CircleShape,
                        )
                        .padding(3.dp)
                        .clip(CircleShape)
                        .background(if (isTransparent) doomusColors.subtleBg else Color(preset))
                        .clickable { onSelectColor(preset) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (isTransparent) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawLine(
                                color = doomusColors.danger,
                                start = Offset(size.width * 0.22f, size.height * 0.78f),
                                end = Offset(size.width * 0.78f, size.height * 0.22f),
                                strokeWidth = 2.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }
                    }
                }
            }

            // Custom Color Picker rainbow wheel swatch
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .border(
                        width = if (isCustomSelected) 2.5.dp else 1.dp,
                        color = if (isCustomSelected) MaterialTheme.colorScheme.primary
                        else doomusColors.swatchUnselectedBorder,
                        shape = CircleShape,
                    )
                    .padding(3.dp)
                    .clip(CircleShape)
                    .clickable { showPicker = true }
                    .semantics { contentDescription = pickerDescription },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(brush = Brush.sweepGradient(rainbowColors))
                    if (isCustomSelected) {
                        drawCircle(
                            color = Color(selectedColor),
                            radius = size.minDimension * 0.30f,
                        )
                        drawCircle(
                            color = Color.White,
                            radius = size.minDimension * 0.30f,
                            style = Stroke(width = 1.5.dp.toPx()),
                        )
                    } else {
                        drawCircle(
                            color = doomusColors.popupBg,
                            radius = size.minDimension * 0.22f,
                        )
                    }
                }
            }
        }
    }

    if (showPicker) {
        ColorPickerDialog(
            title = label,
            initialColor = selectedColor,
            allowAlpha = allowAlpha,
            onDismiss = { showPicker = false },
            onConfirm = { picked ->
                showPicker = false
                onSelectColor(picked)
            },
        )
    }
}

@Composable
fun SettingsGearIcon(
    isSettingsOpen: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val progress by animateFloatAsState(
        targetValue = if (isSettingsOpen) 1f else 0f,
        animationSpec = spring(stiffness = 420f),
        label = "gearBackMorph",
    )
    Canvas(modifier = modifier) {
        val gearAlpha = (1f - progress * 1.4f).coerceIn(0f, 1f)
        val arrowAlpha = ((progress - 0.25f) / 0.75f).coerceIn(0f, 1f)
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val minDim = size.minDimension

        if (gearAlpha > 0.01f) {
            val gearColor = color.copy(alpha = color.alpha * gearAlpha)
            val strokeWidth = minDim * 0.105f
            val bodyRadius = minDim * 0.27f
            val toothInner = minDim * 0.33f
            val toothOuter = minDim * 0.44f
            val innerHoleRadius = minDim * 0.11f

            rotate(degrees = progress * 50f, pivot = Offset(cx, cy)) {
                drawCircle(
                    color = gearColor,
                    radius = bodyRadius,
                    center = Offset(cx, cy),
                    style = Stroke(width = strokeWidth),
                )
                drawCircle(
                    color = gearColor,
                    radius = innerHoleRadius,
                    center = Offset(cx, cy),
                    style = Stroke(width = strokeWidth * 0.85f),
                )
                for (i in 0 until 8) {
                    val angle = i * (PI / 4.0)
                    val dx = cos(angle).toFloat()
                    val dy = sin(angle).toFloat()
                    drawLine(
                        color = gearColor,
                        start = Offset(cx + dx * toothInner, cy + dy * toothInner),
                        end = Offset(cx + dx * toothOuter, cy + dy * toothOuter),
                        strokeWidth = strokeWidth * 1.15f,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }

        if (arrowAlpha > 0.01f) {
            val arrowColor = color.copy(alpha = color.alpha * arrowAlpha)
            val strokeWidth = minDim * 0.115f
            val midY = size.height * 0.50f
            drawLine(
                color = arrowColor,
                start = Offset(size.width * 0.78f, midY),
                end = Offset(size.width * 0.22f, midY),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = arrowColor,
                start = Offset(size.width * 0.48f, size.height * 0.24f),
                end = Offset(size.width * 0.22f, midY),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = arrowColor,
                start = Offset(size.width * 0.48f, size.height * 0.76f),
                end = Offset(size.width * 0.22f, midY),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun BackArrowGlyphIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.12f
        val midY = size.height * 0.50f
        drawLine(
            color = color,
            start = Offset(size.width * 0.76f, midY),
            end = Offset(size.width * 0.24f, midY),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.48f, size.height * 0.24f),
            end = Offset(size.width * 0.24f, midY),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.48f, size.height * 0.76f),
            end = Offset(size.width * 0.24f, midY),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
    }
}
