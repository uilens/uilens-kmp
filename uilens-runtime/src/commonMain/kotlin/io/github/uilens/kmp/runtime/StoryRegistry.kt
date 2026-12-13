package io.github.uilens.kmp.runtime

import io.github.uilens.kmp.core.ArgSpec
import io.github.uilens.kmp.core.StoryEntry
import io.github.uilens.kmp.core.StoryId
import io.github.uilens.kmp.core.StoryIndex
import io.github.uilens.kmp.core.TitlePath

/**
 * A story together with its place in the catalog.
 *
 * @param decorators wrap the story, outermost first.
 * @param tags the tags of the stories object followed by the story's own.
 */
public class RegisteredStory(
    public val title: TitlePath,
    public val story: Story,
    public val decorators: List<Decorator> = story.decorators,
    public val tags: List<String> = story.tags,
) {
    public val id: StoryId = StoryId.of(title, story.name)

    /** The story as the index lists it. [args] are known only once the story has composed. */
    public fun entry(args: List<ArgSpec> = emptyList()): StoryEntry =
        StoryEntry(title, story.name, tags, story.state, args, viewport = story.viewport)

    override fun toString(): String = "RegisteredStory($id)"
}

/**
 * Every story of a project. The code UILens KMP generates for a project implements this; a host
 * looks stories up here by id.
 */
public interface StoryRegistry {
    /** The stories in catalog order. Ids do not repeat. */
    public val stories: List<RegisteredStory>

    public operator fun get(id: StoryId): RegisteredStory? = stories.firstOrNull { it.id == id }

    /** The index of these stories. Arg types are missing from it: no story has run. */
    public fun index(): StoryIndex = StoryIndex(stories.map { it.entry() })
}

/**
 * A registry of [stories].
 *
 * @throws IllegalArgumentException when two of them have the same id.
 */
public fun StoryRegistry(stories: List<RegisteredStory>): StoryRegistry = ListRegistry(stories.toList())

private class ListRegistry(
    override val stories: List<RegisteredStory>,
) : StoryRegistry {
    private val byId = stories.associateBy { it.id }

    init {
        val repeated =
            stories
                .groupingBy { it.id }
                .eachCount()
                .filterValues { it > 1 }
                .keys
        require(repeated.isEmpty()) { "Story ids repeat: $repeated" }
    }

    override fun get(id: StoryId): RegisteredStory? = byId[id]
}

/**
 * The stories of this object as a registry lists them.
 *
 * @param title where the object sits in the catalog.
 * @param tags the tags its stories share.
 */
public fun Meta.registered(
    title: TitlePath,
    tags: List<String> = emptyList(),
): List<RegisteredStory> = registered(title, tags, ignored = emptySet())

/** Used by the generated registry to exclude ignored properties before deriving their story ids. */
public fun Meta.registered(
    title: TitlePath,
    tags: List<String> = emptyList(),
    ignored: Set<String>,
): List<RegisteredStory> =
    stories.mapNotNull { story ->
        if (story.name in ignored) return@mapNotNull null
        RegisteredStory(title, story, decorators + story.decorators, (tags + story.tags).distinct())
    }
