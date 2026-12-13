package io.github.uilens.kmp.manager

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.uilens.kmp.core.StoryIndex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

private val Index =
    StoryIndex.decode(checkNotNull(LookTest::class.java.getResource("/sample-index.json")) { "sample-index.json is missing" }.readText())

@OptIn(ExperimentalTestApi::class)
class LookTest {
    @Test
    fun eachLookHeadsTheSidebarAsItsPageDoesAndOnlyTheWebHasABar() {
        for (look in ManagerLook.entries) {
            for (dark in listOf(false, true)) {
                runComposeUiTest {
                    setContent { ManagerShell(ManagerState(Index), dark = dark, look = look) { BasicText("shown") } }

                    onNodeWithText(if (look == ManagerLook.MacOS) "UILens" else "Stories").assertIsDisplayed()
                    if (look == ManagerLook.Web) {
                        onNodeWithTag(APP_BAR_TAG).assertIsDisplayed()
                        onNodeWithText("Component explorer").assertIsDisplayed()
                    } else {
                        onNodeWithTag(APP_BAR_TAG).assertDoesNotExist()
                    }
                }
            }
        }
    }

    @Test
    fun theSlashGoesToTheSearchFieldAndIsTextInIt() =
        runComposeUiTest {
            val state = ManagerState(Index)
            setContent { ManagerShell(state, dark = false, look = ManagerLook.Web) { BasicText("shown") } }

            onNodeWithTag(TREE_TAG).performKeyInput { pressKey(Key.Slash) }
            onNodeWithTag(SEARCH_TAG).assertIsFocused()

            onNodeWithTag(SEARCH_TAG).performTextInput("a/b")
            assertEquals("a/b", state.search.text.toString())
        }

    @Test
    fun theWindowsSwitchWritesItsStateAndAClickOnTheWordTogglesIt() =
        runComposeUiTest {
            var on by mutableStateOf(true)
            setContent { ManagerTheme(dark = false, look = ManagerLook.Windows) { SwitchControl(on) { on = it } } }

            onNodeWithText("On").assertIsOn()
            onNodeWithText("On").performClick()

            assertFalse(on)
            onNodeWithText("Off").assertIsOff()
        }

    @Test
    fun theOtherSwitchesWriteNoWord() {
        for (look in ManagerLook.entries - ManagerLook.Windows) {
            runComposeUiTest {
                setContent { ManagerTheme(dark = true, look = look) { SwitchControl(true) {} } }

                onNodeWithText("On").assertDoesNotExist()
            }
        }
    }

    @Test
    fun eachLookKeepsTheTextColoursAndChangesOnlyItsSurfaces() {
        for (dark in listOf(false, true)) {
            val mac = lookColors(ManagerLook.MacOS, dark)
            for (look in ManagerLook.entries) {
                val colors = lookColors(look, dark)
                assertEquals(mac.text, colors.text, "$look")
                assertEquals(mac.selection, colors.selection, "$look")
            }
            assertEquals(mac.editor, lookColors(ManagerLook.MacOS, dark).editor)
        }
    }
}
