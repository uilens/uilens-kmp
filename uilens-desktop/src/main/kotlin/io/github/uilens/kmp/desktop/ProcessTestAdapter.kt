package io.github.uilens.kmp.desktop

import io.github.uilens.kmp.core.TestArtifact
import io.github.uilens.kmp.core.TestEvent
import io.github.uilens.kmp.core.TestId
import io.github.uilens.kmp.manager.TestAdapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlin.io.path.deleteIfExists
import kotlin.io.path.readText

/**
 * How to start the tests of a project, as the Gradle plugin writes it for `uilensRun`.
 *
 * @param java the `java` executable of the toolchain the tests are compiled for.
 * @param classpath the project's test runtime classpath, the probe and its engines included.
 * @param roots the directories of the compiled test classes.
 * @param mainClass the probe: it speaks [TestEvent]s, one JSON object per line.
 * @param build compiles the tests before each run, so that a run sees the code as it is; empty
 * for none. Run in [workingDirectory].
 */
@Serializable
public data class TestSetup(
    val java: String,
    val classpath: List<String>,
    val roots: List<String>,
    val mainClass: String = PROBE_MAIN,
    val build: List<String> = emptyList(),
    val workingDirectory: String? = null,
    val jvmArguments: List<String> = emptyList(),
) {
    public companion object {
        public const val PROBE_MAIN: String = "io.github.uilens.kmp.junit.ProbeKt"

        /** Reads a setup written by the plugin. */
        public fun read(file: Path): TestSetup = SetupJson.decodeFromString(serializer(), file.readText())
    }
}

/**
 * Runs the tests of [setup] on the JUnit Platform, each discovery and each run in a JVM of its
 * own, so that a test that hangs or exits cannot take the catalog with it, and a cancelled run
 * leaves no process behind.
 *
 * The child writes its events to a file; that file is the only source of results. What the tests
 * print is kept in a log next to it and shown only when the child fails before it reports.
 */
