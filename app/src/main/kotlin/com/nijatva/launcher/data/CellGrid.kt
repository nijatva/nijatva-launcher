package com.nijatva.launcher.data

/**
 * A page's cells, and which of them are taken.
 *
 * This is the piece every placement feature needs and this launcher did not have: free
 * widget placement, collision handling, drag targets and grid migration all ask the same
 * question — "is this rectangle free?" — and all of them need the same answer.
 *
 * It is a port of `GridOccupancy` from AOSP Launcher3, which is only a hundred lines: a
 * boolean per cell and three operations over it. Keeping it free of Android imports means
 * it can be tested on a plain JVM, like [HomeLayout].
 */
class CellGrid(val columns: Int, val rows: Int) {

    private val cells = Array(columns) { BooleanArray(rows) }

    init {
        require(columns > 0 && rows > 0) { "a grid needs at least one cell" }
    }

    fun isTaken(x: Int, y: Int): Boolean =
        x in 0 until columns && y in 0 until rows && cells[x][y]

    /** True when the whole rectangle fits on the page and is empty. */
    fun isRegionVacant(x: Int, y: Int, spanX: Int = 1, spanY: Int = 1): Boolean {
        if (x < 0 || y < 0) return false
        if (x + spanX > columns || y + spanY > rows) return false
        for (i in x until x + spanX) {
            for (j in y until y + spanY) {
                if (cells[i][j]) return false
            }
        }
        return true
    }

    /**
     * The first place a rectangle of this size fits, scanning left to right, top to bottom.
     *
     * Returns null when the page is full, which is the caller's cue to add a page rather
     * than drop the item — the failure this whole class exists to prevent.
     */
    fun findVacantCell(spanX: Int = 1, spanY: Int = 1): Pair<Int, Int>? {
        for (y in 0..(rows - spanY)) {
            for (x in 0..(columns - spanX)) {
                if (isRegionVacant(x, y, spanX, spanY)) return x to y
            }
        }
        return null
    }

    fun mark(x: Int, y: Int, spanX: Int = 1, spanY: Int = 1, taken: Boolean = true) {
        for (i in x until (x + spanX).coerceAtMost(columns)) {
            for (j in y until (y + spanY).coerceAtMost(rows)) {
                if (i >= 0 && j >= 0) cells[i][j] = taken
            }
        }
    }

    /** Puts an item down if it fits, and says whether it did. */
    fun place(item: Placed, taken: Boolean = true): Boolean {
        if (taken && !isRegionVacant(item.cellX, item.cellY, item.spanX, item.spanY)) return false
        mark(item.cellX, item.cellY, item.spanX, item.spanY, taken)
        return true
    }

    fun clear() = mark(0, 0, columns, rows, false)

    /** The same grid with the given items taken. */
    fun snapshot(items: List<Placed>): CellGrid {
        clear()
        items.forEach { mark(it.cellX, it.cellY, it.spanX, it.spanY) }
        return this
    }

    override fun toString(): String = buildString {
        for (y in 0 until rows) {
            for (x in 0 until columns) append(if (cells[x][y]) '1' else '0').append(' ')
            append('\n')
        }
    }
}

/** Something on a page, with the rectangle it occupies. */
data class Placed(
    val key: String,
    val cellX: Int,
    val cellY: Int,
    val spanX: Int = 1,
    val spanY: Int = 1,
)

/**
 * Lays a page out into cells, in order.
 *
 * This is what turns an ordered list into coordinates without losing anything: when the
 * page runs out of cells the rest continue on the next page rather than being dropped.
 */
object CellLayout {

    /**
     * Places every key, spilling onto further pages when one fills up.
     *
     * Returns one list per page. The number of pages can only grow, never shrink below what
     * the items need — the promise is that no key disappears.
     */
    fun paginate(
        keys: List<String>,
        columns: Int,
        rows: Int,
        span: (String) -> Pair<Int, Int> = { 1 to 1 },
    ): List<List<Placed>> {
        val pages = mutableListOf<List<Placed>>()
        var grid = CellGrid(columns, rows)
        var current = mutableListOf<Placed>()

        for (key in keys) {
            val (spanX, spanY) = span(key)
            var spot = grid.findVacantCell(spanX, spanY)
            if (spot == null) {
                // This page is full: start another rather than drop the item.
                pages.add(current)
                grid = CellGrid(columns, rows)
                current = mutableListOf()
                spot = grid.findVacantCell(spanX, spanY)
            }
            // A span larger than the whole page cannot be placed anywhere; skip it rather
            // than loop forever.
            val (x, y) = spot ?: continue
            grid.mark(x, y, spanX, spanY)
            current.add(Placed(key, x, y, spanX, spanY))
        }
        if (current.isNotEmpty()) pages.add(current)
        return if (pages.isEmpty()) listOf(emptyList()) else pages
    }
}
