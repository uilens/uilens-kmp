package io.github.uilens.kmp.manager

import io.github.uilens.kmp.core.StoryId
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Where the manager keeps what it has to remember from one run to the next. It is one text,
 * written whole each time; the host decides where it goes: a file on desktop, the browser's
 * storage on the web.
 */
public interface ManagerStore {
    /** The text of the last [save]; null when there is none, or when it cannot be read. */
    public fun load(): String?

    public fun save(text: String)

    public companion object {
        /** Remembers nothing. */
        public val None: ManagerStore =
            object : ManagerStore {
                override fun load(): String? = null

                override fun save(text: String) = Unit
            }
    }
}

/** What a [ManagerStore] holds. Every field has a default, so a text of an older build still reads. */
@Serializable
internal data class ManagerSnapshot(
    val selected: StoryId? = null,
    val collapsed: List<List<String>> = emptyList(),
    val tags: List<String> = emptyList(),
    val canvas: Map<StoryId, CanvasSettings> = emptyMap(),
)

// A newer build may have written fields this one does not know.
private val json = Json { ignoreUnknownKeys = true }

/**
 * What the last run kept, or nothing when it kept nothing or the text cannot be used. [warn] is
 * told about the second case: losing a selection is better than not starting.
 */
internal fun ManagerStore.restore(warn: (String) -> Unit): ManagerSnapshot {
    val text = load() ?: return ManagerSnapshot()
    return try {
        json.decodeFromString(ManagerSnapshot.serializer(), text)
    } catch (unreadable: IllegalArgumentException) {
        warn("The saved state of the manager cannot be read and is ignored: ${unreadable.message}")
        ManagerSnapshot()
    }
}

internal fun ManagerStore.keep(snapshot: ManagerSnapshot) {
    save(json.encodeToString(ManagerSnapshot.serializer(), snapshot))
}
