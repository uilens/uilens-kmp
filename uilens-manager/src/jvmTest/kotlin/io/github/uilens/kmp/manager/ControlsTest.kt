package io.github.uilens.kmp.manager

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.uilens.kmp.core.Control
import io.github.uilens.kmp.core.StoryId
import io.github.uilens.kmp.core.TitlePath
import io.github.uilens.kmp.runtime.Meta
import io.github.uilens.kmp.runtime.StoryHostState
import io.github.uilens.kmp.runtime.StoryRegistry
import io.github.uilens.kmp.runtime.registered
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private enum class Tone { Calm, Loud, Urgent }

private class Contact(
    val name: String,
) {
    override fun toString(): String = "Contact($name)"
}

private val Title = TitlePath.parse("Probe/Args")
private val EVERYTHING = StoryId.of(Title, "Everything")

/** Stories that write the value of each arg as a line `name=value`, for a test to read. */
private object ArgStories : Meta() {
    val Everything by story {
        val label by arg("Save")
        val enabled by arg(true)
        val tone by arg(Tone.Calm)
        val count by arg(3)
        val ratio by arg(1.5)
        val radius by arg(4, Control.Range(0.0, 16.0, 2.0))
        val tint by arg(Color.Red)
        val place by arg(Alignment.Center)
        val across by arg(Alignment.Start)
        val down by arg(Alignment.Top)
        val code by arg("A-1", Control.ReadOnly)
        val owner by arg(Contact("Ada"))
        Column {
            BasicText("label=$label")
            BasicText("enabled=$enabled")
            BasicText("tone=$tone")
            BasicText("count=$count")
            BasicText("ratio=$ratio")
            BasicText("radius=$radius")
            BasicText("tint=${tint.toHex()}")
            BasicText("place=${display(place)}")
            BasicText("across=${display(across)}")
            BasicText("down=${display(down)}")
            BasicText("code=$code owner=$owner")
        }
    }

    val Plain by story { BasicText("plain") }

    val Titled by story {
        val title by arg("Hello")
        BasicText("title=$title")
    }
}

private val Registry = StoryRegistry(ArgStories.registered(Title))

@OptIn(ExperimentalTestApi::class)
class ControlsTest {
    /** The manager on the stories above, showing the one that has every kind of arg. */
    private fun ComposeUiTest.open(): StoryHostState {
        val host = StoryHostState(Registry)
        val state = ManagerState(Registry.index())
        setContent { Manager(state, host) }
        return host
    }

    /** A part of the panel, scrolled into view: the panel is longer than the window. */
    private fun ComposeUiTest.part(tag: String): SemanticsNodeInteraction = onNodeWithTag(tag).performScrollTo()

    private fun ComposeUiTest.assertStoryShows(line: String) = onNodeWithText(line).assertExists()

    private fun StoryHostState.valueOf(name: String): Any? = instance(EVERYTHING)?.args?.get(name)?.value

    @Test
    fun thePanelHasAControlForEveryArgInTheOrderTheStoryDeclaresThem() =
        runComposeUiTest {
            open()

            val edited = listOf("label", "enabled", "tone", "count", "ratio", "radius", "tint")
            val aligned = listOf("place", "across", "down")
            val tops = (edited + aligned + "code" + "owner").map { onNodeWithText(it).fetchSemanticsNode().positionInRoot.y }
            assertEquals(tops.sorted(), tops)
            for (name in edited) part(ControlTag.input(name)).assertIsDisplayed()
            for (name in aligned) part(ControlTag.option(name, "Center")).assertIsDisplayed()
        }

    @Test
    fun typingInATextFieldChangesTheStoryAsTheUserTypes() =
        runComposeUiTest {
            open()

            part(ControlTag.input("label")).performTextReplacement("Send")

            assertStoryShows("label=Send")
        }

    @Test
    fun aSwitchTurnsABooleanArgOnAndOff() =
        runComposeUiTest {
            open()

            part(ControlTag.input("enabled")).assertIsOn().performClick()
            assertStoryShows("enabled=false")
            part(ControlTag.input("enabled")).assertIsOff().performClick()
            assertStoryShows("enabled=true")
        }

    @Test
    fun aSelectListsTheEntriesOfAnEnumAndSetsTheOneThatIsPicked() =
        runComposeUiTest {
            open()

            part(ControlTag.input("tone")).assertTextEquals("Calm").performClick()
            onNodeWithTag(ControlTag.option("tone", "Calm")).assertIsSelected()
            onNodeWithTag(ControlTag.option("tone", "Loud")).assertIsDisplayed()
            onNodeWithTag(ControlTag.option("tone", "Urgent")).performClick()

            assertStoryShows("tone=Urgent")
            part(ControlTag.input("tone")).assertTextEquals("Urgent")
            onNodeWithTag(ControlTag.option("tone", "Loud")).assertDoesNotExist()
        }

