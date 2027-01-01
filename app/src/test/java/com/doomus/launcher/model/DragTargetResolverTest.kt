package com.doomus.launcher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DragTargetResolverTest {

    private fun key(name: String) = ComponentKey("com.example.$name", "Main", 0L)

    private val items = listOf(
        Item.App(key("a")),
        Item.App(key("b")),
        Item.Group("g1", "Social", listOf(key("c"), key("d"))),
    )

    private val cells = listOf(
        CellBounds(index = 0, left = 0f, top = 0f, right = 100f, bottom = 100f),
        CellBounds(index = 1, left = 100f, top = 0f, right = 200f, bottom = 100f),
        CellBounds(index = 2, left = 200f, top = 0f, right = 300f, bottom = 100f),
    )

    @Test
    fun outerZoneOfCell_alwaysResolvesToReorderAndResetsDwell() {
        // Near left edge of cell 1 (x = 110 is outside center core [126..174]).
        val (target, dwell) = DragTargetResolver.resolve(
            draggedItem = items[0],
            draggedIndex = 0,
            items = items,
            cells = cells,
            x = 110f,
            y = 50f,
            nowMs = 1000L,
            dwellState = HoverDwellState(candidateIndex = 1, enteredAtMs = 500L),
        )

        assertEquals(DragHoverTarget.Reorder(1), target)
        assertEquals(HoverDwellState(), dwell)
    }

    @Test
    fun centerZoneOfApp_requiresDwellThresholdBeforeArmingGroup() {
        val (initialTarget, initialDwell) = DragTargetResolver.resolve(
            draggedItem = items[0],
            draggedIndex = 0,
            items = items,
            cells = cells,
            x = 150f,
            y = 50f,
            nowMs = 1000L,
            dwellState = HoverDwellState(),
        )
        assertEquals(
            DragHoverTarget.GroupCandidate(
                targetIndex = 1,
                isExistingGroup = false,
                armed = false,
            ),
            initialTarget,
        )

        // Still before 320 ms threshold.
        val (beforeThreshold, _) = DragTargetResolver.resolve(
            draggedItem = items[0],
            draggedIndex = 0,
            items = items,
            cells = cells,
            x = 152f,
            y = 51f,
            nowMs = 1000L + DragTargetResolver.GROUP_HOVER_MS - 1L,
            dwellState = initialDwell,
        )
        assertEquals(
            DragHoverTarget.GroupCandidate(
                targetIndex = 1,
                isExistingGroup = false,
                armed = false,
            ),
            beforeThreshold,
        )

        // At threshold -> armed.
        val (atThreshold, _) = DragTargetResolver.resolve(
            draggedItem = items[0],
            draggedIndex = 0,
            items = items,
            cells = cells,
            x = 150f,
            y = 50f,
            nowMs = 1000L + DragTargetResolver.GROUP_HOVER_MS,
            dwellState = initialDwell,
        )
        assertEquals(
            DragHoverTarget.GroupCandidate(
                targetIndex = 1,
                isExistingGroup = false,
                armed = true,
            ),
            atThreshold,
        )
    }

    @Test
    fun centerZoneOfExistingGroup_armsExistingGroupCandidate() {
        val (_, dwell) = DragTargetResolver.resolve(
            draggedItem = items[0],
            draggedIndex = 0,
            items = items,
            cells = cells,
            x = 250f,
            y = 50f,
            nowMs = 2000L,
            dwellState = HoverDwellState(),
        )

        val (armedTarget, _) = DragTargetResolver.resolve(
            draggedItem = items[0],
            draggedIndex = 0,
            items = items,
            cells = cells,
            x = 250f,
            y = 50f,
            nowMs = 2000L + DragTargetResolver.GROUP_HOVER_MS,
            dwellState = dwell,
        )

        assertEquals(
            DragHoverTarget.GroupCandidate(
                targetIndex = 2,
                isExistingGroup = true,
                armed = true,
            ),
            armedTarget,
        )
    }

    @Test
    fun draggingGroup_neverArmsGroupingOverOtherItems() {
        val (target, dwell) = DragTargetResolver.resolve(
            draggedItem = items[2],
            draggedIndex = 2,
            items = items,
            cells = cells,
            x = 150f,
            y = 50f,
            nowMs = 5000L,
            dwellState = HoverDwellState(),
        )

        assertEquals(DragHoverTarget.Reorder(1), target)
        assertEquals(HoverDwellState(), dwell)
    }

    @Test
    fun hasExitedBounds_respectsExitMargin() {
        assertFalse(
            DragTargetResolver.hasExitedBounds(
                left = 100f,
                top = 100f,
                right = 300f,
                bottom = 300f,
                x = 85f,
                y = 200f,
                exitMarginPx = 20f,
            ),
        )
        assertTrue(
            DragTargetResolver.hasExitedBounds(
                left = 100f,
                top = 100f,
                right = 300f,
                bottom = 300f,
                x = 79f,
                y = 200f,
                exitMarginPx = 20f,
            ),
        )
    }
}
