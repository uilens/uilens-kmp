package io.github.uilens.kmp.desktop

import java.io.File
import kotlin.system.exitProcess

private const val USAGE = 2

/** Writes the index of a project. Arguments: the name of the generated registry, the file to write. */
public fun main(arguments: Array<String>) {
    if (arguments.size != 2) {
        System.err.println("Usage: <registry object> <index file>")
        exitProcess(USAGE)
    }
    val (registryName, path) = arguments
    val composed = composeIndex(loadRegistry(registryName))
    for (failure in composed.failures) {
        System.err.println("UILens KMP: story \"${failure.story}\" failed while composing: ${failure.cause}")
    }
    val file = File(path)
    file.parentFile?.mkdirs()
    file.writeText(composed.index.encode() + "\n")
    println("UILens KMP: ${composed.index.stories.size} stories in $file")
    // Compose keeps non-daemon threads; the work is done.
    exitProcess(0)
}
