package io.github.uilens.kmp.gradle

import io.github.uilens.kmp.core.StoryIndex
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.Assumptions.assumeTrue
import java.io.StringWriter
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.fail
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * UILens KMP from one end to the other: a project gets the plugin the way a user's project does, and
 * what `uilensRun` starts is the real application, in a process of its own. The application
 * opens a window, so these tests need a display.
 */
class EndToEndTest : FixtureTest(published = true) {
    @Test
    fun aProjectThatAppliesThePluginBuildsWritesItsIndexAndOpensItsStories() {
        projectWithStories()
        stories(says = "hello", "Default", "Urgent")
        // Makes the application show every story and exit, with nobody at the window.
        project.resolve("build.gradle.kts").appendText(
            """tasks.withType<JavaExec>().configureEach { systemProperty("uilens.walk", "true") }""" + "\n",
        )

        val result = runner("build", "uilensIndex", "uilensRun", "-Puilens.hotReload=false").build()

        assertEquals(TaskOutcome.SUCCESS, result.outcome("uilensIndex"))
        assertEquals(
            listOf("acme/live--default", "acme/live--urgent"),
            StoryIndex.decode(project.resolve("build/uilens/index.json").readText()).stories.map { it.id.value },
        )
        assertEquals(TaskOutcome.SUCCESS, result.outcome("uilensRunPlain"))
        assertContains(result.output, "UILens KMP: acme/live--default drawn in ")
        assertContains(result.output, "UILens KMP: acme/live--urgent drawn in ")
        assertContains(result.output, "UILens KMP: walked 2 stories, 0 not drawn")
        // The application was left on the last story, and the next run opens there.
        assertContains(project.resolve("build/uilens/manager.json").readText(), "acme/live--urgent")
    }

    @Test
    fun anEditedStoryShowsInTheApplicationThatIsAlreadyRunning() {
        val runtime = System.getProperty("uilens.jbr")
        // On a developer's machine the runtime may be missing. In CI a skip would go unseen, so there it is a failure.
        assumeTrue(runtime != null || System.getenv("CI") != null, NO_RUNTIME)
        checkNotNull(runtime) { NO_RUNTIME }
        projectWithStories()
        stories(says = "one", "Default")
        // Compose Hot Reload builds the edit with the wrapper script of the build it runs in.
        val wrapper = project.resolve("gradlew")
        wrapper.writeText("#!/bin/sh\nexec \"${System.getProperty("uilens.wrapper")}\" \"\$@\"\n")
        wrapper.setExecutable(true)

        val output = StringWriter()
        val run =
            runner(
                "uilensRun",
                "-Pcompose.reload.jbr.binary=$runtime/bin/java",
                // The tools are what builds an edit, so they stay on, only without their own window.
                "-Pcompose.reload.devToolsHeadless=true",
                "-Pcompose.reload.logStdout=true",
            ).forwardStdOutput(output)
                .forwardStdError(output)
        // Ends when the application does, so it runs next to the test, which stops the application.
        val build = thread { runCatching { run.run() } }
        var application: Long? = null
        try {
            application = output.await(Regex("""uilens-e2e Default says one in (\d+)"""), START).groupValues[1].toLong()
            stories(says = "two", "Default")
            // The same process, and the story does what its file says now.
            output.await(Regex("""uilens-e2e Default says two in $application\b"""), RELOAD)
        } finally {
            application?.let(::stop)
            build.join(STOP.inWholeMilliseconds)
        }
    }

    /**
     * Stories in the JVM source set, which print their name, what they were written to say and
     * the process they run in when they are composed: what the test reads to know which code the
     * application has.
     */
    private fun stories(
        says: String,
        vararg names: String,
    ) {
        val stories =
            names.joinToString("\n") { name ->
                """
    val $name by story {
        println("uilens-e2e $name says $says in " + ProcessHandle.current().pid())
        Badge("$name", 1)
    }"""
            }
        project.resolve("src/commonStories").deleteRecursively()
        file(
            "src/jvmStories/kotlin/acme/LiveStories.kt",
            """
package acme

import io.github.uilens.kmp.annotations.UILensStories
import io.github.uilens.kmp.runtime.Meta

@UILensStories(title = "Acme/Live")
object LiveStories : Meta() {$stories
}
""",
        )
    }

    private fun StringWriter.await(
        line: Regex,
        patience: Duration,
    ): MatchResult {
        val start = TimeSource.Monotonic.markNow()
        while (start.elapsedNow() < patience) {
            line.find(toString())?.let { return it }
            Thread.sleep(POLL.inWholeMilliseconds)
        }
        fail("Nothing like \"$line\" in $patience. The build said:\n$this")
    }

    /** Ends the application and what it started: Compose Hot Reload keeps a build going next to it. */
    private fun stop(application: Long) {
        val process = ProcessHandle.of(application).orElse(null) ?: return
        val family = process.descendants().toList() + process
        family.forEach { it.destroy() }
        for (member in family) {
            runCatching { member.onExit().get(STOP.inWholeSeconds, TimeUnit.SECONDS) }.onFailure { member.destroyForcibly() }
        }
    }

    private companion object {
        // The first build of a project resolves the plugins and compiles: minutes on a cold machine.
        val START = 15.minutes
        val RELOAD = 5.minutes
        val STOP = 30.seconds
        val POLL = 200.milliseconds
        const val NO_RUNTIME = "No JetBrains Runtime: give the home of one in the Gradle property uilens.jbr or in UILENS_JBR"
    }
}
