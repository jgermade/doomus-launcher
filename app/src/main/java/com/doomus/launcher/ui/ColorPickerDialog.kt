package com.doomus.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.doomus.launcher.R
import com.doomus.launcher.model.ColorMath
import com.doomus.launcher.ui.theme.LocalDoomusColors
import kotlin.math.roundToInt

@Composable
fun ColorPickerDialog(
    title: String,
    initialColor: Long,
    allowAlpha: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
) {
    val doomusColors = LocalDoomusColors.current
    val initialHsv = remember(initialColor, allowAlpha) {
        val raw = ColorMath.argbToHsv(initialColor)
        if (!allowAlpha) {
            raw.copy(alpha = 1f)
        } else if (raw.alpha == 0f) {
            // Starting from fully transparent: default to visible dark slate at 80% so user sees color moves.
            ColorMath.argbToHsv(0xCC161B24L)
        } else {
            raw
        }
    }

    var hue by remember { mutableFloatStateOf(initialHsv.hue) }
    var saturation by remember { mutableFloatStateOf(initialHsv.saturation) }
    var value by remember { mutableFloatStateOf(initialHsv.value) }
    var alpha by remember { mutableFloatStateOf(if (allowAlpha) initialHsv.alpha else 1f) }

    val currentArgb = ColorMath.hsvToArgb(
        hue = hue,
        saturation = saturation,
        value = value,
        alpha = if (allowAlpha) alpha else 1f,
    )
    val hexState = rememberTextFieldState(
        initialText = ColorMath.formatHex(currentArgb, includeAlpha = allowAlpha),
    )
    var suppressHexParse by remember { mutableStateOf(false) }

    // Keep Hex field synced when user drags pads/sliders.
    LaunchedEffect(currentArgb) {
        val formatted = ColorMath.formatHex(currentArgb, includeAlpha = allowAlpha)
        if (!hexState.text.toString().equals(formatted, ignoreCase = true)) {
            suppressHexParse = true
            hexState.setTextAndPlaceCursorAtEnd(formatted)
            suppressHexParse = false
        }
    }

    // Parse manual Hex edits back into HSV sliders.
    LaunchedEffect(hexState) {
        snapshotFlow { hexState.text.toString() }.collect { text ->
            if (suppressHexParse) return@collect
            val defaultAlphaInt = if (allowAlpha) (alpha * 255f).roundToInt() else 0xFF
            val parsed = ColorMath.parseHex(text, defaultAlpha = defaultAlphaInt) ?: return@collect
            val clamped = if (allowAlpha) parsed else (0xFF000000L or (parsed and 0x00FFFFFFL))
            if (clamped != currentArgb) {
                val next = ColorMath.argbToHsv(clamped)
                hue = next.hue
                saturation = next.saturation
                value = next.value
                alpha = if (allowAlpha) next.alpha else 1f
            }
        }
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
            // Header: title + live swatch preview
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, doomusColors.swatchUnselectedBorder, CircleShape)
                        .padding(2.dp)
                        .clip(CircleShape),
                ) {
                    CheckerboardBackground(modifier = Modifier.fillMaxSize())
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(currentArgb)),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 2D Saturation × Brightness pad
            SaturationValuePad(
                hue = hue,
                saturation = saturation,
                value = value,
                onChange = { s, v ->
                    saturation = s
                    value = v
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp),
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Hue spectrum bar
            HueSpectrumBar(
                hue = hue,
                onHueChange = { hue = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp),
            )

            if (allowAlpha) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.color_picker_opacity),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${(alpha * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                AlphaBar(
                    opaqueRgb = ColorMath.hsvToArgb(hue, saturation, value, 1f),
                    alpha = alpha,
                    onAlphaChange = { alpha = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Hex code field
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(doomusColors.subtleBg)
                    .border(1.dp, doomusColors.subtleBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.color_picker_hex),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.width(10.dp))
                BasicTextField(
                    state = hexState,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        imeAction = ImeAction.Done,
                    ),
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Actions: Cancel & Apply
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(doomusColors.chipUnselectedBg)
                        .clickable(onClick = onDismiss)
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.color_picker_cancel),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.24f))
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                            RoundedCornerShape(12.dp),
                        )
                        .clickable { onConfirm(currentArgb) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.color_picker_apply),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun SaturationValuePad(
    hue: Float,
    saturation: Float,
    value: Float,
    onChange: (saturation: Float, value: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var padSize by remember { mutableStateOf(IntSize.Zero) }
    val pureHueColor = Color(ColorMath.hsvToArgb(hue, 1f, 1f, 1f))
    val activeColor = Color(ColorMath.hsvToArgb(hue, saturation, value, 1f))

    fun updateFromOffset(offset: Offset) {
        if (padSize.width <= 0 || padSize.height <= 0) return
        val nextS = (offset.x / padSize.width.toFloat()).coerceIn(0f, 1f)
        val nextV = (1f - offset.y / padSize.height.toFloat()).coerceIn(0f, 1f)
        onChange(nextS, nextV)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .onSizeChanged { padSize = it }
            .pointerInput(Unit) {
                detectTapGestures { offset -> updateFromOffset(offset) }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset -> updateFromOffset(offset) },
                    onDrag = { change, _ ->
                        change.consume()
                        updateFromOffset(change.position)
                    },
                )
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.White, pureHueColor),
                ),
            )
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black),
                ),
            )

            val thumbX = (saturation * size.width).coerceIn(0f, size.width)
            val thumbY = ((1f - value) * size.height).coerceIn(0f, size.height)
            val radius = 10.dp.toPx()
            drawCircle(
                color = activeColor,
                radius = radius,
                center = Offset(thumbX, thumbY),
            )
            drawCircle(
                color = Color.White,
                radius = radius,
                center = Offset(thumbX, thumbY),
                style = Stroke(width = 2.5.dp.toPx()),
            )
            drawCircle(
                color = Color(0x55000000),
                radius = radius + 1.5.dp.toPx(),
                center = Offset(thumbX, thumbY),
                style = Stroke(width = 1.dp.toPx()),
            )
        }
    }
}

