package io.github.uilens.kmp.runtime

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.uilens.kmp.core.StoryId
import io.github.uilens.kmp.core.TitlePath
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource

private val Trail = compositionLocalOf { "" }

/** Adds its name to [Trail], so the story can tell which decorators are around it and in what order. */
private fun named(name: String) =
    Decorator { content ->
        CompositionLocalProvider(Trail provides Trail.current + name, content)
    }

private object PanelStories : Meta(decorators = listOf(named("A"), named("B"))) {
    var steadyEffects = 0

    val Steady by story(decorators = listOf(named("C"))) {
        val label by arg("Steady")
        val onPick = action1<String>("onPick")
        SideEffect { steadyEffects++ }
        BasicText("${Trail.current}:$label", Modifier.testTag("steady").clickable { onPick(label) })
    }

    val Assertion by story {
        throw AssertionError("unexpected state")
    }

    val Broken by story {
        error("no data source")
    }

    // Its own layer: the host around it has nothing new to draw when only this text changes.
    val Layered by story {
        val label by arg("Layered")
        BasicText(label, Modifier.graphicsLayer().testTag("layered"))
    }

    val Fussy by story {
        val lines by arg(1)
        require(lines > 0) { "lines must be positive, not $lines" }
        BasicText("lines=$lines", Modifier.testTag("fussy"))
    }
}

private val Title = TitlePath.parse("Sample/Panel")
private val Steady = StoryId.of(Title, "Steady")
private val Broken = StoryId.of(Title, "Broken")
private val Fussy = StoryId.of(Title, "Fussy")
private val Layered = StoryId.of(Title, "Layered")

@OptIn(ExperimentalTestApi::class)
class StoryHostTest {
    private val clock = TestTimeSource()
    private val state = StoryHostState(StoryRegistry(PanelStories.registered(Title)), actionCapacity = 2, clock)

    @Composable
    private fun Hosts(
        first: StoryId,
        second: StoryId? = null,
    ) {
        Column {
            StoryHost(state, first)
            if (second != null) StoryHost(state, second)
        }
    }

    @Test
    fun decoratorsWrapTheStoryOutermostFirst() =
        runComposeUiTest {
            setContent { Hosts(Steady) }

            onNodeWithTag("steady").assertTextEquals("ABC:Steady")
        }

    @Test
    fun theStoryShowsItsCurrentArgsAndKeepsThemWhileAnotherStoryIsShown() =
        runComposeUiTest {
            var shown by mutableStateOf(Steady)
            setContent { Hosts(shown) }
            waitForIdle()

            state.instance(Steady)?.args?.set("label", "Changed")
            onNodeWithTag("steady").assertTextEquals("ABC:Changed")

            shown = Fussy
            onNodeWithTag("fussy").assertTextEquals("lines=1")
            shown = Steady
            onNodeWithTag("steady").assertTextEquals("ABC:Changed")
        }

    @Test
    fun actionsAreLoggedWithTheirStoryNameAndArgumentsUpToTheCapacity() =
        runComposeUiTest {
            setContent { Hosts(Steady) }

            repeat(3) { onNodeWithTag("steady").performClick() }
            waitForIdle()

            assertEquals(listOf(2L, 3L), state.actions.entries.map { it.sequence })
            assertEquals(LoggedAction(3, Steady, ActionCall("onPick", listOf("Steady"))), state.actions.entries.last())
        }

    @Test
    fun aFailedAssertionLeavesTheOtherStoryUsable() =
        runComposeUiTest {
            setContent { Hosts(StoryId.of(Title, "Assertion"), Steady) }

            onNodeWithText("Story \"sample/panel--assertion\" failed: unexpected state").assertExists()
            state.instance(Steady)?.args?.set("label", "Still here")
            onNodeWithTag("steady").assertTextEquals("ABC:Still here")
        }

