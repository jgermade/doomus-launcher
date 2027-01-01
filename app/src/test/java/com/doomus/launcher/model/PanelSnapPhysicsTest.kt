package com.doomus.launcher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PanelSnapPhysicsTest {

    // Typical phone layout (density = 3f): Open = 160px, Half = 560px, Closed = 860px
    // dockPromotePx = 84px (closed - 84 = 776px), promoteUpPx = 36px, dismissDownPx = 84px
    private val open = 160f
    private val half = 560f
    private val closed = 860f
    private val density = 3f

    @Test
    fun stationaryReleaseFromDock_settlesAtHalfWhenShowingOneToThreeRows() {
        // Barely moved (< 28dp from Closed) -> returns to Closed
        assertEquals(
            PanelSnapDetent.Closed,
            PanelSnapPhysics.resolveTargetDetent(
                PanelSnapDetent.Closed,
                currentOffsetPx = 810f,
                velocityPxPerSec = 0f,
                openOffsetPx = open,
                halfOffsetPx = half,
                closedOffsetPx = closed,
                density = density,
            ),
        )

        // Pulled slightly up (> 28dp from Closed, showing ~1.5 rows) and stopped -> Half
        assertEquals(
            PanelSnapDetent.Half,
            PanelSnapPhysics.resolveTargetDetent(
                PanelSnapDetent.Closed,
                currentOffsetPx = 740f,
                velocityPxPerSec = 0f,
                openOffsetPx = open,
                halfOffsetPx = half,
                closedOffsetPx = closed,
                density = density,
            ),
        )

        // Pulled up closer to Half (~2.5 rows) and stopped -> Half
        assertEquals(
            PanelSnapDetent.Half,
            PanelSnapPhysics.resolveTargetDetent(
                PanelSnapDetent.Closed,
                currentOffsetPx = 600f,
                velocityPxPerSec = 0f,
                openOffsetPx = open,
                halfOffsetPx = half,
                closedOffsetPx = closed,
                density = density,
            ),
        )

        // Pulled past Half -> opens directly to Open
        assertEquals(
            PanelSnapDetent.Open,
            PanelSnapPhysics.resolveTargetDetent(
                PanelSnapDetent.Closed,
                currentOffsetPx = 500f,
                velocityPxPerSec = 0f,
                openOffsetPx = open,
                halfOffsetPx = half,
                closedOffsetPx = closed,
                density = density,
            ),
        )
    }

    @Test
    fun startingFromHalf_smallUpwardPullOpensAndDownwardPullCloses() {
        // Nudged slightly up from Half (> 12dp above Half) and released stationary -> Open
        assertEquals(
            PanelSnapDetent.Open,
            PanelSnapPhysics.resolveTargetDetent(
                PanelSnapDetent.Half,
                currentOffsetPx = 500f,
                velocityPxPerSec = 0f,
                openOffsetPx = open,
                halfOffsetPx = half,
                closedOffsetPx = closed,
                density = density,
            ),
        )

        // Pulled down below Half (> 28dp) and released stationary -> Closed
        assertEquals(
            PanelSnapDetent.Closed,
            PanelSnapPhysics.resolveTargetDetent(
                PanelSnapDetent.Half,
                currentOffsetPx = 660f,
                velocityPxPerSec = 0f,
                openOffsetPx = open,
                halfOffsetPx = half,
                closedOffsetPx = closed,
                density = density,
            ),
        )
    }

    @Test
    fun releaseInMotion_respectsDirectionAndInertia() {
        // Gentle upward nudge from Closed still well below Half -> Half
        assertEquals(
            PanelSnapDetent.Half,
            PanelSnapPhysics.resolveTargetDetent(
                PanelSnapDetent.Closed,
                currentOffsetPx = 830f,
                velocityPxPerSec = -1500f,
                openOffsetPx = open,
                halfOffsetPx = half,
                closedOffsetPx = closed,
                density = density,
            ),
        )

        // Upward swipe in motion from Half -> Open
        assertEquals(
            PanelSnapDetent.Open,
            PanelSnapPhysics.resolveTargetDetent(
                PanelSnapDetent.Half,
                currentOffsetPx = 550f,
                velocityPxPerSec = -1600f,
                openOffsetPx = open,
                halfOffsetPx = half,
                closedOffsetPx = closed,
                density = density,
            ),
        )

        // Downward swipe in motion from Half -> Closed
        assertEquals(
            PanelSnapDetent.Closed,
            PanelSnapPhysics.resolveTargetDetent(
                PanelSnapDetent.Half,
                currentOffsetPx = 570f,
                velocityPxPerSec = 1600f,
                openOffsetPx = open,
                halfOffsetPx = half,
                closedOffsetPx = closed,
                density = density,
            ),
        )

        // Fast upward flick from near Closed -> directly to Open
        assertEquals(
            PanelSnapDetent.Open,
            PanelSnapPhysics.resolveTargetDetent(
                PanelSnapDetent.Closed,
                currentOffsetPx = 820f,
                velocityPxPerSec = -5500f,
                openOffsetPx = open,
                halfOffsetPx = half,
                closedOffsetPx = closed,
                density = density,
            ),
        )

        // Fast downward flick from near Open -> directly to Closed
        assertEquals(
            PanelSnapDetent.Closed,
            PanelSnapPhysics.resolveTargetDetent(
                PanelSnapDetent.Open,
                currentOffsetPx = 190f,
                velocityPxPerSec = 5500f,
                openOffsetPx = open,
                halfOffsetPx = half,
                closedOffsetPx = closed,
                density = density,
            ),
        )
    }

    @Test
    fun twoDetentMode_whenPinnedRowsIsOneNeverSelectsHalf() {
        // Stationary below midpoint -> Closed; above midpoint -> Open
        assertEquals(
            PanelSnapDetent.Closed,
            PanelSnapPhysics.resolveTargetDetent(
                PanelSnapDetent.Closed,
                currentOffsetPx = 650f,
                velocityPxPerSec = 0f,
                openOffsetPx = open,
                halfOffsetPx = half,
                closedOffsetPx = closed,
                density = density,
                hasHalfDetent = false,
            ),
        )
        assertEquals(
            PanelSnapDetent.Open,
            PanelSnapPhysics.resolveTargetDetent(
                PanelSnapDetent.Closed,
                currentOffsetPx = 450f,
                velocityPxPerSec = 0f,
                openOffsetPx = open,
                halfOffsetPx = half,
                closedOffsetPx = closed,
                density = density,
                hasHalfDetent = false,
            ),
        )
        // Upward swipe in motion -> directly Open
        assertEquals(
            PanelSnapDetent.Open,
            PanelSnapPhysics.resolveTargetDetent(
                PanelSnapDetent.Closed,
                currentOffsetPx = 820f,
                velocityPxPerSec = -1600f,
                openOffsetPx = open,
                halfOffsetPx = half,
                closedOffsetPx = closed,
                density = density,
                hasHalfDetent = false,
            ),
        )
    }

    @Test
    fun isRestingAtAnchor_detectsMidAnchorOffsetsForPostFlingSafeguard() {
        assertTrue(PanelSnapPhysics.isRestingAtAnchor(open, open, half, closed, hasHalfDetent = true))
        assertTrue(PanelSnapPhysics.isRestingAtAnchor(half, open, half, closed, hasHalfDetent = true))
        assertTrue(PanelSnapPhysics.isRestingAtAnchor(closed, open, half, closed, hasHalfDetent = true))

        // Mid-offset stranded below Open -> not resting at any anchor
        assertFalse(PanelSnapPhysics.isRestingAtAnchor(open + 32f, open, half, closed, hasHalfDetent = true))
        // Half offset is NOT a valid anchor when hasHalfDetent is false
        assertFalse(PanelSnapPhysics.isRestingAtAnchor(half, open, half, closed, hasHalfDetent = false))
    }
}
