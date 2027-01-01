package com.doomus.launcher.model

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class HsvColor(
    val hue: Float,
    val saturation: Float,
    val value: Float,
    val alpha: Float = 1f,
)

object ColorMath {

    fun argbToHsv(argb: Long): HsvColor {
        val a = ((argb ushr 24) and 0xFFL).toFloat() / 255f
        val r = ((argb ushr 16) and 0xFFL).toFloat() / 255f
        val g = ((argb ushr 8) and 0xFFL).toFloat() / 255f
        val b = (argb and 0xFFL).toFloat() / 255f

        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val delta = maxC - minC

        val hue = when {
            delta == 0f -> 0f
            maxC == r -> 60f * (((g - b) / delta) % 6f)
            maxC == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }

        val saturation = if (maxC == 0f) 0f else delta / maxC
        return HsvColor(
            hue = hue.coerceIn(0f, 360f),
            saturation = saturation.coerceIn(0f, 1f),
            value = maxC.coerceIn(0f, 1f),
            alpha = a.coerceIn(0f, 1f),
        )
    }

    fun hsvToArgb(
        hue: Float,
        saturation: Float,
        value: Float,
        alpha: Float = 1f,
    ): Long {
        val h = ((hue % 360f) + 360f) % 360f
        val s = saturation.coerceIn(0f, 1f)
        val v = value.coerceIn(0f, 1f)
        val a = (alpha.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)

        val c = v * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = v - c

        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }

        val r = ((r1 + m) * 255f).roundToInt().coerceIn(0, 255)
        val g = ((g1 + m) * 255f).roundToInt().coerceIn(0, 255)
        val b = ((b1 + m) * 255f).roundToInt().coerceIn(0, 255)

        return (a.toLong() shl 24) or
            (r.toLong() shl 16) or
            (g.toLong() shl 8) or
            b.toLong()
    }

    fun formatHex(argb: Long, includeAlpha: Boolean): String {
        return if (includeAlpha) {
            val masked = argb and 0xFFFFFFFFL
            "#" + masked.toString(16).uppercase().padStart(8, '0')
        } else {
            val masked = argb and 0x00FFFFFFL
            "#" + masked.toString(16).uppercase().padStart(6, '0')
        }
    }

    fun parseHex(input: String, defaultAlpha: Int = 0xFF): Long? {
        val cleaned = input.trim().removePrefix("#")
        return when (cleaned.length) {
            6 -> {
                val rgb = cleaned.toLongOrNull(16) ?: return null
                ((defaultAlpha.coerceIn(0, 255).toLong()) shl 24) or (rgb and 0x00FFFFFFL)
            }
            8 -> cleaned.toLongOrNull(16)?.and(0xFFFFFFFFL)
            else -> null
        }
    }
}
