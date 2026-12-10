package kmp.project.gameoflife.ui.board

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.MouseInjectionScope
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Mouse gestures on the board (desktop). */
@OptIn(ExperimentalTestApi::class)
class BoardGesturesMouseTest {
    private val events = mutableListOf<String>()
    private val pans = mutableListOf<Offset>()

    private fun ComposeUiTest.board(input: MouseInjectionScope.() -> Unit) {
        setContent {
            Box(
                Modifier
                    .size(300.dp)
                    .testTag("board")
                    .pointerInput(Unit) {
                        detectBoardGestures(
                            onTap = { events += "tap" },
                            onStrokeStart = { events += "strokeStart" },
                            onStrokeMove = { events += "strokeMove" },
                            onStrokeEnd = { events += "strokeEnd" },
                            onTransformStart = { events += "transformStart" },
                            onTransform = { _, pan, _ -> pans += pan },
                        )
                    },
            )
        }
        onNodeWithTag("board").performMouseInput(input)
        waitForIdle()
    }

    @Test
    fun middleButtonDrag_pans_withoutDrawing() =
        runComposeUiTest {
            board {
                moveTo(Offset(100f, 100f))
                press(MouseButton.Tertiary)
                moveBy(Offset(30f, 0f))
                moveBy(Offset(30f, 0f))
                release(MouseButton.Tertiary)
            }

            assertEquals(listOf("transformStart"), events)
            assertEquals(Offset(60f, 0f), pans.fold(Offset.Zero) { sum, pan -> sum + pan })
        }

    @Test
    fun leftClick_stillTaps() =
        runComposeUiTest {
            board {
                moveTo(Offset(100f, 100f))
                press(MouseButton.Primary)
                release(MouseButton.Primary)
            }

            assertEquals(listOf("tap"), events)
            assertTrue(pans.isEmpty())
        }

    @Test
    fun rightClick_doesNothing() =
        runComposeUiTest {
            board {
                moveTo(Offset(100f, 100f))
                press(MouseButton.Secondary)
                moveBy(Offset(30f, 0f))
                release(MouseButton.Secondary)
            }

            assertTrue(events.isEmpty(), "events were $events")
            assertTrue(pans.isEmpty())
        }
}
