package io.github.uilens.kmp.desktop

import io.github.uilens.kmp.runtime.StoryRegistry

/**
 * The registry UILens KMP generated for a project, found by the name of its object.
 *
 * The desktop tools are started with the project's classes on the class path and learn the name
 * from the Gradle plugin, so they cannot refer to the object in code.
 */
internal fun loadRegistry(name: String): StoryRegistry {
    val type =
        try {
            Class.forName(name)
        } catch (missing: ClassNotFoundException) {
            throw IllegalArgumentException(
                "No story registry \"$name\" on the class path. UILens KMP generates it when the project has " +
                    "an object annotated with @UILensStories.",
                missing,
            )
        }
    val instance = type.fields.firstOrNull { it.name == "INSTANCE" }?.get(null)
    return instance as? StoryRegistry
        ?: throw IllegalArgumentException("\"$name\" is not an object that implements StoryRegistry.")
}
