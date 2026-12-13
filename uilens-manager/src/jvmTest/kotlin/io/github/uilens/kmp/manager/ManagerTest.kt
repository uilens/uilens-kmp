package io.github.uilens.kmp.manager

import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import io.github.uilens.kmp.core.StoryId
import io.github.uilens.kmp.core.StoryIndex
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The index `uilensIndex` writes for `samples/design-system`. A test of the sample fails when
 * this copy is no longer what the sample gives.
 */
private val SampleIndex =
    StoryIndex.decode(checkNotNull(ManagerTest::class.java.getResource("/sample-index.json")) { "sample-index.json is missing" }.readText())

private const val BUTTON_LOADING = "design-system/button--loading"
private const val CARD_LAYOUT = "design-system/card--layout"
private const val CONTACTS_OFFLINE = "design-system/screens/contacts--offline"

@OptIn(ExperimentalTestApi::class)
class ManagerTest {
    /** The manager on the sample index, with the id of the story in place of the story. */
    private fun ComposeUiTest.open(state: ManagerState = ManagerState(SampleIndex)): ManagerState {
        setContent { ManagerShell(state, dark = false) { BasicText("shown ${it.id}") } }
        return state
    }

    /** The ids of the stories the tree lists, top to bottom. */
    private fun ManagerState.listed(): List<String> = rows.filterIsInstance<StoryRow>().map { it.story.id.value }

    @Test
    fun theSidebarListsTheStoriesUnderTheirGroupsAndShowsTheFirstOne() =
        runComposeUiTest {
            open()

            onNodeWithTag("group:Design System").assertIsDisplayed()
            onNodeWithTag("group:Design System/Button").assertIsDisplayed()
            onNodeWithTag("group:Design System/Screens/Contacts").assertIsDisplayed()
            onNodeWithTag("story:design-system/button--default").assertIsSelected()
            onNodeWithText("shown design-system/button--default").assertIsDisplayed()
        }

    @Test
    fun aStoryOfAStateIsMarkedWithIt() =
        runComposeUiTest {
            open()

            // A row is one node to a screen reader; the mark is found inside it.
            onNodeWithTag("state:$BUTTON_LOADING", useUnmergedTree = true).assertTextEquals("Loading")
            onNodeWithTag("state:$CONTACTS_OFFLINE", useUnmergedTree = true).assertTextEquals("offline")
            onNodeWithTag("state:design-system/button--default", useUnmergedTree = true).assertDoesNotExist()
        }

    @Test
    fun clickingAStoryShowsItAndNamesItInTheHeader() =
        runComposeUiTest {
            val state = open()

            onNodeWithTag("story:$CONTACTS_OFFLINE").performClick()

            assertEquals(StoryId(CONTACTS_OFFLINE), state.selected)
            onNodeWithTag("story:$CONTACTS_OFFLINE").assertIsSelected()
            onNodeWithText("shown $CONTACTS_OFFLINE").assertIsDisplayed()
            onNodeWithText("Design System / Screens / Contacts").assertIsDisplayed()
            onNodeWithText("#screen").assertIsDisplayed()
        }

    @Test
    fun clickingAGroupFoldsItAndClickingAgainUnfoldsIt() =
        runComposeUiTest {
            open()

            onNodeWithTag("group:Design System/Button").performClick()
            onNodeWithTag("story:$BUTTON_LOADING").assertDoesNotExist()
            onNodeWithTag("group:Design System/Card").assertIsDisplayed()

            onNodeWithTag("group:Design System/Button").performClick()
            onNodeWithTag("story:$BUTTON_LOADING").assertIsDisplayed()
        }

    @Test
    fun typingInTheSearchFieldNarrowsTheTreeToTitlesNamesAndTags() =
        runComposeUiTest {
            val state = open()

            onNodeWithTag(SEARCH_TAG).performTextInput("contacts off")
            waitForIdle()
            assertEquals(listOf(CONTACTS_OFFLINE), state.listed())
            onNodeWithTag("story:$BUTTON_LOADING").assertDoesNotExist()

            onNodeWithTag(SEARCH_TAG).performKeyInput { pressKey(Key.Escape) }
            onNodeWithTag(SEARCH_TAG).performTextInput("screen")
            waitForIdle()
            assertEquals(6, state.listed().size)
            onNodeWithTag("story:$CONTACTS_OFFLINE").assertIsDisplayed()

            onNodeWithTag(SEARCH_TAG).performKeyInput { pressKey(Key.Escape) }
            onNodeWithTag(SEARCH_TAG).performTextInput("no such story")
            onNodeWithText("No story matches.").assertIsDisplayed()
        }

