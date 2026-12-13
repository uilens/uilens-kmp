package io.github.uilens.kmp.gradle

import groovy.json.JsonOutput
import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/**
 * Writes down how the catalog starts the project's JVM tests for its Tests panel: the `java` of
 * the test task's toolchain, the test runtime classpath with the probe of uilens-junit and its
 * engines, the directories of the compiled tests, and the command that compiles them again
 * before a run. The catalog reads the file; nothing here runs a test.
 */
@DisableCachingByDefault(because = "It writes a few paths of this machine; writing them is cheaper than caching them")
public abstract class TestSetupTask : DefaultTask() {
    @get:Input
    public abstract val java: Property<String>

    @get:Classpath
    public abstract val classpath: ConfigurableFileCollection

    // The directories, not their content: the catalog looks in them when it runs.
    @get:Internal
    public abstract val roots: ConfigurableFileCollection

    @get:Input
    public abstract val build: ListProperty<String>

    @get:Input
    public abstract val workingDirectory: Property<String>

    // The test task's system properties and JVM options, so that a test sees what it sees under Gradle.
    @get:Input
    public abstract val jvmArguments: ListProperty<String>

    @get:OutputFile
    public abstract val setupFile: RegularFileProperty

    @TaskAction
    public fun write() {
        val setup =
            mapOf(
                "java" to java.get(),
                "classpath" to classpath.files.map { it.absolutePath },
                "roots" to roots.files.map { it.absolutePath },
                "build" to build.get(),
                "workingDirectory" to workingDirectory.get(),
                "jvmArguments" to jvmArguments.get(),
            )
        setupFile.get().asFile.apply {
            parentFile.mkdirs()
            writeText(JsonOutput.prettyPrint(JsonOutput.toJson(setup)))
        }
    }
}
