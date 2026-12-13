package io.github.uilens.kmp.manager

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.uilens.kmp.core.ArtifactRole
import io.github.uilens.kmp.core.StoryId
import io.github.uilens.kmp.core.TestArtifact
import io.github.uilens.kmp.core.TestEvent
import io.github.uilens.kmp.core.TestId
import io.github.uilens.kmp.core.TestNode
import io.github.uilens.kmp.core.TestResult
import io.github.uilens.kmp.core.TestStatus
import io.github.uilens.kmp.core.TitlePath
import io.github.uilens.kmp.runtime.Meta
import io.github.uilens.kmp.runtime.StoryHost
import io.github.uilens.kmp.runtime.StoryHostState
import io.github.uilens.kmp.runtime.StoryRegistry
import io.github.uilens.kmp.runtime.registered
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlin.test.Test
import kotlin.test.assertEquals

private val Title = TitlePath.parse("Probe/Tests")
private val STORY = StoryId.of(Title, "Plain")

private object PlainStories : Meta() {
    val Plain by story { action("onClick") }
}

private val Registry = StoryRegistry(PlainStories.registered(Title))

private val GROUP = TestId("[class:MixedTest]")
private val PASSES = TestId("[class:MixedTest]/[method:passes]")
private val FAILS = TestId("[class:MixedTest]/[method:fails]")
private val SKIPPED = TestId("[class:MixedTest]/[method:skipped]")
private val OTHER_GROUP = TestId("[class:OtherTest]")
private val OTHER = TestId("[class:OtherTest]/[method:passes]")
private val SLOW = TestId("[class:OtherTest]/[method:slow]")

/**
 * The second adapter: a scripted engine, for the panel's own tests. It runs nothing; it reports
 * what it is told, and keeps what it was asked to run.
 */
private class FakeTestAdapter : TestAdapter {
    override val name = "Fake"
    val runs = mutableListOf<Set<TestId>>()
    var failing = true
    var startFails = false
    val slowStarted = CompletableDeferred<Unit>()

    val nodes =
        listOf(
            TestNode(GROUP, "MixedTest", isTest = false, stories = listOf(STORY)),
            TestNode(PASSES, "passes", GROUP),
            TestNode(FAILS, "fails", GROUP),
            TestNode(SKIPPED, "skipped", GROUP),
            TestNode(OTHER_GROUP, "OtherTest", isTest = false),
            TestNode(OTHER, "passes", OTHER_GROUP),
            TestNode(SLOW, "slow", OTHER_GROUP),
        )

    override fun discover(): Flow<TestEvent> =
        flow {
            emit(TestEvent.Discovered(nodes))
            emit(TestEvent.Done)
        }

    override fun run(ids: Set<TestId>): Flow<TestEvent> =
        flow {
            runs += ids
            if (startFails) {
                emit(TestEvent.RunFailed("Could not start the tests: no java"))
                return@flow
            }
            emit(TestEvent.Discovered(nodes))
            val tests =
                ids.flatMap { id ->
                    if (nodes.single { it.id == id }.isTest) listOf(id) else nodes.filter { it.parent == id }.map { it.id }
                }
            for (test in tests) {
                emit(TestEvent.Started(test))
                if (test == SLOW) {
                    slowStarted.complete(Unit)
                    awaitCancellation()
                }
                emit(TestEvent.Finished(test, outcome(test)))
            }
            emit(TestEvent.Done)
        }

    private fun outcome(test: TestId): TestResult =
        when (test) {
            FAILS -> {
                if (failing) {
                    TestResult(
                        TestStatus.Failed,
                        42,
                        "The screenshot differs in 12 pixels",
                        artifacts =
                            listOf(
                                TestArtifact(ArtifactRole.Expected, "/goldens/a.png"),
                                TestArtifact(ArtifactRole.Actual, "/out/a.actual.png"),
                                TestArtifact(ArtifactRole.Diff, "/out/a.diff.png"),
                            ),
                    )
                } else {
                    TestResult(TestStatus.Passed, 40)
                }
            }

            SKIPPED -> {
                TestResult(TestStatus.Skipped, message = "Needs goldens for this system")
            }

            else -> {
                TestResult(TestStatus.Passed, 7)
            }
        }
}

