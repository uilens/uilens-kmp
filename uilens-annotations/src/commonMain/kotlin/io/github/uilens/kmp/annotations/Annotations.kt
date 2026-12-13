package io.github.uilens.kmp.annotations

/**
 * Marks a stories object, so that UILens KMP lists its stories in the catalog.
 *
 * Each listed story property needs at least one letter or digit for its catalog id.
 *
 * @param title where the object sits in the catalog: groups and then the component, separated by
 * `/`, as in `Design System/Buttons/PrimaryButton`.
 * @param tags the tags every story of the object carries. Blank tags are rejected at build time.
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
public annotation class UILensStories(
    val title: String,
    val tags: Array<String> = [],
)

/** Excludes a stories object or a single story before UILens KMP derives catalog ids. */
@Target(AnnotationTarget.CLASS, AnnotationTarget.PROPERTY)
@Retention(AnnotationRetention.BINARY)
public annotation class UILensIgnore
