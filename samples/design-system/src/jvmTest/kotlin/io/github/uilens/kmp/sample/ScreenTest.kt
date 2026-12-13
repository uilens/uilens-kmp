package io.github.uilens.kmp.sample

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.LayoutInfo
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.ScrollWheel
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import uilens.generated.UILensRegistry
import io.github.uilens.kmp.core.StoryId
import io.github.uilens.kmp.desktop.Catalog
import io.github.uilens.kmp.desktop.checkStoryScreenshot
import io.github.uilens.kmp.desktop.hostOs
import io.github.uilens.kmp.runtime.StoryHostState
import java.nio.file.Path
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val CONTACTS = "design-system/screens/contacts--default"
private const val CONTACTS_ERROR = "design-system/screens/contacts--error"

// Long enough to wrap on the phone: a line break is what a zoom that lays out again would move.
private const val LONG_MESSAGE = "The server did not answer in time, so the list of contacts could not be brought up to date"

/** Where the goldens of the screens are kept, and where a failed check leaves its images. */
internal val Goldens: Path = Path.of("src/jvmTest/goldens")
internal val ScreenshotOutput: Path = Path.of("build/uilens/screenshots")

/**
 * The contacts screen, a story with a phone viewport, in the catalog as a person uses it: the
 * zoom is set with the toolbar, and the button is clicked where it is drawn.
 */
@OptIn(ExperimentalTestApi::class)
class ScreenTest {
    private var window by mutableStateOf(DpSize(1200.dp, 800.dp))

    private fun ComposeUiTest.open() {
        setContent { Box(Modifier.size(window)) { Catalog(UILensRegistry) } }
        onNodeWithTag("story:$CONTACTS_ERROR").performClick()
        // The side panel edits the story's own value, not a zoomed copy of it.
        onNodeWithTag("control:message").performScrollTo().performTextReplacement(LONG_MESSAGE)
        waitForIdle()
    }

    private fun ComposeUiTest.node(text: String): SemanticsNode = onNode(hasText(text) and OnCanvas).fetchSemanticsNode()

    private fun ComposeUiTest.screen(): SemanticsNode = onNodeWithTag("screen").fetchSemanticsNode()

    /** What the screen laid out, in its own pixels: no zoom may change any of it. */
    private data class Layout(
        val message: IntSize,
        val lines: Int,
        val button: IntSize,
        val buttonFromMessage: Offset,
    )

    private fun ComposeUiTest.layout(): Layout {
        val message = node(LONG_MESSAGE)
        val results = mutableListOf<TextLayoutResult>()
        check(checkNotNull(message.config[SemanticsActions.GetTextLayoutResult].action)(results)) { "The message has no text layout" }
        val button = node("Try again")
        return Layout(
            message.size,
            results.single().lineCount,
            button.layoutInfo.coordinates.size,
            message.layoutInfo.coordinates.localPositionOf(button.layoutInfo.coordinates, Offset.Zero),
        )
    }

    /** From a pixel of the screen to a pixel of the catalog, read off the size the screen is drawn at. */
    private fun ComposeUiTest.scales(): Pair<Float, Float> {
        val size = screen().size
        return size.width / Phone.pixelWidth.toFloat() to size.height / Phone.pixelHeight.toFloat()
    }

    private fun ComposeUiTest.canvas(): Rect = onNodeWithTag("canvas").fetchSemanticsNode().boundsInRoot

    /**
     * Where the button is drawn, worked out from where the screen is drawn, the scale and the
     * button's place in the screen's own layout, not from the button's bounds in the catalog.
     */
    private fun ComposeUiTest.buttonCenter(): Offset {
        val button = node("Try again").layoutInfo
        val inScreen = storyRoot(button).localPositionOf(button.coordinates, Offset.Zero)
        val origin = drawn(screen().layoutInfo.coordinates).topLeft
        val (scale, _) = scales()
        val size = button.coordinates.size
        return origin + (inScreen + Offset(size.width / 2f, size.height / 2f)) * scale
    }

    /** The node the screen's content is laid out in: the child of the screen, unscaled. */
    private fun ComposeUiTest.storyRoot(of: LayoutInfo): LayoutCoordinates {
        val screen = screen().layoutInfo
        var info = of
        while (info.parentInfo != screen) info = requireNotNull(info.parentInfo) { "Not on the screen" }
        return info.coordinates
    }

    private fun drawn(coordinates: LayoutCoordinates): Rect = coordinates.findRootCoordinates().localBoundingBoxOf(coordinates, clipBounds = false)

