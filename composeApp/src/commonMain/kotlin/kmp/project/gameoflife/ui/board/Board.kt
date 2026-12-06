package kmp.project.gameoflife.ui.board

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import kmp.project.gameoflife.ui.GameUiState
import kmp.project.gameoflife.ui.draganddrop.CustomDropTarget
import kotlin.math.abs
import kotlin.math.min

/**
 * A composable that renders the Game of Life grid and handles user interactions.
 *
 * This component manages the drawing of the grid lines, alive cells, and hover highlights.
 * It supports various input methods including tapping to toggle cells, dragging to draw/erase
 * paths (using Bresenham's line algorithm for interpolation), and drag-and-drop support
 * for placing predefined patterns.
 *
 * @param modifier The [Modifier] to be applied to the board container.
 * dimensions or dynamically calculated ones.
 * @param gameUIState The current state of the game, containing the set of currently alive (colored) cells.
 * @param camera Zoom and pan applied to the grid. The default shows the whole grid.
 * @param onCellClick Callback triggered when a cell is tapped. Returns the (row, column) coordinates.
 * @param onToggleCell Callback triggered when a cell's state should be modified.
 * Returns the (row, column) coordinates and an optional boolean for the forced state (null for toggle).
 * @param gridChange Callback triggered when the board size changes, providing the new [Size].
 */
