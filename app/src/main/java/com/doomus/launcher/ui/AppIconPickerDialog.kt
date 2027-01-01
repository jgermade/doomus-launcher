package com.doomus.launcher.ui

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.doomus.launcher.R
import com.doomus.launcher.data.AppIconChoices
import com.doomus.launcher.data.IconPackManager
import com.doomus.launcher.model.ComponentKey
import com.doomus.launcher.model.CustomIconSpec
import com.doomus.launcher.ui.theme.LocalDoomusColors

@Composable
fun AppIconPickerDialog(
    appKey: ComponentKey,
    appLabel: String,
    currentSpec: CustomIconSpec?,
    accentColorArgb: Int,
    iconPackManager: IconPackManager,
    onSelectIcon: (CustomIconSpec?) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val doomusColors = LocalDoomusColors.current
    val densityDpi = context.resources.displayMetrics.densityDpi

    val defaultLabel = stringResource(R.string.icon_picker_default)
    val originalLabel = stringResource(R.string.icon_picker_original)
    val monochromeLabel = stringResource(R.string.icon_picker_monochrome)
    val altPrefix = stringResource(R.string.icon_picker_alt_prefix)

    var choices by remember(appKey) { mutableStateOf<AppIconChoices?>(null) }
    var selectedPackIndex by remember(appKey) { mutableIntStateOf(0) }
    val searchState = rememberTextFieldState()

    LaunchedEffect(appKey, accentColorArgb, iconPackManager) {
        choices = iconPackManager.loadIconChoicesForApp(
            key = appKey,
            defaultLabel = defaultLabel,
            originalLabel = originalLabel,
            monochromeLabel = monochromeLabel,
            altLabelPrefix = altPrefix,
            accentColorArgb = accentColorArgb,
            densityDpi = densityDpi,
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(doomusColors.popupBg)
                .border(1.dp, doomusColors.popupBorder, RoundedCornerShape(24.dp))
                .padding(18.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.icon_picker_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = appLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "✕",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            val loaded = choices
            if (loaded == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.icon_picker_loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                // Section 1: App's own choices (Default, Original, Monochrome, Alternate APK icons)
                Text(
                    text = stringResource(R.string.icon_picker_app_icons),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    for (choice in loaded.appChoices) {
                        val selected = choice.spec == currentSpec
                        Column(
                            modifier = Modifier
                                .width(76.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                    else doomusColors.subtleBg,
                                )
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else doomusColors.subtleBorder,
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .clickable { onSelectIcon(choice.spec) }
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Image(
                                bitmap = choice.preview,
                                contentDescription = choice.label,
                                modifier = Modifier.size(44.dp),
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = choice.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Section 2: Installed Icon Packs (with suggested variants + full search)
                Text(
                    text = stringResource(R.string.icon_picker_pack_icons),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (loaded.packSections.isEmpty()) {
                    Text(
                        text = stringResource(R.string.icon_picker_no_packs_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    val safeIndex = selectedPackIndex.coerceIn(0, loaded.packSections.lastIndex)
                    val activeSection = loaded.packSections[safeIndex]

                    if (loaded.packSections.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            loaded.packSections.forEachIndexed { idx, section ->
                                val selected = idx == safeIndex
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                                            else doomusColors.chipUnselectedBg,
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary
                                            else Color.Transparent,
                                            shape = RoundedCornerShape(10.dp),
                                        )
                                        .clickable { selectedPackIndex = idx }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = section.packLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    // Search bar inside pack
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(doomusColors.searchBarBg)
                            .border(1.dp, doomusColors.subtleBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BasicTextField(
                            state = searchState,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            textStyle = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            decorator = { inner ->
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    if (searchState.text.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.icon_picker_search_placeholder),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    inner()
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                        if (searchState.text.isNotEmpty()) {
                            Text(
                                text = "✕",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { searchState.clearText() }
                                    .padding(horizontal = 4.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    val query = searchState.text.toString().trim().lowercase()
                    val filteredDrawables = remember(activeSection, query) {
                        if (query.isEmpty()) {
                            val remaining = activeSection.allDrawables.filter {
                                it !in activeSection.suggestedDrawables
                            }
                            activeSection.suggestedDrawables + remaining
                        } else {
                            activeSection.allDrawables.filter { it.lowercase().contains(query) }
                        }
                    }

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 260.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(
                            items = filteredDrawables,
                            key = { "${activeSection.packPackage}/$it" },
                        ) { drawableName ->
                            val spec = CustomIconSpec.IconPackDrawable(
                                packPackage = activeSection.packPackage,
                                drawableName = drawableName,
                            )
                            val selected = currentSpec == spec
                            PackDrawableTile(
                                packPackage = activeSection.packPackage,
                                drawableName = drawableName,
                                selected = selected,
                                iconPackManager = iconPackManager,
                                onClick = { onSelectIcon(spec) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PackDrawableTile(
    packPackage: String,
    drawableName: String,
    selected: Boolean,
    iconPackManager: IconPackManager,
    onClick: () -> Unit,
) {
    val doomusColors = LocalDoomusColors.current
    var bitmap by remember(packPackage, drawableName) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(packPackage, drawableName) {
        bitmap = iconPackManager.loadPackDrawableBitmap(packPackage, drawableName)
    }

    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                else doomusColors.subtleBg,
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary
                else doomusColors.subtleBorder,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded,
                contentDescription = drawableName,
                modifier = Modifier.size(40.dp),
            )
        }
    }
}
