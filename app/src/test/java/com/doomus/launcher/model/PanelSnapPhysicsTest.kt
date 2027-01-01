package com.doomus.launcher.model

import org.junit.Assert.assertEquals
import org.junit.Test

class PanelSnapPhysicsTest {

    // Typical phone layout (density = 3f): Open = 160px, Half = 560px, Closed = 860px
    private val open = 160f
    private val half = 560f
    private val closed = 860f
    private val density = 3f

    @Test
    fun stationaryRelease_snapsStrictlyToClosestDetent() {
        // Near closed with zero/tiny velocity -> Closed
        assertEquals(
            PanelSnapDetent.Closed,
            PanelSnapPhysics.resolveTargetDetent(760f, -200f, open, half, closed, density),
        )
        // Near half with zero/tiny velocity -> Half
        assertEquals(
            PanelSnapDetent.Half,
            PanelSnapPhysics.resolveTargetDetent(590f, 300f, open, half, closed, density),
        )
        // Near open with zero/tiny velocity -> Open
        assertEquals(
            PanelSnapDetent.Open,
            PanelSnapPhysics.resolveTargetDetent(260f, 150f, open, half, closed, density),
        )
    }

    @Test
    fun moderateSwipeInMotion_stepsSmoothlyToNextDetentInSwipeDirection() {
        // Moderate upward swipe starting below Half -> settles at Half
        assertEquals(
            PanelSnapDetent.Half,
            PanelSnapPhysics.resolveTargetDetent(780f, -1800f, open, half, closed, density),
        )
        // Moderate upward swipe already at/above Half -> advances to Open
        assertEquals(
            PanelSnapDetent.Open,
            PanelSnapPhysics.resolveTargetDetent(540f, -1800f, open, half, closed, density),
        )
        // Moderate downward swipe starting above Half -> settles at Half
        assertEquals(
            PanelSnapDetent.Half,
            PanelSnapPhysics.resolveTargetDetent(220f, 1800f, open, half, closed, density),
        )
        // Moderate downward swipe at/below Half -> settles at Closed
        assertEquals(
            PanelSnapDetent.Closed,
            PanelSnapPhysics.resolveTargetDetent(580f, 1800f, open, half, closed, density),
        )
    }

    @Test
    fun fastFlick_glidesDirectlyToFarEndWithoutSnaggingOnHalf() {
        // Fast upward flick from near Closed -> straight to Open
        assertEquals(
            PanelSnapDetent.Open,
            PanelSnapPhysics.resolveTargetDetent(820f, -6000f, open, half, closed, density),
        )
        // Fast downward flick from near Open -> straight to Closed
        assertEquals(
            PanelSnapDetent.Closed,
            PanelSnapPhysics.resolveTargetDetent(190f, 6000f, open, half, closed, density),
        )
    }
}