public class ProcessTestAdapter(
    private val setup: TestSetup,
    private val cancelGrace: Long = DEFAULT_CANCEL_GRACE_MILLIS,
) : TestAdapter {
    override val name: String = "JUnit Platform"

    override fun discover(): Flow<TestEvent> = session(emptySet())

    override fun run(ids: Set<TestId>): Flow<TestEvent> = session(ids)

    override suspend fun acceptGolden(
        golden: TestArtifact,
        actual: TestArtifact,
    ): String? = withContext(Dispatchers.IO) { acceptGolden(setup.workingDirectory?.let(Path::of), golden, actual) }

    private fun session(ids: Set<TestId>): Flow<TestEvent> =
        flow {
            val failedBuild = build()
            if (failedBuild != null) {
                emit(TestEvent.RunFailed(failedBuild))
                return@flow
            }
            val directory = Files.createTempDirectory("uilens-tests")
            val request = directory.resolve("request.json")
            val events = directory.resolve("events.jsonl")
            val log = directory.resolve("output.log")
            try {
                Files.writeString(request, SetupJson.encodeToString(Request.serializer(), Request(setup.roots, ids.map { it.value })))
                Files.createFile(events)
                val command = listOf(setup.java) + setup.jvmArguments + listOf("-cp", setup.classpath.joinToString(File.pathSeparator))
                val process = start(command + listOf(setup.mainClass, request.toString(), events.toString()), log)
                if (process == null) {
                    emit(TestEvent.RunFailed("Could not start the tests with ${setup.java}"))
                    return@flow
                }
                try {
                    if (!follow(process, events)) {
                        val ended = "The test process ended with exit code ${process.exitValue()} before it finished."
                        emit(TestEvent.RunFailed("$ended\n${tail(log)}".trim()))
                    }
                } finally {
                    stop(process)
                }
            } finally {
                listOf(request, events, log).forEach { it.deleteIfExists() }
                directory.deleteIfExists()
            }
        }.flowOn(Dispatchers.IO)

    /**
     * Emits the events [process] writes to [events] until it ends.
     *
     * @return whether the child said it was done.
     */
    private suspend fun FlowCollector<TestEvent>.follow(
        process: Process,
        events: Path,
    ): Boolean {
        var done = false
        Files.newBufferedReader(events).use { reader ->
            val pending = StringBuilder()
            val buffer = CharArray(BUFFER)
            while (true) {
                // Checked before the read, so that what was written before the exit is still read.
                val ended = !process.isAlive
                val count = reader.read(buffer)
                when {
                    count > 0 -> {
                        pending.append(buffer, 0, count)
                        // Only whole lines: the child may be in the middle of writing the last one.
                        for (line in pending.takeLines()) {
                            val event = decode(line) ?: continue
                            done = done || event == TestEvent.Done
                            emit(event)
                        }
                    }

                    ended -> {
                        return done
                    }

                    else -> {
                        delay(POLL_MILLIS)
                    }
                }
            }
        }
    }

    /** Compiles the tests, as the setup says; the output of a failed build, or null. */
    private suspend fun build(): String? = if (setup.build.isEmpty()) null else compile()

    private suspend fun compile(): String? {
        val log = Files.createTempFile("uilens-build", ".log")
        try {
            val process = start(setup.build, log) ?: return "Could not compile the tests: ${setup.build.first()} does not start"
            try {
                while (process.isAlive) delay(POLL_MILLIS)
            } finally {
                stop(process)
            }
            return if (process.exitValue() ==
                0
            ) {
                null
            } else {
                "Could not compile the tests (exit code ${process.exitValue()}):\n${tail(log)}".trim()
            }
        } finally {
            log.deleteIfExists()
        }
    }

    /** Starts [command] with its output in [log]; null when it cannot be started at all. */
    private fun start(
        command: List<String>,
        log: Path,
    ): Process? =
        try {
            ProcessBuilder(command)
                .redirectErrorStream(true)
                .redirectOutput(log.toFile())
                .apply { setup.workingDirectory?.let { directory(File(it)) } }
                .start()
        } catch (_: IOException) {
            null
        }

    private fun tail(log: Path): String =
        runCatching { log.readText() }
            .getOrDefault("")
            .lines()
            .takeLast(LOG_LINES)
            .joinToString("\n")

    /**
     * Asks the child to cancel through the launcher, then kills it and everything it started
     * when it has not ended within [cancelGrace].
     */
    private fun stop(process: Process) {
        if (!process.isAlive) return
        try {
            process.outputStream.bufferedWriter().apply {
                write("cancel\n")
                flush()
            }
        } catch (_: IOException) {
            // The child closed its input or is ending: killing it below is all that is left.
        }
        if (process.waitFor(cancelGrace, TimeUnit.MILLISECONDS)) return
        val descendants = process.descendants().toList()
        descendants.forEach { it.destroyForcibly() }
        process.destroyForcibly()
        process.waitFor(cancelGrace, TimeUnit.MILLISECONDS)
    }

    private fun decode(line: String): TestEvent? =
        try {
            SetupJson.decodeFromString(TestEvent.serializer(), line)
        } catch (_: SerializationException) {
            // A line cut short by a killed child, or written by something else: not an event.
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    @Serializable
    private data class Request(
        val roots: List<String>,
        val run: List<String>,
    )

    public companion object {
        public const val DEFAULT_CANCEL_GRACE_MILLIS: Long = 3_000
        private const val POLL_MILLIS = 50L
        private const val LOG_LINES = 40
        private const val BUFFER = 8192
    }
}

private val SetupJson = Json { ignoreUnknownKeys = true }

/** Takes the whole lines off the front of this text, leaving a line still being written. */
private fun StringBuilder.takeLines(): List<String> {
    val end = lastIndexOf("\n")
    if (end < 0) return emptyList()
    val lines = substring(0, end).split("\n")
    deleteRange(0, end + 1)
    return lines
}
