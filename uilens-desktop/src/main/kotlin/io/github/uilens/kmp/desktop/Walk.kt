package io.github.uilens.kmp.desktop

import androidx.compose.runtime.withFrameNanos
import io.github.uilens.kmp.core.StoryId
import io.github.uilens.kmp.manager.ManagerState
import io.github.uilens.kmp.runtime.StoryHostState
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** The system property that makes the application walk through its stories and exit. */
internal const val WALK_PROPERTY = "uilens.walk"

/**
 * Shows every story in turn and waits until each has been drawn: the check, with nobody at the
 * window, that the application works from its start to a story on the screen.
 *
 * A story counts as drawn when the telemetry of [host] has timed it. That takes an arg change,
 * and the walk makes the one a click on "Reset all" makes. A story that fails to compose is
 * drawn too, as its message: finding those is the job of the index.
 *
 * @param patience how long one story may take.
 * @return false when a story was not drawn.
 */
internal suspend fun walk(
    state: ManagerState,
    host: StoryHostState,
    patience: Duration = Patience,
    report: (String) -> Unit,
): Boolean {
    val stories = state.index.stories.map { it.id }
    val drawn =
        stories.count { story ->
            state.select(story)
            val time = withTimeoutOrNull(patience) { host.timeToDraw(story) }
            report(if (time == null) "UILens KMP: $story was not drawn" else "UILens KMP: $story drawn in $time")
            time != null
        }
    report("UILens KMP: walked ${stories.size} stories, ${stories.size - drawn} not drawn")
    return drawn == stories.size
}

/** The time the story on show took to be drawn again, or null for a story the host does not have. */
private suspend fun StoryHostState.timeToDraw(story: StoryId): Duration? {
    val args = instance(story)?.args ?: return null
    telemetry.clear()
    while (true) {
        telemetry.of(story).lastOrNull()?.let { return it.time }
        // Asked again on every frame: a change is timed only once the story is on show, and
        // nothing says when that is.
        args.resetAll()
        withFrameNanos { }
    }
}

private val Patience = 10.seconds
