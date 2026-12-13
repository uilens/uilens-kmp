package io.github.uilens.kmp.runtime

import androidx.compose.runtime.Composable
import io.github.uilens.kmp.core.StoryState
import io.github.uilens.kmp.core.Viewport
import kotlin.properties.ReadOnlyProperty
import kotlin.reflect.KProperty

/** Wraps a story in what it needs around it: a theme, fake dependencies, padding. */
public fun interface Decorator {
    @Composable
    public fun Decorate(content: @Composable () -> Unit)
}

/**
 * The base of a stories object. It holds what the stories of one file share and collects the
 * stories declared in it:
 *
 * ```
 * object PrimaryButtonStories : Meta(decorators = listOf(AcmeTheme)) {
 *     val Default by story {
 *         val text by arg("Continue")
 *         PrimaryButton(text, onClick = action("onClick"))
 *     }
 * }
 * ```
 *
 * @param decorators wrap every story of the object, outermost first.
 * @param viewport the screen every story of the object is laid out on, unless a story names its own.
 */
public abstract class Meta(
    public val decorators: List<Decorator> = emptyList(),
    public val viewport: Viewport? = null,
) {
    private val declared = mutableListOf<Story>()

    /** The stories of this object, in the order they are declared. */
    public val stories: List<Story> get() = declared.toList()

    /**
     * Declares a story; the property it is delegated to gives the story its name.
     *
     * @param state which state of the component the story shows.
     * @param decorators wrap this story only, inside the object's own decorators.
     * @param tags added to the tags of the object.
     * @param viewport the screen the story is laid out on, for a whole screen; by default the
     * object's [Meta.viewport], and with neither the story takes the room the catalog gives it.
     */
    protected fun story(
        state: StoryState = StoryState.Default,
        decorators: List<Decorator> = emptyList(),
        tags: List<String> = emptyList(),
        viewport: Viewport? = this.viewport,
        content: @Composable StoryScope.() -> Unit,
    ): StoryDeclaration = StoryDeclaration(state, decorators, tags, viewport, content)

    /** A story that has no name yet; delegating a property to it names and registers it. */
    public inner class StoryDeclaration internal constructor(
        private val state: StoryState,
        private val decorators: List<Decorator>,
        private val tags: List<String>,
        private val viewport: Viewport?,
        private val content: @Composable StoryScope.() -> Unit,
    ) {
        public operator fun provideDelegate(
            thisRef: Meta,
            property: KProperty<*>,
        ): ReadOnlyProperty<Meta, Story> {
            val story = Story(property.name, state, decorators, tags, viewport, content)
            declared += story
            return ReadOnlyProperty { _, _ -> story }
        }
    }
}

/** One declared story: what the catalog needs to list it, and the content that renders it. */
public class Story internal constructor(
    public val name: String,
    public val state: StoryState,
    public val decorators: List<Decorator>,
    public val tags: List<String>,
    public val viewport: Viewport?,
    internal val content: @Composable StoryScope.() -> Unit,
) {
    override fun toString(): String = "Story($name)"
}
