package io.github.uilens.kmp.junit

import io.github.uilens.kmp.annotations.StoryTest
import io.github.uilens.kmp.core.ArtifactRole
import io.github.uilens.kmp.core.StoryId
import io.github.uilens.kmp.core.TestArtifact
import io.github.uilens.kmp.core.TestArtifactsError
import io.github.uilens.kmp.core.TestEvent
import io.github.uilens.kmp.core.TestId
import io.github.uilens.kmp.core.TestNode
import io.github.uilens.kmp.core.TestResult
import io.github.uilens.kmp.core.TestStatus
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.platform.engine.CancellationToken
import org.junit.platform.engine.TestExecutionResult
import org.junit.platform.engine.discovery.DiscoverySelectors
import org.junit.platform.engine.reporting.FileEntry
import org.junit.platform.engine.support.descriptor.ClassSource
import org.junit.platform.engine.support.descriptor.MethodSource
import org.junit.platform.launcher.TestExecutionListener
import org.junit.platform.launcher.TestIdentifier
import org.junit.platform.launcher.TestPlan
import org.junit.platform.launcher.core.LauncherDiscoveryRequestBuilder
import org.junit.platform.launcher.core.LauncherExecutionRequestBuilder
import org.junit.platform.launcher.core.LauncherFactory
import java.io.PrintWriter
import java.io.StringWriter
import java.io.Writer
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.concurrent.thread
import kotlin.system.exitProcess

/**
 * What the catalog asks the probe to do.
 *
 * @param roots the directories of compiled test classes to look for tests in.
 * @param run the tests to run; empty to only discover them.
 */
@Serializable
public data class ProbeRequest(
    val roots: List<String>,
    val run: List<String> = emptyList(),
)

/**
 * Discovers, or runs, the tests of a project on the JUnit Platform and writes what happens to a
 * file, one [TestEvent] as JSON per line. Arguments: the request file and the events file.
 *
 * The events file is the only channel: what the tests print goes to the process's own output,
 * which is not read. A line `cancel` on standard input cancels the run through the launcher's
 * cancellation token; the catalog kills the process when that is not enough.
 */
public fun main(arguments: Array<String>) {
    if (arguments.size != 2) {
        System.err.println("Usage: <request file> <events file>")
        exitProcess(2)
    }
    val request = ProbeJson.decodeFromString(ProbeRequest.serializer(), Files.readString(Path.of(arguments[0])))
    Files.newBufferedWriter(Path.of(arguments[1])).use { out ->
        val events = EventWriter(out)
        try {
            Probe(request, events).run()
        } catch (
            @Suppress("TooGenericExceptionCaught") failure: Throwable,
        ) {
            // Anything the launcher throws is a run that could not happen; the catalog says so.
            events.write(TestEvent.RunFailed(failure.toString()))
        }
    }
    // A test can leave threads behind that would keep the JVM alive.
    exitProcess(0)
}

internal val ProbeJson = Json { ignoreUnknownKeys = true }

/** Writes events and flushes each, so that the catalog sees a test start while it runs. */
internal class EventWriter(
    private val out: Writer,
) {
    @Synchronized
    fun write(event: TestEvent) {
        out.write(ProbeJson.encodeToString(TestEvent.serializer(), event))
        out.write("\n")
        out.flush()
    }
}

internal class Probe(
    private val request: ProbeRequest,
    private val events: EventWriter,
) {
    private val launcher = LauncherFactory.create()

    fun run() {
        val roots =
            request.roots
                .map { Paths.get(it) }
                .filter { Files.isDirectory(it) }
                .toSet()
        val plan =
            launcher.discover(
                LauncherDiscoveryRequestBuilder.request().selectors(DiscoverySelectors.selectClasspathRoots(roots)).build(),
            )
        events.write(TestEvent.Discovered(nodes(plan)))
        if (request.run.isNotEmpty()) execute(request.run)
        events.write(TestEvent.Done)
    }

    private fun execute(ids: List<String>) {
        val token = CancellationToken.create()
        // Daemon: a run that ends on its own must not wait for a line on standard input.
        thread(isDaemon = true, name = "uilens-cancel") {
            val input = System.`in`.bufferedReader()
            while (true) {
                val line = input.readLine() ?: break
                if (line.trim() == CANCEL) token.cancel()
            }
        }
        val selection = LauncherDiscoveryRequestBuilder.request().selectors(ids.map { DiscoverySelectors.selectUniqueId(it) }).build()
        launcher.execute(
            LauncherExecutionRequestBuilder
                .request(selection)
                .listeners(Listener(events, token))
                .cancellationToken(token)
                .build(),
        )
    }

    /** The tree of the plan, without the engines: a test is found by its class, not by the engine that runs it. */
    private fun nodes(plan: TestPlan): List<TestNode> {
        val nodes = mutableListOf<TestNode>()

        fun visit(
            identifier: TestIdentifier,
            parent: TestId?,
        ) {
            val engine = identifier.parentId.isEmpty
            val id = TestId(identifier.uniqueId)
            if (!engine) nodes += nodeOf(identifier, parent)
            for (child in plan.getChildren(identifier)) visit(child, if (engine) null else id)
        }
        plan.roots.forEach { visit(it, null) }
        // A group with no test under it, such as an engine's class that holds none, says nothing.
        // A template, such as a parameterised Jupiter test, has its tests only once it runs.
        val withTests = mutableSetOf<TestId>()
        val byId = nodes.associateBy { it.id }
        for (test in nodes.filter { it.isTest || it.location?.contains('#') == true }) {
            var at: TestNode? = test
            while (at != null && withTests.add(at.id)) at = at.parent?.let(byId::get)
        }
        return nodes.filter { it.id in withTests }
    }
}

