package com.doomus.launcher.model

object PanelAutoScroll {

    /**
     * Computes signed vertical scroll velocity (px/sec) for auto-scrolling a container while
     * dragging a pointer at [pointerY] inside `[gridTop, gridBottom]`.
     *
     * - Negative velocity scrolls backward (revealing hidden items above, such as pinned rows).
     * - Positive velocity scrolls forward (revealing hidden items below).
     * - Zero when pointer is outside the edge zones or cannot scroll further in that direction.
     */
    fun computeVelocityPxPerSec(
        pointerY: Float,
        gridTop: Float,
        gridBottom: Float,
        edgeZonePx: Float,
        maxSpeedPxPerSec: Float,
        canScrollBackward: Boolean,
        canScrollForward: Boolean,
    ): Float {
        if (gridBottom <= gridTop || edgeZonePx <= 0f || maxSpeedPxPerSec <= 0f) return 0f

        val topZoneEnd = gridTop + edgeZonePx
        val bottomZoneStart = gridBottom - edgeZonePx

        return when {
            canScrollBackward && pointerY < topZoneEnd -> {
                val depth = ((topZoneEnd - pointerY) / edgeZonePx).coerceIn(0f, 1f)
                -maxSpeedPxPerSec * depth
            }

            canScrollForward && pointerY > bottomZoneStart && pointerY <= gridBottom + edgeZonePx -> {
                val depth = ((pointerY - bottomZoneStart) / edgeZonePx).coerceIn(0f, 1f)
                maxSpeedPxPerSec * depth
            }

            else -> 0f
        }
    }
}