@OptIn(ExperimentalTestApi::class)
class TestsPanelTest {
    private fun ComposeUiTest.open(
        adapter: FakeTestAdapter = FakeTestAdapter(),
        dark: Boolean = false,
    ): FakeTestAdapter {
        val host = StoryHostState(Registry)
        setContent { ManagerShell(ManagerState(Registry.index()), dark = dark, host = host, tests = adapter) { StoryHost(host, it.id) } }
        onNodeWithTag(sideTabTag(SideTab.Tests)).performClick()
        waitForIdle()
        return adapter
    }

    private fun ComposeUiTest.status(id: TestId): String =
        onNodeWithTag(TestsTag.row(id)).fetchSemanticsNode().config[SemanticsProperties.StateDescription]

    private fun ComposeUiTest.row(id: TestId) = onNodeWithTag(TestsTag.row(id))

    /** Two clicks on a row, as a person double-clicks it. */
    private fun ComposeUiTest.doubleClickRow(id: TestId) {
        row(id).performClick()
        row(id).performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.details(text: String) =
        onNode(hasText(text, substring = true) and hasAnyAncestor(hasTestTag(TestsTag.DETAILS)))

    @Test
    fun theTreeListsGroupsAndTestsThatHaveNotRun() =
        runComposeUiTest {
            open()
            row(GROUP).assertIsDisplayed().assertTextContains("MixedTest", substring = true)
            for (id in listOf(PASSES, FAILS, SKIPPED, OTHER)) assertEquals("Not run", status(id))
            onNodeWithTag(TestsTag.RUN_STORY).assertTextContains("Run story (3)")
        }

    @Test
    fun aGroupRunsAndEachTestSaysHowItEndedInWordsAndGlyphs() =
        runComposeUiTest {
            val adapter = open()
            row(GROUP).performClick()
            waitForIdle()
            onNodeWithTag(TestsTag.RUN_SELECTED).performClick()
            waitForIdle()

            assertEquals(listOf(setOf(GROUP)), adapter.runs)
            assertEquals("Passed", status(PASSES))
            assertEquals("Failed", status(FAILS))
            assertEquals("Skipped", status(SKIPPED))
            assertEquals("Failed", status(GROUP))
            onNodeWithTag(TestsTag.status(FAILS), useUnmergedTree = true).assertTextContains("✕")
            onNodeWithTag(TestsTag.status(PASSES), useUnmergedTree = true).assertTextContains("✓")
            onNodeWithTag(TestsTag.status(SKIPPED), useUnmergedTree = true).assertTextContains("⊘")
            assertEquals("Not run", status(OTHER))
        }

    @Test
    fun theDetailsOfAFailedTestShowItsDurationItsReasonAndItsImages() =
        runComposeUiTest {
            open()
            doubleClickRow(GROUP)
            row(FAILS).performClick()
            waitForIdle()

            details("Took 42 ms").assertIsDisplayed()
            onNodeWithTag(TestsTag.MESSAGE, useUnmergedTree = true).assertTextContains("The screenshot differs in 12 pixels")
            for (role in listOf(ArtifactRole.Expected, ArtifactRole.Actual, ArtifactRole.Diff)) {
                onNodeWithTag(TestsTag.artifact(role), useUnmergedTree = true).assertIsDisplayed()
            }
            onNodeWithTag(TestsTag.RUN_SELECTED).assertTextContains("Rerun")
        }

    @Test
    fun rerunningTheFailedTestRunsItAloneAndUpdatesItsResult() =
        runComposeUiTest {
            val adapter = open()
            doubleClickRow(GROUP)
            row(FAILS).performClick()
            waitForIdle()
            adapter.failing = false
            onNodeWithTag(TestsTag.RUN_SELECTED).performClick()
            waitForIdle()

            assertEquals(listOf(setOf(GROUP), setOf(FAILS)), adapter.runs)
            assertEquals("Passed", status(FAILS))
            assertEquals("Passed", status(GROUP))
            details("Took 40 ms").assertIsDisplayed()
            // The images were those of the failure; the passing run left none.
            onNodeWithTag(TestsTag.artifact(ArtifactRole.Diff), useUnmergedTree = true).assertDoesNotExist()
        }

    @Test
    fun theKeyboardMovesTheSelectionAndEnterRunsIt() =
        runComposeUiTest {
            val adapter = open()
            row(PASSES).performClick()
            waitForIdle()
            onNodeWithTag(TestsTag.TREE).performKeyInput {
                pressKey(Key.DirectionDown)
                pressKey(Key.Enter)
            }
            waitForIdle()
            assertEquals(listOf(setOf(FAILS)), adapter.runs)
            row(FAILS).assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))

