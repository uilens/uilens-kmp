package io.github.uilens.kmp.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.uilens.kmp.manager.Manager
import io.github.uilens.kmp.manager.ManagerState
import io.github.uilens.kmp.runtime.rememberStoryHostState
import org.junit.jupiter.api.Assumptions.assumeTrue
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteIfExists
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

// A real run takes a Gradle build and a JVM of its own, well past the default wait.
private const val RUN_WAIT = 300_000L

/**
 * The Tests panel on the tests of samples/design-system, run for real by the JUnit Platform in a
 * JVM of their own. It needs that sample's test setup, so it runs only when Gradle is given
 * -Puilens.liveSetup=<its build/uilens/tests.json>; it leaves screenshots of the panel in
 * build/uilens/live.
 */
@OptIn(ExperimentalTestApi::class)
class LiveTestsPanelTest {
    private val setup = System.getProperty("uilens.liveSetup").orEmpty()
    private val shots = Path.of("build/uilens/live")

    private fun ComposeUiTest.open(dark: Boolean) {
        val adapter = ProcessTestAdapter(TestSetup.read(Path.of(setup)))
        setContent {
            Box(Modifier.size(1320.dp, 860.dp)) {
                val host = rememberStoryHostState(SampleRegistry)
                Manager(ManagerState(SampleRegistry.index()), host, tests = adapter, loadImage = ::loadImage, dark = dark)
            }
        }
        onNodeWithText("Tests").performClick()
        waitUntil(timeoutMillis = RUN_WAIT) { tagOf("TestsPanelDemo") != null }
    }

    /** The tag of the row that names [text], which carries the id the engine gave it. */
    private fun ComposeUiTest.tagOf(text: String): String? =
        onAllNodes(
            hasText(text) and
                SemanticsMatcher("a test row") { it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("test:") == true },
        ).fetchSemanticsNodes()
            .firstOrNull()
            ?.config
            ?.get(SemanticsProperties.TestTag)

    /** The tag of the row that names [text], scrolled into the tree, which only composes the rows it shows. */
    private fun ComposeUiTest.shown(text: String): String {
        onNodeWithTag("tests-tree").performScrollToNode(hasText(text))
        return checkNotNull(tagOf(text)) { "no row for $text" }
    }

    private fun ComposeUiTest.status(text: String): String =
        onNodeWithTag(shown(text)).fetchSemanticsNode().config[SemanticsProperties.StateDescription]

    private fun ComposeUiTest.select(text: String) {
        onNodeWithTag(shown(text)).performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.runSelected(text: String) {
        select(text)
        onNodeWithTag("tests-run-selected").performClick()
        // The panel offers Cancel for as long as the run goes, up to the end of the test process.
        waitUntil(timeoutMillis = RUN_WAIT) { running() }
        waitUntil(timeoutMillis = RUN_WAIT) { !running() }
    }

    private fun ComposeUiTest.running(): Boolean = onAllNodesWithTag("tests-cancel").fetchSemanticsNodes().isNotEmpty()

    private fun ComposeUiTest.shoot(name: String) {
        shots.createDirectories()
        ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", shots.resolve("$name.png").toFile())
    }

    private fun live(dark: Boolean) =
        runComposeUiTest(ComposeUiTestConfig(testTimeout = 15.minutes)) {
            assumeTrue(setup.isNotEmpty(), "Give -Puilens.liveSetup=<samples/design-system/build/uilens/tests.json>")
            val message = Path.of(TestSetup.read(Path.of(setup)).workingDirectory, "build/uilens/demo-message.txt")
            val theme = if (dark) "dark" else "light"
            message.parent.createDirectories()
            message.writeText("Down for maintenance")
            try {
                open(dark)
                runSelected("TestsPanelDemo")
                assertEquals("Failed", status("TestsPanelDemo"))
                assertEquals("Failed", status("theScreenWithAnErrorMatchesItsGolden"))
                assertEquals("Passed", status("theErrorMessageIsTheStorysDefault"))
                assertEquals("Skipped", status("aSkippedTest"))

                val group = checkNotNull(tagOf("TestsPanelDemo")).removePrefix("test:")
                onNodeWithTag("test-fold:$group").performClick()
                waitForIdle()
                assertEquals(null, tagOf("aSkippedTest"), "a folded group hides its tests")
                onNodeWithTag("test-fold:$group").performClick()
                waitForIdle()

                select("theScreenWithAnErrorMatchesItsGolden")
                onNodeWithTag("artifact:Diff").assertExists()
                // The images themselves, not the names the panel shows for files it cannot read.
                for (role in listOf("Expected", "Actual", "Diff")) onNodeWithContentDescription(role).assertExists()
                shoot("$theme-1-group-failed")

                message.deleteIfExists()
                runSelected("theScreenWithAnErrorMatchesItsGolden")
                assertEquals("Passed", status("theScreenWithAnErrorMatchesItsGolden"))
                // Only the selected test ran again: the others keep how they ended.
                assertEquals("Passed", status("theErrorMessageIsTheStorysDefault"))
                assertEquals("Skipped", status("aSkippedTest"))
                assertEquals("Passed", status("TestsPanelDemo"))
                onNodeWithTag("artifact:Diff").assertDoesNotExist()
                shoot("$theme-2-rerun-passed")
                assertTrue(Files.size(shots.resolve("$theme-2-rerun-passed.png")) > 0)
            } finally {
                message.deleteIfExists()
            }
        }

    @Test
    fun aRealGroupRunsAndOneFailedTestRunsAgainInTheLightTheme() = live(dark = false)

    @Test
    fun aRealGroupRunsAndOneFailedTestRunsAgainInTheDarkTheme() = live(dark = true)
}
