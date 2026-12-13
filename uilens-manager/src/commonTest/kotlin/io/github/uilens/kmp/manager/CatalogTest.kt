package io.github.uilens.kmp.manager

import io.github.uilens.kmp.core.StoryEntry
import io.github.uilens.kmp.core.StoryIndex
import io.github.uilens.kmp.core.StoryState
import io.github.uilens.kmp.core.TitlePath
import kotlin.test.Test
import kotlin.test.assertEquals

internal fun entry(
    title: String,
    name: String,
    tags: List<String> = emptyList(),
    state: StoryState = StoryState.Default,
): StoryEntry = StoryEntry(TitlePath.parse(title), name, tags, state)

internal val Index =
    StoryIndex(
        listOf(
            entry("Kit/Button", "Default", listOf("component")),
            entry("Kit/Button", "Loading", listOf("component"), StoryState.Loading),
            entry("Kit/Screens/Inbox", "Default", listOf("screen", "mail")),
            entry("Badge", "Default"),
        ),
    )

/** The rows as text: indented by depth, a group with its fold mark and its count. */
private fun List<CatalogRow>.drawn(): List<String> =
    map { row ->
        "  ".repeat(row.depth) +
            when (row) {
                is GroupRow -> "${if (row.expanded) "v" else ">"} ${row.name} ${row.stories}"
                is StoryRow -> row.story.name
            }
    }

class CatalogTest {
    @Test
    fun storiesAreListedUnderTheSegmentsOfTheirTitles() {
        assertEquals(
            listOf(
                "v Kit 3",
                "  v Button 2",
                "    Default",
                "    Loading",
                "  v Screens 1",
                "    v Inbox 1",
                "      Default",
                "v Badge 1",
                "  Default",
            ),
            catalogRows(Index, CatalogFilter(), emptySet()).drawn(),
        )
    }

    @Test
    fun aCollapsedGroupKeepsItsCountAndHidesWhatIsUnderIt() {
        assertEquals(
            listOf("> Kit 3", "v Badge 1", "  Default"),
            catalogRows(Index, CatalogFilter(), setOf(listOf("Kit"))).drawn(),
        )
        assertEquals(
            listOf("v Kit 3", "  > Button 2", "  v Screens 1", "    v Inbox 1", "      Default", "v Badge 1", "  Default"),
            catalogRows(Index, CatalogFilter(), setOf(listOf("Kit", "Button"))).drawn(),
        )
    }

    @Test
    fun theQueryIsLookedForInTitlesNamesAndTags() {
        fun found(query: String) =
            catalogRows(Index, CatalogFilter(query), emptySet()).filterIsInstance<StoryRow>().map { it.story.id.value }

        assertEquals(listOf("kit/button--default", "kit/button--loading"), found("button"))
        assertEquals(listOf("kit/button--loading"), found("  BUTTON load "))
        assertEquals(listOf("kit/screens/inbox--default"), found("mail"))
        assertEquals(listOf("kit/screens/inbox--default"), found("kit/screens"))
        assertEquals(emptyList(), found("button mail"))
    }

    @Test
    fun aGroupWithNoMatchIsNotListed() {
        assertEquals(
            listOf("v Kit 1", "  v Screens 1", "    v Inbox 1", "      Default"),
            catalogRows(Index, CatalogFilter("inbox"), emptySet()).drawn(),
        )
    }

    @Test
    fun oneOfThePickedTagsIsEnough() {
        fun tagged(vararg tags: String) = catalogRows(Index, CatalogFilter(tags = tags.toSet()), emptySet()).count { it is StoryRow }

        assertEquals(2, tagged("component"))
        assertEquals(3, tagged("component", "screen"))
        assertEquals(1, catalogRows(Index, CatalogFilter("loading", setOf("component", "screen")), emptySet()).count { it is StoryRow })
    }

    @Test
    fun theTagsOfTheIndexAreListedOnceInOrder() {
        assertEquals(listOf("component", "mail", "screen"), Index.tags())
    }
}
