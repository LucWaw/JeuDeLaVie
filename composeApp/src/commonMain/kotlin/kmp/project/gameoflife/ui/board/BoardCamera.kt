package kmp.project.gameoflife.ui.board

import androidx.compose.ui.geometry.Offset
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Size of the board when the whole grid is visible (scale 1).
 *
 * The board viewport always keeps this size: zooming makes the grid bigger than the
 * viewport, it never resizes the viewport itself.
 *
 * @param baseTileSize Side of a cell in px at scale 1.
 */
data class BoardGeometry(
    val rows: Int,
    val columns: Int,
    val baseTileSize: Float,
) {
    val width: Float get() = columns * baseTileSize
    val height: Float get() = rows * baseTileSize
}

/** Inclusive range of rows and columns that are at least partly inside the viewport. */
data class VisibleCells(val rows: IntRange, val columns: IntRange)

/**
 * Zoom and pan of the board.
 *
 * A point of the grid at scale 1 (`gridPoint`) is shown on screen at
 * `gridPoint * scale + offset`, where screen coordinates are relative to the top-left
 * corner of the board viewport. Every conversion between screen and cells goes through
 * this class, so drawing, touch and drop always agree.
 *
 * @param scale Zoom factor, 1 means the whole grid is visible.
 * @param offset Position of the grid's top-left corner in the viewport, in px. Always
 * between `viewport - grid * scale` and zero, so the grid edges never come inside the viewport.
 */
data class BoardCamera(
    val scale: Float = 1f,
    val offset: Offset = Offset.Zero,
) {

    /** Side of a cell on screen, in px. */
    fun tileSize(geometry: BoardGeometry): Float = geometry.baseTileSize * scale

    /** Top-left corner on screen of the cell at ([row], [column]). */
    fun cellTopLeft(row: Int, column: Int, geometry: BoardGeometry): Offset {
        val tile = tileSize(geometry)
        return Offset(column * tile + offset.x, row * tile + offset.y)
    }

    /**
     * Cell under [screenPoint], as (row, column), without checking the grid bounds.
     * Used to anchor dropped patterns, which may stick out of the grid.
     */
    fun rawCellAt(screenPoint: Offset, geometry: BoardGeometry): Pair<Int, Int> {
        val tile = tileSize(geometry)
        val column = floor((screenPoint.x - offset.x) / tile).toInt()
        val row = floor((screenPoint.y - offset.y) / tile).toInt()
        return Pair(row, column)
    }

    /** Cell under [screenPoint], as (row, column), or null when the point is outside the grid. */
    fun cellAt(screenPoint: Offset, geometry: BoardGeometry): Pair<Int, Int>? {
        if (geometry.baseTileSize <= 0f) return null
        val (row, column) = rawCellAt(screenPoint, geometry)
        return if (row in 0 until geometry.rows && column in 0 until geometry.columns) {
            Pair(row, column)
        } else {
            null
        }
    }

    /** Rows and columns to draw: the ones at least partly inside the viewport. */
    fun visibleCells(geometry: BoardGeometry): VisibleCells {
        val tile = tileSize(geometry)
        if (tile <= 0f) return VisibleCells(IntRange.EMPTY, IntRange.EMPTY)
        fun range(offset: Float, viewport: Float, count: Int): IntRange {
            val first = max(0, floor(-offset / tile).toInt())
            val last = min(count - 1, ceil((viewport - offset) / tile).toInt() - 1)
            return first..last
        }
        return VisibleCells(
            rows = range(offset.y, geometry.height, geometry.rows),
            columns = range(offset.x, geometry.width, geometry.columns),
        )
    }
}
