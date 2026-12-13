package io.github.uilens.kmp.gradle

import io.github.uilens.kmp.core.ArgSpec
import io.github.uilens.kmp.core.ArgType
import io.github.uilens.kmp.core.StoryEntry
import io.github.uilens.kmp.core.StoryIndex
import io.github.uilens.kmp.core.TitlePath
import org.gradle.testkit.runner.TaskOutcome
import java.util.zip.ZipFile
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UILensPluginTest : FixtureTest() {
    @Test
    fun theIndexIsWrittenOnceAndTheSecondRunReusesTheConfiguration() {
        projectWithStories()

        val first = runner("uilensIndex").build()

        assertEquals(TaskOutcome.SUCCESS, first.outcome("uilensIndex"))
        assertEquals(
            listOf(
                StoryEntry(
                    TitlePath.parse("Acme/Badge"),
                    "Default",
                    tags = listOf("ds"),
                    args = listOf(ArgSpec("label", ArgType.Text), ArgSpec("count", ArgType.Integer)),
                ),
            ),
            StoryIndex.decode(project.resolve("build/uilens/index.json").readText()).stories,
        )

        val second = runner("uilensIndex").build()

        assertContains(second.output, "Reusing configuration cache.")
        assertEquals(TaskOutcome.UP_TO_DATE, second.outcome("uilensIndex"))
    }

    @Test
    fun theArtifactOfTheProjectHasNoStories() {
        projectWithStories()

        runner("jvmJar").build()

        val jar =
            project
                .resolve("build/libs")
                .listFiles()
                .orEmpty()
                .single { it.name.endsWith(".jar") }
        val entries =
            ZipFile(jar).use { zip ->
                zip
                    .entries()
                    .asSequence()
                    .map { it.name }
                    .toList()
            }
        assertContains(entries, "acme/BadgeKt.class")
        assertTrue(entries.none { "Stories" in it || "uilens" in it.lowercase() }, entries.toString())
    }

    @Test
    fun theRegistryAndTheIndexFileCanBeNamed() {
        projectWithStories()
        project.resolve("build.gradle.kts").appendText(
            """
            uilens {
                registry.set("acme.catalog.AcmeStories")
                indexFile.set(layout.buildDirectory.file("stories.json"))
            }
            """.trimIndent(),
        )

        runner("uilensIndex").build()

        assertEquals(1, StoryIndex.decode(project.resolve("build/stories.json").readText()).stories.size)
        assertTrue(project.resolve("build/generated/ksp/jvm/jvmStories/kotlin/acme/catalog/AcmeStories.kt").isFile)
    }

    @Test
    fun theProjectKeepsTheDefaultHierarchyAndTheStoriesGetOne() {
        projectWithStories()
        file("gradle.properties", "kotlin.native.ignoreDisabledTargets=true")
        project.resolve("build.gradle.kts").appendText(
            """
            kotlin {
                iosArm64()
                iosSimulatorArm64()
            }

            tasks.register("sourceSets") {
                val names = kotlin.sourceSets.names.sorted()
                doLast { println("source sets: " + names) }
            }
            """.trimIndent(),
        )

        val result = runner("sourceSets").build()

        val names =
            result.output
                .lineSequence()
                .single { it.startsWith("source sets: ") }
                .removePrefix("source sets: [")
                .removeSuffix("]")
                .split(", ")
        assertTrue(names.containsAll(listOf("commonMain", "iosMain", "commonStories", "iosStories", "jvmStories")), names.toString())
        assertFalse("Hierarchy Template Not Applied" in result.output, result.output)
    }

    @Test
    fun aProjectWithoutKotlinMultiplatformIsToldSo() {
        settings()
        file("build.gradle.kts", """plugins { id("io.github.uilens.kmp") }""")

        val result = runner("help").buildAndFail()

        assertContains(
            result.output,
            "UILens KMP needs the Kotlin Multiplatform plugin: apply org.jetbrains.kotlin.multiplatform in :.",
        )
    }
}
