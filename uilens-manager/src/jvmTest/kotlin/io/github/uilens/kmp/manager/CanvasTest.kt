package io.github.uilens.kmp.manager

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.uilens.kmp.core.StoryId
import io.github.uilens.kmp.core.TitlePath
import io.github.uilens.kmp.runtime.Meta
import io.github.uilens.kmp.runtime.StoryHostState
import io.github.uilens.kmp.runtime.StoryRegistry
import io.github.uilens.kmp.runtime.registered
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

private val Title = TitlePath.parse("Probe/Canvas")
private val SQUARE = StoryId.of(Title, "Square")
private val WORD = StoryId.of(Title, "Word")

/** A story of a known size and colour, and another one, each reporting the clicks on it. */
private object CanvasStories : Meta() {
    val Square by story {
        val onClick = action("onClick")
        val onPick = action2<String, Int>("onPick")
        Box(
            Modifier.size(40.dp).background(Color.Red).testTag("square").clickable {
                onClick()
                onPick("red", 40)
            },
        )
    }

    val Word by story {
        val onOpen = action1<String>("onOpen")
        BasicText("word", Modifier.testTag("word").clickable { onOpen("Ada") })
    }
}

private val Registry = StoryRegistry(CanvasStories.registered(Title))

@OptIn(ExperimentalTestApi::class)
class CanvasTest {
    /** The manager on the stories above, showing the square. */
    private fun ComposeUiTest.open(): ManagerState {
        val state = ManagerState(Registry.index())
        setContent { Manager(state, StoryHostState(Registry)) }
        return state
    }

    /** A part of the toolbar, scrolled into view: the toolbar is wider than the canvas of a small window. */
    private fun ComposeUiTest.tool(tag: String): SemanticsNodeInteraction = onNodeWithTag(tag).performScrollTo()

    private fun ComposeUiTest.canvasPixels(): PixelMap = onNodeWithTag(CANVAS_TAG).captureToImage().toPixelMap()

    private fun ComposeUiTest.boundsOf(tag: String): Rect = onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    private fun ComposeUiTest.show(story: StoryId) = onNodeWithTag("story:$story").performClick()

    @Test
    fun aStoryStartsOnALightCanvasInTheCentreAtItsOwnSize() =
        runComposeUiTest {
            open()

            assertEquals(Color.White, canvasPixels()[CORNER, CORNER])
            assertNear(boundsOf(CANVAS_TAG).center, boundsOf("square").center)
            assertEquals(SIDE, boundsOf("square").width)
            tool(CanvasTag.background(CanvasBackground.Light)).assertIsSelected()
            tool(CanvasTag.position(CanvasPosition.Center)).assertIsSelected()
            tool(CanvasTag.GRID).assertIsOff()
            tool(CanvasTag.ZOOM).assertTextEquals("100%")
        }

    @Test
    fun theDarkBackgroundAndTheTilesArePutBehindTheStory() =
        runComposeUiTest {
            open()

            tool(CanvasTag.background(CanvasBackground.Dark)).performClick()
            assertEquals(Color(0xFF1C1C1E), canvasPixels()[CORNER, CORNER])
            tool(CanvasTag.background(CanvasBackground.Dark)).assertIsSelected()

            tool(CanvasTag.background(CanvasBackground.Checkerboard)).performClick()
            val tiles = canvasPixels()
            assertNotEquals(tiles[CORNER, CORNER], tiles[CORNER + TILE, CORNER])
            assertEquals(tiles[CORNER, CORNER], tiles[CORNER + TILE, CORNER + TILE])

            tool(CanvasTag.background(CanvasBackground.Light)).performClick()
            assertEquals(Color.White, canvasPixels()[CORNER, CORNER])
            // The story is drawn over every one of them.
            assertEquals(Color.Red, canvasPixels().let { it[it.width / 2, it.height / 2] })
        }

