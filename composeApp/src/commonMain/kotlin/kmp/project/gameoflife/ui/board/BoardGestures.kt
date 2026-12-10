package kmp.project.gameoflife.ui.board

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.positionChanged

/**
 * How long a single finger must stay alone on the board before it starts drawing.
 * A second finger arriving within this delay turns the gesture into a zoom/pan and
 * nothing is drawn. Tune it on a real device: shorter feels more responsive, longer
 * avoids drawing a cell when the two fingers of a pinch do not land together.
 */
const val DRAW_DELAY_MS = 60L

private enum class BoardGestureMode {
    /** One finger is down, we do not know yet whether it draws, taps or starts a pinch. */
    Pending,

    /** One finger alone for longer than [DRAW_DELAY_MS] and moving: it draws. */
    Drawing,

    /** Two fingers or more: zoom and pan until every finger is up. */
    Transforming,
}

/**
 * Board gestures:
 * - a tap (one finger down then up without moving) calls [onTap];
 * - one finger moving draws: [onStrokeStart] receives every position since the finger went
 *   down (starting with the first contact), then [onStrokeMove] each new position;
 * - two fingers zoom and pan through [onTransform];
 * - with a mouse, dragging with the middle button pans through [onTransform].
 *
 * One finger waits [DRAW_DELAY_MS] before drawing so that a pinch does not draw a cell.
 * If a second finger arrives after that, the stroke stops where it is and the gesture
 * becomes a zoom/pan.
 */
internal suspend fun PointerInputScope.detectBoardGestures(
    onTap: (Offset) -> Unit,
    onStrokeStart: (positions: List<Offset>) -> Unit,
    onStrokeMove: (Offset) -> Unit,
    onStrokeEnd: () -> Unit,
    onTransformStart: () -> Unit,
    onTransform: (centroid: Offset, pan: Offset, zoom: Float) -> Unit,
) {
    awaitEachGesture {
        // Not awaitFirstDown: it only reacts to the primary mouse button, and the middle
        // button must reach us to pan.
        var downEvent: PointerEvent
        do {
            downEvent = awaitPointerEvent()
        } while (!downEvent.changes.all { it.changedToDownIgnoreConsumed() })
        val down = downEvent.changes.first()
        val isMouse = down.type == PointerType.Mouse

        // Mouse (desktop): dragging with the middle button moves the view.
        if (isMouse && downEvent.buttons.isTertiaryPressed) {
            down.consume()
            onTransformStart()
            while (true) {
                val change = awaitPointerEvent().changes.first()
                if (!change.pressed) break
                val pan = change.position - change.previousPosition
                if (pan != Offset.Zero) onTransform(change.position, pan, 1f)
                change.consume()
            }
            return@awaitEachGesture
        }
        // Other mouse buttons than the primary one (right click) do nothing.
        if (isMouse && !downEvent.buttons.isPrimaryPressed) return@awaitEachGesture

        val downTime = down.uptimeMillis
        // Time of the last event handled. Events are handled as soon as they arrive, so it is
        // close to "now" and tells how much of the delay is left.
        var lastEventTime = downTime
        // Finger positions while we wait to know whether this is a stroke.
        val pendingPath = mutableListOf(down.position)
        var mode = BoardGestureMode.Pending
        var movedPastSlop = false
        var delayElapsed = false

        fun startTransform() {
            if (mode == BoardGestureMode.Drawing) onStrokeEnd()
            mode = BoardGestureMode.Transforming
            onTransformStart()
        }

        fun startStroke() {
            mode = BoardGestureMode.Drawing
            onStrokeStart(pendingPath.toList())
        }

        while (true) {
            val event: PointerEvent? =
                if (mode == BoardGestureMode.Pending && !delayElapsed) {
                    val remaining = DRAW_DELAY_MS - (lastEventTime - downTime)
                    withTimeoutOrNull(remaining.coerceAtLeast(1L)) { awaitPointerEvent() }
                } else {
                    awaitPointerEvent()
                }

            if (event == null) {
                // The delay ran out with a single finger down.
                delayElapsed = true
                if (movedPastSlop) startStroke()
                continue
            }

            val pressed = event.changes.filter { it.pressed }
            if (pressed.isEmpty()) {
                // Every finger is up.
                when (mode) {
                    BoardGestureMode.Pending -> {
                        if (movedPastSlop) {
                            // A short, fast stroke that ended before the delay.
                            startStroke()
                            onStrokeEnd()
                        } else {
                            onTap(down.position)
                        }
                    }

                    BoardGestureMode.Drawing -> {
                        onStrokeEnd()
                    }

                    BoardGestureMode.Transforming -> {
                        // A pinch or pan ended: nothing to commit.
                    }
                }
                event.changes.forEach { it.consume() }
                break
            }

            lastEventTime = event.changes.maxOf { it.uptimeMillis }
            if (lastEventTime - downTime >= DRAW_DELAY_MS) delayElapsed = true

            when (mode) {
                BoardGestureMode.Pending -> {
                    if (pressed.size >= 2) {
                        startTransform()
                    } else {
                        val position = pressed.first().position
                        pendingPath.add(position)
                        if ((position - down.position).getDistance() > viewConfiguration.touchSlop) {
                            movedPastSlop = true
                        }
                        if (movedPastSlop && delayElapsed) startStroke()
                    }
                }

                BoardGestureMode.Drawing -> {
                    if (pressed.size >= 2) {
                        startTransform()
                    } else {
                        onStrokeMove(pressed.first().position)
                    }
                }

                BoardGestureMode.Transforming -> {
                    // Only two fingers or more move the view: a finger left alone after a
                    // pinch does nothing until every finger is up.
                    if (pressed.size >= 2) {
                        val zoom = event.calculateZoom()
                        val pan = event.calculatePan()
                        val centroid = event.calculateCentroid(useCurrent = true)
                        if (zoom != 1f || pan != Offset.Zero) {
                            onTransform(centroid, pan, zoom)
                        }
                    }
                }
            }

            event.changes.forEach { if (it.positionChanged()) it.consume() }
        }
    }
}
