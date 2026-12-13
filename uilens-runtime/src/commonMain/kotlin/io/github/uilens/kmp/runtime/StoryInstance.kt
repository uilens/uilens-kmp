package io.github.uilens.kmp.runtime

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable

/**
 * A story on screen: the story plus the current values of its args.
 *
 * Two instances of one story do not share arg values, so a catalog can show a story twice with
 * different args.
 *
 * @param onAction receives every call of a callback the story made with [StoryScope.action].
 */
@Stable
public class StoryInstance internal constructor(
    public val story: Story,
    onAction: (ActionCall) -> Unit,
    onArgChange: (String?) -> Unit,
) {
    public constructor(story: Story, onAction: (ActionCall) -> Unit = {}) : this(story, onAction, {})

    /** The args the story has declared so far. It is empty until the story has composed once. */
    public val args: ArgsState = ArgsState(onArgChange)

    private val scope = StoryScope(args, onAction)

    /** The story's own content with its current arg values, without any decorator. */
    @Composable
    public fun Content() {
        story.content.invoke(scope)
    }
}

/** One call of a callback made with [StoryScope.action]. */
public data class ActionCall(
    val name: String,
    val arguments: List<Any?> = emptyList(),
)
