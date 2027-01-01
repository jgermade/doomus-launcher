package com.doomus.launcher.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationShadeHelperTest {

    @Test
    fun isPullDownGesture_requiresVerticalDominancePastThreshold() {
        val threshold = 100f

        // Clear downward swipe -> triggers
        assertTrue(NotificationShadeHelper.isPullDownGesture(dx = 10f, dy = 120f, thresholdPx = threshold))
        assertTrue(NotificationShadeHelper.isPullDownGesture(dx = -30f, dy = 100f, thresholdPx = threshold))

        // Too short -> does not trigger
        assertFalse(NotificationShadeHelper.isPullDownGesture(dx = 0f, dy = 80f, thresholdPx = threshold))

        // Upward swipe -> does not trigger
        assertFalse(NotificationShadeHelper.isPullDownGesture(dx = 0f, dy = -150f, thresholdPx = threshold))

        // Diagonal / horizontal page swipe -> does not trigger
        assertFalse(NotificationShadeHelper.isPullDownGesture(dx = 100f, dy = 120f, thresholdPx = threshold))
        assertFalse(NotificationShadeHelper.isPullDownGesture(dx = -140f, dy = 110f, thresholdPx = threshold))
    }
}
