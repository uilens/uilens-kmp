package io.github.uilens.kmp.sample

import io.github.uilens.kmp.core.Control
import io.github.uilens.kmp.core.StoryIndex
import io.github.uilens.kmp.core.StoryState
import io.github.uilens.kmp.desktop.composeIndex
import uilens.generated.UILensRegistry
import java.nio.file.Path
import kotlin.io.path.readText
import kotlin.test.Test
import kotlin.test.assertEquals

class StoriesTest {
    // Composed once: every test reads the same result, and rendering fourteen stories takes a while.
    private val composed by lazy { composeIndex(UILensRegistry) }

    @Test
    fun everyStoryRendersThroughTheStoryHost() {
        composed.failures.firstOrNull()?.let { throw AssertionError("The story \"${it.story}\" failed to render", it.cause) }
    }

    @Test
    fun theRegistryListsEveryStoryOfTheSample() {
        assertEquals(
            listOf(
                "design-system/button--default",
                "design-system/button--loading",
                "design-system/button--disabled",
                "design-system/card--default",
                "design-system/card--layout",
                "design-system/screens/contacts--default",
                "design-system/screens/contacts--loading",
                "design-system/screens/contacts--empty",
                "design-system/screens/contacts--error",
                "design-system/screens/contacts--offline",
                "design-system/screens/contacts--window",
                "design-system/text-field--default",
                "design-system/text-field--error",
                "design-system/text-field--empty",
            ),
            composed.index.stories.map { it.id.toString() },
        )
    }

    // The sample is what later checks look at, so it must keep one story for each of these.
    @Test
    fun theManagerIsTestedAgainstTheIndexOfThisSample() {
        val copy = Path.of(System.getProperty("uilens.managerTestIndex"))

        assertEquals(
            composed.index,
            StoryIndex.decode(copy.readText()),
            "$copy is out of date: run uilensIndex here and copy build/uilens/index.json over it",
        )
    }

    @Test
    fun theStoriesCoverEveryControlAndEveryState() {
        val stories = composed.index.stories
        assertEquals(
            setOf("text", "switch", "select", "number", "range", "color", "alignment", "read-only"),
            stories.flatMap { story -> story.args.map { it.control.kind } }.toSet(),
        )
        assertEquals(
            setOf(StoryState.Default, StoryState.Loading, StoryState.Empty, StoryState.Error),
            stories.map { it.state }.filterNot { it.isCustom }.toSet(),
        )
        assertEquals(
            setOf("disabled", "offline"),
            stories
                .map { it.state }
                .filter { it.isCustom }
                .map { it.name }
                .toSet(),
        )
    }
}

internal val Control.kind: String
    get() =
        when (this) {
            Control.Text -> "text"
            Control.Switch -> "switch"
            Control.Select -> "select"
            Control.Number -> "number"
            is Control.Range -> "range"
            Control.Color -> "color"
            Control.Alignment -> "alignment"
            Control.ReadOnly -> "read-only"
        }
