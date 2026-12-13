package io.github.uilens.kmp.core

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline

/**
 * Identifies a story in links, in the index and in golden file names.
 *
 * Derived from the title path and the story's name only, so moving a story inside its file, or
 * reordering the files, does not change it: `design-system/buttons/primary-button--default`.
 */
@Serializable
@JvmInline
public value class StoryId(
    public val value: String,
) {
    init {
        require(value.isNotBlank()) { "A story id must not be blank" }
    }

    override fun toString(): String = value

    public companion object {
        /** The id of the story [storyName] declared under [title]. */
        public fun of(
            title: TitlePath,
            storyName: String,
        ): StoryId = StoryId(title.segments.joinToString("/") { slug(it) } + "--" + slug(storyName))
    }
}

/**
 * Lower-case words joined by `-`. A word ends at anything that is not a letter or a digit, and
 * before a capital that follows a lower-case letter or a digit, so `PrimaryButton` and
 * `Primary button` both give `primary-button`.
 */
internal fun slug(text: String): String {
    val out = StringBuilder()
    var previous = ' '
    for (char in text) {
        val startsWord = char.isUpperCase() && (previous.isLowerCase() || previous.isDigit())
        if (!char.isLetterOrDigit() || startsWord) {
            if (out.isNotEmpty() && out.last() != '-') out.append('-')
        }
        if (char.isLetterOrDigit()) out.append(char.lowercaseChar())
        previous = char
    }
    val result = out.trimEnd('-').toString()
    require(result.isNotEmpty()) { "\"$text\" has no letter or digit to build an id from" }
    return result
}
