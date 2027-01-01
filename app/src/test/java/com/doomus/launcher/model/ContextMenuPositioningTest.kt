package com.doomus.launcher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContextMenuPositioningTest {

    @Test
    fun computeTopLeft_placesAboveAnchorWhenSpaceAllowsAndClampsHorizontally() {
        val offset = ContextMenuPositioning.computeTopLeft(
            anchorCenterX = 500f,
            anchorTopY = 800f,
            anchorBottomY = 900f,
            popupWidthPx = 400f,
            popupHeightPx = 300f,
            screenWidthPx = 1080f,
            screenHeightPx = 2200f,
            topInsetPx = 80f,
            bottomInsetPx = 60f,
            marginPx = 24f,
            gapPx = 16f,
        )
        // Centered at x = 500 - 200 = 300; placed above at y = 800 - 16 - 300 = 484
        assertEquals(PopupOffset(x = 300, y = 484), offset)

        // Near left edge -> clamped to marginPx (24)
        val leftClamped = ContextMenuPositioning.computeTopLeft(
            anchorCenterX = 80f,
            anchorTopY = 800f,
            anchorBottomY = 900f,
            popupWidthPx = 400f,
            popupHeightPx = 300f,
            screenWidthPx = 1080f,
            screenHeightPx = 2200f,
            topInsetPx = 80f,
            bottomInsetPx = 60f,
            marginPx = 24f,
            gapPx = 16f,
        )
        assertEquals(24, leftClamped.x)

        // Near right edge -> clamped to 1080 - 400 - 24 = 656
        val rightClamped = ContextMenuPositioning.computeTopLeft(
            anchorCenterX = 1020f,
            anchorTopY = 800f,
            anchorBottomY = 900f,
            popupWidthPx = 400f,
            popupHeightPx = 300f,
            screenWidthPx = 1080f,
            screenHeightPx = 2200f,
            topInsetPx = 80f,
            bottomInsetPx = 60f,
            marginPx = 24f,
            gapPx = 16f,
        )
        assertEquals(656, rightClamped.x)
    }

    @Test
    fun computeTopLeft_flipsBelowAnchorWhenTooCloseToTopEdge() {
        val offset = ContextMenuPositioning.computeTopLeft(
            anchorCenterX = 540f,
            anchorTopY = 180f,
            anchorBottomY = 280f,
            popupWidthPx = 400f,
            popupHeightPx = 300f,
            screenWidthPx = 1080f,
            screenHeightPx = 2200f,
            topInsetPx = 80f,
            bottomInsetPx = 60f,
            marginPx = 24f,
            gapPx = 16f,
        )
        // Not enough room above (180 - 16 - 300 < 104), so flips below: 280 + 16 = 296
        assertEquals(PopupOffset(x = 340, y = 296), offset)
        assertTrue(offset.y >= 280)
    }
}