    @Test
    fun aStoryThatThrowsShowsItsErrorAndLeavesTheOtherUsable() =
        runComposeUiTest {
            setContent { Hosts(Broken, Steady) }

            onNodeWithText("Story \"sample/panel--broken\" failed: no data source").assertExists()
            onNodeWithTag("steady").assertTextEquals("ABC:Steady")

            state.instance(Steady)?.args?.set("label", "Still here")

            onNodeWithTag("steady").assertTextEquals("ABC:Still here")
            onNodeWithText("Story \"sample/panel--broken\" failed: no data source").assertExists()
        }

    @Test
    fun aStoryThatAnArgChangeBreaksShowsItsErrorUntilTheArgIsFixed() =
        runComposeUiTest {
            setContent { Hosts(Fussy, Steady) }
            onNodeWithTag("fussy").assertTextEquals("lines=1")

            state.instance(Fussy)?.args?.set("lines", 0)

            onNodeWithText("Story \"sample/panel--fussy\" failed: lines must be positive, not 0").assertExists()
            onNodeWithTag("fussy").assertDoesNotExist()

            state.instance(Steady)?.args?.set("label", "Unharmed")
            onNodeWithTag("steady").assertTextEquals("ABC:Unharmed")

            state.instance(Fussy)?.args?.set("lines", 3)
            onNodeWithTag("fussy").assertTextEquals("lines=3")

            state.instance(Fussy)?.args?.set("lines", -1)
            state.instance(Fussy)?.args?.resetAll()
            onNodeWithTag("fussy").assertTextEquals("lines=1")
        }

    @Test
    fun theFailureIsHandedToTheCallersPlaceholder() =
        runComposeUiTest {
            var failure: StoryFailure? = null
            setContent {
                Column {
                    StoryHost(state, Broken, failed = { failure = it })
                    StoryHost(state, StoryId("sample/panel--missing"))
                }
            }
            waitForIdle()

            assertEquals(Broken, failure?.story)
            assertIs<IllegalStateException>(failure?.cause)
            onNodeWithText("Story \"sample/panel--missing\" failed: No story with the id \"sample/panel--missing\"").assertExists()
            assertNull(state.instance(StoryId("sample/panel--missing")))
        }

    @Test
    fun aChangedArgIsTimedUntilTheHostHasDrawnTheStoryAgain() =
        runComposeUiTest {
            setContent { Hosts(Steady, Layered) }
            waitForIdle()
            assertEquals(0, state.telemetry.samples.size)

            state.instance(Steady)?.args?.set("label", "Timed")
            clock += 5.milliseconds
            waitForIdle()
            state.instance(Layered)?.args?.set("label", "Timed too")
            clock += 7.milliseconds
            waitForIdle()
            state.instance(Layered)?.args?.resetAll()
            waitForIdle()

            onNodeWithTag("layered").assertTextEquals("Layered")
            assertEquals(
                listOf(
                    RenderSample(Steady, "label", 5.milliseconds),
                    RenderSample(Layered, "label", 7.milliseconds),
                    RenderSample(Layered, null, 0.milliseconds),
                ),
                state.telemetry.samples.toList(),
            )
        }

    @Test
    fun aStoryThatIsNotOnShowIsNotTimed() =
        runComposeUiTest {
            var shown by mutableStateOf(Steady)
            setContent { Hosts(shown) }
            onNodeWithTag("steady").assertExists()
            shown = Fussy
            onNodeWithTag("fussy").assertExists()

            state.instance(Steady)?.args?.set("label", "Unseen")
            clock += 900.milliseconds
            shown = Steady
            onNodeWithTag("steady").assertTextEquals("ABC:Unseen")

            assertEquals(0, state.telemetry.samples.size)
        }

    @Test
    fun checkingAStoryBeforeShowingItRunsNoneOfItsEffects() =
        runComposeUiTest {
            val before = PanelStories.steadyEffects
            setContent { Hosts(Steady) }
            waitForIdle()
            assertEquals(before + 1, PanelStories.steadyEffects)

            state.instance(Steady)?.args?.set("label", "Again")
            waitForIdle()

            assertEquals(before + 2, PanelStories.steadyEffects)
        }
}
