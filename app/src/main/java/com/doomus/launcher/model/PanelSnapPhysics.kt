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
     * Offsets satisfy: [openOffsetPx] <= [halfOffsetPx] <= [closedOffsetPx].
     *
     * Rules:
     * - From Closed, pulling up > 28dp (showing 1..3 rows) and releasing without inertia settles at Half.
     * - Releasing anywhere above Half (> 12dp above Half) opens directly to Open.
     * - Releasing in motion respects swipe direction and inertia.
     */
    fun resolveTargetDetent(
        startDetent: PanelSnapDetent,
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
        val dockPromotePx = DOCK_PROMOTE_TO_HALF_DP * safeDensity
        val promoteUpPx = HALF_PROMOTE_UP_DP * safeDensity
        val dismissDownPx = HALF_DISMISS_DOWN_DP * safeDensity
        val dockToHalfMid = (halfOffsetPx + closedOffsetPx) / 2f
        val absVelocity = abs(velocityPxPerSec)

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

                // Starting from Closed (dock): pulling up past 28dp (showing 1..3 rows) settles at Half.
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
            // Moving upward toward Open:
            when {
                startDetent == PanelSnapDetent.Half -> PanelSnapDetent.Open
                currentOffsetPx < halfOffsetPx -> PanelSnapDetent.Open
                projectedOffset < halfOffsetPx -> PanelSnapDetent.Open
                else -> PanelSnapDetent.Half
            }
        } else {
            // Moving downward toward Closed:
            when {
                startDetent == PanelSnapDetent.Half -> PanelSnapDetent.Closed
                currentOffsetPx > halfOffsetPx -> PanelSnapDetent.Closed
                projectedOffset > dockToHalfMid -> PanelSnapDetent.Closed
                else -> PanelSnapDetent.Half
            }
        }
    }
}
