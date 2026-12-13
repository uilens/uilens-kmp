package io.github.uilens.kmp.manager

import io.github.uilens.kmp.core.StoryEntry
import io.github.uilens.kmp.core.StoryId
import io.github.uilens.kmp.core.StoryIndex

/** What the sidebar is narrowed to: the words typed into the search field and the picked tags. */
internal data class CatalogFilter(
    val query: String = "",
    val tags: Set<String> = emptySet(),
) {
    private val words = query.lowercase().split(' ', '\t', '\n').filter { it.isNotEmpty() }

    /**
     * Every word has to be found in the story's title, its name or one of its tags. Of the
     * picked tags one is enough: picking a second tag widens the list, as adding a filter chip
     * does elsewhere.
     */
    fun matches(story: StoryEntry): Boolean {
        val tagged = tags.isEmpty() || story.tags.any { it in tags }
        val texts = (story.tags + story.title.toString() + story.name).map { it.lowercase() }
        return tagged && words.all { word -> texts.any { word in it } }
    }
}

/** One line of the sidebar. [key] names it among the lines, and in tests. */
internal sealed interface CatalogRow {
    val key: String
    val depth: Int
}

/** A segment of a title path. The last one is the component; the ones before it are its groups. */
internal data class GroupRow(
    val path: List<String>,
    override val depth: Int,
    val expanded: Boolean,
    /** How many stories under it pass the filter, counted whether it is expanded or not. */
    val stories: Int,
) : CatalogRow {
    val name: String get() = path.last()
    override val key: String get() = groupKey(path)
}

internal data class StoryRow(
    val story: StoryEntry,
    override val depth: Int,
) : CatalogRow {
    override val key: String get() = storyKey(story.id)
}

internal fun groupKey(path: List<String>): String = "group:" + path.joinToString("/")

internal fun storyKey(id: StoryId): String = "story:$id"

/** Every tag of the index, for the filter. */
internal fun StoryIndex.tags(): List<String> = stories.flatMap { it.tags }.distinct().sorted()

/**
 * The lines of the sidebar: the stories that pass [filter] under the segments of their titles,
 * in the order of the index. A group in [collapsed] is listed without what is under it.
 */
internal fun catalogRows(
    index: StoryIndex,
    filter: CatalogFilter,
    collapsed: Set<List<String>>,
): List<CatalogRow> {
    val root = Branch(emptyList())
    index.stories.filter(filter::matches).forEach(root::add)
    return buildList { root.rows(collapsed, this) }
}

private sealed interface Node

private class Leaf(
    val story: StoryEntry,
) : Node

private class Branch(
    val path: List<String>,
) : Node {
    private val children = mutableListOf<Node>()
    private val branches = mutableMapOf<String, Branch>()
    private var stories = 0

    fun add(story: StoryEntry) {
        stories++
        val segments = story.title.segments
        if (path.size == segments.size) {
            children += Leaf(story)
        } else {
            branches.getOrPut(segments[path.size]) { Branch(segments.take(path.size + 1)).also { children += it } }.add(story)
        }
    }

    fun rows(
        collapsed: Set<List<String>>,
        into: MutableList<CatalogRow>,
    ) {
        for (child in children) {
            when (child) {
                is Leaf -> {
                    into += StoryRow(child.story, path.size)
                }

                is Branch -> {
                    val expanded = child.path !in collapsed
                    into += GroupRow(child.path, path.size, expanded, child.stories)
                    if (expanded) child.rows(collapsed, into)
                }
            }
        }
    }
}
