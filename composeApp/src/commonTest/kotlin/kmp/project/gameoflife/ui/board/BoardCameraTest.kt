package kmp.project.gameoflife.ui.board

import androidx.compose.ui.geometry.Offset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BoardCameraTest {

    // 20 rows x 40 columns, 10 px per cell: the viewport is 400 x 200 px.
    private val geometry = BoardGeometry(rows = 20, columns = 40, baseTileSize = 10f)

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
    fun cellAt_whenZoomedAndPanned_takesScaleAndOffsetIntoAccount() {
        // Cells are 40 px wide, and the grid is moved 100 px left and 60 px up.
        val camera = BoardCamera(scale = 4f, offset = Offset(-100f, -60f))

        // Screen (0, 0) is grid point (100, 60): column 2, row 1.
        assertEquals(Pair(1, 2), camera.cellAt(Offset(0f, 0f), geometry))
        // Screen (39, 19) is grid point (139, 79): still column 3, row 1.
        assertEquals(Pair(1, 3), camera.cellAt(Offset(39f, 19f), geometry))
    }

    @Test
    fun cellTopLeft_isTheInverseOfCellAt() {
        val camera = BoardCamera(scale = 2.5f, offset = Offset(-37f, -12f))

        val topLeft = camera.cellTopLeft(row = 3, column = 7, geometry = geometry)

        assertEquals(Offset(7 * 25f - 37f, 3 * 25f - 12f), topLeft)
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
        // Cells are 40 px. Columns visible from x = 100 to 500 in grid space: 2..12,
        // column 12 only partly. Rows visible from y = 60 to 260: 1..6, row 6 only partly.
        val camera = BoardCamera(scale = 4f, offset = Offset(-100f, -60f))

        val visible = camera.visibleCells(geometry)

        assertEquals(1..6, visible.rows)
        assertEquals(2..12, visible.columns)
    }
}
