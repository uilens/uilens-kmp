package io.github.uilens.kmp.sample

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import io.github.uilens.kmp.core.StoryId
import io.github.uilens.kmp.core.TestArtifactsError
import io.github.uilens.kmp.core.TestEvent
import io.github.uilens.kmp.core.TestId
import io.github.uilens.kmp.core.TestNode
import io.github.uilens.kmp.core.TestResult
import io.github.uilens.kmp.core.TestStatus
import io.github.uilens.kmp.desktop.checkStoryScreenshot
import io.github.uilens.kmp.manager.Manager
import io.github.uilens.kmp.manager.ManagerLook
import io.github.uilens.kmp.manager.ManagerState
import io.github.uilens.kmp.manager.TestAdapter
import io.github.uilens.kmp.runtime.StoryHostState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import uilens.generated.UILensRegistry
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertFailsWith

private const val SHOT_WIDTH = 1320
private const val SHOT_HEIGHT = 860
private val Story = StoryId("design-system/screens/contacts--default")
private val Group = TestId("[class:ContactsScreenshotTest]")
private val Check = TestId("[class:ContactsScreenshotTest]/[method:looksAsItDid]")

/** A test engine that has one screenshot check, which fails the way [failure] says. */
private class FailingCheck(
    private val failure: TestArtifactsError,
) : TestAdapter {
    override val name = "Shots"

    private val nodes =
        listOf(
            TestNode(Group, "ContactsScreenshotTest", isTest = false, stories = listOf(Story)),
            TestNode(Check, "looksAsItDid", Group),
        )

    override fun discover(): Flow<TestEvent> =
        flow {
            emit(TestEvent.Discovered(nodes))
            emit(TestEvent.Done)
        }

    override fun run(ids: Set<TestId>): Flow<TestEvent> =
        flow {
            emit(TestEvent.Discovered(nodes))
            emit(TestEvent.Started(Check))
            emit(TestEvent.Finished(Check, TestResult(TestStatus.Failed, 120, failure.message, null, failure.artifacts, failure.metrics)))
            emit(TestEvent.Done)
        }
}

/**
 * The Tests panel and the diff viewer of a real failed screenshot check, in every look and both
 * themes, for a review next to the 04 Test runner sections of the Figma file. Only with the
 * environment variable UILENS_LOOK_SHOTS set; the screenshots go to build/uilens/diff.
 */
@OptIn(ExperimentalTestApi::class)
class DiffShotsTest {
    @Test
    fun theViewerInEveryLookAndTheme() {
        if (System.getenv("UILENS_LOOK_SHOTS").isNullOrEmpty()) return
        val shots = Files.createDirectories(Path.of("build/uilens/diff"))
        val failure = failure(Files.createTempDirectory("uilens-diff"))
        for (look in ManagerLook.entries) {
            for (dark in listOf(false, true)) {
                val name = "${look.name.lowercase()}-${if (dark) "dark" else "light"}"
                runDesktopComposeUiTest(SHOT_WIDTH, SHOT_HEIGHT) {
                    val host = StoryHostState(UILensRegistry)
                    setContent {
                        Manager(ManagerState(UILensRegistry.index()), host, dark = dark, look = look, tests = FailingCheck(failure), loadImage = ::load)
                    }
                    click("tab:Tests")
                    click("tests-run-all")
                    click("test:$Check")
                    // The details scroll: the buttons under the images are below their fold.
                    click("tests-accept", scroll = true)
                    onNodeWithTag("tests-accept-cancel").performScrollTo()
                    save(onRoot().captureToImage(), shots.resolve("$name-1-panel.png"))
                    click("tests-accept-cancel", scroll = true)
                    click("tests-viewer-open", scroll = true)
                    for ((index, mode) in listOf("Side by side", "Overlay", "Swipe", "Diff").withIndex()) {
                        click("option:diff-mode:$mode")
                        save(onNodeWithTag("diff-viewer").captureToImage(), shots.resolve("$name-${index + 2}-${mode.lowercase().replace(' ', '-')}.png"))
                    }
                    click("diff-viewer-jump")
                    save(onNodeWithTag("diff-viewer").captureToImage(), shots.resolve("$name-6-jump.png"))
                }
            }
        }
    }

    /** The contacts screen recorded as it opens, then checked with one contact more. */
    private fun failure(directory: Path): TestArtifactsError {
        val host = StoryHostState(UILensRegistry)
        val goldens = directory.resolve("goldens")
        val output = directory.resolve("out")
        checkStoryScreenshot(host, Story, goldens, output, record = true)
        checkNotNull(host.instance(Story)).args.set("count", 13)
        return assertFailsWith<TestArtifactsError> { checkStoryScreenshot(host, Story, goldens, output, record = false) }
    }

    private fun ComposeUiTest.click(
        tag: String,
        scroll: Boolean = false,
    ) {
        onNodeWithTag(tag).apply { if (scroll) performScrollTo() }.performClick()
        waitForIdle()
    }

    private fun save(
        image: ImageBitmap,
        file: Path,
    ) {
        val png = Image.makeFromBitmap(image.asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)
        Files.write(file, checkNotNull(png).bytes)
    }
}

private fun load(path: String): ImageBitmap? =
    runCatching { Image.makeFromEncoded(Files.readAllBytes(Path.of(path))).toComposeImageBitmap() }.getOrNull()
