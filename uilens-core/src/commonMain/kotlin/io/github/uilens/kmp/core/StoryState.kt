package io.github.uilens.kmp.core

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline

/**
 * Which state of a component a story shows. The catalog marks the well-known ones; a project
 * may add its own with [custom].
 */
@Serializable
@JvmInline
public value class StoryState private constructor(
    public val name: String,
) {
    init {
        require(name == slug(name)) { "A state name is lower-case words joined by '-': \"$name\"" }
    }

    /** False for the four states UILens KMP knows. */
    public val isCustom: Boolean get() = this !in wellKnown

    override fun toString(): String = name

    public companion object {
        public val Default: StoryState = StoryState("default")
        public val Loading: StoryState = StoryState("loading")
        public val Empty: StoryState = StoryState("empty")
        public val Error: StoryState = StoryState("error")

        private val wellKnown = setOf(Default, Loading, Empty, Error)

        /** A project's own state, such as `offline`. */
        public fun custom(name: String): StoryState = StoryState(name)
    }
}
