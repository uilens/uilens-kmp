package io.github.uilens.kmp.desktop

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.uilens.kmp.core.ArgSpec
import io.github.uilens.kmp.core.ArgType
import io.github.uilens.kmp.core.StoryEntry
import io.github.uilens.kmp.core.StoryId
import io.github.uilens.kmp.core.StoryIndex
import io.github.uilens.kmp.core.TitlePath
import io.github.uilens.kmp.manager.Manager
import io.github.uilens.kmp.manager.ManagerState
import io.github.uilens.kmp.manager.ManagerStore
import io.github.uilens.kmp.runtime.Meta
import io.github.uilens.kmp.runtime.StoryHostState
import io.github.uilens.kmp.runtime.StoryRegistry
import io.github.uilens.kmp.runtime.registered
import java.nio.file.Files
import kotlin.io.path.isDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

private val Title = TitlePath.parse("Sample/Badge")

private object BadgeStories : Meta() {
    val Default by story {
        val label by arg("New")
        val count by arg(3)
        BasicText("$label $count")
    }

    val Broken by story {
        val label by arg("Late")
        error("no data for $label")
    }
}

object SampleRegistry : StoryRegistry by StoryRegistry(BadgeStories.registered(Title))

object NotARegistry

@OptIn(ExperimentalTestApi::class)
class DesktopTest {
    @Test
    fun theIndexListsTheArgsOfEveryStoryAndTheStoriesThatFailed() {
        val composed = composeIndex(SampleRegistry)

        assertEquals(
            listOf(
                StoryEntry(Title, "Default", args = listOf(ArgSpec("label", ArgType.Text), ArgSpec("count", ArgType.Integer))),
                StoryEntry(Title, "Broken", args = listOf(ArgSpec("label", ArgType.Text))),
            ),
            composed.index.stories,
        )
        assertEquals(listOf(StoryId.of(Title, "Broken")), composed.failures.map { it.story })
        assertEquals(
            "no data for Late",
            composed.failures
                .single()
                .cause.message,
        )
    }

    @Test
    fun aRegistryIsFoundByTheNameOfItsObject() {
        assertSame(SampleRegistry, loadRegistry("io.github.uilens.kmp.desktop.SampleRegistry"))

        val missing = assertFailsWith<IllegalArgumentException> { loadRegistry("acme.Missing") }
        assertEquals(
            "No story registry \"acme.Missing\" on the class path. UILens KMP generates it when the project has " +
                "an object annotated with @UILensStories.",
            missing.message,
        )
        val wrong = assertFailsWith<IllegalArgumentException> { loadRegistry("io.github.uilens.kmp.desktop.NotARegistry") }
        assertEquals("\"io.github.uilens.kmp.desktop.NotARegistry\" is not an object that implements StoryRegistry.", wrong.message)
    }

    @Test
    fun theCatalogShowsTheStoryThatIsPicked() =
        runComposeUiTest {
            setContent { Catalog(SampleRegistry) }

            onNodeWithText("New 3").assertIsDisplayed()

            onNodeWithTag("story:sample/badge--broken").performClick()
            onNodeWithText("Story \"sample/badge--broken\" failed: no data for Late").assertIsDisplayed()
        }

    @Test
    fun anArgChangedInThePanelChangesTheStoryInTheCatalog() =
        runComposeUiTest {
            setContent { Catalog(SampleRegistry) }

            onNodeWithTag("control:label").performTextReplacement("Hot")
            onNodeWithTag("control:count").performTextReplacement("5")

            onNodeWithText("Hot 5").assertIsDisplayed()
        }

    @Test
    fun renamedStatePathReadsTheOldStateAndOnlyWritesTheNewFile() {
        val base = Files.createTempDirectory("uilens-rename")
        val old = base.resolve("kstage/manager.json")
        val current = base.resolve("uilens/manager.json")
        Files.createDirectories(old.parent)
        Files.writeString(old, "old selection")
        val store = FileStore(current, ::error)

        assertEquals("old selection", store.load())
        store.save("new selection")

        assertEquals("new selection", store.load())
        assertEquals("old selection", Files.readString(old))
        assertEquals("new selection", Files.readString(current))
    }

    @Test
    fun theNextRunOpensOnTheStoryTheLastOneShowed() {
        val file = Files.createTempDirectory("uilens").resolve("state/manager.json")
        runComposeUiTest {
            setContent { Catalog(SampleRegistry, FileStore(file, ::error)) }
            onNodeWithTag("story:sample/badge--broken").performClick()
        }

        runComposeUiTest {
            setContent { Catalog(SampleRegistry, FileStore(file, ::error)) }

            onNodeWithTag("story:sample/badge--broken").assertIsSelected()
            onNodeWithText("Story \"sample/badge--broken\" failed: no data for Late").assertIsDisplayed()
        }
    }

    @Test
    fun theWalkShowsEveryStoryAndSaysSo() =
        runComposeUiTest {
            val said = mutableListOf<String>()
            var complete: Boolean? = null
            setContent { Catalog(SampleRegistry, ManagerStore.None) { state, host -> complete = walk(state, host, report = said::add) } }

            waitUntil { complete != null }

            assertEquals(true, complete)
            assertEquals(3, said.size, said.toString())
            assertTrue(said[0].startsWith("UILens KMP: sample/badge--default drawn in "), said[0])
            // A story that fails to compose is drawn as its message.
            assertTrue(said[1].startsWith("UILens KMP: sample/badge--broken drawn in "), said[1])
            assertEquals("UILens KMP: walked 2 stories, 0 not drawn", said[2])
            onNodeWithTag("story:sample/badge--broken").assertIsSelected()
        }

    @Test
    fun aStoryThatCannotBeDrawnFailsTheWalk() =
        runComposeUiTest {
            // An index that is ahead of the registry: the host has nothing to draw for the last story.
            val state = ManagerState(StoryIndex(SampleRegistry.index().stories + StoryEntry(Title, "Gone")))
            val host = StoryHostState(SampleRegistry)
            val said = mutableListOf<String>()
            var complete: Boolean? = null
            setContent {
                Manager(state, host)
                LaunchedEffect(Unit) { complete = walk(state, host, report = said::add) }
            }

            waitUntil { complete != null }

            assertEquals(false, complete)
            assertEquals(
                listOf("UILens KMP: sample/badge--gone was not drawn", "UILens KMP: walked 3 stories, 1 not drawn"),
                said.takeLast(2),
            )
        }

    @Test
    fun aStateFileThatCannotBeUsedIsReportedAndTheCatalogStillOpens() {
        val directory = Files.createTempDirectory("uilens")
        val warnings = mutableListOf<String>()

        // A directory where the file should be: it can be neither read nor replaced.
        val store = FileStore(directory, warnings::add)
        assertNull(store.load())
        store.save("{}")

        assertEquals(2, warnings.size, warnings.toString())
        assertTrue(directory.isDirectory())
    }
}
