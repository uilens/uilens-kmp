package io.github.uilens.kmp.gradle

import com.google.devtools.ksp.gradle.KspExtension
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.JavaExec
import org.gradle.api.tasks.OutputFile
import org.gradle.process.CommandLineArgumentProvider
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.KotlinCompilation
import org.jetbrains.kotlin.gradle.plugin.KotlinHierarchyTemplate
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType
import org.jetbrains.kotlin.gradle.plugin.KotlinSourceSetTree
import org.jetbrains.kotlin.gradle.plugin.KotlinTarget
import org.jetbrains.kotlin.gradle.plugin.extend
import java.util.Properties

/**
 * Wires UILens KMP into a Kotlin Multiplatform project: a source set for stories that the project's
 * artifacts do not contain, the processor that finds the stories, and the tasks that use them.
 */
public class UILensPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val extension = project.extensions.create(UILensExtension.NAME, UILensExtension::class.java)
        extension.registry.convention(UILensExtension.DEFAULT_REGISTRY)
        extension.indexFile.convention(project.layout.buildDirectory.file(UILensExtension.DEFAULT_INDEX))

        var multiplatform = false
        project.pluginManager.withPlugin("org.jetbrains.kotlin.multiplatform") {
            multiplatform = true
            project.pluginManager.apply("com.google.devtools.ksp")
            Wiring(project, extension).wire()
        }
        project.afterEvaluate {
            if (!multiplatform) {
                throw GradleException(
                    "UILens KMP needs the Kotlin Multiplatform plugin: apply org.jetbrains.kotlin.multiplatform in ${project.path}.",
                )
            }
        }
    }
}

