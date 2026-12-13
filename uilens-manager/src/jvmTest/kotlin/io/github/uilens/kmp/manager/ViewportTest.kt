package io.github.uilens.kmp.manager

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.ScrollWheel
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import io.github.uilens.kmp.core.TitlePath
import io.github.uilens.kmp.core.Viewport
import io.github.uilens.kmp.runtime.Meta
import io.github.uilens.kmp.runtime.StoryHostState
import io.github.uilens.kmp.runtime.StoryRegistry
import io.github.uilens.kmp.runtime.registered
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val Title = TitlePath.parse("Probe/Viewport")
private val Screen = Viewport(width = 200, height = 300, density = 2f)

/** What the screen measured last: its own size and its paragraph's, in its device pixels. */
private object Measured {
    var screen = IntSize.Zero
    var paragraph = IntSize.Zero
    var lines = 0
}

/** A screen with a paragraph that wraps, a button, a popup and a mark at its bottom right. */
private object ScreenStories : Meta(viewport = Screen) {
    val Phone by story {
        val onTap = action("onTap")
        val popup by arg(false)
        Box(Modifier.fillMaxSize().background(Color.White).onSizeChanged { Measured.screen = it }) {
            Column {
                BasicText(
                    "A paragraph long enough to wrap over a few lines of a narrow screen",
                    Modifier.width(150.dp).onSizeChanged { Measured.paragraph = it }.testTag("paragraph"),
                    onTextLayout = { Measured.lines = it.lineCount },
                    style =
                        androidx.compose.ui.text
                            .TextStyle(fontSize = 14.sp),
                )
                Box(
                    Modifier
                        .size(ButtonSide)
                        .background(Color.Blue)
                        .testTag("button")
                        .clickable { onTap() },
                )
            }
            if (popup) {
                Popup(Alignment.TopStart) { Box(Modifier.size(PopupSide).background(Color.Green).testTag("popup")) }
            }
            Box(
                Modifier
                    .offset(180.dp, 280.dp)
                    .size(20.dp)
                    .background(Color.Red)
                    .testTag("corner"),
            )
        }
    }
}

private val Registry = StoryRegistry(ScreenStories.registered(Title))

@OptIn(ExperimentalTestApi::class)
class ViewportTest {
    private class Opened(
        val state: ManagerState,
        val host: StoryHostState,
        val window: (Dp, Dp) -> Unit,
    )

    /** The manager on the screen, in a box that stands for the window and can be resized. */
    private fun ComposeUiTest.open(): Opened {
        val state = ManagerState(Registry.index())
        val host = StoryHostState(Registry)
        var size by mutableStateOf(WindowWidth to WindowHeight)
        setContent {
            val (width, height) = size
            Box(Modifier.size(width, height)) { Manager(state, host) }
        }
        return Opened(state, host) { width, height -> size = width to height }
    }

    private fun ComposeUiTest.boundsOf(tag: String): Rect = onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    /** Where [tag] is drawn, also the part the canvas cuts off, in dp of the catalog. */
    private fun ComposeUiTest.drawnBoundsOf(tag: String): Rect {
        val node = onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode()
        val coordinates = node.layoutInfo.coordinates
        val px = coordinates.findRootCoordinates().localBoundingBoxOf(coordinates, clipBounds = false)
        // The catalog's density: the screen's own nodes are laid out at the screen's.
        val density =
            onNodeWithTag(CANVAS_TAG)
                .fetchSemanticsNode()
                .layoutInfo.density.density
        return Rect(px.left / density, px.top / density, px.right / density, px.bottom / density)
    }

    private fun ComposeUiTest.zoomTo(
        state: ManagerState,
        settings: CanvasSettings,
    ) {
        state.canvas.change(state.selected!!, settings)
        waitForIdle()
    }

    /** The layout of the screen, which no zoom may change. */
    private data class Layout(
        val screen: IntSize,
        val paragraph: IntSize,
        val lines: Int,
    )

    private fun layout() = Layout(Measured.screen, Measured.paragraph, Measured.lines)

    @Test
    fun theScreenIsLaidOutAtItsViewportAtEveryZoomAndWindowSize() =
        runComposeUiTest {
            val opened = open()
            waitForIdle()
            val first = layout()
            assertEquals(IntSize(Screen.pixelWidth, Screen.pixelHeight), first.screen)
            assertTrue(first.lines > 1, "The paragraph wraps: ${first.lines} lines")

            val zooms =
                listOf(
                    CanvasSettings(zoomMode = ZoomMode.Fit),
                    CanvasSettings(zoom = 50, zoomMode = ZoomMode.Percent),
                    CanvasSettings(zoom = 100, zoomMode = ZoomMode.Percent),
                    CanvasSettings(zoom = 200, zoomMode = ZoomMode.Percent),
                    CanvasSettings(zoomMode = ZoomMode.Pixels),
                )
            for (zoom in zooms) {
                zoomTo(opened.state, zoom)
                assertEquals(first, layout(), "The layout at $zoom")
            }
            opened.window(WindowWidth - 200.dp, WindowHeight - 150.dp)
            zoomTo(opened.state, CanvasSettings(zoomMode = ZoomMode.Fit))
            assertEquals(first, layout(), "The layout after the window was resized")
        }

