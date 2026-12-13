package io.github.uilens.kmp.sample

import uilens.generated.UILensRegistry
import org.junit.Assume.assumeTrue
import io.github.uilens.kmp.annotations.StoryTest
import io.github.uilens.kmp.core.StoryId
import io.github.uilens.kmp.desktop.checkStoryScreenshot
import io.github.uilens.kmp.desktop.hostOs
import io.github.uilens.kmp.desktop.renderStory
import io.github.uilens.kmp.runtime.StoryHostState
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals

private const val ERROR_STORY = "design-system/screens/contacts--error"

/** Write a message here to see a screenshot check fail in the catalog's Tests panel; delete it to see it pass. */
private val DemoMessage: Path = Path.of("build/uilens/demo-message.txt")

/**
 * A group to try the catalog's Tests panel on: under the story of the contacts screen with an
 * error, one test passes, one is skipped, and the screenshot check fails while
 * `build/uilens/demo-message.txt` holds a message of its own, with the golden, the actual image
 * and the diff to look at. Without that file, as in CI, the check passes.
 */
@StoryTest(ERROR_STORY)
class TestsPanelDemo {
    @Test
    fun theScreenWithAnErrorMatchesItsGolden() {
        val host = StoryHostState(UILensRegistry)
        val id = StoryId(ERROR_STORY)
        // A story declares its args while it composes: render it once before one is set.
        renderStory(host, id)
        if (Files.exists(DemoMessage)) host.instance(id)!!.args.set("message", Files.readString(DemoMessage).trim())
        assumeTrue("No golden for ${hostOs()}", checkStoryScreenshot(host, id, Goldens, ScreenshotOutput, name = "demo-error"))
    }

    @Test
    fun theErrorMessageIsTheStorysDefault() {
        val host = StoryHostState(UILensRegistry)
        renderStory(host, StoryId(ERROR_STORY))
        assertEquals("Could not reach the server", host.instance(StoryId(ERROR_STORY))!!.args["message"]?.value)
    }

    @Test
    fun aSkippedTest() = assumeTrue("Skipped on purpose, to show what a skipped test looks like", false)
}