    @Test
    fun theCustomBackgroundHasTheColourThatIsTypedAndKeepsItWhenTheTextIsNotAColour() =
        runComposeUiTest {
            open()
            onNodeWithTag(CanvasTag.COLOR).assertDoesNotExist()

            tool(CanvasTag.background(CanvasBackground.Custom)).performClick()
            tool(CanvasTag.COLOR).assertTextEquals("#808080")
            assertEquals(Color(0xFF808080), canvasPixels()[CORNER, CORNER])

            tool(CanvasTag.COLOR).performTextReplacement("#00FF7F")
            assertEquals(Color(0xFF00FF7F), canvasPixels()[CORNER, CORNER])
            onNodeWithTag(CanvasTag.COLOR_ERROR).assertDoesNotExist()

            tool(CanvasTag.COLOR).performTextReplacement("#00FF")
            tool(CanvasTag.COLOR_ERROR).assertTextEquals("Not a colour")
            assertEquals(Color(0xFF00FF7F), canvasPixels()[CORNER, CORNER])
        }

    @Test
    fun theGridIsDrawnAtTheChosenStepAndGrowsWithTheZoom() =
        runComposeUiTest {
            open()
            // The step is on show before the grid is, and setting it draws nothing.
            tool(ControlTag.input(CanvasTag.GRID_STEP)).assertTextEquals("8")
            assertEquals(emptyList(), canvasPixels().linesUpTo(30))

            tool(CanvasTag.GRID).performClick()
            tool(CanvasTag.GRID).assertIsOn()
            assertEquals(listOf(8, 16, 24), canvasPixels().linesUpTo(30))

            tool(ControlTag.input(CanvasTag.GRID_STEP)).performClick()
            onNodeWithTag(ControlTag.option(CanvasTag.GRID_STEP, "20")).performClick()
            assertEquals(listOf(20, 40), canvasPixels().linesUpTo(50))

            repeat(3) { tool(CanvasTag.ZOOM_IN).performClick() }
            assertEquals(listOf(40, 80), canvasPixels().linesUpTo(100))

            tool(CanvasTag.GRID).performClick()
            assertEquals(emptyList(), canvasPixels().linesUpTo(100))
        }

    @Test
    fun theGridShowsOnADarkBackgroundToo() =
        runComposeUiTest {
            open()

            tool(CanvasTag.background(CanvasBackground.Dark)).performClick()
            tool(CanvasTag.GRID).performClick()

            assertEquals(listOf(8, 16, 24), canvasPixels().linesUpTo(30))
        }

    @Test
    fun theStorySitsWhereThePositionSays() =
        runComposeUiTest {
            open()
            val canvas = boundsOf(CANVAS_TAG)
            val middle = canvas.center

            tool(CanvasTag.position(CanvasPosition.Left)).performClick()
            assertNear(Offset(canvas.left, middle.y), boundsOf("square").centerLeft)
            tool(CanvasTag.position(CanvasPosition.Right)).performClick()
            assertNear(Offset(canvas.right, middle.y), boundsOf("square").centerRight)
            tool(CanvasTag.position(CanvasPosition.Top)).performClick()
            assertNear(Offset(middle.x, canvas.top), boundsOf("square").topCenter)
            tool(CanvasTag.position(CanvasPosition.Bottom)).performClick()
            assertNear(Offset(middle.x, canvas.bottom), boundsOf("square").bottomCenter)
            tool(CanvasTag.position(CanvasPosition.Bottom)).assertIsSelected()
            tool(CanvasTag.position(CanvasPosition.Center)).performClick()
            assertNear(middle, boundsOf("square").center)
        }

    @Test
    fun zoomMakesTheStoryLargerAndSmallerAndAClickOnItPutsItBack() =
        runComposeUiTest {
            open()

            repeat(3) { tool(CanvasTag.ZOOM_IN).performClick() }
            tool(CanvasTag.ZOOM).assertTextEquals("200%")
            assertEquals(2 * SIDE, boundsOf("square").width)
            assertNear(boundsOf(CANVAS_TAG).center, boundsOf("square").center)

            repeat(5) { tool(CanvasTag.ZOOM_OUT).performClick() }
            tool(CanvasTag.ZOOM).assertTextEquals("50%")
            assertEquals(SIDE / 2, boundsOf("square").width)

            tool(CanvasTag.ZOOM).performClick()
            tool(CanvasTag.ZOOM).assertTextEquals("100%")
            assertEquals(SIDE, boundsOf("square").width)
        }