            // Left folds the group the selection is in once the selection is on it.
            onNodeWithTag(TestsTag.TREE).performKeyInput {
                repeat(2) { pressKey(Key.DirectionUp) }
                pressKey(Key.DirectionLeft)
            }
            waitForIdle()
            row(PASSES).assertDoesNotExist()
        }

    @Test
    fun theTestsOfTheStoryRunTogether() =
        runComposeUiTest {
            val adapter = open()
            onNodeWithTag(TestsTag.RUN_STORY).performClick()
            waitForIdle()
            assertEquals(listOf(setOf(PASSES, FAILS, SKIPPED)), adapter.runs)
            assertEquals("Not run", status(OTHER))
        }

    @Test
    fun aCancelledRunMarksWhatIsLeftAsCancelled() =
        runComposeUiTest {
            val adapter = open()
            doubleClickRow(OTHER_GROUP)
            waitUntil { adapter.slowStarted.isCompleted }
            waitForIdle()
            assertEquals("Running", status(SLOW))
            onNodeWithTag(TestsTag.CANCEL).performClick()
            waitForIdle()
            assertEquals("Cancelled", status(SLOW))
            assertEquals("Passed", status(OTHER))
            onNodeWithTag(TestsTag.RELOAD).assertIsDisplayed()
        }

    @Test
    fun aRunThatCannotStartSaysWhyAndLeavesTheTestsNotRun() =
        runComposeUiTest {
            val adapter = open(FakeTestAdapter().apply { startFails = true })
            onNodeWithTag(TestsTag.RUN_ALL).performClick()
            waitForIdle()
            onNodeWithTag(TestsTag.PROBLEM, useUnmergedTree = true).assertTextContains("Could not start the tests: no java")
            assertEquals("Not run", status(PASSES))
            assertEquals(1, adapter.runs.size)
        }

    @Test
    fun thePanelHasTheSameStructureInTheDarkTheme() =
        runComposeUiTest {
            open(dark = true)
            doubleClickRow(GROUP)
            assertEquals("Failed", status(FAILS))
            onNodeWithTag(TestsTag.RUN_STORY).assertIsDisplayed()
        }

    @Test
    fun theControlsTabIsStillThereAndTheRunGoesOnBehindIt() =
        runComposeUiTest {
            val adapter = open()
            doubleClickRow(OTHER_GROUP)
            waitUntil { adapter.slowStarted.isCompleted }
            onNodeWithTag(sideTabTag(SideTab.Controls)).performClick()
            onNodeWithTag(CONTROLS_TAG).assertIsDisplayed()
            onNodeWithTag(sideTabTag(SideTab.Tests)).performClick()
            assertEquals("Running", status(SLOW))
        }
}