    @Test
    fun aNumberFieldSetsWholeAndDecimalNumbers() =
        runComposeUiTest {
            open()

            part(ControlTag.input("count")).performTextReplacement("12")
            part(ControlTag.input("ratio")).performTextReplacement("0.25")

            assertStoryShows("count=12")
            assertStoryShows("ratio=0.25")
        }

    @Test
    fun textThatIsNotANumberIsReportedAtTheFieldAndTheStoryKeepsItsValue() =
        runComposeUiTest {
            open()

            part(ControlTag.input("count")).performTextReplacement("abc")
            part(ControlTag.error("count")).assertTextEquals("\"abc\" is not a whole number")
            assertStoryShows("count=3")

            part(ControlTag.input("count")).performTextReplacement("3.5")
            part(ControlTag.error("count")).assertTextEquals("3.5 is not a whole number")
            assertStoryShows("count=3")

            part(ControlTag.input("count")).performTextReplacement("8")
            onNodeWithTag(ControlTag.error("count")).assertDoesNotExist()
            assertStoryShows("count=8")
        }

    @Test
    fun draggingASliderMovesTheArgAlongTheStepsOfItsRange() =
        runComposeUiTest {
            open()

            part(ControlTag.slider("radius")).performTouchInput {
                down(centerLeft)
                moveTo(centerRight)
                up()
            }
            assertStoryShows("radius=16")
            part(ControlTag.input("radius")).assertTextEquals("16")

            part(ControlTag.slider("radius")).performTouchInput { click(center) }
            assertStoryShows("radius=8")
            part(ControlTag.input("radius")).assertTextEquals("8")
        }

    @Test
    fun aNumberOutsideTheRangeIsReportedAtTheFieldAndTheStoryKeepsItsValue() =
        runComposeUiTest {
            open()

            part(ControlTag.input("radius")).performTextReplacement("20")
            part(ControlTag.error("radius")).assertTextEquals("20 is outside 0.0..16.0")
            assertStoryShows("radius=4")

            part(ControlTag.input("radius")).performTextReplacement("6")
            onNodeWithTag(ControlTag.error("radius")).assertDoesNotExist()
            assertStoryShows("radius=6")
        }

    @Test
    fun aHexCodeSetsAColourArg() =
        runComposeUiTest {
            open()

            part(ControlTag.input("tint")).assertTextEquals("#FF0000").performTextReplacement("#00ff7f")
            assertStoryShows("tint=#00FF7F")

            part(ControlTag.input("tint")).performTextReplacement("#80112233")
            assertStoryShows("tint=#80112233")
        }

    @Test
    fun aMalformedColourIsReportedAtTheFieldAndTheStoryKeepsItsColour() =
        runComposeUiTest {
            open()

            part(ControlTag.input("tint")).performTextReplacement("#12")

            part(ControlTag.error("tint")).assertTextEquals("\"#12\" is not a colour")
            assertStoryShows("tint=#FF0000")
        }

    @Test
    fun theColourWheelOpensFromTheSwatchAndSetsTheColourThatIsTouched() =
        runComposeUiTest {
            val host = open()

            onNodeWithTag(ControlTag.picker("tint")).assertDoesNotExist()
            part(ControlTag.swatch("tint")).performClick()
            // The wheel is at the top of the picker, in the middle. Left of its centre is cyan.
            part(ControlTag.picker("tint")).performTouchInput { click(Offset(width / 2f - 60.dp.toPx(), 90.dp.toPx())) }

            val picked = host.valueOf("tint") as Color
            assertTrue(picked.red < 1f && picked.green == 1f && picked.blue == 1f, "expected a cyan, got $picked")
            assertStoryShows("tint=${picked.toHex()}")
            part(ControlTag.input("tint")).assertTextEquals(picked.toHex())
        }

    @Test
    fun theColourWheelFollowsTheHexCode() =
        runComposeUiTest {
            val host = open()
            part(ControlTag.swatch("tint")).performClick()

            part(ControlTag.input("tint")).performTextReplacement("#3366CC")
            waitForIdle()

            // Moving the wheel to the colour is not the user picking one: the arg keeps the code.
            assertEquals(Color(0xFF3366CC), host.valueOf("tint"))
            part(ControlTag.input("tint")).assertTextEquals("#3366CC")
        }

