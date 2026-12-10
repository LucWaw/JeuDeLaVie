package kmp.project.gameoflife.ui.board

import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BoardCameraTest {
    // 20 rows x 40 columns, 10 px per cell: the viewport is 400 x 200 px.
    private val geometry = BoardGeometry(rows = 20, columns = 40, baseTileSize = 10f)

    private fun assertOffsetEquals(
        expected: Offset,
        actual: Offset,
        tolerance: Float = 0.001f,
    ) {
        assertTrue(
            abs(expected.x - actual.x) <= tolerance && abs(expected.y - actual.y) <= tolerance,
            "Expected $expected but was $actual",
        )
    }

    // --- Screen to cell conversion ---

    @Test
    fun cellAt_atScaleOne_mapsPixelsToCells() {
        val camera = BoardCamera()

        assertEquals(Pair(0, 0), camera.cellAt(Offset(0f, 0f), geometry))
        assertEquals(Pair(0, 0), camera.cellAt(Offset(9.9f, 9.9f), geometry))
        assertEquals(Pair(1, 2), camera.cellAt(Offset(25f, 15f), geometry))
        assertEquals(Pair(19, 39), camera.cellAt(Offset(399f, 199f), geometry))
    }

    @Test
    fun cellAt_outsideTheGrid_returnsNull() {
        val camera = BoardCamera()

        assertNull(camera.cellAt(Offset(-1f, 5f), geometry))
        assertNull(camera.cellAt(Offset(5f, -1f), geometry))
        assertNull(camera.cellAt(Offset(400f, 5f), geometry))
        assertNull(camera.cellAt(Offset(5f, 200f), geometry))
    }

    @Test
    fun cellAt_whenZoomedAndPanned_takesScaleAndOriginIntoAccount() {
        // Cells are 40 px wide, and the viewport starts at column 2.5, row 1.5.
        val camera = BoardCamera(scale = 4f, origin = Offset(2.5f, 1.5f))

        // Screen (0, 0) is grid point (2.5, 1.5): column 2, row 1.
        assertEquals(Pair(1, 2), camera.cellAt(Offset(0f, 0f), geometry))
        // Screen (39, 19) is grid point (3.475, 1.975): column 3, row 1.
        assertEquals(Pair(1, 3), camera.cellAt(Offset(39f, 19f), geometry))
    }

    @Test
    fun cellTopLeft_isTheInverseOfCellAt() {
        val camera = BoardCamera(scale = 2.5f, origin = Offset(1.48f, 0.48f))

        val topLeft = camera.cellTopLeft(row = 3, column = 7, geometry = geometry)

        assertOffsetEquals(Offset((7 - 1.48f) * 25f, (3 - 0.48f) * 25f), topLeft)
        assertEquals(Pair(3, 7), camera.cellAt(topLeft + Offset(1f, 1f), geometry))
    }

    @Test
    fun rawCellAt_doesNotClampToTheGrid() {
        val camera = BoardCamera()

        assertEquals(Pair(-1, -1), camera.rawCellAt(Offset(-5f, -5f), geometry))
        assertEquals(Pair(25, 45), camera.rawCellAt(Offset(455f, 255f), geometry))
    }

    @Test
    fun visibleCells_atScaleOne_isTheWholeGrid() {
        val visible = BoardCamera().visibleCells(geometry)

        assertEquals(0..19, visible.rows)
        assertEquals(0..39, visible.columns)
    }

    @Test
    fun visibleCells_whenZoomed_includesPartlyVisibleCells() {
        // At scale 4 the viewport shows 10 columns and 5 rows. From column 2.5 to 12.5,
        // column 12 only partly; from row 1.5 to 6.5, row 6 only partly.
        val camera = BoardCamera(scale = 4f, origin = Offset(2.5f, 1.5f))

        val visible = camera.visibleCells(geometry)

        assertEquals(1..6, visible.rows)
        assertEquals(2..12, visible.columns)
    }

    // --- Pan limits ---

    @Test
    fun constrained_keepsTheGridEdgesOutsideTheViewport() {
        // At scale 4 the viewport shows 10 of 40 columns and 5 of 20 rows.
        val maxScale = 10f

        val beforeStart = BoardCamera(scale = 4f, origin = Offset(-3f, -1f))
        assertEquals(Offset(0f, 0f), beforeStart.constrained(geometry, maxScale).origin)

        val pastEnd = BoardCamera(scale = 4f, origin = Offset(35f, 18f))
        assertEquals(Offset(30f, 15f), pastEnd.constrained(geometry, maxScale).origin)

        val inside = BoardCamera(scale = 4f, origin = Offset(12f, 7f))
        assertEquals(Offset(12f, 7f), inside.constrained(geometry, maxScale).origin)
    }

    @Test
    fun constrained_atScaleOne_cannotPan() {
        val camera = BoardCamera(scale = 1f, origin = Offset(5f, 5f))

        assertEquals(Offset.Zero, camera.constrained(geometry, maxScale = 10f).origin)
    }

    @Test
    fun constrained_keepsTheScaleBetweenOneAndMax() {
        assertEquals(1f, BoardCamera(scale = 0.5f).constrained(geometry, maxScale = 3f).scale)
        assertEquals(3f, BoardCamera(scale = 5f).constrained(geometry, maxScale = 3f).scale)
    }

    // --- Two-finger gesture ---

    @Test
    fun transformed_keepsTheGridPointUnderTheFingers() {
        val camera = BoardCamera()
        val centroid = Offset(200f, 100f) // grid point (20, 10) at scale 1

        val zoomed =
            camera.transformed(
                zoom = 2f,
                centroid = centroid,
                pan = Offset.Zero,
                geometry = geometry,
                maxScale = 10f,
            )

        assertEquals(2f, zoomed.scale)
        assertEquals(Pair(10, 20), zoomed.cellAt(centroid, geometry))
        assertOffsetEquals(Offset(10f, 5f), zoomed.origin)
    }

    @Test
    fun transformed_withPanOnly_movesTheGridWithTheFingers() {
        // Cells are 20 px at scale 2. Moving the fingers 40 px left moves the view 2 cells right.
        val camera = BoardCamera(scale = 2f, origin = Offset(10f, 5f))

        val panned =
            camera.transformed(
                zoom = 1f,
                centroid = Offset(160f, 100f),
                pan = Offset(-40f, 0f),
                geometry = geometry,
                maxScale = 10f,
            )

        assertOffsetEquals(Offset(12f, 5f), panned.origin)
    }

    @Test
    fun transformed_cannotZoomPastTheLimits() {
        val camera = BoardCamera(scale = 2f)
        val centroid = Offset(200f, 100f)

        assertEquals(
            3f,
            camera.transformed(10f, centroid, Offset.Zero, geometry, maxScale = 3f).scale,
        )
        assertEquals(
            1f,
            camera.transformed(0.1f, centroid, Offset.Zero, geometry, maxScale = 3f).scale,
        )
    }

    @Test
    fun isZoomed_isFalseOnlyAtScaleOne() {
        assertFalse(BoardCamera(scale = 1f).isZoomed)
        assertTrue(BoardCamera(scale = 1.5f).isZoomed)
    }

    // --- Viewport bigger than the grid ---

    // Same grid (400 x 200 px at scale 1) in a 400 x 400 px viewport.
    private val tallViewport = geometry.copy(viewportWidth = 400f, viewportHeight = 400f)

    @Test
    fun constrained_atScaleOne_centresTheGridInTheViewport() {
        val camera = BoardCamera().constrained(tallViewport, maxScale = 10f)

        // 40 rows fit in the viewport for 20 in the grid: 10 empty rows above and below.
        assertOffsetEquals(Offset(0f, -10f), camera.origin)
        assertEquals(Pair(0, 0), camera.cellAt(Offset(0f, 100f), tallViewport))
        assertNull(camera.cellAt(Offset(0f, 99f), tallViewport))
    }

    @Test
    fun constrained_whenZoomed_letsTheGridFillTheWholeViewport() {
        // At scale 3 the viewport shows 13.3 of 20 rows: the grid covers the viewport
        // vertically and pans between rows 0 and 6.7.
        val zoomed = BoardCamera(scale = 3f, origin = Offset(5f, 50f))

        val constrained = zoomed.constrained(tallViewport, maxScale = 10f)

        assertOffsetEquals(Offset(5f, 20f - 400f / 30f), constrained.origin)
        assertEquals(6..19, constrained.visibleCells(tallViewport).rows)
    }

    @Test
    fun visibleCells_usesTheViewportSize() {
        val camera = BoardCamera(scale = 2f, origin = Offset(0f, 0f))

        // At scale 2 the 400 x 400 viewport shows 20 columns and 20 rows.
        val visible = camera.visibleCells(tallViewport)

        assertEquals(0..19, visible.rows)
        assertEquals(0..19, visible.columns)
    }

    // --- Maximum zoom ---

    @Test
    fun maxScale_isTheCellSizeOfATenByTenGrid() {
        // 1080 x 1080 px viewport: a 10 x 10 grid has 108 px cells.
        val grid100 = BoardGeometry(100, 100, baseTileSize = 10f, viewportWidth = 1080f, viewportHeight = 1080f)

        assertEquals(10.8f, BoardCamera.maxScale(grid100), 0.0001f)
    }

    @Test
    fun maxScale_usesTheShortSideOfTheViewport() {
        // 1080 x 1500 px viewport: a 10 x 10 grid is limited by the width, 108 px cells.
        val grid50 = BoardGeometry(50, 50, baseTileSize = 21f, viewportWidth = 1080f, viewportHeight = 1500f)

        assertEquals(108f / 21f, BoardCamera.maxScale(grid50), 0.0001f)
    }

    @Test
    fun maxScale_isOne_forATenByTenGrid() {
        val grid10 = BoardGeometry(10, 10, baseTileSize = 108f, viewportWidth = 1080f, viewportHeight = 1500f)

        assertEquals(1f, BoardCamera.maxScale(grid10))
    }

    @Test
    fun maxScale_allowsZoom_forANonSquareGridWithASideOfTen() {
        // 10 rows x 80 columns in 1080 x 1500 px: cells are limited by the width, 13 px.
        val grid10x80 = BoardGeometry(10, 80, baseTileSize = 13f, viewportWidth = 1080f, viewportHeight = 1500f)

        assertEquals(108f / 13f, BoardCamera.maxScale(grid10x80), 0.0001f)
    }
}
