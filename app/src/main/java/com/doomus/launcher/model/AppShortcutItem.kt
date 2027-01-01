package com.doomus.launcher.model

import kotlin.math.roundToInt

data class AppShortcutItem(
    val id: String,
    val packageName: String,
    val userSerial: Long,
    val label: String,
)

object ContextMenuPositioning {

    /**
     * Positions a contextual menu directly above ([anchorCenterX], [anchorTopY]) when there is
     * enough vertical space, otherwise flips it directly below [anchorBottomY], clamped inside the
     * safe screen bounds.
     */
    fun computeTopLeft(
        anchorCenterX: Float,
        anchorTopY: Float,
        anchorBottomY: Float,
        popupWidthPx: Float,
        popupHeightPx: Float,
        screenWidthPx: Float,
        screenHeightPx: Float,
        topInsetPx: Float,
        bottomInsetPx: Float,
        marginPx: Float,
        gapPx: Float,
    ): PopupOffset {
        val minLeft = marginPx
        val maxLeft = (screenWidthPx - popupWidthPx - marginPx).coerceAtLeast(minLeft)
        val minTop = topInsetPx + marginPx
        val maxTop = (screenHeightPx - bottomInsetPx - popupHeightPx - marginPx).coerceAtLeast(minTop)

        val desiredLeft = anchorCenterX - popupWidthPx / 2f
        val aboveTop = anchorTopY - gapPx - popupHeightPx
        val belowTop = anchorBottomY + gapPx

        val desiredTop = if (aboveTop >= minTop) {
            aboveTop
        } else if (belowTop + popupHeightPx <= screenHeightPx - bottomInsetPx - marginPx) {
            belowTop
        } else {
            // Neither side fits completely without clamping; pick whichever side has more space.
            val spaceAbove = anchorTopY - minTop
            val spaceBelow = (screenHeightPx - bottomInsetPx - marginPx) - anchorBottomY
            if (spaceAbove >= spaceBelow) aboveTop else belowTop
        }

        return PopupOffset(
            x = desiredLeft.coerceIn(minLeft, maxLeft).roundToInt(),
            y = desiredTop.coerceIn(minTop, maxTop).roundToInt(),
        )
    }
}