    @Test
    fun anAlignmentIsPickedOnTheNinePointGridOrAlongOneAxis() =
        runComposeUiTest {
            open()

            part(ControlTag.option("place", "Center")).assertIsSelected()
            part(ControlTag.option("place", "BottomEnd")).performClick()
            part(ControlTag.option("across", "End")).performClick()
            part(ControlTag.option("down", "Bottom")).performClick()

            assertStoryShows("place=BottomEnd")
            assertStoryShows("across=End")
            assertStoryShows("down=Bottom")
            part(ControlTag.option("place", "BottomEnd")).assertIsSelected()
            part(ControlTag.option("across", "End")).assertIsSelected()
        }

    @Test
    fun anArgWithoutAControlIsShownWithItsValueAndItsTypeAndCannotBeChanged() =
        runComposeUiTest {
            open()

            // The value and the type are two texts of the one row.
            part(ControlTag.input("owner")).assertTextEquals("Contact(Ada)", "Contact")
            part(ControlTag.input("code")).assertTextEquals("A-1", "text")
            onNodeWithTag(ControlTag.reset("owner")).assertDoesNotExist()
        }

    @Test
    fun resetPutsOneArgBackAndLeavesTheOthers() =
        runComposeUiTest {
            open()
            onNodeWithTag(RESET_ALL_TAG).assertDoesNotExist()
            part(ControlTag.input("label")).performTextReplacement("Send")
            part(ControlTag.input("count")).performTextReplacement("12")

            part(ControlTag.reset("label")).performClick()

            assertStoryShows("label=Save")
            assertStoryShows("count=12")
            part(ControlTag.input("label")).assertTextEquals("Save")
            onNodeWithTag(ControlTag.reset("label")).assertDoesNotExist()
            onNodeWithTag(ControlTag.reset("count")).assertExists()
        }

    @Test
    fun resettingOneArgPreservesRejectedTextInAnotherField() =
        runComposeUiTest {
            open()
            part(ControlTag.input("label")).performTextReplacement("Send")
            part(ControlTag.input("count")).performTextReplacement("abc")

            part(ControlTag.reset("label")).performClick()

            part(ControlTag.input("count")).assertTextEquals("abc")
            part(ControlTag.error("count")).assertTextEquals("\"abc\" is not a whole number")
            assertStoryShows("count=3")
            onNodeWithTag(RESET_ALL_TAG).performClick()
            part(ControlTag.input("count")).assertTextEquals("3")
            onNodeWithTag(ControlTag.error("count")).assertDoesNotExist()
        }

    @Test
    fun resetAllPutsEveryArgBack() =
        runComposeUiTest {
            open()
            part(ControlTag.input("label")).performTextReplacement("Send")
            part(ControlTag.input("enabled")).performClick()
            part(ControlTag.input("tint")).performTextReplacement("#000000")
            part(ControlTag.option("place", "TopStart")).performClick()

            onNodeWithTag(RESET_ALL_TAG).performClick()

            assertStoryShows("label=Save")
            assertStoryShows("enabled=true")
            assertStoryShows("tint=#FF0000")
            assertStoryShows("place=Center")
            part(ControlTag.input("tint")).assertTextEquals("#FF0000")
            onNodeWithTag(RESET_ALL_TAG).assertDoesNotExist()
        }

    @Test
    fun resetAlsoDropsTextTheArgTurnedDown() =
        runComposeUiTest {
            open()
            part(ControlTag.input("count")).performTextReplacement("abc")

            part(ControlTag.reset("count")).performClick()

            onNodeWithTag(ControlTag.error("count")).assertDoesNotExist()
            part(ControlTag.input("count")).assertTextEquals("3")
            assertStoryShows("count=3")
        }

    @Test
    fun thePanelShowsTheArgsOfTheStoryOnShowAndAStoryKeepsItsValuesMeanwhile() =
        runComposeUiTest {
            open()
            part(ControlTag.input("label")).performTextReplacement("Send")

            onNodeWithTag("story:probe/args--titled").performClick()
            onNodeWithTag(ControlTag.input("title")).assertTextEquals("Hello")
            onNodeWithTag(ControlTag.input("label")).assertDoesNotExist()

            onNodeWithTag("story:probe/args--plain").performClick()
            onNodeWithText("This story has no args.").assertIsDisplayed()

            onNodeWithTag("story:probe/args--everything").performClick()
            assertStoryShows("label=Send")
            part(ControlTag.input("label")).assertTextEquals("Send")
        }
}
