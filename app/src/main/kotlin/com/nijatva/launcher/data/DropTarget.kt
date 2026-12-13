package com.nijatva.launcher.data

/**
 * Where a dragged icon lands.
 *
 * Taken from how Launcher3 and Fossify answer the question. A finger is a pixel position; a
 * grid is cells. The two have to be connected by arithmetic that can be tested without a
 * screen, which is why this is here and not inside the composable.
 *
 * The rule both references follow: a drop on an occupied cell is **refused**. Nothing moves,
 * nothing is pushed aside, nothing is lost. A launcher that quietly rearranges a home screen
 * because a finger passed over an icon is worse than one that does nothing.
 */
object DropTarget {

    /** The cell a point falls in, clamped to the grid. */
    fun cellAt(x: Float, y: Float, cellWidth: Float, cellHeight: Float, columns: Int, rows: Int): Pair<Int, Int> {
        if (cellWidth <= 0f || cellHeight <= 0f) return 0 to 0
        val column = (x / cellWidth).toInt().coerceIn(0, columns - 1)
        val row = (y / cellHeight).toInt().coerceIn(0, rows - 1)
        return column to row
    }

    /**
     * The cell to drop into, or null when the wanted one is taken.
     *
     * [spill] asks for the nearest free cell instead of refusing, which is what a widget
     * placement flow wants: a 3x2 widget does not fit where the finger is, but it fits
     * somewhere. Icon drags leave it off, because a refusal is the honest answer there.
     */
    fun resolve(
        page: List<Placed>,
        wanted: Pair<Int, Int>,
        columns: Int,
        rows: Int,
        spanX: Int = 1,
        spanY: Int = 1,
        spill: Boolean = false,
    ): Pair<Int, Int>? {
        val grid = CellGrid(columns, rows).snapshot(page)
        if (grid.isRegionVacant(wanted.first, wanted.second, spanX, spanY)) return wanted
        if (!spill) return null
        return nearestFree(grid, wanted, spanX, spanY)
    }

    /** The free cell closest to [wanted] by Manhattan distance, scanning the whole page. */
    fun nearestFree(grid: CellGrid, wanted: Pair<Int, Int>, spanX: Int = 1, spanY: Int = 1): Pair<Int, Int>? {
        var best: Pair<Int, Int>? = null
        var bestDistance = Int.MAX_VALUE
        for (y in 0..(grid.rows - spanY)) {
            for (x in 0..(grid.columns - spanX)) {
                if (!grid.isRegionVacant(x, y, spanX, spanY)) continue
                val distance = kotlin.math.abs(x - wanted.first) + kotlin.math.abs(y - wanted.second)
                if (distance < bestDistance) {
                    bestDistance = distance
                    best = x to y
                }
            }
        }
        return best
    }

    /** The page's items as cells, in the order they are drawn. */
    fun pageAsPlaced(keys: List<String>, columns: Int): List<Placed> =
        keys.mapIndexed { index, key ->
            Placed(key, index % columns, index / columns)
        }
}
