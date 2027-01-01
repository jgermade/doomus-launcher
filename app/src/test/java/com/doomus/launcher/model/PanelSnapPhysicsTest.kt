package com.doomus.launcher.model

import org.junit.Assert.assertEquals
import org.junit.Test

class PanelSnapPhysicsTest {

    // Typical phone layout (density = 3f): Open = 160px, Half = 560px, Closed = 860px
    // dockToHalfMid = 710px, promoteUpPx = 36px, dismissDownPx = 84px
    private val open = 160f
    private val half = 560f
    private val closed = 860f
    private val density = 3f

    @Test
    fun stationaryRelease_entersHalfOnlyBetweenDockAndHalf() {
        // Dragged from Closed partway to Half (below midpoint 710) -> snaps back to Closed
        assertEquals(
            PanelSnapDetent.Closed,
            PanelSnapPhysics.resolveTargetDetent(
                PanelSnapDetent.Closed,
                currentOffsetPx = 760f,
                velocityPxPerSec = 0f,
                openOffsetPx = open,
                halfOffsetPx = half,
                closedOffsetPx = closed,
                density = density,
            ),
        )

        // Dragged from Closed into upper half between Dock and Half (560..710) -> settles at Half
        assertEquals(
            PanelSnapDetent.Half,
            PanelSnapPhysics.resolveTargetDetent(
                PanelSnapDetent.Closed,
                currentOffsetPx = 640f,
                velocityPxPerSec = 0f,
                openOffsetPx = open,
                halfOffsetPx = half,
                closedOffsetPx = closed,
                density = density,
            ),
        )

        // Dragged from Closed past Half -> opens directly to Open (does not snag on Half)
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
        // Nudged slightly up from Half (500px is 60px = 20dp above Half) and released stationary -> Open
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
}
