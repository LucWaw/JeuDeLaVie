package kmp.project.gameoflife.ui.board

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import gameoflife.composeapp.generated.resources.Res
import gameoflife.composeapp.generated.resources.fullscreen_24px
import gameoflife.composeapp.generated.resources.show_whole_grid
import kmp.project.gameoflife.ui.GameUiState
import kmp.project.gameoflife.ui.draganddrop.CustomDropTarget
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round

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
 * @param gridChange Called with the size of the whole grid as drawn (zoom included) when it
 * changes.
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
        modifier =
            modifier
                .fillMaxSize()
                .background(colorSurface)
                // Keep the board out of the side areas where a swipe triggers the system back
                // gesture, so a stroke can start on the edge of the grid without leaving the app.
                // The width of these areas depends on the device and its gesture settings.
                .windowInsetsPadding(WindowInsets.systemGestures.only(WindowInsetsSides.Horizontal)),
        contentAlignment = Alignment.Center,
    ) {
        val widthPx = constraints.maxWidth
        val heightPx = constraints.maxHeight

        // Fractional, so that the grid uses the whole width or height whatever its size
        // (whole pixels left up to one pixel per cell unused). Drawing snaps the edges of
        // cells and lines to whole pixels to keep them sharp.
        val baseTileSize =
            if (columns > 0 && rows > 0) {
                min(widthPx.toFloat() / columns, heightPx.toFloat() / rows)
            } else {
                0f
            }

        if (baseTileSize > 0f) {
            val geometry =
                BoardGeometry(
                    rows = rows,
                    columns = columns,
                    baseTileSize = baseTileSize,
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

            // Size of the whole grid at scale 1. The pattern previews shown while dragging
            // multiply it by the zoom themselves, so zooming does not recompose the pattern list.
            LaunchedEffect(geometry.width, geometry.height) {
                gridChange(Size(geometry.width, geometry.height))
            }

            // The board takes the whole area, so that the zoomed grid can use all of it.
            CustomDropTarget(
                modifier = Modifier.fillMaxSize(),
                onDropPattern = { pattern, dropOffset ->
                    // Only drops on the grid itself place a pattern.
                    if (currentCamera.cellAt(dropOffset, geometry) == null) return@CustomDropTarget false
                    val [rawDropRow, rawDropCol] = currentCamera.rawCellAt(dropOffset, geometry)

                    val rowOffset = pattern.gridSize - 1
                    val colOffset = pattern.gridSize - 1

                    pattern.cells.forEach { patternCell ->
                        val targetRow = patternCell.first + rawDropRow - rowOffset
                        val targetCol = patternCell.second + rawDropCol - colOffset

                        if (targetRow in 0 until rows && targetCol in 0 until columns) {
                            onToggleCell(Pair(targetRow, targetCol), true)
                        }
                    }
                    true
                },
            ) {
                Canvas(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .clipToBounds()
                            .pointerInput(geometry) {
                                // Camera being moved by the current two-finger gesture. Kept here
                                // because several pointer events can arrive before the new camera
                                // comes back through recomposition.
                                var gestureCamera = currentCamera

                                // A finger that leaves the board is still tracked. Once zoomed in,
                                // its positions outside the board are on hidden parts of the grid:
                                // they must not change any cell.
                                fun isOnBoard(position: Offset) =
                                    position.x >= 0f && position.y >= 0f &&
                                        position.x < size.width && position.y < size.height

                                fun strokeTo(position: Offset) {
                                    if (!isOnBoard(position)) return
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
                                        if (!isOnBoard(position)) return@detectBoardGestures
                                        val cell = currentCamera.cellAt(position, geometry)
                                        if (cell != null) onCellClick(cell)
                                    },
                                    onStrokeStart = { positions ->
                                        hoverCell = null
                                        lastToggledCell = null
                                        positions.forEach(::strokeTo)
                                    },
                                    onStrokeMove = ::strokeTo,
                                    onStrokeEnd = {
                                        lastToggledCell = null
                                        hoverCell = null
                                    },
                                    onTransformStart = {
                                        hoverCell = null
                                        gestureCamera = currentCamera
                                    },
                                    onTransform = { centroid, pan, zoom ->
                                        gestureCamera =
                                            gestureCamera.transformed(
                                                zoom,
                                                centroid,
                                                pan,
                                                geometry,
                                                currentMaxScale,
                                            )
                                        currentOnCameraChange(gestureCamera)
                                    },
                                )
                            }.pointerInput(geometry) {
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

                                            // Mouse wheel: zoom around the pointer.
                                            PointerEventType.Scroll -> {
                                                val notches = change.scrollDelta.y
                                                if (notches != 0f) {
                                                    val zoom = WHEEL_ZOOM_STEP.pow(-notches)
                                                    currentOnCameraChange(
                                                        currentCamera.transformed(
                                                            zoom,
                                                            position,
                                                            Offset.Zero,
                                                            geometry,
                                                            currentMaxScale,
                                                        ),
                                                    )
                                                    change.consume()
                                                }
                                            }

                                            PointerEventType.Exit, PointerEventType.Release -> {
                                                hoverCell = null
                                            }
                                        }
                                    }
                                }
                            },
                ) {
                    val strokeWidthPx = 0.5.dp.toPx()
                    val tileSize = visibleCamera.tileSize(geometry)

                    // Cell edges snapped to whole pixels: neighbouring cells share their
                    // edges, so cells and lines stay sharp and aligned.
                    fun drawCell(
                        row: Int,
                        col: Int,
                        color: Color,
                    ) {
                        val topLeft = visibleCamera.cellTopLeft(row, col, geometry)
                        val left = round(topLeft.x)
                        val top = round(topLeft.y)
                        drawRect(
                            color = color,
                            topLeft = Offset(left, top),
                            size = Size(round(topLeft.x + tileSize) - left, round(topLeft.y + tileSize) - top),
                            style = Fill,
                        )
                    }
                    // Only the cells inside the viewport are drawn, so zooming in on a large
                    // grid draws fewer cells instead of drawing everything bigger.
                    val visible = visibleCamera.visibleCells(geometry)

                    gameUIState.colored.forEach { [row, col] ->
                        if (row in visible.rows && col in visible.columns) {
                            drawCell(row, col, colorPrimary)
                        }
                    }

                    hoverCell?.let { cell ->
                        if (!gameUIState.colored.contains(cell)) {
                            drawCell(cell.first, cell.second, colorPrimary.copy(alpha = 0.3f))
                        }
                    }

                    // Lines keep the same width at every zoom level.
                    // Line positions use the same arithmetic as the cell edges (cellTopLeft),
                    // so that both round to the same pixel.
                    val gridTopLeft = visibleCamera.cellTopLeft(0, 0, geometry)
                    val gridBottomRight = visibleCamera.cellTopLeft(rows, columns, geometry)
                    val gridTop = round(gridTopLeft.y)
                    val gridLeft = round(gridTopLeft.x)
                    val gridBottom = round(gridBottomRight.y)
                    val gridRight = round(gridBottomRight.x)
                    for (i in visible.columns.first..visible.columns.last + 1) {
                        val x = round(visibleCamera.cellTopLeft(0, i, geometry).x)
                        drawLine(
                            color = colorOutline,
                            start = Offset(x, gridTop),
                            end = Offset(x, gridBottom),
                            strokeWidth = strokeWidthPx,
                        )
                    }
                    for (i in visible.rows.first..visible.rows.last + 1) {
                        val y = round(visibleCamera.cellTopLeft(i, 0, geometry).y)
                        drawLine(
                            color = colorOutline,
                            start = Offset(gridLeft, y),
                            end = Offset(gridRight, y),
                            strokeWidth = strokeWidthPx,
                        )
                    }
                }
            }

            // Back to the whole grid, only offered while zoomed in.
            if (visibleCamera.isZoomed) {
                FilledTonalIconButton(
                    onClick = { onCameraChange(BoardCamera()) },
                    modifier =
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp),
                ) {
                    Icon(
                        painter = painterResource(Res.drawable.fullscreen_24px),
                        contentDescription = stringResource(Res.string.show_whole_grid),
                    )
                }
            }
        }
    }
}

/** Zoom factor applied for each notch of the mouse wheel. */
private const val WHEEL_ZOOM_STEP = 1.15f

fun interpolateCells(
    start: Pair<Int, Int>,
    end: Pair<Int, Int>,
): List<Pair<Int, Int>> {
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
