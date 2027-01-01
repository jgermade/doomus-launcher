package com.doomus.launcher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PanelAutoScrollTest {

    @Test
    fun topEdgeZone_scrollsBackwardProportionalToDepthWhenCanScrollBackward() {
        val speed = PanelAutoScroll.computeVelocityPxPerSec(
            pointerY = 125f, // halfway into top 50px edge zone (100..150)
            gridTop = 100f,
            gridBottom = 700f,
            edgeZonePx = 50f,
            maxSpeedPxPerSec = 1000f,
            canScrollBackward = true,
            canScrollForward = true,
        )
        assertEquals(-500f, speed, 0.01f)

        // At top edge -> full backward speed
        val maxBackward = PanelAutoScroll.computeVelocityPxPerSec(
            pointerY = 100f,
            gridTop = 100f,
            gridBottom = 700f,
            edgeZonePx = 50f,
            maxSpeedPxPerSec = 1000f,
            canScrollBackward = true,
            canScrollForward = true,
        )
        assertEquals(-1000f, maxBackward, 0.01f)

        // Cannot scroll backward -> zero
        val blocked = PanelAutoScroll.computeVelocityPxPerSec(
            pointerY = 110f,
            gridTop = 100f,
            gridBottom = 700f,
            edgeZonePx = 50f,
            maxSpeedPxPerSec = 1000f,
            canScrollBackward = false,
            canScrollForward = true,
        )
        assertEquals(0f, blocked, 0.01f)
    }

    @Test
    fun bottomEdgeZoneAndCenter_behaveCleanly() {
        val center = PanelAutoScroll.computeVelocityPxPerSec(
            pointerY = 400f,
            gridTop = 100f,
            gridBottom = 700f,
            edgeZonePx = 50f,
            maxSpeedPxPerSec = 1000f,
            canScrollBackward = true,
            canScrollForward = true,
        )
        assertEquals(0f, center, 0.01f)

        val bottom = PanelAutoScroll.computeVelocityPxPerSec(
            pointerY = 675f,
            gridTop = 100f,
            gridBottom = 700f,
            edgeZonePx = 50f,
            maxSpeedPxPerSec = 1000f,
            canScrollBackward = true,
            canScrollForward = true,
        )
        assertTrue(bottom > 0f)
        assertEquals(500f, bottom, 0.01f)
    }
}
