package com.doomus.launcher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ColorMathTest {

    @Test
    fun hsvRoundTrip_preservesRgbAndAlpha() {
        val samples = listOf(
            0xFF58A6FFL,
            0xFF14171FL,
            0xFFF4F6FAL,
            0xCC161B24L,
            0x00000000L,
            0xFF34D399L,
            0xFFFFFFFFL,
        )
        for (color in samples) {
            val hsv = ColorMath.argbToHsv(color)
            val rebuilt = ColorMath.hsvToArgb(hsv.hue, hsv.saturation, hsv.value, hsv.alpha)
            assertEquals("Round-trip mismatch for ${ColorMath.formatHex(color, true)}", color, rebuilt)
        }
    }

    @Test
    fun formatAndParseHex_handlesRgbAndArgb() {
        assertEquals("#58A6FF", ColorMath.formatHex(0xFF58A6FFL, includeAlpha = false))
        assertEquals("#CC161B24", ColorMath.formatHex(0xCC161B24L, includeAlpha = true))
        assertEquals(0xFF58A6FFL, ColorMath.parseHex("#58A6FF"))
        assertEquals(0xFF58A6FFL, ColorMath.parseHex("58a6ff"))
        assertEquals(0xCC161B24L, ColorMath.parseHex("#CC161B24"))
        assertNull(ColorMath.parseHex("#12345"))
        assertNull(ColorMath.parseHex("#ZZZZZZ"))
    }
}
