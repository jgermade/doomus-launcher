package com.doomus.launcher.model

import kotlin.math.abs

enum class PanelSnapDetent {
    Open,
    Half,
    Closed,
}

object PanelSnapPhysics {

    /** Below this speed, release is treated as stationary -> snap strictly to closest detent. */
    const val STATIONARY_VELOCITY_DP_PER_SEC = 450f

    /** At or above this speed, a quick flick skips directly to the far end in its direction. */
    const val FAST_FLICK_VELOCITY_DP_PER_SEC = 1700f

    /** Effective inertia time constant used to project natural deceleration distance. */
    const val INERTIA_PROJECTION_SECONDS = 0.16f

    /**
     * Resolves the target detent for a panel released at [currentOffsetPx] with vertical
     * velocity [velocityPxPerSec] (negative = moving up toward Open, positive = moving down
     * toward Closed).
     *
     * Offsets satisfy: [openOffsetPx] <= [halfOffsetPx] <= [closedOffsetPx].
     */
    fun resolveTargetDetent(
        currentOffsetPx: Float,
        velocityPxPerSec: Float,
        openOffsetPx: Float,
        halfOffsetPx: Float,
        closedOffsetPx: Float,
        density: Float,
    ): PanelSnapDetent {
        val safeDensity = density.coerceAtLeast(0.5f)
        val stationaryThreshold = STATIONARY_VELOCITY_DP_PER_SEC * safeDensity
        val fastFlickThreshold = FAST_FLICK_VELOCITY_DP_PER_SEC * safeDensity
        val absVelocity = abs(velocityPxPerSec)

        // 1. Finger stopped before release -> purely closest anchor by current position.
        if (absVelocity < stationaryThreshold) {
            return closestDetent(currentOffsetPx, openOffsetPx, halfOffsetPx, closedOffsetPx)
        }

        // 2. Fast flick -> glide straight to the extreme in the swipe direction without snagging on Half.
        if (absVelocity >= fastFlickThreshold) {
            return if (velocityPxPerSec < 0f) PanelSnapDetent.Open else PanelSnapDetent.Closed
        }

        // 3. Moderate release in motion -> project inertia forward along the swipe direction,
        //    ensuring at least a clean step to the next detent in that direction.
        val projectedOffset = (currentOffsetPx + velocityPxPerSec * INERTIA_PROJECTION_SECONDS)
            .coerceIn(openOffsetPx, closedOffsetPx)
        val projectedDetent = closestDetent(projectedOffset, openOffsetPx, halfOffsetPx, closedOffsetPx)

        return if (velocityPxPerSec < 0f) {
            // Moving upward toward Open: never fall back down to Closed.
            when {
                projectedDetent == PanelSnapDetent.Open -> PanelSnapDetent.Open
                currentOffsetPx <= halfOffsetPx -> PanelSnapDetent.Open
                else -> PanelSnapDetent.Half
            }
        } else {
            // Moving downward toward Closed: never bounce back up to Open.
            when {
                projectedDetent == PanelSnapDetent.Closed -> PanelSnapDetent.Closed
                currentOffsetPx >= halfOffsetPx -> PanelSnapDetent.Closed
                else -> PanelSnapDetent.Half
            }
        }
    }

    fun closestDetent(
        offsetPx: Float,
        openOffsetPx: Float,
        halfOffsetPx: Float,
        closedOffsetPx: Float,
    ): PanelSnapDetent {
        val distOpen = abs(offsetPx - openOffsetPx)
        val distHalf = abs(offsetPx - halfOffsetPx)
        val distClosed = abs(offsetPx - closedOffsetPx)

        return when {
            distOpen <= distHalf && distOpen <= distClosed -> PanelSnapDetent.Open
            distClosed <= distHalf && distClosed <= distOpen -> PanelSnapDetent.Closed
            else -> PanelSnapDetent.Half
        }
    }
}
