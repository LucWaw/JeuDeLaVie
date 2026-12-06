package kmp.project.gameoflife.ui.board

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kmp.project.gameoflife.ui.GameUiState
import kmp.project.gameoflife.ui.draganddrop.CustomDropTarget
import kotlin.math.abs
import kotlin.math.min

/**
 * A composable that renders the Game of Life grid and handles user interactions.
 *
 * This component manages the drawing of the grid lines, alive cells, and hover highlights.
 * It supports various input methods including tapping to toggle cells, dragging to draw/erase
 * paths (using Bresenham's line algorithm for interpolation), zooming and panning with two
 * fingers, and drag-and-drop support for placing predefined patterns.
 *
 * @param modifier The [Modifier] to be applied to the board container.
 * dimensions or dynamically calculated ones.
 * @param gameUIState The current state of the game, containing the set of currently alive (colored) cells.
 * @param camera Zoom and pan applied to the grid. The default shows the whole grid.
 * @param onCameraChange Called when a two-finger gesture zooms or pans the grid.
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
    onCameraChange: (BoardCamera) -> Unit = {},
    onCellClick: (Pair<Int, Int>) -> Unit,
    onToggleCell: (Pair<Int, Int>, Boolean?) -> Unit = { _, _ -> },
    gridChange: (Size) -> Unit,
) {

    var lastToggledCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var hoverCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    val colorPrimary = MaterialTheme.colorScheme.primary
    val colorSurface = MaterialTheme.colorScheme.surface
    val colorOutline = MaterialTheme.colorScheme.outline

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colorSurface)
            // Keep the board out of the side areas where a swipe triggers the system back
            // gesture, so a stroke can start on the edge of the grid without leaving the app.
            // The width of these areas depends on the device and its gesture settings.
            .windowInsetsPadding(WindowInsets.systemGestures.only(WindowInsetsSides.Horizontal)),
        contentAlignment = Alignment.Center
    ) {
        val widthPx = constraints.maxWidth
        val heightPx = constraints.maxHeight

        // Whole pixels at scale 1, so grid lines stay sharp when the whole grid is visible.
        val baseTileSize = if (columns > 0 && rows > 0) {
            min(widthPx / columns, heightPx / rows)
        } else 0

        if (baseTileSize > 0) {
            val geometry = BoardGeometry(
                rows = rows,
                columns = columns,
                baseTileSize = baseTileSize.toFloat(),
                viewportWidth = widthPx.toFloat(),
                viewportHeight = heightPx.toFloat(),
            )
            val maxScale = BoardCamera.maxScale(geometry)
            // The stored camera may come from another screen size (rotation): keep it valid here.
            val visibleCamera = camera.constrained(geometry, maxScale)

            // Read through updated states so that pointer handlers are not restarted (which
            // would cancel the gesture in progress) every time the camera moves.
            val currentCamera by rememberUpdatedState(visibleCamera)
            val currentMaxScale by rememberUpdatedState(maxScale)
            val currentOnCameraChange by rememberUpdatedState(onCameraChange)

            // Size of the whole grid at scale 1, used to size the pattern previews.
            LaunchedEffect(geometry.width, geometry.height) {
                gridChange(Size(geometry.width, geometry.height))
            }

            // The board takes the whole area, so that the zoomed grid can use all of it.
            CustomDropTarget(
                modifier = Modifier.fillMaxSize(),
                onDropPattern = { pattern, dropOffset ->
                    // Only drops on the grid itself place a pattern.
                    if (currentCamera.cellAt(dropOffset, geometry) == null) return@CustomDropTarget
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
                            // Camera being moved by the current two-finger gesture. Kept here
                            // because several pointer events can arrive before the new camera
                            // comes back through recomposition.
                            var gestureCamera = currentCamera

                            fun strokeTo(position: Offset) {
                                val cell = currentCamera.cellAt(position, geometry) ?: return
                                val last = lastToggledCell
                                if (last == null) {
                                    onToggleCell(cell, null)
                                } else if (cell != last) {
                                    interpolateCells(last, cell).forEach { interpolatedCell ->
                                        if (interpolatedCell != last) {
                                            onToggleCell(interpolatedCell, null)
                                        }
                                    }
                                }
                                lastToggledCell = cell
                            }

                            detectBoardGestures(
                                onTap = { position ->
                                    val cell = currentCamera.cellAt(position, geometry)
                                    if (cell != null) onCellClick(cell)
                                },
                                onStrokeStart = { positions ->
                                    hoverCell = null
                                    lastToggledCell = null
                                    positions.forEach(::strokeTo)
                                },
                                onStrokeMove = ::strokeTo,
                                onStrokeEnd = { lastToggledCell = null; hoverCell = null },
                                onTransformStart = {
                                    hoverCell = null
                                    gestureCamera = currentCamera
                                },
                                onTransform = { centroid, pan, zoom ->
                                    gestureCamera = gestureCamera.transformed(
                                        zoom, centroid, pan, geometry, currentMaxScale
                                    )
                                    currentOnCameraChange(gestureCamera)
                                },
                            )
                        }
                        .pointerInput(geometry) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.first()
                                    // Hover only makes sense with a mouse: on a touch screen
                                    // the highlight would just follow the finger.
                                    if (change.type != PointerType.Mouse) {
                                        hoverCell = null
                                        continue
                                    }
                                    val position = change.position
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
                    val tileSize = visibleCamera.tileSize(geometry)
                    val cellSize = Size(tileSize, tileSize)
                    // Only the cells inside the viewport are drawn, so zooming in on a large
                    // grid draws fewer cells instead of drawing everything bigger.
                    val visible = visibleCamera.visibleCells(geometry)

                    gameUIState.colored.forEach { (row, col) ->
                        if (row in visible.rows && col in visible.columns) {
                            drawRect(
                                color = colorPrimary,
                                topLeft = visibleCamera.cellTopLeft(row, col, geometry),
                                size = cellSize,
                                style = Fill
                            )
                        }
                    }

                    hoverCell?.let { cell ->
                        if (!gameUIState.colored.contains(cell)) {
                            drawRect(
                                color = colorPrimary.copy(alpha = 0.3f),
                                topLeft = visibleCamera.cellTopLeft(cell.first, cell.second, geometry),
                                size = cellSize,
                                style = Fill
                            )
                        }
                    }

                    // Lines keep the same width at every zoom level.
                    val gridTopLeft = visibleCamera.cellTopLeft(0, 0, geometry)
                    val gridBottom = gridTopLeft.y + rows * tileSize
                    val gridRight = gridTopLeft.x + columns * tileSize
                    for (i in visible.columns.first..visible.columns.last + 1) {
                        val x = gridTopLeft.x + i * tileSize
                        drawLine(
                            color = colorOutline,
                            start = Offset(x, gridTopLeft.y),
                            end = Offset(x, gridBottom),
                            strokeWidth = strokeWidthPx
                        )
                    }
                    for (i in visible.rows.first..visible.rows.last + 1) {
                        val y = gridTopLeft.y + i * tileSize
                        drawLine(
                            color = colorOutline,
                            start = Offset(gridTopLeft.x, y),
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
