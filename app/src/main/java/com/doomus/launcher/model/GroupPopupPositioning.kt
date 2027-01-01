package com.doomus.launcher.model

import kotlin.math.roundToInt

data class PopupOffset(
    val x: Int,
    val y: Int,
)

object GroupPopupPositioning {

    /**
     * Computes top-left pixel coordinates to position a group popup centered directly over
     * ([anchorCenterX], [anchorCenterY]), clamped inside the safe screen bounds so the card
     * never clips off-screen near the dock or side edges.
     */
    fun computeTopLeft(
        anchorCenterX: Float?,
        anchorCenterY: Float?,
        popupWidthPx: Float,
        popupHeightPx: Float,
        screenWidthPx: Float,
        screenHeightPx: Float,
        topInsetPx: Float,
        bottomInsetPx: Float,
        marginPx: Float,
    ): PopupOffset {
        val minLeft = marginPx
        val maxLeft = (screenWidthPx - popupWidthPx - marginPx).coerceAtLeast(minLeft)
        val minTop = topInsetPx + marginPx
        val maxTop = (screenHeightPx - bottomInsetPx - popupHeightPx - marginPx).coerceAtLeast(minTop)

        val desiredLeft = if (anchorCenterX != null) {
            anchorCenterX - popupWidthPx / 2f
        } else {
            (screenWidthPx - popupWidthPx) / 2f
        }
        val desiredTop = if (anchorCenterY != null) {
            anchorCenterY - popupHeightPx / 2f
        } else {
            (screenHeightPx - popupHeightPx) / 2f
        }

        return PopupOffset(
            x = desiredLeft.coerceIn(minLeft, maxLeft).roundToInt(),
            y = desiredTop.coerceIn(minTop, maxTop).roundToInt(),
        )
    }
}
