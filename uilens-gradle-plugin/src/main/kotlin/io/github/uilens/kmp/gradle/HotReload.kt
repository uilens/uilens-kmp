package io.github.uilens.kmp.gradle

import org.gradle.api.Action
import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.JavaExec
import org.jetbrains.compose.reload.gradle.ComposeHotRun
import org.jetbrains.kotlin.gradle.plugin.KotlinCompilation

/**
 * The run of the stories under Compose Hot Reload, which the Compose Multiplatform plugin applies
 * with itself, and whether this build can use it.
 *
 * @param arguments what the application is started with, read when it starts.
 */
internal class HotReload(
    private val project: Project,
    compilation: KotlinCompilation<*>,
    mainClass: String,
    arguments: List<Provider<String>>,
) {
    // Why the task below was not registered. It stays this when the plugin is never applied.
    private var unregistered: String? =
        "the Compose Hot Reload plugin is not applied. It comes with org.jetbrains.compose 1.10 and later"

    /** The user turned hot reload off: the plain run is what was asked for, and nothing is said. */
    val off: Boolean = project.providers.gradleProperty(PROPERTY).orNull == "false"

    init {
        project.pluginManager.withPlugin(PLUGIN) {
            unregistered =
                try {
                    HotRun.register(project, compilation, mainClass, arguments)
                    null
                } catch (
                    // The plugin is in a class loader this one cannot see into.
                    _: LinkageError,
                ) {
                    "the Compose Hot Reload plugin cannot be reached from the UILens KMP plugin. Apply org.jetbrains.compose and " +
                        "io.github.uilens.kmp in the same plugins block"
                }
        }
    }

    /**
     * Why hot reload cannot be used, or null when it can. Finding out looks for a JetBrains
     * Runtime, which can download one, so this is asked only when a run is planned.
     */
    val missing: String? by lazy { unregistered ?: runtimeMissing() }

    private fun runtimeMissing(): String? {
        val launcher =
            project.tasks
                .named(TASK, JavaExec::class.java)
                .get()
                .javaLauncher
        val failure = runCatching { launcher.get() }.exceptionOrNull() ?: return null
        val cause = generateSequence(failure) { it.cause }.last().message
        return "no JetBrains Runtime to run on ($cause). Set compose.reload.jbr.autoProvisioningEnabled=true in " +
            "gradle.properties to have one downloaded, or give the path of its java in compose.reload.jbr.binary"
    }

    companion object {
        const val TASK = "uilensRunHot"
        const val PLUGIN = "org.jetbrains.compose.hot-reload"
        const val PROPERTY = "uilens.hotReload"
    }
}

/**
 * Everything that names a class of the hot reload plugin, apart from [HotReload]: the JVM loads
 * this class, and with it those, only when [register] is first called.
 */
private object HotRun {
    fun register(
        project: Project,
        compilation: KotlinCompilation<*>,
        mainClass: String,
        arguments: List<Provider<String>>,
    ) {
        project.tasks.register(HotReload.TASK, ComposeHotRun::class.java) { task ->
            task.description = "Opens the project's stories in a window that follows changes in their code."
            task.compilation.set(compilation)
            task.mainClass.set(mainClass)
            // Not argumentProviders: the plugin writes down how to start the application again
            // from `args` alone.
            task.args(arguments.map(::ReadWhenAsked))
            // A saved file is what a story author changes; no second command should be needed.
            // The plugin's own property still turns this off.
            val continuous = project.providers.gradleProperty(CONTINUOUS).map { it.toBoolean() }
            task.isAutoReloadEnabled.convention(continuous.orElse(true))
        }
    }

    private const val CONTINUOUS = "compose.reload.build.continuous"
}

/** An argument of a `JavaExec`: Gradle asks it for its text when the task runs. */
private class ReadWhenAsked(
    private val text: Provider<String>,
) {
    override fun toString(): String = text.get()
}

/** Says before a plain run that it is one, and why, when hot reload was wanted. */
internal class WarnWithoutHotReload(
    private val reason: Provider<String>,
) : Action<Task> {
    override fun execute(task: Task) {
        val reason = reason.orNull ?: return
        task.logger.warn(
            "UILens KMP: no hot reload in this run: $reason. The stories open without it; a change in their code shows after a restart.",
        )
    }
}
