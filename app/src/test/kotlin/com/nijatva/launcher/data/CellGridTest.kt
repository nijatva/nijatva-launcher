package com.nijatva.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CellGridTest {

    @Test
    fun aFreshGridIsEmpty() {
        val grid = CellGrid(4, 5)
        assertTrue(grid.isRegionVacant(0, 0))
        assertFalse(grid.isTaken(0, 0))
    }

    @Test
    fun theFirstVacantCellIsTopLeft() {
        val grid = CellGrid(4, 5)
        assertEquals(0 to 0, grid.findVacantCell())
    }

    @Test
    fun aTakenCellIsSkipped() {
        val grid = CellGrid(4, 5)
        grid.mark(0, 0)
        assertEquals(1 to 0, grid.findVacantCell())
    }

    @Test
    fun theScanWrapsToTheNextRow() {
        val grid = CellGrid(2, 2)
        grid.mark(0, 0)
        grid.mark(1, 0)
        assertEquals(0 to 1, grid.findVacantCell())
    }

    @Test
    fun aFullPageHasNoVacantCell() {
        val grid = CellGrid(2, 2)
        for (x in 0 until 2) for (y in 0 until 2) grid.mark(x, y)
        assertNull(grid.findVacantCell())
    }

    @Test
    fun aSpanThatDoesNotFitIsRefused() {
        val grid = CellGrid(4, 4)
        assertFalse(grid.isRegionVacant(3, 0, spanX = 2))
        assertFalse(grid.isRegionVacant(0, 3, spanY = 2))
        assertTrue(grid.isRegionVacant(2, 2, spanX = 2, spanY = 2))
    }

    @Test
    fun aSpanOverACornerIsRefused() {
        val grid = CellGrid(4, 4)
        grid.mark(2, 2)
        assertFalse(grid.isRegionVacant(1, 1, spanX = 2, spanY = 2))
        assertTrue(grid.isRegionVacant(0, 0, spanX = 2, spanY = 2))
    }

    @Test
    fun placingReportsWhetherItFitted() {
        val grid = CellGrid(2, 1)
        assertTrue(grid.place(Placed("a", 0, 0)))
        assertFalse(grid.place(Placed("b", 0, 0)))
    }

    @Test
    fun noItemIsLostWhenThePageFills() {
        // Twenty apps on a 4x4 page: the last four must continue, not vanish.
        val keys = (1..20).map { "app$it" }
        val pages = CellLayout.paginate(keys, columns = 4, rows = 4)
        val placed = pages.flatten().map { it.key }
        assertEquals(keys, placed)
        assertEquals(2, pages.size)
        assertEquals(16, pages[0].size)
        assertEquals(4, pages[1].size)
    }

    @Test
    fun spansMakePagesFillSooner() {
        val keys = (1..9).map { "app$it" }
        // Every item is 2x2 on a 4x4 page, so four fit per page.
        val pages = CellLayout.paginate(keys, columns = 4, rows = 4) { 2 to 2 }
        assertEquals(9, pages.flatten().size)
        assertEquals(4, pages[0].size)
    }

    @Test
    fun anEmptyListStillHasOnePage() {
        assertEquals(1, CellLayout.paginate(emptyList(), 4, 4).size)
    }
}