private class Wiring(
    private val project: Project,
    private val extension: UILensExtension,
) {
    private val kotlin = project.extensions.getByType(KotlinMultiplatformExtension::class.java)
    private val sourceSetName = project.providers.gradleProperty(SOURCE_SET_PROPERTY).orNull ?: DEFAULT_SOURCE_SET

    // commonStories is compiled by the compilation "stories" of each target, as commonTest is by "test".
    private val compilationName = sourceSetName.removePrefix(COMMON).replaceFirstChar { it.lowercase() }

    fun wire() {
        if (!sourceSetName.startsWith(COMMON) || compilationName.isEmpty()) {
            throw GradleException("$SOURCE_SET_PROPERTY must be a name such as $DEFAULT_SOURCE_SET, not \"$sourceSetName\".")
        }
        // Created now, not by the hierarchy below, so that the build script can add dependencies to it.
        kotlin.sourceSets.create(sourceSetName).dependencies { implementation(library("uilens-runtime")) }
        joinTheHierarchy()
        project.extensions.getByType(KspExtension::class.java).arg(RegistryOption(extension.registry))
        // all, not configureEach: creating a compilation makes the Kotlin plugin call afterEvaluate,
        // which Gradle refuses inside a lazy configuration action.
        kotlin.targets.all { target ->
            // Android compiles per build variant and has no place for a compilation of its own
            // yet; stories reach Android with the mobile agent.
            if (target.platformType != KotlinPlatformType.common && target.platformType != KotlinPlatformType.androidJvm) {
                addStories(target)
            }
        }
    }

    /**
     * Puts the stories of every target under the shared source set, as "test" is under commonTest.
     *
     * Not with dependsOn: one explicit edge makes the Kotlin plugin drop its default hierarchy
     * for the whole project, and the project would lose source sets such as iosMain. A template
     * for the stories alone would do the same, because the plugin applies its default only when
     * no template was applied. So the default is applied here, as the plugin would have done,
     * and then once more for the stories.
     */
    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    private fun joinTheHierarchy() {
        // The project opted out of templates. The Kotlin plugin then links each compilation to
        // the source set named common plus the name of the compilation, which is this one.
        if (project.providers.gradleProperty(DEFAULT_HIERARCHY_PROPERTY).orNull == "false") return
        kotlin.applyDefaultHierarchyTemplate()
        kotlin.applyHierarchyTemplate(KotlinHierarchyTemplate.default.extend { sourceSetTrees(KotlinSourceSetTree(compilationName)) })
    }

    /**
     * A compilation next to "main" and "test": it sees the project's code, and what a target
     * publishes is built from "main" alone, so no story reaches a release artifact.
     */
    private fun addStories(target: KotlinTarget) {
        val compilation = target.compilations.create(compilationName)
        compilation.associateWith(target.compilations.getByName(KotlinCompilation.MAIN_COMPILATION_NAME))

        // One run of the processor per target, not one for the shared source set: its output
        // would join that source set, and every target would then see the registry twice.
        val processor = "ksp" + compilation.defaultSourceSet.name.replaceFirstChar { it.uppercase() }
        project.configurations.matching { it.name == processor }.all {
            it.dependencies.add(project.dependencies.create(library("uilens-ksp")))
        }

        if (target.platformType == KotlinPlatformType.jvm && TASK_INDEX !in project.tasks.names) {
            compilation.defaultSourceSet.dependencies { runtimeOnly(library("uilens-desktop")) }
            addDesktopTasks(compilation)
        }
    }

    private fun addDesktopTasks(compilation: KotlinCompilation<*>) {
        val classes = project.files(compilation.output.allOutputs, compilation.runtimeDependencyFiles)
        val registry = extension.registry
        val indexFile = extension.indexFile
        project.tasks.register(TASK_INDEX, JavaExec::class.java) { task ->
            task.group = GROUP
            task.description = "Writes the index of the project's stories."
            task.classpath(classes)
            task.mainClass.set("io.github.uilens.kmp.desktop.IndexMainKt")
            // The stories are composed off screen; no display is needed, and CI has none.
            task.systemProperty("java.awt.headless", "true")
            task.argumentProviders.add(IndexArguments(registry, indexFile))
        }
        // Under build/, so nothing new has to be kept out of version control; the price is
        // that `clean` forgets the selection too.
        val state =
            project.layout.buildDirectory
                .file(STATE_FILE)
                .map { it.asFile.absolutePath }
        val hotReload = HotReload(project, compilation, MAIN_CLASS, listOf(registry, state))
        project.tasks.register(TASK_RUN_PLAIN, JavaExec::class.java) { task ->
            task.description = "Opens the project's stories in a window. A change in their code needs a restart."
            task.classpath(classes)
            task.mainClass.set(MAIN_CLASS)
            task.argumentProviders.add(CommandLineArgumentProvider { listOf(registry.get(), state.get()) })
            task.doFirst(WarnWithoutHotReload(project.provider { hotReload.missing.takeUnless { hotReload.off } }))
        }
        // Two runs and a task that picks one, not one task that changes its mind: whether hot
        // reload can be used is known only once every plugin is applied, and a hot run cannot be
        // turned into a plain one after that.
        project.tasks.register(TASK_RUN) { task ->
            task.group = GROUP
            task.description = "Opens the project's stories in a window, with hot reload when the build can use it."
            task.dependsOn(project.provider { if (hotReload.off || hotReload.missing != null) TASK_RUN_PLAIN else HotReload.TASK })
        }
    }

    private fun library(name: String): String = "$GROUP_ID:$name:$VERSION"

    private companion object {
        const val SOURCE_SET_PROPERTY = "uilens.storiesSourceSet"
        const val DEFAULT_SOURCE_SET = "commonStories"
        const val COMMON = "common"
        const val DEFAULT_HIERARCHY_PROPERTY = "kotlin.mpp.applyDefaultHierarchyTemplate"
        const val GROUP = "uilens"
        const val GROUP_ID = "io.github.uilens.kmp"
        const val TASK_INDEX = "uilensIndex"
        const val TASK_RUN = "uilensRun"
        const val TASK_RUN_PLAIN = "uilensRunPlain"
        const val MAIN_CLASS = "io.github.uilens.kmp.desktop.MainKt"
        const val STATE_FILE = "uilens/manager.json"

        val VERSION: String =
            Properties()
                .apply { UILensPlugin::class.java.getResourceAsStream("uilens.properties").use { load(it) } }
                .getProperty("version")
    }
}

/** Tells the processor what to call the registry, read when the processor runs. */
private class RegistryOption(
    @get:Input val registry: Property<String>,
) : CommandLineArgumentProvider {
    override fun asArguments(): Iterable<String> = listOf("uilens.registry=${registry.get()}")
}

/** The arguments of the index writer; the file is declared, so the task is skipped when nothing changed. */
private class IndexArguments(
    @get:Input val registry: Property<String>,
    @get:OutputFile val indexFile: RegularFileProperty,
) : CommandLineArgumentProvider {
    override fun asArguments(): Iterable<String> = listOf(registry.get(), indexFile.get().asFile.absolutePath)
}
