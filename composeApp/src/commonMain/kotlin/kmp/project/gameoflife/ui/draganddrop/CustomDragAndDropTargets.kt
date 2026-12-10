package kmp.project.gameoflife.ui.draganddrop

import androidx.compose.foundation.draganddrop.dragAndDropSource
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import kmp.project.gameoflife.buildTextTransferData
import kmp.project.gameoflife.domain.modele.PatternMovable
import kmp.project.gameoflife.getPositionIn
import kmp.project.gameoflife.getText
import kmp.project.gameoflife.hasText
import kotlin.math.max
import kotlin.math.min

object LocalDragDropState {
    var draggedPattern: PatternMovable? = null
}

@Composable
fun CustomDragTarget(
    data: () -> PatternMovable?,
    modifier: Modifier = Modifier,
    gridSize: Int = 1,
    tileSide: Float = 20f,
    zoom: () -> Float = { 1f },
    isEnabled: Boolean,
    visual: @Composable () -> Unit,
) {
    // The preview is centred on the pointer and drawn at the board's cell size, zoom
    // included. A large pattern on a zoomed board would need a huge preview: it is capped
    // to the longest side of the window, which keeps everything within half a window of
    // the pointer visible.
    // [zoom] is only read in the layout and drag phases, so zooming the board relayouts
    // this box without recomposing the pattern list.
    val windowSize = LocalWindowInfo.current.containerSize
    val maxGhostSide = max(windowSize.width, windowSize.height).toFloat()
    val ghostSide: () -> Int =
        remember(gridSize, tileSide, maxGhostSide, zoom) {
            {
                val side = tileSide * zoom() * gridSize * 2
                val cappedSide = if (maxGhostSide > 0f) min(side, maxGhostSide) else side
                cappedSide.toInt().coerceAtLeast(1)
            }
        }

    val colorOfColoredCells = MaterialTheme.colorScheme.primary
    val outlineColor = MaterialTheme.colorScheme.outline

    val dragSourceModifier =
        remember(data, tileSide, zoom, ghostSide, isEnabled) {
            if (!isEnabled) {
                Modifier
            } else {
                Modifier.dragAndDropSource(
                    drawDragDecoration = {
                        val currentState = data()
                        if (currentState != null) {
                            val patternGridSize = currentState.gridSize

                            // Appliquer la même réduction que dans le Modifier.layout
                            val gSide = ghostSide().toFloat()
                            // 'size' est la taille de la zone allouée au drag
                            val scale = min(size.width / gSide, size.height / gSide)

                            // La vraie taille d'une case, adaptée à l'écran
                            val drawTileSide = tileSide * zoom() * scale

                            // Calculer le point central de la case en bas à droite
                            val bottomRightCenterX = (patternGridSize * drawTileSide) - (drawTileSide / 2)
                            val bottomRightCenterY = (patternGridSize * drawTileSide) - (drawTileSide / 2)

                            // Calculer le décalage pour que ce point soit EXACTEMENT
                            //    au milieu de la zone de drag (là où se trouve le pointeur)
                            val startX = (size.width / 2f) - bottomRightCenterX
                            val startY = (size.height / 2f) - bottomRightCenterY

                            // Living cells first, then the grid lines on top. Only the living
                            // cells are visited, so a large pattern stays cheap to draw.
                            val rectSize = Size(drawTileSide, drawTileSide)
                            currentState.cells.fastForEach { (row, col) ->
                                drawRect(
                                    color = colorOfColoredCells,
                                    topLeft = Offset(startX + col * drawTileSide, startY + row * drawTileSide),
                                    size = rectSize,
                                    style = Fill,
                                )
                            }
                            val lineWidth = 1.dp.toPx()
                            val patternSide = patternGridSize * drawTileSide
                            for (i in 0..patternGridSize) {
                                val offset = i * drawTileSide
                                drawLine(
                                    color = outlineColor,
                                    start = Offset(startX + offset, startY),
                                    end = Offset(startX + offset, startY + patternSide),
                                    strokeWidth = lineWidth,
                                )
                                drawLine(
                                    color = outlineColor,
                                    start = Offset(startX, startY + offset),
                                    end = Offset(startX + patternSide, startY + offset),
                                    strokeWidth = lineWidth,
                                )
                            }
                        }
                    },
                ) { pointerOffset ->
                    val currentState = data()
                    if (currentState != null) {
                        LocalDragDropState.draggedPattern = currentState

                        // On calcule le centre exact de la Box pour y accrocher la souris Desktop
                        // The drag source is laid out as a ghostSide x ghostSide square.
                        val side = ghostSide()
                        val centerOffset = Offset(side / 2f, side / 2f)

                        buildTextTransferData("LOCAL_PATTERN", dragOffset = centerOffset)
                    } else {
                        null
                    }
                }
            }
        }
    Box { visual() } // BOX for Visual

    Box( // Box for dragdecoration size
        modifier =
            modifier
                .layout { measurable, constraints ->
                    // Avoir de la place pour dragDecoration
                    val width = constraints.maxWidth
                    val height = constraints.maxHeight

                    val gSide = ghostSide()

                    val placeable =
                        measurable.measure(
                            Constraints.fixed(gSide, gSide),
                        )

                    layout(width, height) {
                        placeable.placeWithLayer(
                            (width - gSide) / 2,
                            (height - gSide) / 2,
                        ) {
                            scaleX = width.toFloat() / gSide
                            scaleY = height.toFloat() / gSide
                        }
                    }
                }.then(dragSourceModifier),
        contentAlignment = Alignment.TopCenter,
    ) {
        // if visual() here size before any drag is bad
        // Need to be as big as possible to have a big dragTarget
    }
}

@Composable
fun CustomDropTarget(
    modifier: Modifier = Modifier,
    /** Places the pattern; returns false when nothing was placed (dropped beside the grid). */
    onDropPattern: (PatternMovable, Offset) -> Boolean,
    visual: @Composable () -> Unit,
) {
    var layoutCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val dropTarget =
        remember(onDropPattern) {
            object : DragAndDropTarget {
                override fun onDrop(event: DragAndDropEvent): Boolean {
                    val textReceived = event.getText()
                    if (textReceived == "LOCAL_PATTERN") {
                        val pattern = LocalDragDropState.draggedPattern
                        if (pattern != null) {
                            val dropPosition = layoutCoordinates?.let { event.getPositionIn(it) } ?: Offset.Zero
                            val placed = onDropPattern(pattern, dropPosition)

                            // Clean up memory after the drop
                            LocalDragDropState.draggedPattern = null
                            // A refused drop lets the system animate the preview back.
                            return placed
                        }
                    }
                    return false
                }
            }
        }

    val shouldStartDrag = remember { { event: DragAndDropEvent -> event.hasText() } }

    Box(
        modifier =
            modifier
                .onGloballyPositioned { layoutCoordinates = it }
                .dragAndDropTarget(
                    shouldStartDragAndDrop = shouldStartDrag,
                    target = dropTarget,
                ),
        contentAlignment = Alignment.Center,
    ) {
        visual()
    }
}
