package io.github.uilens.kmp.runtime

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.Stable
import androidx.compose.runtime.currentCompositionLocalContext
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import io.github.uilens.kmp.core.StoryId
import io.github.uilens.kmp.core.StoryIndex
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.time.TimeSource

/**
 * What a host keeps between the stories it shows: the running instance of each story, so that
 * arg values survive while another story is on screen, the log of the actions they report, and
 * the time they take to show a changed arg.
 */
@Stable
public class StoryHostState internal constructor(
    public val registry: StoryRegistry,
    actionCapacity: Int,
    clock: TimeSource,
) {
    public constructor(
        registry: StoryRegistry,
        actionCapacity: Int = ActionLog.DEFAULT_CAPACITY,
    ) : this(registry, actionCapacity, TimeSource.Monotonic)

    public val actions: ActionLog = ActionLog(actionCapacity)

    public val telemetry: RenderTelemetry = RenderTelemetry(RenderTelemetry.DEFAULT_CAPACITY, clock)

    private val instances = mutableMapOf<StoryId, StoryInstance>()

    // Never started: dry runs only need a context to hang their compositions from.
    private val detached = Recomposer(EmptyCoroutineContext)

    /** The running instance of the story [id], or null when the registry has no such story. */
    public fun instance(id: StoryId): StoryInstance? {
        val registered = registry[id] ?: return null
        return instances.getOrPut(id) {
            StoryInstance(
                registered.story,
                onAction = { call -> actions.record(id, call) },
                onArgChange = { arg -> telemetry.changed(id, arg) },
            )
        }
    }

    /**
     * The index of the registry with the args of every story this host has composed. A story it
     * has not shown yet is listed without args: a story declares them while it composes.
     */
    public fun index(): StoryIndex =
        StoryIndex(
            registry.stories.map { story ->
                story.entry(
                    instances[story.id]
                        ?.args
                        ?.all
                        .orEmpty()
                        .map { it.spec },
                )
            },
        )

    internal fun failureOf(content: @Composable () -> Unit): Throwable? = failureOf(detached, content)
}

@Composable
public fun rememberStoryHostState(registry: StoryRegistry): StoryHostState = remember(registry) { StoryHostState(registry) }

/** A story that could not be shown, and why. */
public class StoryFailure(
    public val story: StoryId,
    public val cause: Throwable,
)

/**
 * Shows the story [id] of the state's registry with its current arg values, inside its
 * decorators: those of the stories object first, then the story's own, outermost first.
 *
 * A story that throws an exception or fails an assertion while it composes is replaced by [failed]
 * and the rest of the UI goes on.
 * The story is tried again when one of its args changes. What this does not catch: an exception
 * thrown later, when the story recomposes on state of its own, lays out, draws, or handles an
 * event, and one thrown by content that composes during layout, such as the items of a lazy list.
 *
 * @param failed shown in place of a story that threw, or of an [id] the registry does not have.
 */
@Composable
public fun StoryHost(
    state: StoryHostState,
    id: StoryId,
    modifier: Modifier = Modifier,
    failed: @Composable (StoryFailure) -> Unit = { StoryFailureMessage(it) },
) {
    val registered = state.registry[id]
    val instance = state.instance(id)
    val telemetry = state.telemetry
    DisposableEffect(telemetry, id) {
        telemetry.show(id)
        onDispose { telemetry.hide(id) }
    }
    // After the content: this is where a changed arg has been drawn.
    val measured =
        modifier.drawWithContent {
            drawContent()
            telemetry.drawn(id)
        }
    Box(measured) {
        if (registered == null || instance == null) {
            failed(StoryFailure(id, NoSuchElementException("No story with the id \"$id\"")))
        } else {
            key(instance) {
                val content: @Composable () -> Unit = { Decorated(registered.decorators, 0) { instance.Content() } }
                val locals = currentCompositionLocalContext
                // The version is read here, above the story, so that after an arg change this
                // runs before the story recomposes and can take a failing story out first.
                val failure =
                    remember(instance.args.version) {
                        state.failureOf { CompositionLocalProvider(locals, content) }
                    }
                if (failure == null) content() else failed(StoryFailure(id, failure))
            }
        }
    }
}

@Composable
private fun Decorated(
    decorators: List<Decorator>,
    index: Int,
    content: @Composable () -> Unit,
) {
    if (index == decorators.size) {
        content()
    } else {
        decorators[index].Decorate { Decorated(decorators, index + 1, content) }
    }
}

/** The plain message a host shows for a failed story when it is given nothing else to show. */
@Composable
public fun StoryFailureMessage(
    failure: StoryFailure,
    modifier: Modifier = Modifier,
) {
    val cause = failure.cause
    val reason = cause.message?.takeIf { it.isNotBlank() } ?: (cause::class.simpleName ?: "an error")
    BasicText(
        "Story \"${failure.story}\" failed: $reason",
        modifier.padding(FailurePadding),
        TextStyle(color = FailureColor),
    )
}

private val FailurePadding = 16.dp
private val FailureColor = Color(0xFFB3261E)
