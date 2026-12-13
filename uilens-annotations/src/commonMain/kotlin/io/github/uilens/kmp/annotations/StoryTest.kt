package io.github.uilens.kmp.annotations

/**
 * Says which stories a test, or every test of a class, is about, so that the catalog lists it
 * with those stories and can run the tests of the story on show. A test runs the same with or
 * without it.
 *
 * @param stories the ids of the stories, as `design-system/button--default`.
 */
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
public annotation class StoryTest(
    vararg val stories: String,
)
