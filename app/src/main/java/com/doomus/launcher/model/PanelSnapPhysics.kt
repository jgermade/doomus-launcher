package com.doomus.launcher.model

import kotlin.math.abs

enum class PanelSnapDetent {
    Open,
    Half,
    Closed,
}

object PanelSnapPhysics {

    /** Below this speed, release is treated as stationary. */
    const val STATIONARY_VELOCITY_DP_PER_SEC = 450f

    /** At or above this speed, a quick flick skips directly to the far end in its direction. */
    const val FAST_FLICK_VELOCITY_DP_PER_SEC = 1600f

    /** Effective inertia time constant used to project natural deceleration distance. */
    const val INERTIA_PROJECTION_SECONDS = 0.16f

    /** Minimal upward displacement above Closed (dock) to settle in Half when released stationary. */
    const val DOCK_PROMOTE_TO_HALF_DP = 28f

    /** Minimal upward displacement above Half required to promote Half -> Open on stationary release. */
    const val HALF_PROMOTE_UP_DP = 12f

    /** Minimal downward displacement below Half required to dismiss Half -> Closed on stationary release. */
    const val HALF_DISMISS_DOWN_DP = 28f

    /**
     * Resolves the target detent for a panel starting from [startDetent] and released at
     * [currentOffsetPx] with vertical velocity [velocityPxPerSec] (negative = up toward Open,
     * positive = down toward Closed).
     *
     * When [hasHalfDetent] is false (pinnedRows == 1), only Open and Closed are considered.
     * Offsets satisfy: [openOffsetPx] <= [halfOffsetPx] <= [closedOffsetPx].
     */
    fun resolveTargetDetent(
        startDetent: PanelSnapDetent,
        currentOffsetPx: Float,
        velocityPxPerSec: Float,
        openOffsetPx: Float,
        halfOffsetPx: Float,
        closedOffsetPx: Float,
        density: Float,
        hasHalfDetent: Boolean = true,
    ): PanelSnapDetent {
        val safeDensity = density.coerceAtLeast(0.5f)
        val stationaryThreshold = STATIONARY_VELOCITY_DP_PER_SEC * safeDensity
        val fastFlickThreshold = FAST_FLICK_VELOCITY_DP_PER_SEC * safeDensity
        val absVelocity = abs(velocityPxPerSec)

        // Two-detent mode (pinnedRows == 1): smoothly choose strictly between Closed and Open.
        if (!hasHalfDetent) {
            if (absVelocity >= stationaryThreshold) {
                return if (velocityPxPerSec < 0f) PanelSnapDetent.Open else PanelSnapDetent.Closed
            }
            val mid = (openOffsetPx + closedOffsetPx) / 2f
            return if (currentOffsetPx <= mid) PanelSnapDetent.Open else PanelSnapDetent.Closed
        }

        val dockPromotePx = DOCK_PROMOTE_TO_HALF_DP * safeDensity
        val promoteUpPx = HALF_PROMOTE_UP_DP * safeDensity
        val dismissDownPx = HALF_DISMISS_DOWN_DP * safeDensity
        val dockToHalfMid = (halfOffsetPx + closedOffsetPx) / 2f

        // 1. Fast flick -> glide straight to Open or Closed without snagging on Half.
        if (absVelocity >= fastFlickThreshold) {
            return if (velocityPxPerSec < 0f) PanelSnapDetent.Open else PanelSnapDetent.Closed
        }

        // 2. Stationary release -> purely by position.
        if (absVelocity < stationaryThreshold) {
            return when {
                // Pulled above Half -> always Open (except tiny jitter if already resting at Half).
                currentOffsetPx < halfOffsetPx - promoteUpPx -> PanelSnapDetent.Open

                currentOffsetPx < halfOffsetPx -> {
                    if (startDetent == PanelSnapDetent.Half) PanelSnapDetent.Half
                    else PanelSnapDetent.Open
                }

                // Starting from Closed (dock): pulling up past 28dp (showing 1..pinnedRows) settles at Half.
                startDetent == PanelSnapDetent.Closed -> {
                    if (currentOffsetPx < closedOffsetPx - dockPromotePx) {
                        PanelSnapDetent.Half
                    } else {
                        PanelSnapDetent.Closed
                    }
                }

                // Starting from Half: pulling down > 28dp closes to Dock.
                startDetent == PanelSnapDetent.Half -> {
                    if (currentOffsetPx > halfOffsetPx + dismissDownPx) {
                        PanelSnapDetent.Closed
                    } else {
                        PanelSnapDetent.Half
                    }
                }

                // Starting from Open and dragged down into [half .. closed]:
                currentOffsetPx < closedOffsetPx - dockPromotePx -> PanelSnapDetent.Half
                else -> PanelSnapDetent.Closed
            }
        }

        // 3. Moderate release in motion -> project inertia forward in swipe direction.
        val projectedOffset = (currentOffsetPx + velocityPxPerSec * INERTIA_PROJECTION_SECONDS)
            .coerceIn(openOffsetPx, closedOffsetPx)

        return if (velocityPxPerSec < 0f) {
            when {
                startDetent == PanelSnapDetent.Half -> PanelSnapDetent.Open
                currentOffsetPx < halfOffsetPx -> PanelSnapDetent.Open
                projectedOffset < halfOffsetPx -> PanelSnapDetent.Open
                else -> PanelSnapDetent.Half
            }
        } else {
            when {
                startDetent == PanelSnapDetent.Half -> PanelSnapDetent.Closed
                currentOffsetPx > halfOffsetPx -> PanelSnapDetent.Closed
                projectedOffset > dockToHalfMid -> PanelSnapDetent.Closed
                else -> PanelSnapDetent.Half
            }
        }
    }

    /**
     * Returns true if [offsetPx] is already settled at any valid anchor within [tolerancePx].
     */
    fun isRestingAtAnchor(
        offsetPx: Float,
        openOffsetPx: Float,
        halfOffsetPx: Float,
        closedOffsetPx: Float,
        hasHalfDetent: Boolean,
        tolerancePx: Float = 0.5f,
    ): Boolean {
        if (abs(offsetPx - openOffsetPx) <= tolerancePx) return true
        if (abs(offsetPx - closedOffsetPx) <= tolerancePx) return true
        if (hasHalfDetent && abs(offsetPx - halfOffsetPx) <= tolerancePx) return true
        return false
    }
}
