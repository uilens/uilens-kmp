package io.github.uilens.kmp.sample

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.uilens.kmp.desktop.Catalog
import uilens.generated.UILensRegistry
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val BUTTON = "design-system/button--default"
private const val CARD = "design-system/card--default"
private const val CARD_LAYOUT = "design-system/card--layout"
private const val FIELD = "design-system/text-field--default"
private const val CONTACTS_EMPTY = "design-system/screens/contacts--empty"
private const val CONTACTS_OFFLINE = "design-system/screens/contacts--offline"

/**
 * The catalog as `uilensRun` opens it for this sample, used the way a user uses it: every step
 * goes through what is on the screen, and what a step did is read from the screen again.
 */
@OptIn(ExperimentalTestApi::class)
class EndToEndTest {
    private fun ComposeUiTest.open(stateFile: Path? = null) {
        setContent { Catalog(UILensRegistry, stateFile) }
        waitForIdle()
    }

    private fun ComposeUiTest.show(story: String) = onNodeWithTag("story:$story").performClick()

    /** A part of a panel or of the toolbar, scrolled into view: both are longer than a small window. */
    private fun ComposeUiTest.part(tag: String): SemanticsNodeInteraction = onNodeWithTag(tag).performScrollTo()

    /** What the story on the canvas shows with this text. The panels have fields with the same texts. */
    private fun ComposeUiTest.onStory(text: String): SemanticsNodeInteraction = onNode(hasText(text) and OnCanvas)

    private fun ComposeUiTest.canvasPixels(): IntArray = onNodeWithTag("canvas").captureToImage().toPixelMap().buffer

    private fun ComposeUiTest.assertChangesTheCanvas(
        what: String,
        change: () -> Unit,
    ) {
        val before = canvasPixels()
        change()
        waitForIdle()
        assertFalse(before.contentEquals(canvasPixels()), "$what left the canvas as it was")
    }

    private fun SemanticsNodeInteraction.bounds(): Rect = fetchSemanticsNode().boundsInRoot

    @Test
    fun aStoryIsFoundBySearchOrByTagAndShownWhenItIsPicked() =
        runComposeUiTest {
            open()
            onNodeWithTag("story:$BUTTON").assertIsSelected()

            onNodeWithTag("search").performTextInput("contacts off")
            waitForIdle()
            onNodeWithTag("story:$BUTTON").assertDoesNotExist()
            show(CONTACTS_OFFLINE)
            onNodeWithText("Design System / Screens / Contacts").assertIsDisplayed()
            onStory("Contacts").assertIsDisplayed()

            onNodeWithTag("search").performKeyInput { pressKey(Key.Escape) }
            onNodeWithTag("tag:input").performClick()
            onNodeWithTag("tag:input").assertIsOn()
            onNodeWithTag("story:$BUTTON").assertDoesNotExist()
            show(FIELD)
            onStory("Name").assertIsDisplayed()

            onNodeWithTag("tag:input").performClick()
            onNodeWithTag("tag:input").assertIsOff()
            // A story of a state: the screen with nothing to list.
            show(CONTACTS_EMPTY)
            onStory("No contacts yet").assertIsDisplayed()
        }

    @Test
    fun textASwitchAndASelectChangeTheButton() =
        runComposeUiTest {
            open()
            val button = onNode(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button) and OnCanvas)
            button.assertTextEquals("Continue").assertIsEnabled()

            part("control:text").performTextReplacement("Send")
            button.assertTextEquals("Send")

            part("control:enabled").assertIsOn().performClick()
            button.assertIsNotEnabled()

            assertChangesTheCanvas("The variant") {
                part("control:variant").assertTextEquals("Primary").performClick()
                onNodeWithTag("option:variant:Danger").performClick()
            }
            part("control:variant").assertTextEquals("Danger")
        }

    @Test
    fun aNumberSetsHowMuchTheFieldTakes() =
        runComposeUiTest {
            open()
            show(FIELD)
            val field = onNode(hasSetTextAction() and OnCanvas)

            part("control:maxLength").assertTextEquals("40").performTextReplacement("2")
            field.performTextInput("Ada")
            // Too long for the field now: it took nothing and still shows its placeholder.
            onStory("Ada Lovelace").assertIsDisplayed()

            part("control:maxLength").performTextReplacement("3")
            field.performTextInput("Ada")
            onStory("Ada Lovelace").assertDoesNotExist()
            onNodeWithText("onType(\"Ada\")").assertIsDisplayed()
        }

    @Test
    fun aColourARangeAndAnAlignmentChangeTheCard() =
        runComposeUiTest {
            open()
            show(CARD)

            assertChangesTheCanvas("The accent") { part("control:accent").assertTextEquals("#3355FF").performTextReplacement("#FF0000") }
            assertChangesTheCanvas("The elevation") { part("slider:elevation").performTouchInput { click(center) } }
            // The arg is a Float, and the field shows it as one.
            part("control:elevation").assertTextEquals("8.0")

            show(CARD_LAYOUT)
            val before = onStory("Layout").bounds()
            part("option:titleAlignment:End").performClick()
            assertTrue(onStory("Layout").bounds().left > before.left, "The title did not move to the end")
        }

    @Test
    fun aClickInAStoryIsListedInTheActionsPanel() =
        runComposeUiTest {
            open()
            onNodeWithText("Nothing reported yet.").assertIsDisplayed()

            onNode(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button) and OnCanvas).performClick()

            onNodeWithText("onClick()").assertIsDisplayed()
            onNodeWithText("Nothing reported yet.").assertDoesNotExist()
        }

    @Test
    fun theCanvasSettingsChangeHowTheStoryIsShown() =
        runComposeUiTest {
            open()
            val button = onNode(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button) and OnCanvas)
            val width = button.bounds().width

            assertChangesTheCanvas("The dark background") { part("background:Dark").performClick() }
            part("background:Dark").assertIsSelected()
            assertChangesTheCanvas("The grid") { part("grid").performClick() }
            part("grid").assertIsOn()

            part("zoom-in").performClick()
            part("zoom").assertTextEquals("125%")
            assertTrue(button.bounds().width > width, "Zoom did not make the story larger")

            part("position:Left").performClick()
            assertTrue(button.bounds().left - onNodeWithTag("canvas").bounds().left < width, "The story did not move to the left")
        }

    @Test
    fun theStatusLineSaysHowFastAChangeWasShown() =
        runComposeUiTest {
            open()
            onNodeWithTag("render-status").assertTextEquals("Render: no arg changed yet")

            part("control:text").performTextReplacement("Send")
            waitForIdle()

            val status = onNodeWithTag("render-status").fetchSemanticsNode().config[SemanticsProperties.Text].joinToString("") { it.text }
            // Nothing after the count: a change over the budget of 100 ms would be marked there.
            assertTrue(Regex("""Render: \d+\.\d ms · median \d+\.\d ms of 1 change""").matches(status), status)
        }

    @Test
    fun theNextRunOpensWhereTheLastOneWasLeft() {
        val directory = Files.createTempDirectory("uilens")
        val stateFile = directory.resolve("manager.json")
        try {
            runComposeUiTest {
                open(stateFile)
                show(CARD_LAYOUT)
                part("background:Dark").performClick()
            }

            runComposeUiTest {
                open(stateFile)

                onNodeWithTag("story:$CARD_LAYOUT").assertIsSelected()
                onStory("Layout").assertIsDisplayed()
                part("background:Dark").assertIsSelected()
            }
        } finally {
            directory.toFile().deleteRecursively()
        }
    }
}

private val OnCanvas = hasAnyAncestor(hasTestTag("canvas"))