@Composable
fun Board(
    modifier: Modifier = Modifier,
    rows: Int,
    columns: Int,
    gameUIState: GameUiState,
    camera: BoardCamera = BoardCamera(),
    onCellClick: (Pair<Int, Int>) -> Unit,
    onToggleCell: (Pair<Int, Int>, Boolean?) -> Unit = { _, _ -> },
    gridChange: (Size) -> Unit,
) {

    var lastToggledCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var hoverCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    // Read the camera through an updated state so that pointer handlers are not restarted
    // (which would cancel the gesture in progress) every time the camera moves.
    val currentCamera by rememberUpdatedState(camera)

    val colorPrimary = MaterialTheme.colorScheme.primary
    val colorSurface = MaterialTheme.colorScheme.surface
    val colorOutline = MaterialTheme.colorScheme.outline
    val density = LocalDensity.current

    BoxWithConstraints(modifier = modifier.fillMaxSize().background(colorSurface), contentAlignment = Alignment.Center) {
        val widthPx = constraints.maxWidth
        val heightPx = constraints.maxHeight

        // Whole pixels at scale 1, so grid lines stay sharp when the whole grid is visible.
        val baseTileSize = if (columns > 0 && rows > 0) {
            min(widthPx / columns, heightPx / rows)
        } else 0

        if (baseTileSize > 0) {
            val geometry = BoardGeometry(rows, columns, baseTileSize.toFloat())

            CustomDropTarget(
                modifier = Modifier
                    .size(
                        width = with(density) { geometry.width.toDp() },
                        height = with(density) { geometry.height.toDp() }
                    )
                    .onSizeChanged { gridChange(it.toSize()) },
                onDropPattern = { pattern, dropOffset ->
                    val (rawDropRow, rawDropCol) = currentCamera.rawCellAt(dropOffset, geometry)

                    val rowOffset = pattern.gridSize - 1
                    val colOffset = pattern.gridSize - 1

                    pattern.cells.forEach { patternCell ->
                        val targetRow = patternCell.first + rawDropRow - rowOffset
                        val targetCol = patternCell.second + rawDropCol - colOffset

                        if (targetRow in 0 until rows && targetCol in 0 until columns) {
                            onToggleCell(Pair(targetRow, targetCol), true)
                        }
                    }
                }
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .pointerInput(geometry) {
                            detectTapGestures { offset ->
                                val cell = currentCamera.cellAt(offset, geometry)
                                if (cell != null) onCellClick(cell)
                            }
                        }
                        .pointerInput(geometry) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    val cell = currentCamera.cellAt(offset, geometry)
                                    if (cell != null) {
                                        onToggleCell(cell, null)
                                        lastToggledCell = cell
                                    }
                                    hoverCell = null
                                },
                                onDrag = { change, _ ->
                                    val cell = currentCamera.cellAt(change.position, geometry)
                                    if (cell != null && cell != lastToggledCell) {
                                        interpolateCells(
                                            lastToggledCell ?: cell,
                                            cell
                                        ).forEach { interpolatedCell ->
                                            if (interpolatedCell != lastToggledCell) {
                                                onToggleCell(interpolatedCell, null)
                                            }
                                        }
                                        lastToggledCell = cell
                                    }
                                },
                                onDragEnd = { lastToggledCell = null; hoverCell = null },
                                onDragCancel = { lastToggledCell = null; hoverCell = null }
                            )
                        }
                        .pointerInput(geometry) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val position = event.changes.first().position
                                    when (event.type) {
                                        PointerEventType.Move, PointerEventType.Enter -> {
                                            hoverCell = currentCamera.cellAt(position, geometry)
                                        }

                                        PointerEventType.Exit, PointerEventType.Release -> {
                                            hoverCell = null
                                        }
                                    }
                                }
                            }
                        }
                ) {
                    val strokeWidthPx = 0.5.dp.toPx()
                    val tileSize = camera.tileSize(geometry)
                    val cellSize = Size(tileSize, tileSize)
                    // Only the cells inside the viewport are drawn, so zooming in on a large
                    // grid draws fewer cells instead of drawing everything bigger.
                    val visible = camera.visibleCells(geometry)

                    gameUIState.colored.forEach { (row, col) ->
                        if (row in visible.rows && col in visible.columns) {
                            drawRect(
                                color = colorPrimary,
                                topLeft = camera.cellTopLeft(row, col, geometry),
                                size = cellSize,
                                style = Fill
                            )
                        }
                    }

                    hoverCell?.let { cell ->
                        if (!gameUIState.colored.contains(cell)) {
                            drawRect(
                                color = colorPrimary.copy(alpha = 0.3f),
                                topLeft = camera.cellTopLeft(cell.first, cell.second, geometry),
                                size = cellSize,
                                style = Fill
                            )
                        }
                    }

                    // Lines keep the same width at every zoom level.
                    val gridTop = camera.offset.y
                    val gridBottom = gridTop + rows * tileSize
                    val gridLeft = camera.offset.x
                    val gridRight = gridLeft + columns * tileSize
                    for (i in visible.columns.first..visible.columns.last + 1) {
                        val x = gridLeft + i * tileSize
                        drawLine(
                            color = colorOutline,
                            start = Offset(x, gridTop),
                            end = Offset(x, gridBottom),
                            strokeWidth = strokeWidthPx
                        )
                    }
                    for (i in visible.rows.first..visible.rows.last + 1) {
                        val y = gridTop + i * tileSize
                        drawLine(
                            color = colorOutline,
                            start = Offset(gridLeft, y),
                            end = Offset(gridRight, y),
                            strokeWidth = strokeWidthPx
                        )
                    }
                }
            }

        }
    }
}

fun interpolateCells(start: Pair<Int, Int>, end: Pair<Int, Int>): List<Pair<Int, Int>> {
    val result = mutableListOf<Pair<Int, Int>>()
    var x0 = start.second
    var y0 = start.first
    val x1 = end.second
    val y1 = end.first
    val dx = abs(x1 - x0)
    val dy = abs(y1 - y0)
    val sx = if (x0 < x1) 1 else -1
    val sy = if (y0 < y1) 1 else -1
    var err = dx - dy
    while (true) {
        result.add(Pair(y0, x0))
        if (x0 == x1 && y0 == y1) break
        val e2 = 2 * err
        if (e2 > -dy) {
            err -= dy
            x0 += sx
        }
        if (e2 < dx) {
            err += dx
            y0 += sy
        }
    }
    return result
}
