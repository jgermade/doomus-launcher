package com.doomus.launcher.model

import org.junit.Assert.assertEquals
import org.junit.Test

class GroupPopupPositioningTest {

    @Test
    fun centersDirectlyOverAnchorWhenInsideBounds() {
        val pos = GroupPopupPositioning.computeTopLeft(
            anchorCenterX = 500f,
            anchorCenterY = 900f,
            popupWidthPx = 300f,
            popupHeightPx = 260f,
            screenWidthPx = 1080f,
            screenHeightPx = 2400f,
            topInsetPx = 80f,
            bottomInsetPx = 60f,
            marginPx = 32f,
        )
        assertEquals(PopupOffset(x = 350, y = 770), pos)
    }

    @Test
    fun clampsNearEdgesAndDockWithoutClippingOffScreen() {
        // Bottom-left dock icon -> clamps to left margin and above bottom inset + margin
        val bottomLeft = GroupPopupPositioning.computeTopLeft(
            anchorCenterX = 80f,
            anchorCenterY = 2300f,
            popupWidthPx = 320f,
            popupHeightPx = 300f,
            screenWidthPx = 1080f,
            screenHeightPx = 2400f,
            topInsetPx = 80f,
            bottomInsetPx = 60f,
            marginPx = 32f,
        )
        assertEquals(PopupOffset(x = 32, y = 2008), bottomLeft)

        // Top-right icon -> clamps to right margin and below status bar + margin
        val topRight = GroupPopupPositioning.computeTopLeft(
            anchorCenterX = 1020f,
            anchorCenterY = 120f,
            popupWidthPx = 320f,
            popupHeightPx = 300f,
            screenWidthPx = 1080f,
            screenHeightPx = 2400f,
            topInsetPx = 80f,
            bottomInsetPx = 60f,
            marginPx = 32f,
        )
        assertEquals(PopupOffset(x = 728, y = 112), topRight)
    }
}
