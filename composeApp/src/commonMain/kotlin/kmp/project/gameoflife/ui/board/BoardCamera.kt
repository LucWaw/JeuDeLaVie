package kmp.project.gameoflife.ui.board

import androidx.compose.ui.geometry.Offset
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * At maximum zoom, a cell is as big as a cell of a grid with this many rows and columns
 * on the same screen. So a grid of this size cannot be zoomed at all.
 */
const val MAX_ZOOM_GRID_SIDE = 10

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
 * Every conversion between screen and cells goes through this class, so drawing, touch
 * and drop always agree. Screen coordinates are relative to the top-left corner of the
 * board viewport.
 *
 * The position is stored in cells rather than in pixels, so it stays valid when the
 * viewport is resized (for example on rotation).
 *
 * @param scale Zoom factor, 1 means the whole grid is visible.
 * @param origin Grid position, in cells (fractional), shown at the top-left corner of the
 * viewport. (0, 0) is the top-left corner of the grid.
 */
data class BoardCamera(
    val scale: Float = 1f,
    val origin: Offset = Offset.Zero,
) {

    /** True when the grid is zoomed in, false when the whole grid is visible. */
    val isZoomed: Boolean get() = scale > 1f + ZOOM_EPSILON

    /** Side of a cell on screen, in px. */
    fun tileSize(geometry: BoardGeometry): Float = geometry.baseTileSize * scale

    /** Top-left corner on screen of the cell at ([row], [column]). */
    fun cellTopLeft(row: Int, column: Int, geometry: BoardGeometry): Offset {
        val tile = tileSize(geometry)
        return Offset((column - origin.x) * tile, (row - origin.y) * tile)
    }

    /**
     * Cell under [screenPoint], as (row, column), without checking the grid bounds.
     * Used to anchor dropped patterns, which may stick out of the grid.
     */
    fun rawCellAt(screenPoint: Offset, geometry: BoardGeometry): Pair<Int, Int> {
        val tile = tileSize(geometry)
        val column = floor(origin.x + screenPoint.x / tile).toInt()
        val row = floor(origin.y + screenPoint.y / tile).toInt()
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
        if (geometry.baseTileSize <= 0f) return VisibleCells(IntRange.EMPTY, IntRange.EMPTY)
        fun range(origin: Float, count: Int): IntRange {
            val first = max(0, floor(origin).toInt())
            val last = min(count - 1, ceil(origin + count / scale).toInt() - 1)
            return first..last
        }
        return VisibleCells(
            rows = range(origin.y, geometry.rows),
            columns = range(origin.x, geometry.columns),
        )
    }

    /**
     * This camera with its scale kept between 1 and [maxScale] and its origin kept inside
     * the grid, so that the grid always fills the viewport (panning stops at the edges).
     */
    fun constrained(geometry: BoardGeometry, maxScale: Float): BoardCamera {
        val newScale = scale.coerceIn(1f, max(1f, maxScale))
        val maxOriginX = geometry.columns - geometry.columns / newScale
        val maxOriginY = geometry.rows - geometry.rows / newScale
        return BoardCamera(
            scale = newScale,
            origin = Offset(
                origin.x.coerceIn(0f, max(0f, maxOriginX)),
                origin.y.coerceIn(0f, max(0f, maxOriginY)),
            ),
        )
    }

    /**
     * Applies one step of a two-finger gesture: the grid point that was under the previous
     * centroid of the fingers ends up under the current [centroid], scaled by [zoom].
     *
     * @param centroid Current point between the fingers, in screen coordinates.
     * @param pan Movement of that point since the previous step.
     * @param zoom Change of the distance between the fingers since the previous step.
     */
    fun transformed(
        zoom: Float,
        centroid: Offset,
        pan: Offset,
        geometry: BoardGeometry,
        maxScale: Float,
    ): BoardCamera {
        val oldTile = tileSize(geometry)
        val gridPointUnderFingers = origin + (centroid - pan) / oldTile
        val newScale = (scale * zoom).coerceIn(1f, max(1f, maxScale))
        val newTile = geometry.baseTileSize * newScale
        return BoardCamera(
            scale = newScale,
            origin = gridPointUnderFingers - centroid / newTile,
        ).constrained(geometry, maxScale)
    }

    companion object {
        private const val ZOOM_EPSILON = 0.001f

        /**
         * Maximum scale for a grid shown in an area of [availableWidth] x [availableHeight] px:
         * a cell can grow up to the size it would have in a [MAX_ZOOM_GRID_SIDE] x
         * [MAX_ZOOM_GRID_SIDE] grid in the same area. Returns 1 (no zoom) when cells are
         * already that big.
         */
        fun maxScale(geometry: BoardGeometry, availableWidth: Float, availableHeight: Float): Float {
            if (geometry.baseTileSize <= 0f) return 1f
            // Whole pixels, like the base tile size, so a 10 x 10 grid gets exactly 1.
            val tileAtMaxZoom = floor(min(availableWidth, availableHeight) / MAX_ZOOM_GRID_SIDE)
            return max(1f, tileAtMaxZoom / geometry.baseTileSize)
        }
    }
}