    /** Scrolls the canvas with the wheel, as a person does, until the button is in it. */
    private fun ComposeUiTest.bringButtonIntoCanvas() {
        repeat(WHEEL_TRIES) {
            if (canvas().contains(buttonCenter())) return
            val center = buttonCenter()
            val canvas = canvas()
            onNodeWithTag("canvas").performMouseInput {
                moveTo(this.center)
                if (center.y > canvas.bottom) scroll(WHEEL_STEP, ScrollWheel.Vertical)
                if (center.x > canvas.right) scroll(WHEEL_STEP, ScrollWheel.Horizontal)
            }
            waitForIdle()
        }
        assertTrue(canvas().contains(buttonCenter()), "The button could not be scrolled into the canvas")
    }

    private fun ComposeUiTest.retries(): Int = onAllNodesWithText("onRetry()").fetchSemanticsNodes().size

    // The toolbar scrolls when it is wider than the canvas.
    private fun ComposeUiTest.press(tag: String) {
        onNodeWithTag(tag).performScrollTo().performClick()
        waitForIdle()
    }

    @Test
    fun theScreenKeepsItsLayoutAndAClickHitsTheSameButtonAtEveryZoom() =
        runComposeUiTest {
            open()
            val reference = layout()
            assertTrue(reference.lines > 1, "The message wraps on the phone: ${reference.lines} lines")
            val density = onNodeWithTag("canvas").fetchSemanticsNode().layoutInfo.density.density

            // A screen opens at Fit. Then 100%, 75% and 50% down from it, 125%, 150% and 200% up,
            // Fit again and 1:1 px.
            val steps =
                listOf<Pair<String, Int?>>(
                    "zoom" to 100,
                    "zoom-out" to 75,
                    "zoom-out" to 50,
                    "zoom" to 100,
                    "zoom-in" to 125,
                    "zoom-in" to 150,
                    "zoom-in" to 200,
                    "zoom-fit" to null,
                    "zoom-pixels" to null,
                )
            for ((index, step) in steps.withIndex()) {
                val (tag, percent) = step
                press(tag)
                val what = "after $tag${percent?.let { " ($it%)" }.orEmpty()}"
                assertEquals(reference, layout(), "The layout $what")

                val (x, y) = scales()
                assertNear(x, y, 0.01f, "One scale on both axes $what")
                percent?.let { assertNear(it / 100f * density / Phone.density, x, 0.01f, "The scale $what") }
                if (tag == "zoom-pixels") assertNear(1f, x, 0.01f, "One pixel of the screen per pixel of the display")
                val button = drawn(node("Try again").layoutInfo.coordinates)
                assertNear(reference.button.width * x, button.width, 1.5f, "The width the button is drawn at $what")

                bringButtonIntoCanvas()
                val at = buttonCenter() - canvas().topLeft
                onNodeWithTag("canvas").performTouchInput { click(at) }
                waitForIdle()
                assertEquals(index + 1, retries(), "Clicks on the button $what")
            }

            // A smaller window: Fit follows it, the layout does not.
            press("zoom-fit")
            val before = scales().first
            window = DpSize(960.dp, 640.dp)
            waitForIdle()
            assertTrue(scales().first < before, "Fit follows the window")
            assertEquals(reference, layout(), "The layout after the window was resized")
        }

    @Test
    fun theScreenLooksTheSameAfterTheWindowIsResized() =
        runComposeUiTest {
            open()
            press("zoom")
            press("zoom-out")
            press("zoom-out")
            val before = onNodeWithTag("screen").captureToImage().toPixelMap()
            // Narrower only: the screen at 50% still fits the canvas, so nothing of it is cut off.
            window = DpSize(1000.dp, 800.dp)
            waitForIdle()
            val after = onNodeWithTag("screen").captureToImage().toPixelMap()
            assertEquals(before.width to before.height, after.width to after.height)
            assertTrue(before.buffer.contentEquals(after.buffer), "The screen at 50% changed with the window")
        }

    /**
     * The goldens are rendered at the story's viewport, density and a font scale of 1, apart from
     * the catalog: the zoom it shows a screen at cannot reach them.
     */
    @Test
    fun theScreensMatchTheirGoldens() {
        val host = StoryHostState(UILensRegistry)
        val checked = listOf(CONTACTS, CONTACTS_ERROR).filter { checkStoryScreenshot(host, StoryId(it), Goldens, ScreenshotOutput) }
        org.junit.Assume.assumeTrue("No goldens for ${hostOs()}: record them with -Puilens.record=true", checked.isNotEmpty())
        assertEquals(2, checked.size, "Every screen has a golden for ${hostOs()}")
    }
}

private val OnCanvas = hasAnyAncestor(hasTestTag("canvas"))

private fun assertNear(
    expected: Float,
    actual: Float,
    tolerance: Float,
    what: String,
) {
    assertTrue(abs(expected - actual) <= tolerance, "$what: expected $expected, was $actual")
}

private const val WHEEL_TRIES = 60
private const val WHEEL_STEP = 10f
