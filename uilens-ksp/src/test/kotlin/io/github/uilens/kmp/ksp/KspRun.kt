package io.github.uilens.kmp.ksp

import com.google.devtools.ksp.impl.KotlinSymbolProcessing
import com.google.devtools.ksp.processing.KSPJvmConfig
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.symbol.FileLocation
import com.google.devtools.ksp.symbol.KSNode
import java.io.File
import java.nio.file.Files

/** What one run of the processor produced. */
class KspRun(
    val errors: List<String>,
    val generated: Map<String, String>,
)

/**
 * Runs KSP with the UILens KMP processor over [sources] (file name to content), resolving them
 * against the classpath of the tests.
 */
fun runProcessor(
    sources: Map<String, String>,
    options: Map<String, String> = emptyMap(),
): KspRun {
    val root = Files.createTempDirectory("uilens-ksp").toFile()
    try {
        val sourceDir = root.resolve("src").apply { mkdirs() }
        sources.forEach { (name, content) -> sourceDir.resolve(name).writeText(content.trimIndent()) }
        val output = root.resolve("out")
        val config =
            KSPJvmConfig
                .Builder()
                .apply {
                    moduleName = "stories"
                    sourceRoots = listOf(sourceDir)
                    libraries = System.getProperty("java.class.path").split(File.pathSeparator).map(::File)
                    jdkHome = File(System.getProperty("java.home"))
                    jvmTarget = "21"
                    languageVersion = "2.3"
                    apiVersion = "2.3"
                    processorOptions = options
                    projectBaseDir = root
                    outputBaseDir = output
                    cachesDir = root.resolve("caches")
                    classOutputDir = output.resolve("classes")
                    kotlinOutputDir = output.resolve("kotlin")
                    javaOutputDir = output.resolve("java")
                    resourceOutputDir = output.resolve("resources")
                }.build()
        val logger = CollectingLogger()
        KotlinSymbolProcessing(config, listOf(UILensProcessorProvider()), logger).execute()
        val generated =
            output
                .resolve("kotlin")
                .walkTopDown()
                .filter { it.isFile }
                .associate { it.name to it.readText() }
        return KspRun(logger.errors, generated)
    } finally {
        root.deleteRecursively()
    }
}

private class CollectingLogger : KSPLogger {
    val errors = mutableListOf<String>()

    override fun logging(
        message: String,
        symbol: KSNode?,
    ) = Unit

    override fun info(
        message: String,
        symbol: KSNode?,
    ) = Unit

    override fun warn(
        message: String,
        symbol: KSNode?,
    ) = Unit

    override fun error(
        message: String,
        symbol: KSNode?,
    ) {
        val location = symbol?.location as? FileLocation
        errors += if (location == null) message else "${File(location.filePath).name}:${location.lineNumber}: $message"
    }

    override fun exception(e: Throwable) {
        errors += e.toString()
    }
}
