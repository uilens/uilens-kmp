package io.github.uilens.kmp.runtime

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import io.github.uilens.kmp.core.StoryId

/**
 * The calls stories reported through [StoryScope.action], oldest first.
 *
 * The log is Compose state, so a panel that reads [entries] follows it. It keeps the last
 * [capacity] calls: a story that reports on every frame must not grow it without bound.
 */
@Stable
public class ActionLog(
    public val capacity: Int = DEFAULT_CAPACITY,
) {
    private val logged = mutableStateListOf<LoggedAction>()
    private var recorded = 0L

    init {
        require(capacity > 0) { "An action log keeps at least one call, not $capacity" }
    }

    public val entries: List<LoggedAction> get() = logged

    public fun record(
        story: StoryId,
        call: ActionCall,
    ) {
        if (logged.size == capacity) logged.removeAt(0)
        recorded += 1
        logged += LoggedAction(recorded, story, call)
    }

    /** Empties the log. Numbering goes on, so a later call is never mistaken for an earlier one. */
    public fun clear() {
        logged.clear()
    }

    /** Drops the calls of [story] and keeps those of the other stories. Numbering goes on here too. */
    public fun clear(story: StoryId) {
        logged.removeAll { it.story == story }
    }

    public companion object {
        public const val DEFAULT_CAPACITY: Int = 200
    }
}

/**
 * One logged call.
 *
 * @param sequence counts the calls of the log from 1 and keeps counting past the calls the log
 * has dropped, so a gap at the start shows that something was dropped.
 */
public data class LoggedAction(
    val sequence: Long,
    val story: StoryId,
    val call: ActionCall,
)
