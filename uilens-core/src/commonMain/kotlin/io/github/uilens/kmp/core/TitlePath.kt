package io.github.uilens.kmp.core

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline

/**
 * Where a component sits in the catalog: its groups, outermost first, then the component itself.
 * `Design System/Buttons/PrimaryButton` has the groups `Design System` and `Buttons`.
 */
@Serializable
@JvmInline
public value class TitlePath(
    public val segments: List<String>,
) {
    init {
        require(segments.isNotEmpty()) { "A title needs at least one segment" }
        // Also proves every segment can be turned into a part of a story id.
        segments.forEach { slug(it) }
        require(segments.all { it == it.trim() && '/' !in it }) {
            "Title segments must be trimmed and must not contain '/': $segments"
        }
    }

    /** The groups the component is filed under, outermost first. */
    public val groups: List<String> get() = segments.dropLast(1)

    /** The component's own name: the last segment. */
    public val component: String get() = segments.last()

    override fun toString(): String = segments.joinToString("/")

    public companion object {
        /** Parses `Group/Subgroup/Component`. Spaces around a segment are dropped. */
        public fun parse(title: String): TitlePath = TitlePath(title.split('/').map { it.trim() })
    }
}
