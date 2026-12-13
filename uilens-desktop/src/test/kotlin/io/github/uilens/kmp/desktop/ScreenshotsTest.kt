package io.github.uilens.kmp.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.uilens.kmp.core.ArtifactRole
import io.github.uilens.kmp.core.DiffMetrics
import io.github.uilens.kmp.core.PixelBox
import io.github.uilens.kmp.core.StoryId
import io.github.uilens.kmp.core.TestArtifactsError
import io.github.uilens.kmp.core.TitlePath
import io.github.uilens.kmp.core.Viewport
import io.github.uilens.kmp.runtime.Meta
import io.github.uilens.kmp.runtime.StoryHostState
import io.github.uilens.kmp.runtime.StoryRegistry
import io.github.uilens.kmp.runtime.registered
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

private val SquareTitle = TitlePath.parse("Sample/Square")

/** A white screen of 40×20 with a mark of 10×5 that the args move and shade. */
private object SquareStories : Meta(viewport = Viewport(40, 20)) {
    val Mark by story {
        val x by arg(0)
        val shade by arg(0)
        Box(Modifier.fillMaxSize().background(Color.White)) {
            Box(Modifier.offset(x.dp, 0.dp).size(10.dp, 5.dp).background(Color(shade, shade, shade)))
        }
    }
}

private object SquareRegistry : StoryRegistry by StoryRegistry(SquareStories.registered(SquareTitle))

class ScreenshotsTest {
    private val id = StoryId.of(SquareTitle, "Mark")
    private val root: Path = Files.createTempDirectory("uilens-screenshots")
    private val goldens = root.resolve("goldens")
    private val output = root.resolve("out")
    private val host = StoryHostState(SquareRegistry)

    /** Records the golden of the mark as the story opens, then gives the args [changes]. */
    private fun recordThenChange(vararg changes: Pair<String, Int>) {
        assertTrue(checkStoryScreenshot(host, id, goldens, output, record = true))
        val args = checkNotNull(host.instance(id)).args
        for ((name, value) in changes) args.set(name, value)
    }

    @Test
    fun anUnchangedScreenPassesAndLeavesNoImages() {
        recordThenChange()

        assertTrue(checkStoryScreenshot(host, id, goldens, output, record = false))
        assertTrue(!output.exists())
    }

    @Test
    fun aMovedMarkFailsWithTheCountTheShareAndTheBoxOfTheChange() {
        recordThenChange("x" to 20)

        val failure = assertFailsWith<TestArtifactsError> { checkStoryScreenshot(host, id, goldens, output, record = false) }

        // The mark leaves 50 pixels white and covers 50 new ones, ten to thirty across.
        assertEquals(DiffMetrics(100, 800, PixelBox(0, 0, 30, 5)), failure.metrics)
        assertEquals(0.125, failure.metrics?.ratio)
        assertEquals("The screenshot of $id differs from its golden: 100 of 800 pixels differ", failure.message)
        assertEquals(listOf(ArtifactRole.Expected, ArtifactRole.Actual, ArtifactRole.Diff), failure.artifacts.map { it.role })
        assertTrue(failure.artifacts.all { Path.of(it.path).isAbsolute && Path.of(it.path).exists() })
    }

    @Test
    fun aShareOfChangedPixelsUnderTheToleranceStillPasses() {
        recordThenChange("x" to 20)

        assertTrue(checkStoryScreenshot(host, id, goldens, output, record = false, tolerance = ScreenshotTolerance(ratio = 0.125)))
        assertFailsWith<TestArtifactsError> {
            checkStoryScreenshot(host, id, goldens, output, record = false, tolerance = ScreenshotTolerance(ratio = 0.12))
        }
    }

    @Test
    fun aChannelThatMovesNoMoreThanAllowedIsNotAChange() {
        recordThenChange("shade" to 3)

        val exact = assertFailsWith<TestArtifactsError> { checkStoryScreenshot(host, id, goldens, output, record = false) }
        assertEquals(50, exact.metrics?.changed)
        assertTrue(checkStoryScreenshot(host, id, goldens, output, record = false, tolerance = ScreenshotTolerance(channel = 3)))
    }

    @Test
    fun aToleranceOutOfItsRangeIsRefused() {
        assertFailsWith<IllegalArgumentException> { ScreenshotTolerance(channel = 256) }
        assertFailsWith<IllegalArgumentException> { ScreenshotTolerance(ratio = -0.1) }
        assertFailsWith<IllegalArgumentException> { ScreenshotTolerance(ratio = 1.5) }
    }
}