internal fun nodeOf(
    identifier: TestIdentifier,
    parent: TestId?,
): TestNode {
    val source = identifier.source.orElse(null)
    val (name, location, stories) =
        when (source) {
            is MethodSource -> Triple(identifier.displayName, "${source.className}#${source.methodName}", storiesOf(source))
            is ClassSource -> Triple(source.className.substringAfterLast('.'), source.className, storiesOf(source))
            else -> Triple(identifier.displayName, null, emptyList())
        }
    return TestNode(TestId(identifier.uniqueId), name, parent, identifier.isTest, stories, location)
}

/** The stories a test method says it is about, and those of its class. */
private fun storiesOf(source: MethodSource): List<StoryId> {
    val type = source.loadClass()
    val method = type?.declaredMethods?.filter { it.name == source.methodName }.orEmpty()
    val own =
        method.flatMap {
            it
                .getAnnotation(StoryTest::class.java)
                ?.stories
                ?.toList()
                .orEmpty()
        }
    return (own + type?.storyAnnotation().orEmpty()).toStoryIds()
}

private fun storiesOf(source: ClassSource): List<StoryId> =
    source
        .loadClass()
        ?.storyAnnotation()
        .orEmpty()
        .toStoryIds()

private fun Class<*>.storyAnnotation(): List<String> = getAnnotation(StoryTest::class.java)?.stories?.toList().orEmpty()

private fun List<String>.toStoryIds(): List<StoryId> = filter { it.isNotBlank() }.distinct().map(::StoryId)

// A class that does not load is listed without stories: discovery already found it, the run says the rest.
private fun MethodSource.loadClass(): Class<*>? = runCatching { getJavaClass() }.getOrNull()

private fun ClassSource.loadClass(): Class<*>? = runCatching { getJavaClass() }.getOrNull()

/** Turns the launcher's events into the catalog's, timing each test. */
private class Listener(
    private val events: EventWriter,
    private val token: CancellationToken,
) : TestExecutionListener {
    // After a cancel the launcher skips or aborts what is left; that is a cancel, not a skip.
    private fun skippedOrCancelled(): TestStatus = if (token.isCancellationRequested) TestStatus.Cancelled else TestStatus.Skipped

    private val started = mutableMapOf<String, Long>()
    private val files = mutableMapOf<String, MutableList<TestArtifact>>()

    override fun dynamicTestRegistered(identifier: TestIdentifier) {
        val parent = identifier.parentId.map(::TestId).orElse(null)
        events.write(TestEvent.Registered(nodeOf(identifier, parent)))
    }

    override fun executionStarted(identifier: TestIdentifier) {
        started[identifier.uniqueId] = System.nanoTime()
        if (identifier.isTest) events.write(TestEvent.Started(TestId(identifier.uniqueId)))
    }

    override fun executionSkipped(
        identifier: TestIdentifier,
        reason: String,
    ) {
        if (identifier.isTest) {
            events.write(TestEvent.Finished(TestId(identifier.uniqueId), TestResult(skippedOrCancelled(), message = reason)))
        }
    }

    override fun fileEntryPublished(
        identifier: TestIdentifier,
        file: FileEntry,
    ) {
        val name = file.path.fileName.toString()
        val role = ArtifactRole.entries.firstOrNull { name.contains(it.name, ignoreCase = true) } ?: ArtifactRole.Other
        files.getOrPut(identifier.uniqueId) { mutableListOf() } += TestArtifact(role, file.path.toString(), name)
    }

    override fun executionFinished(
        identifier: TestIdentifier,
        result: TestExecutionResult,
    ) {
        val millis = started.remove(identifier.uniqueId)?.let { (System.nanoTime() - it) / NANOS_PER_MILLI } ?: 0
        if (!identifier.isTest) return
        val failure = result.throwable.orElse(null)
        val status =
            when (result.status) {
                TestExecutionResult.Status.SUCCESSFUL -> TestStatus.Passed

                // An assumption that does not hold is a skip on every engine.
                TestExecutionResult.Status.ABORTED -> skippedOrCancelled()

                TestExecutionResult.Status.FAILED -> TestStatus.Failed
            }
        val carrier =
            generateSequence(failure) { it.cause }
                .filterIsInstance<TestArtifactsError>()
                .firstOrNull()
        val artifacts = carrier?.artifacts.orEmpty() + files.remove(identifier.uniqueId).orEmpty()
        val message = failure?.message ?: failure?.javaClass?.name
        events.write(
            TestEvent.Finished(
                TestId(identifier.uniqueId),
                TestResult(status, millis, message, failure?.stackTraceText(), artifacts, carrier?.metrics),
            ),
        )
    }
}

private fun Throwable.stackTraceText(): String = StringWriter().also { printStackTrace(PrintWriter(it)) }.toString()

internal const val CANCEL = "cancel"
private const val NANOS_PER_MILLI = 1_000_000
