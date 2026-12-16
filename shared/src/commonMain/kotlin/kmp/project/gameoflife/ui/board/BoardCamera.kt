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
 * Size of the grid and of the area it is shown in.
 *
 * At scale 1 the whole grid is visible, centred in the viewport. Zooming in lets the grid
 * grow until it fills the whole viewport, so a narrow grid uses all the available space
 * once zoomed.
 *
 * @param baseTileSize Side of a cell in px at scale 1.
 * @param viewportWidth Width in px of the area the grid is drawn in.
 * @param viewportHeight Height in px of the area the grid is drawn in.
 */
data class BoardGeometry(
    val rows: Int,
    val columns: Int,
    val baseTileSize: Float,
    val viewportWidth: Float = columns * baseTileSize,
    val viewportHeight: Float = rows * baseTileSize,
) {
    val width: Float get() = columns * baseTileSize
    val height: Float get() = rows * baseTileSize
}

/** Inclusive range of rows and columns that are at least partly inside the viewport. */
data class VisibleCells(
    val rows: IntRange,
    val columns: IntRange,
)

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
 * viewport. (0, 0) is the top-left corner of the grid; it is negative on an axis where the
 * grid is smaller than the viewport and centred in it.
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
    fun cellTopLeft(
        row: Int,
        column: Int,
        geometry: BoardGeometry,
    ): Offset {
        val tile = tileSize(geometry)
        return Offset((column - origin.x) * tile, (row - origin.y) * tile)
    }

    /**
     * Cell under [screenPoint], as (row, column), without checking the grid bounds.
     * Used to anchor dropped patterns, which may stick out of the grid.
     */
    fun rawCellAt(
        screenPoint: Offset,
        geometry: BoardGeometry,
    ): Pair<Int, Int> {
        val tile = tileSize(geometry)
        val column = floor(origin.x + screenPoint.x / tile).toInt()
        val row = floor(origin.y + screenPoint.y / tile).toInt()
        return Pair(row, column)
    }

    /** Cell under [screenPoint], as (row, column), or null when the point is outside the grid. */
    fun cellAt(
        screenPoint: Offset,
        geometry: BoardGeometry,
    ): Pair<Int, Int>? {
        if (geometry.baseTileSize <= 0f) return null
        val [row, column] = rawCellAt(screenPoint, geometry)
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

        fun range(
            origin: Float,
            viewport: Float,
            count: Int,
        ): IntRange {
            val first = max(0, floor(origin).toInt())
            val last = min(count - 1, ceil(origin + viewport / tile).toInt() - 1)
            return first..last
        }
        return VisibleCells(
            rows = range(origin.y, geometry.viewportHeight, geometry.rows),
            columns = range(origin.x, geometry.viewportWidth, geometry.columns),
        )
    }

    /**
     * This camera with its scale kept between 1 and [maxScale] and its origin kept valid.
     * On each axis, a grid smaller than the viewport is centred, and a grid bigger than the
     * viewport always covers it: panning stops at the grid edges.
     */
    fun constrained(
        geometry: BoardGeometry,
        maxScale: Float,
    ): BoardCamera {
        val newScale = scale.coerceIn(1f, max(1f, maxScale))
        val tile = geometry.baseTileSize * newScale
        if (tile <= 0f) return BoardCamera(newScale, origin)

        fun axis(
            origin: Float,
            viewport: Float,
            count: Int,
        ): Float {
            val visibleCount = viewport / tile
            return if (visibleCount >= count) {
                // The whole axis fits: centre it (the origin is then zero or negative).
                (count - visibleCount) / 2f
            } else {
                origin.coerceIn(0f, count - visibleCount)
            }
        }
        return BoardCamera(
            scale = newScale,
            origin =
                Offset(
                    axis(origin.x, geometry.viewportWidth, geometry.columns),
                    axis(origin.y, geometry.viewportHeight, geometry.rows),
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
         * Maximum scale: a cell can grow up to the size it would have in a
         * [MAX_ZOOM_GRID_SIDE] x [MAX_ZOOM_GRID_SIDE] grid in the same viewport. Returns 1
         * (no zoom) when cells are already that big.
         */
        fun maxScale(geometry: BoardGeometry): Float {
            if (geometry.baseTileSize <= 0f) return 1f
            val shortSide = min(geometry.viewportWidth, geometry.viewportHeight)
            val tileAtMaxZoom = shortSide / MAX_ZOOM_GRID_SIDE
            return max(1f, tileAtMaxZoom / geometry.baseTileSize)
        }
    }
}
