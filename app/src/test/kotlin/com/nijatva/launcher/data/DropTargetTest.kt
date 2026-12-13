package com.nijatva.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DropTargetTest {

    @Test
    fun aPointFallsInTheCellItIsOver() {
        // 100 x 120 cells: (250, 250) is column 2, row 2.
        assertEquals(2 to 2, DropTarget.cellAt(250f, 250f, 100f, 120f, 4, 5))
    }

    @Test
    fun aPointOutsideIsClampedToTheEdge() {
        assertEquals(3 to 4, DropTarget.cellAt(9999f, 9999f, 100f, 120f, 4, 5))
        assertEquals(0 to 0, DropTarget.cellAt(-40f, -40f, 100f, 120f, 4, 5))
    }

    @Test
    fun anEmptyCellIsAccepted() {
        val page = DropTarget.pageAsPlaced(listOf("a"), columns = 4)
        assertEquals(2 to 1, DropTarget.resolve(page, 2 to 1, 4, 4))
    }

    @Test
    fun anOccupiedCellIsRefused() {
        // "a" sits at 0,0; dropping onto 0,0 must be refused, not swapped.
        val page = DropTarget.pageAsPlaced(listOf("a", "b"), columns = 4)
        assertNull(DropTarget.resolve(page, 0 to 0, 4, 4))
    }

    @Test
    fun spillingFindsTheNearestFreeCell() {
        val page = DropTarget.pageAsPlaced(listOf("a", "b", "c", "d"), columns = 4)
        // Row 0 is full; the nearest free cell to 1,0 is 1,1.
        assertEquals(1 to 1, DropTarget.resolve(page, 1 to 0, 4, 4, spill = true))
    }

    @Test
    fun aSpanThatDoesNotFitAnywhereReturnsNull() {
        val page = DropTarget.pageAsPlaced(listOf("a"), columns = 4)
        assertNull(DropTarget.resolve(page, 0 to 0, 4, 4, spanX = 9, spanY = 9, spill = true))
    }

    @Test
    fun aFullPageHasNoFreeCell() {
        val keys = (1..16).map { "app$it" }
        val page = DropTarget.pageAsPlaced(keys, columns = 4)
        assertNull(DropTarget.resolve(page, 0 to 0, 4, 4, spill = true))
    }

    @Test
    fun pageAsPlacedWrapsRowsInOrder() {
        val page = DropTarget.pageAsPlaced(listOf("a", "b", "c", "d", "e"), columns = 4)
        assertEquals(0 to 0, page[0].cellX to page[0].cellY)
        assertEquals(3 to 0, page[3].cellX to page[3].cellY)
        assertEquals(0 to 1, page[4].cellX to page[4].cellY)
    }
}
