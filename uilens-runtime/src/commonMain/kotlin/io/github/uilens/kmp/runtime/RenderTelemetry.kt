package io.github.uilens.kmp.runtime

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import io.github.uilens.kmp.core.StoryId
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * How long the stories of a host take to show a changed arg.
 *
 * A measurement starts when an arg of a story on show is given a value, and ends when the host has
 * drawn that story again: one recomposition, layout and drawing of the story. It leaves out what
 * the platform does with the drawing afterwards, on a thread of its own or on the GPU.
 *
 * The samples are Compose state, so a status line that reads [samples] follows them. Only the
 * last [capacity] are kept.
 */
@Stable
public class RenderTelemetry internal constructor(
    public val capacity: Int,
    private val clock: TimeSource,
) {
    private val measured = mutableStateListOf<RenderSample>()

    // The host's draw hook reads this. A change then brings the hook back in the next frame even
    // when the story draws into a layer of its own and the host has nothing new to draw.
    private var changes by mutableIntStateOf(0)

    // Not Compose state: the draw hook writes these, and state written while drawing that the
    // drawing also reads would ask for one more frame after each sample.
    private val waiting = mutableMapOf<StoryId, Change>()
    private val shown = mutableMapOf<StoryId, Int>()

    init {
        require(capacity > 0) { "Render telemetry keeps at least one sample, not $capacity" }
    }

    /** The samples of every story, oldest first. */
    public val samples: List<RenderSample> get() = measured

    /** The samples of [story], oldest first. */
    public fun of(story: StoryId): List<RenderSample> = measured.filter { it.story == story }

    public fun clear() {
        measured.clear()
    }

    /** A host started to show [story]. Two hosts can show one story. */
    internal fun show(story: StoryId) {
        shown[story] = (shown[story] ?: 0) + 1
    }

    internal fun hide(story: StoryId) {
        val left = (shown[story] ?: 0) - 1
        if (left > 0) {
            shown[story] = left
        } else {
            shown.remove(story)
            waiting.remove(story)
        }
    }

    /**
     * @param arg the arg that was given a value, or null when all of them were reset at once.
     */
    internal fun changed(
        story: StoryId,
        arg: String?,
    ) {
        // Nobody draws a story that is not on show, and the time until someone opens it is not
        // the time it takes to render.
        if (story !in shown) return
        // One frame shows every change made since the frame before, and the first of them has
        // waited longest.
        if (story !in waiting) waiting[story] = Change(arg, clock.markNow())
        changes++
    }

    /** The host has drawn [story] with everything that changed so far. */
    internal fun drawn(story: StoryId) {
        if (changes == 0) return
        val change = waiting.remove(story) ?: return
        if (measured.size == capacity) measured.removeAt(0)
        measured += RenderSample(story, change.arg, change.since.elapsedNow())
    }

    private class Change(
        val arg: String?,
        val since: TimeMark,
    )

    public companion object {
        public const val DEFAULT_CAPACITY: Int = 200

        /** What a changed arg may take to show and still feel immediate to the person who changed it. */
        public val BUDGET: Duration = 100.milliseconds
    }
}

/**
 * One measurement of [RenderTelemetry].
 *
 * @param arg the arg that changed, or null when every arg of the story was reset at once.
 */
public data class RenderSample(
    val story: StoryId,
    val arg: String?,
    val time: Duration,
)

/** The time in the middle of the samples, the later of two when their number is even; null when there are none. */
public fun Iterable<RenderSample>.medianTime(): Duration? = map { it.time }.sorted().let { it.getOrNull(it.size / 2) }
