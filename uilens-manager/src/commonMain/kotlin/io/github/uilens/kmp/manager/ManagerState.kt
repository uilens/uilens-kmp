package io.github.uilens.kmp.manager

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.uilens.kmp.core.StoryEntry
import io.github.uilens.kmp.core.StoryId
import io.github.uilens.kmp.core.StoryIndex

/**
 * What the manager shows of [index]: the story that is picked, the groups that are folded,
 * what the sidebar is narrowed to and how the canvas shows each story. The pick, the folded
 * groups, the tags and the canvas settings are written to [store] as they change and read back
 * by the next run; the search text is not kept.
 *
 * @param warn told when the stored state cannot be used. The manager then starts without it.
 */
@Stable
public class ManagerState(
    public val index: StoryIndex,
    private val store: ManagerStore = ManagerStore.None,
    private val warn: (String) -> Unit = {},
) {
    internal val search = TextFieldState()
    internal val allTags: List<String> = index.tags()

    private val restored = store.restore(warn)

    internal var tags: Set<String> by mutableStateOf(restored.tags.filter { it in allTags }.toSet())
        private set

    internal var collapsed: Set<List<String>> by mutableStateOf(restored.collapsed.toSet())
        private set

    /** How the canvas shows each story. Settings of a story the project no longer has are dropped. */
    internal val canvas: CanvasState =
        CanvasState(restored.canvas.filterKeys { story(it) != null }.mapValues { it.value.usable() }) { save() }

    /**
     * The story on show: the one picked in the last run when the project still has it, else the
     * first one. Null only when the project has no stories.
     */
    public var selected: StoryId? by mutableStateOf((story(restored.selected) ?: index.stories.firstOrNull())?.id)
        private set

    /** Where the arrow keys are in the sidebar: the key of a row. */
    internal var highlighted: String? by mutableStateOf(selected?.let { storyKey(it) })
        private set

    internal val rows: List<CatalogRow> by derivedStateOf {
        catalogRows(index, CatalogFilter(search.text.toString(), tags), collapsed)
    }

    internal val selectedStory: StoryEntry? get() = story(selected)

    /** Shows the story [id] and unfolds the groups it is under. An id the index does not have is ignored. */
    public fun select(id: StoryId) {
        val story = story(id) ?: return
        val above =
            story.title.segments.indices
                .map { story.title.segments.take(it + 1) }
        selected = id
        highlighted = storyKey(id)
        collapsed = collapsed - above.toSet()
        save()
    }

    internal fun toggle(path: List<String>) {
        collapsed = if (path in collapsed) collapsed.minusElement(path) else collapsed.plusElement(path)
        highlighted = groupKey(path)
        save()
    }

    internal fun toggleTag(tag: String) {
        tags = if (tag in tags) tags - tag else tags + tag
        save()
    }

    /** Moves the highlight [by] rows, stopping at the ends. From nowhere it goes to the nearest end. */
    internal fun move(by: Int) {
        if (rows.isEmpty()) return
        val at = rows.indexOfFirst { it.key == highlighted }
        val next = if (at < 0 && by < 0) rows.lastIndex else (at + by).coerceIn(0, rows.lastIndex)
        highlighted = rows[next].key
    }

    /** What Enter does: shows the highlighted story or folds the highlighted group. */
    internal fun activate() {
        // The highlight can be on a row the filter has taken away; Enter then takes the first match.
        when (val row = highlightedRow() ?: rows.firstOrNull { it is StoryRow }) {
            is StoryRow -> select(row.story.id)
            is GroupRow -> toggle(row.path)
            null -> Unit
        }
    }

    /** What the left and right arrows do: fold or unfold a group; left on a story goes to its component. */
    internal fun fold(open: Boolean) {
        when (val row = highlightedRow()) {
            is GroupRow -> if (row.expanded != open) toggle(row.path)
            is StoryRow -> if (!open) highlighted = groupKey(row.story.title.segments)
            null -> Unit
        }
    }

    /** Called as the search text changes, so that Enter takes the best match without a key press before it. */
    internal fun highlightFirstMatch() {
        highlighted = rows.firstOrNull { it is StoryRow }?.key ?: highlighted
    }

    private fun highlightedRow(): CatalogRow? = rows.firstOrNull { it.key == highlighted }

    private fun story(id: StoryId?): StoryEntry? = index.stories.firstOrNull { it.id == id }

    private fun save() {
        store.keep(ManagerSnapshot(selected, collapsed.toList(), tags.toList(), canvas.kept))
    }
}
