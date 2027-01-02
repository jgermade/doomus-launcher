package com.doomus.launcher.model

import org.junit.Assert.assertEquals
import org.junit.Test

class GroupGridLayoutTest {

    @Test
    fun `1 and 2 items use 2x1 single page`() {
        assertEquals(GroupGridSpec(columns = 2, rows = 1, pageCount = 1), GroupGridLayout.compute(1))
        assertEquals(GroupGridSpec(columns = 2, rows = 1, pageCount = 1), GroupGridLayout.compute(2))
    }

    @Test
    fun `3 items prioritize square 2x2 layout`() {
        assertEquals(GroupGridSpec(columns = 2, rows = 2, pageCount = 1), GroupGridLayout.compute(3))
    }

    @Test
    fun `4 to 6 items use 3x2 layout`() {
        assertEquals(GroupGridSpec(columns = 3, rows = 2, pageCount = 1), GroupGridLayout.compute(4))
        assertEquals(GroupGridSpec(columns = 3, rows = 2, pageCount = 1), GroupGridLayout.compute(5))
        assertEquals(GroupGridSpec(columns = 3, rows = 2, pageCount = 1), GroupGridLayout.compute(6))
    }

    @Test
    fun `7 to 9 items use square 3x3 single page`() {
        assertEquals(GroupGridSpec(columns = 3, rows = 3, pageCount = 1), GroupGridLayout.compute(7))
        assertEquals(GroupGridSpec(columns = 3, rows = 3, pageCount = 1), GroupGridLayout.compute(8))
        assertEquals(GroupGridSpec(columns = 3, rows = 3, pageCount = 1), GroupGridLayout.compute(9))
    }

    @Test
    fun `10 or more items paginate horizontally in 3x3 pages`() {
        assertEquals(GroupGridSpec(columns = 3, rows = 3, pageCount = 2), GroupGridLayout.compute(10))
        assertEquals(GroupGridSpec(columns = 3, rows = 3, pageCount = 2), GroupGridLayout.compute(18))
        assertEquals(GroupGridSpec(columns = 3, rows = 3, pageCount = 3), GroupGridLayout.compute(19))
    }

    @Test
    fun `pageSlotRange slices slots cleanly across pages`() {
        assertEquals(0 until 9, GroupGridLayout.pageSlotRange(totalSlots = 12, pageIndex = 0))
        assertEquals(9 until 12, GroupGridLayout.pageSlotRange(totalSlots = 12, pageIndex = 1))
        assertEquals(0 until 3, GroupGridLayout.pageSlotRange(totalSlots = 3, pageIndex = 0))
    }
}