@Composable
private fun HueSpectrumBar(
    hue: Float,
    onHueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var barSize by remember { mutableStateOf(IntSize.Zero) }
    val spectrumColors = remember {
        listOf(
            Color(0xFFFF0000),
            Color(0xFFFFFF00),
            Color(0xFF00FF00),
            Color(0xFF00FFFF),
            Color(0xFF0000FF),
            Color(0xFFFF00FF),
            Color(0xFFFF0000),
        )
    }

    fun updateFromX(x: Float) {
        if (barSize.width <= 0) return
        val frac = (x / barSize.width.toFloat()).coerceIn(0f, 1f)
        onHueChange(frac * 360f)
    }

    Box(
        modifier = modifier
            .clip(CircleShape)
            .onSizeChanged { barSize = it }
            .pointerInput(Unit) {
                detectTapGestures { offset -> updateFromX(offset.x) }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset -> updateFromX(offset.x) },
                    onDrag = { change, _ ->
                        change.consume()
                        updateFromX(change.position.x)
                    },
                )
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRoundRect(
                brush = Brush.horizontalGradient(spectrumColors),
                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
            )
            val thumbRadius = (size.height / 2f - 2.dp.toPx()).coerceAtLeast(6.dp.toPx())
            val thumbX = ((hue / 360f) * size.width).coerceIn(thumbRadius, size.width - thumbRadius)
            val thumbColor = Color(ColorMath.hsvToArgb(hue, 1f, 1f, 1f))
            drawCircle(
                color = thumbColor,
                radius = thumbRadius,
                center = Offset(thumbX, size.height / 2f),
            )
            drawCircle(
                color = Color.White,
                radius = thumbRadius,
                center = Offset(thumbX, size.height / 2f),
                style = Stroke(width = 2.5.dp.toPx()),
            )
        }
    }
}

@Composable
private fun AlphaBar(
    opaqueRgb: Long,
    alpha: Float,
    onAlphaChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var barSize by remember { mutableStateOf(IntSize.Zero) }

    fun updateFromX(x: Float) {
        if (barSize.width <= 0) return
        onAlphaChange((x / barSize.width.toFloat()).coerceIn(0f, 1f))
    }

    Box(
        modifier = modifier
            .clip(CircleShape)
            .onSizeChanged { barSize = it }
            .pointerInput(Unit) {
                detectTapGestures { offset -> updateFromX(offset.x) }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset -> updateFromX(offset.x) },
                    onDrag = { change, _ ->
                        change.consume()
                        updateFromX(change.position.x)
                    },
                )
            },
    ) {
        CheckerboardBackground(modifier = Modifier.fillMaxSize())
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, Color(opaqueRgb)),
                ),
                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
            )
            val thumbRadius = (size.height / 2f - 2.dp.toPx()).coerceAtLeast(6.dp.toPx())
            val thumbX = (alpha * size.width).coerceIn(thumbRadius, size.width - thumbRadius)
            drawCircle(
                color = Color(opaqueRgb).copy(alpha = alpha),
                radius = thumbRadius,
                center = Offset(thumbX, size.height / 2f),
            )
            drawCircle(
                color = Color.White,
                radius = thumbRadius,
                center = Offset(thumbX, size.height / 2f),
                style = Stroke(width = 2.5.dp.toPx()),
            )
        }
    }
}

@Composable
private fun CheckerboardBackground(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cell = 6.dp.toPx()
        val cols = (size.width / cell).toInt() + 1
        val rows = (size.height / cell).toInt() + 1
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val color = if ((r + c) % 2 == 0) Color(0xFFCCCCCC) else Color(0xFF888888)
                drawRect(
                    color = color,
                    topLeft = Offset(c * cell, r * cell),
                    size = Size(cell, cell),
                )
            }
        }
    }
}