    @Test
    fun zoomStopsAtItsEnds() =
        runComposeUiTest {
            open()

            repeat(ZoomLevels.size + 1) { tool(CanvasTag.ZOOM_OUT).performClick() }
            tool(CanvasTag.ZOOM).assertTextEquals("25%")
            repeat(2 * ZoomLevels.size) { tool(CanvasTag.ZOOM_IN).performClick() }
            tool(CanvasTag.ZOOM).assertTextEquals("400%")
        }

    @Test
    fun theSettingsAreKeptForEachStoryApart() =
        runComposeUiTest {
            open()
            tool(CanvasTag.background(CanvasBackground.Dark)).performClick()
            tool(CanvasTag.position(CanvasPosition.Left)).performClick()
            tool(CanvasTag.ZOOM_IN).performClick()

            show(WORD)
            assertEquals(Color.White, canvasPixels()[CORNER, CORNER])
            tool(CanvasTag.position(CanvasPosition.Center)).assertIsSelected()
            tool(CanvasTag.ZOOM).assertTextEquals("100%")

            show(SQUARE)
            assertEquals(Color(0xFF1C1C1E), canvasPixels()[CORNER, CORNER])
            assertEquals(boundsOf(CANVAS_TAG).left, boundsOf("square").left)
            tool(CanvasTag.ZOOM).assertTextEquals("125%")
        }

    @Test
    fun aClickInTheStoryAddsARowWithTheNameTheArgumentsAndTheOrder() =
        runComposeUiTest {
            open()
            onNodeWithText("Nothing reported yet.").assertExists()
            onNodeWithTag(CLEAR_ACTIONS_TAG).assertDoesNotExist()

            onNodeWithTag("square").performClick()

            onNodeWithTag(actionTag(1)).assertTextEquals("#1", "onClick()")
            onNodeWithTag(actionTag(2)).assertTextEquals("#2", "onPick(\"red\", 40)")
            assertTrue(boundsOf(actionTag(2)).top < boundsOf(actionTag(1)).top, "the last call is on top")
            onNodeWithText("Nothing reported yet.").assertDoesNotExist()
        }

    @Test
    fun thePanelListsTheCallsOfTheStoryOnShowAndClearDropsOnlyThose() =
        runComposeUiTest {
            open()
            onNodeWithTag("square").performClick()

            show(WORD)
            onNodeWithTag(actionTag(1)).assertDoesNotExist()
            onNodeWithTag("word").performClick()
            onNodeWithTag(actionTag(3)).assertTextEquals("#3", "onOpen(\"Ada\")")

            onNodeWithTag(CLEAR_ACTIONS_TAG).performClick()
            onNodeWithTag(actionTag(3)).assertDoesNotExist()
            onNodeWithText("Nothing reported yet.").assertExists()

            show(SQUARE)
            onNodeWithTag(actionTag(1)).assertExists()
            onNodeWithTag(actionTag(2)).assertExists()
        }

    @Test
    fun aClientThatRunsNoStoriesItselfHasTheCanvasWithoutThePanels() =
        runComposeUiTest {
            val state = ManagerState(Registry.index())
            setContent { ManagerShell(state) { BasicText("shown ${it.id}") } }

            tool(CanvasTag.background(CanvasBackground.Dark)).performClick()

            assertEquals(Color(0xFF1C1C1E), canvasPixels()[CORNER, CORNER])
            onNodeWithTag(ACTIONS_TAG).assertDoesNotExist()
            onNodeWithTag(CONTROLS_TAG).assertDoesNotExist()
        }
}

/** A story is placed on whole pixels, so the middle of an odd length is half a pixel off. */
private fun assertNear(
    expected: Offset,
    actual: Offset,
) {
    assertEquals(expected.x, actual.x, HALF_PIXEL, "x of $actual")
    assertEquals(expected.y, actual.y, HALF_PIXEL, "y of $actual")
}

/** Where the lines of the grid cross the row [CORNER] of the canvas, up to [end]. */
private fun PixelMap.linesUpTo(end: Int): List<Int> {
    // The row is between two lines of every step the toolbar offers, so only the lines down the canvas cross it.
    val bare = this[CORNER, CORNER]
    return (0 until end).filter { this[it, CORNER] != bare }
}

private const val CORNER = 3
private const val TILE = 8
private const val SIDE = 40f
private const val HALF_PIXEL = 0.5f
