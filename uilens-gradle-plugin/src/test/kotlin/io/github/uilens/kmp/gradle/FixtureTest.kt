package io.github.uilens.kmp.gradle

import org.gradle.testkit.runner.BuildResult
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * A project that applies the plugin, in a directory of its own, and what the tests do with it.
 *
 * @param published true for a project that gets its plugins as a user's project does: named with
 * their versions and resolved from repositories, UILens KMP from the one the build publishes to.
 * Otherwise the plugins are put on the class path of the build, which is faster.
 */
abstract class FixtureTest(
    private val published: Boolean = false,
) {
    @TempDir
    lateinit var directory: File

    // Gradle does not watch files through a link, and the temporary directory of macOS is one.
    protected val project: File get() = directory.canonicalFile

    protected fun file(
        path: String,
        text: String,
    ) {
        project.resolve(path).apply { parentFile.mkdirs() }.writeText(text.trimIndent() + "\n")
    }

    protected fun runner(vararg arguments: String): GradleRunner =
        GradleRunner
            .create()
            .withProjectDir(project)
            .withArguments(*arguments, "--configuration-cache", "--stacktrace")
            .apply { if (!published) withPluginClasspath() }

    protected fun settings() {
        val repository = File(System.getProperty("uilens.testRepository")).toURI()
        val repositories = """repositories { maven("$repository"); gradlePluginPortal(); mavenCentral(); google() }"""
        val plugins = if (published) "pluginManagement { $repositories }" else ""
        file(
            "settings.gradle.kts",
            """
            $plugins
            dependencyResolutionManagement {
                repositories {
                    maven("$repository")
                    mavenCentral()
                    google()
                }
            }
            rootProject.name = "fixture"
            """,
        )
        file("gradle.properties", "org.gradle.jvmargs=-Xmx2g")
    }

    /**
     * A project as a user writes it: one component, one stories file, and the plugin.
     *
     * @param composePlugin false for a project that takes Compose as libraries alone.
     */
    protected fun projectWithStories(composePlugin: Boolean = true) {
        settings()
        file(
            "build.gradle.kts",
            """
            plugins {
                id("org.jetbrains.kotlin.multiplatform")${version("uilens.kotlinVersion")}
                id("org.jetbrains.kotlin.plugin.compose")${version("uilens.kotlinVersion")}
                ${if (composePlugin) """id("org.jetbrains.compose")${version("uilens.composeVersion")}""" else ""}
                id("io.github.uilens.kmp")${version("uilens.version")}
            }

            kotlin {
                jvm()
                sourceSets {
                    commonMain.dependencies {
                        implementation("org.jetbrains.compose.foundation:foundation:${System.getProperty("uilens.composeVersion")}")
                    }
                }
            }
            """,
        )
        file(
            "src/commonMain/kotlin/acme/Badge.kt",
            """
            package acme

            import androidx.compose.foundation.text.BasicText
            import androidx.compose.runtime.Composable

            @Composable
            fun Badge(label: String, count: Int) {
                BasicText(label + " " + count)
            }

            internal fun onlyForThisModule() = "seen"
            """,
        )
        file(
            "src/commonStories/kotlin/acme/BadgeStories.kt",
            """
            package acme

            import io.github.uilens.kmp.annotations.UILensStories
            import io.github.uilens.kmp.runtime.Meta

            @UILensStories(title = "Acme/Badge", tags = ["ds"])
            object BadgeStories : Meta() {
                val Default by story {
                    val label by arg(onlyForThisModule())
                    val count by arg(3)
                    Badge(label, count)
                }
            }
            """,
        )
    }

    /** The version of a plugin as a build script gives it, from the property the build hands to the tests. */
    private fun version(property: String): String = if (published) """ version "${System.getProperty(property)}"""" else ""

    protected fun BuildResult.outcome(task: String): TaskOutcome? = task(":$task")?.outcome
}