    @Test
    fun theScreenIsDrawnAtOneScaleOnBothAxes() =
        runComposeUiTest {
            val opened = open()
            for (percent in listOf(50, 100, 200)) {
                zoomTo(opened.state, CanvasSettings(zoom = percent, zoomMode = ZoomMode.Percent))
                val zoom = percent / 100f
                val screen = drawnBoundsOf(CanvasTag.SCREEN)
                val button = drawnBoundsOf("button")
                assertNear(Screen.width * zoom, screen.width, "screen width at $percent%")
                assertNear(Screen.height * zoom, screen.height, "screen height at $percent%")
                assertNear(ButtonSide.value * zoom, button.width, "button width at $percent%")
                assertNear(ButtonSide.value * zoom, button.height, "button height at $percent%")
                assertNear(screen.left, button.left, "button left at $percent%")
            }
        }

    @Test
    fun fitShowsTheWholeScreenWithoutStretchingItAndFollowsTheWindow() =
        runComposeUiTest {
            val opened = open()
            zoomTo(opened.state, CanvasSettings(zoomMode = ZoomMode.Fit))
            val canvas = boundsOf(CANVAS_TAG)
            val screen = boundsOf(CanvasTag.SCREEN)
            assertTrue(canvas.contains(screen.topLeft) && canvas.contains(screen.bottomRight - Offset(1f, 1f)), "$screen in $canvas")
            assertNear(Screen.width / Screen.height.toFloat(), screen.width / screen.height, "aspect ratio")

            opened.window(WindowWidth, WindowHeight - 200.dp)
            waitForIdle()
            val smaller = boundsOf(CanvasTag.SCREEN)
            assertTrue(smaller.height < screen.height, "Fit follows the canvas: $smaller after $screen")
        }

    @Test
    fun aClickLandsOnTheSameButtonAtEveryZoom() =
        runComposeUiTest {
            val opened = open()
            val story = opened.state.selected!!
            for ((index, zoom) in listOf(50, 100, 200).withIndex()) {
                zoomTo(opened.state, CanvasSettings(zoom = zoom, zoomMode = ZoomMode.Percent))
                // At the place the button is drawn, worked out from the screen and the zoom alone.
                val screen = boundsOf(CanvasTag.SCREEN)
                val middle = ButtonSide.value * zoom / 100f / 2
                val at = Offset(screen.left + middle, boundsOf("paragraph").bottom + middle)
                onNodeWithTag(CANVAS_TAG).performTouchInput { click(at - boundsOf(CANVAS_TAG).topLeft) }
                waitForIdle()
                assertEquals(
                    index + 1,
                    opened.host.actions.entries
                        .count { it.story == story },
                    "clicks at $zoom%",
                )
            }
        }

    @Test
    fun aZoomedScreenScrollsToWhatIsOutsideTheCanvas() =
        runComposeUiTest {
            val opened = open()
            zoomTo(opened.state, CanvasSettings(zoom = 400, zoomMode = ZoomMode.Percent))
            val canvas = boundsOf(CANVAS_TAG)
            val before = drawnBoundsOf("corner")
            assertTrue(!canvas.contains(before.center), "The corner starts outside the canvas: $before")
            // The wheel, as a person scrolls; both axes, to the far corner.
            onNodeWithTag(CANVAS_TAG).performMouseInput {
                moveTo(center)
                repeat(WHEEL_TURNS) {
                    scroll(WHEEL_STEP, ScrollWheel.Vertical)
                    scroll(WHEEL_STEP, ScrollWheel.Horizontal)
                }
            }
            waitForIdle()
            val after = drawnBoundsOf("corner")
            assertTrue(canvas.contains(after.center), "The corner is scrolled into the canvas: $after (before $before) in $canvas")
        }

    /**
     * A popup is a layer of the window, outside the scaled screen: it opens at its anchor at
     * every zoom, and is drawn at the screen's own density, which matches the screen at 1:1 px.
     * The limitation is listed in `design/README.md`.
     */
    @Test
    fun aPopupOfTheScreenOpensAtItsAnchorAndMatchesTheScreenAtOnePixelPerPixel() =
        runComposeUiTest {
            val opened = open()
            val story = opened.state.selected!!
            opened.host
                .instance(story)!!
                .args
                .set("popup", true)
            for (settings in listOf(CanvasSettings(zoom = 50, zoomMode = ZoomMode.Percent), CanvasSettings(zoomMode = ZoomMode.Pixels))) {
                zoomTo(opened.state, settings)
                val popup = drawnBoundsOf("popup")
                val screen = drawnBoundsOf(CanvasTag.SCREEN)
                assertNear(screen.left, popup.left, "popup left at $settings")
                assertNear(screen.top, popup.top, "popup top at $settings")
            }
            val zoom = Screen.density / 1f
            assertNear(PopupSide.value * zoom, drawnBoundsOf("popup").width, "popup width at 1:1 px")
            assertNear(PopupSide.value * zoom, drawnBoundsOf("button").width * PopupSide.value / ButtonSide.value, "button at 1:1 px")
        }
}

private fun assertNear(
    expected: Float,
    actual: Float,
    what: String,
) {
    assertTrue(kotlin.math.abs(expected - actual) <= 1.5f, "$what: expected $expected, was $actual")
}

private const val WHEEL_TURNS = 40
private const val WHEEL_STEP = 10f
private val WindowWidth = 1200.dp
private val WindowHeight = 800.dp
private val ButtonSide = 60.dp
private val PopupSide = 40.dp
