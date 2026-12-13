package io.github.uilens.kmp.runtime

import io.github.uilens.kmp.core.StoryState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class MetaTest {
    private val frame = Decorator { content -> content() }
    private val padding = Decorator { content -> content() }

    private val stories =
        object : Meta(decorators = listOf(frame)) {
            val Default by story { }
            val Loading by story(state = StoryState.Loading, decorators = listOf(padding), tags = listOf("slow")) { }
            val Offline by story(state = StoryState.custom("offline")) { }
        }

    @Test
    fun namesStoriesAfterTheirPropertiesInDeclarationOrder() {
        assertEquals(listOf("Default", "Loading", "Offline"), stories.stories.map { it.name })
        assertSame(stories.Loading, stories.stories[1])
    }

    @Test
    fun keepsWhatEachStoryDeclares() {
        assertEquals(StoryState.Default, stories.Default.state)
        assertEquals(StoryState.Loading, stories.Loading.state)
        assertEquals(listOf(padding), stories.Loading.decorators)
        assertEquals(listOf("slow"), stories.Loading.tags)
        assertEquals(StoryState.custom("offline"), stories.Offline.state)
        assertEquals(listOf(frame), stories.decorators)
    }
}
