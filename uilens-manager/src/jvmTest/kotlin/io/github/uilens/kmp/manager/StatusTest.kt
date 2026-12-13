package io.github.uilens.kmp.manager

import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.uilens.kmp.core.StoryId
import io.github.uilens.kmp.core.TitlePath
import io.github.uilens.kmp.runtime.Meta
import io.github.uilens.kmp.runtime.StoryHostState
import io.github.uilens.kmp.runtime.StoryRegistry
import io.github.uilens.kmp.runtime.registered
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val Title = TitlePath.parse("Probe/Status")
private val TAG = StoryId.of(Title, "Tag")
private val NOTE = StoryId.of(Title, "Note")

private object StatusStories : Meta() {
    val Tag by story {
        val label by arg("New")
        BasicText(label, Modifier.testTag("tag"))
    }

    val Note by story {
        val text by arg("Remember")
        BasicText(text, Modifier.testTag("note"))
    }
}

private val Registry = StoryRegistry(StatusStories.registered(Title))

@OptIn(ExperimentalTestApi::class)
class StatusTest {
    private val host = StoryHostState(Registry)

    private fun ComposeUiTest.open() {
        val state = ManagerState(Registry.index())
        setContent { Manager(state, host) }
        waitForIdle()
    }

    private fun ComposeUiTest.status(): String =
        onNodeWithTag(RENDER_STATUS_TAG)
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsProperties.Text)
            .orEmpty()
            .joinToString("") { it.text }

    @Test
    fun theStatusLineGivesTheTimesOfTheStoryOnShowAfterEachChange() =
        runComposeUiTest {
            open()
            onNodeWithTag(RENDER_STATUS_TAG).assertTextEquals("Render: no arg changed yet")

            host.instance(TAG)?.args?.set("label", "Sale")
            waitForIdle()

            onNodeWithTag("tag").assertTextEquals("Sale")
            assertTrue(Regex("""Render: \d+\.\d ms · median \d+\.\d ms of 1 change""").matches(status()), status())

            host.instance(TAG)?.args?.reset("label")
            waitForIdle()

            assertTrue(Regex("""Render: \d+\.\d ms · median \d+\.\d ms of 2 changes""").matches(status()), status())
            assertEquals(listOf("label", "label"), host.telemetry.of(TAG).map { it.arg })
        }

    @Test
    fun eachStoryHasItsOwnTimes() =
        runComposeUiTest {
            open()
            host.instance(TAG)?.args?.set("label", "Sale")
            waitForIdle()

            onNodeWithTag("story:$NOTE").performClick()

            onNodeWithTag("note").assertTextEquals("Remember")
            onNodeWithTag(RENDER_STATUS_TAG).assertTextEquals("Render: no arg changed yet")
            assertEquals(1, host.telemetry.samples.size)
        }
}