    @Test
    fun theCrossInTheSearchFieldEmptiesItAndLeavesTheCaretThere() =
        runComposeUiTest {
            val state = open()
            val all = state.listed()
            onNodeWithTag(CLEAR_SEARCH_TAG, useUnmergedTree = true).assertDoesNotExist()

            onNodeWithTag(SEARCH_TAG).performTextInput("card")
            onNodeWithTag(CLEAR_SEARCH_TAG, useUnmergedTree = true).performClick()

            assertEquals("", state.search.text.toString())
            assertEquals(all, state.listed())
            onNodeWithTag(CLEAR_SEARCH_TAG, useUnmergedTree = true).assertDoesNotExist()
            onNodeWithTag(SEARCH_TAG).assertIsFocused()
        }

    @Test
    fun theArrowKeysAndEnterPickAMatchFromTheSearchField() =
        runComposeUiTest {
            val state = open()

            onNodeWithTag(SEARCH_TAG).performTextInput("card")
            onNodeWithTag(SEARCH_TAG).performKeyInput {
                pressKey(Key.DirectionDown)
                pressKey(Key.Enter)
            }

            assertEquals(StoryId(CARD_LAYOUT), state.selected)
            onNodeWithText("shown $CARD_LAYOUT").assertIsDisplayed()
        }

    @Test
    fun theTreeIsWalkedWithTheArrowKeys() =
        runComposeUiTest {
            val state = open()

            onNodeWithTag(TREE_TAG).assertIsFocused()
            onNodeWithTag(TREE_TAG).performKeyInput {
                pressKey(Key.DirectionDown)
                pressKey(Key.Enter)
            }
            assertEquals(StoryId(BUTTON_LOADING), state.selected)

            onNodeWithTag(TREE_TAG).performKeyInput {
                pressKey(Key.DirectionLeft)
                pressKey(Key.DirectionLeft)
            }
            onNodeWithTag("story:$BUTTON_LOADING").assertDoesNotExist()
            onNodeWithTag(TREE_TAG).performKeyInput { pressKey(Key.DirectionRight) }
            onNodeWithTag("story:$BUTTON_LOADING").assertIsDisplayed()
        }

    @Test
    fun aClickedRowLeavesTheKeysWithTheTree() =
        runComposeUiTest {
            val state = open()
            onNodeWithTag(SEARCH_TAG).performClick()

            onNodeWithTag("story:$BUTTON_LOADING").performClick()
            onNodeWithTag(TREE_TAG).assertIsFocused()
            onNodeWithTag(TREE_TAG).performKeyInput {
                pressKey(Key.DirectionDown)
                pressKey(Key.Enter)
            }

            assertEquals(StoryId("design-system/button--disabled"), state.selected)
        }

    @Test
    fun theShortcutGoesToTheSearchField() =
        runComposeUiTest {
            open()

            onNodeWithTag(TREE_TAG).performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.K) } }

            onNodeWithTag(SEARCH_TAG).assertIsFocused()
        }

    @Test
    fun aTagNarrowsTheTreeToTheStoriesThatHaveIt() =
        runComposeUiTest {
            val state = open()
            onNodeWithTag("tag:screen").assertIsOff()

            onNodeWithTag("tag:screen").performClick()

            onNodeWithTag("tag:screen").assertIsOn()
            assertEquals(6, state.listed().size)
            onNodeWithTag("group:Design System/Button").assertDoesNotExist()

            onNodeWithTag("tag:screen").performClick()
            onNodeWithTag("group:Design System/Button").assertIsDisplayed()
        }

    @Test
    fun aHighlightedRowBelowTheWindowIsScrolledIntoView() =
        runComposeUiTest {
            val state = open(ManagerState(Tall))

            repeat(Tall.stories.size) { state.move(1) }

            onNodeWithTag("story:long/list--story${Tall.stories.size}").assertIsDisplayed()
        }
}

/** More stories than a window shows at once. */
private val Tall = StoryIndex((1..TALL_STORIES).map { entry("Long/List", "Story$it") })

private const val TALL_STORIES = 80
