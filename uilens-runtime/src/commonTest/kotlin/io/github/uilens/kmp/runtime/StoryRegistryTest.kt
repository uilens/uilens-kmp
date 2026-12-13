package io.github.uilens.kmp.runtime

import io.github.uilens.kmp.core.StoryId
import io.github.uilens.kmp.core.StoryState
import io.github.uilens.kmp.core.TitlePath
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame

private val Outer = Decorator { it() }
private val Inner = Decorator { it() }

private object CardStories : Meta(decorators = listOf(Outer)) {
    val Default by story(tags = listOf("stable")) {}
    val Loading by story(state = StoryState.Loading, decorators = listOf(Inner), tags = listOf("card", "slow")) {}
}

class StoryRegistryTest {
    private val title = TitlePath.parse("Design System/Card")

    @Test
    fun registeredStoriesCarryTheirIdTagsAndDecorators() {
        val (default, loading) = CardStories.registered(title, tags = listOf("card"))

        assertEquals(StoryId("design-system/card--default"), default.id)
        assertEquals(listOf("card", "stable"), default.tags)
        assertEquals(listOf(Outer), default.decorators)
        assertEquals(listOf("card", "slow"), loading.tags)
        assertEquals(listOf(Outer, Inner), loading.decorators)
    }

    @Test
    fun aRegistryFindsStoriesByIdAndListsThemInTheIndex() {
        val registry = StoryRegistry(CardStories.registered(title))

        assertSame(CardStories.Loading, registry[StoryId("design-system/card--loading")]?.story)
        assertNull(registry[StoryId("design-system/card--missing")])
        val entries = registry.index().stories
        assertEquals(listOf("Default", "Loading"), entries.map { it.name })
        assertEquals(StoryState.Loading, entries[1].state)
        assertEquals(listOf("card", "slow"), entries[1].tags)
    }

    @Test
    fun aRegistryRejectsARepeatedId() {
        val stories = CardStories.registered(title)

        val error = assertFailsWith<IllegalArgumentException> { StoryRegistry(stories + stories.first()) }

        assertEquals("Story ids repeat: [design-system/card--default]", error.message)
    }

    @Test
    fun theActionLogKeepsTheLastCallsAndTheirOrder() {
        val story = StoryId("design-system/card--default")
        val log = ActionLog(capacity = 3)

        for (index in 1..5) log.record(story, ActionCall("onClick", listOf(index)))

        assertEquals(listOf(3L, 4L, 5L), log.entries.map { it.sequence })
        assertEquals(ActionCall("onClick", listOf(5)), log.entries.last().call)

        log.clear()
        log.record(story, ActionCall("onClick"))

        assertEquals(listOf(6L), log.entries.map { it.sequence })
        assertFailsWith<IllegalArgumentException> { ActionLog(capacity = 0) }
    }
}
