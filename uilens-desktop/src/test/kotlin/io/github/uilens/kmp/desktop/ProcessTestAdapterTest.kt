package io.github.uilens.kmp.desktop

import io.github.uilens.kmp.core.ArtifactRole
import io.github.uilens.kmp.core.DiffMetrics
import io.github.uilens.kmp.core.PixelBox
import io.github.uilens.kmp.core.StoryId
import io.github.uilens.kmp.core.TestEvent
import io.github.uilens.kmp.core.TestId
import io.github.uilens.kmp.core.TestNode
import io.github.uilens.kmp.core.TestStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.readLines
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The adapter on real JUnit 4 and JUnit Jupiter tests, run by the probe in a JVM of its own. */
class ProcessTestAdapterTest {
    private val work: Path = Files.createTempDirectory("uilens-adapter-test")
    private val log = work.resolve("ran.log")
    private val failSwitch = work.resolve("fail")
    private val hangSwitch = work.resolve("hang")

    private fun setup(
        classpath: List<String> = System.getProperty("uilens.fixtureClasspath").split(File.pathSeparator),
        build: List<String> = emptyList(),
    ) = TestSetup(
        java = Path.of(System.getProperty("java.home"), "bin", "java").toString(),
        classpath = classpath,
        roots = System.getProperty("uilens.fixtureRoots").split(File.pathSeparator),
        build = build,
        jvmArguments =
            listOf(
                "-Duilens.fixtureLog=$log",
                "-Duilens.fixtureFail=$failSwitch",
                "-Duilens.fixtureHang=$hangSwitch",
            ),
    )

    private val adapter = ProcessTestAdapter(setup(), cancelGrace = 1_000)

    private fun discover(): List<TestNode> =
        runBlocking { adapter.discover().toList() }
            .filterIsInstance<TestEvent.Discovered>()
            .single()
            .nodes

    private fun run(id: TestId): List<TestEvent> = runBlocking { withTimeout(TIMEOUT) { adapter.run(setOf(id)).toList() } }

    private fun ran(): List<String> = if (Files.exists(log)) log.readLines() else emptyList()

    private fun List<TestNode>.test(location: String): TestNode = single { it.isTest && it.location == location }

    @Test
    fun discoveryFindsEveryTestWithItsGroupAndItsStories() {
        val nodes = discover()
        val mixed = nodes.single { !it.isTest && it.name == "MixedTest" }
        assertEquals(listOf(StoryId("kit/button--default")), mixed.stories)
        assertEquals(
            setOf("passes", "fails", "skipped"),
            nodes.filter { it.parent == mixed.id }.map { it.name }.toSet(),
        )
        assertEquals(listOf(StoryId("kit/card--default")), nodes.test("io.github.uilens.kmp.fixture.OtherTest#passes").stories)
        // One test per parameter, each with an id of its own. A Jupiter template is a group
        // whose tests are made when it runs.
        assertEquals(3, nodes.count { it.isTest && it.location == "io.github.uilens.kmp.fixture.SquaresTest#square" })
        assertEquals(1, nodes.count { !it.isTest && it.location == "io.github.uilens.kmp.fixture.JupiterTest#letters" })
        assertEquals(nodes.size, nodes.map { it.id }.toSet().size, "ids repeat")
        assertTrue(ran().isEmpty(), "Discovery ran ${ran()}")
    }

    @Test
    fun aRunReportsPassFailAndSkipWithDurationsMessagesAndImages() {
        Files.createFile(failSwitch)
        val nodes = discover()
        val mixed = nodes.single { it.name == "MixedTest" }
        val events = run(mixed.id)
        val finished =
            events.filterIsInstance<TestEvent.Finished>().associate { event ->
                nodes.single { it.id == event.id }.name to
                    event.result
            }

        assertEquals(
            mapOf(
                "passes" to TestStatus.Passed,
                "fails" to TestStatus.Failed,
                "skipped" to TestStatus.Skipped,
            ),
            finished.mapValues {
                it.value.status
            },
        )
        assertEquals("The screenshot differs in 12 pixels", finished.getValue("fails").message)
        assertEquals(
            listOf(ArtifactRole.Expected, ArtifactRole.Actual, ArtifactRole.Diff),
            finished.getValue("fails").artifacts.map { it.role },
        )
        assertTrue(finished.getValue("fails").trace!!.contains("TestArtifactsError"))
        assertEquals(DiffMetrics(12, 800, PixelBox(4, 2, 10, 4)), finished.getValue("fails").metrics)
        assertEquals("Needs goldens for this system", finished.getValue("skipped").message)
        assertEquals(TestEvent.Done, events.last())
        assertEquals(3, events.count { it is TestEvent.Started })
    }

    @Test
    fun oneTestRunsAloneEvenWhenAnotherHasTheSameName() {
        val nodes = discover()
        val other = nodes.test("io.github.uilens.kmp.fixture.OtherTest#passes")
        val events = run(other.id)
        assertEquals(listOf("OtherTest.passes"), ran())
        assertEquals(listOf(other.id), events.filterIsInstance<TestEvent.Finished>().map { it.id })
    }

    @Test
    fun oneInvocationOfAParameterisedTestRunsAlone() {
        val nodes = discover()
        val second = nodes.filter { it.location == "io.github.uilens.kmp.fixture.SquaresTest#square" }.single { it.name.contains("2") }
        run(second.id)
        assertEquals(listOf("SquaresTest.square[2]"), ran())

        // Its invocations are known once the template has run; then one of them runs alone.
        val template = nodes.single { it.location == "io.github.uilens.kmp.fixture.JupiterTest#letters" }
        val invocations = run(template.id).filterIsInstance<TestEvent.Registered>().map { it.node }
        assertEquals(listOf(template.id, template.id), invocations.map { it.parent })
        run(invocations.single { it.name.contains("b") }.id)
        assertEquals(
            listOf("SquaresTest.square[2]", "JupiterTest.letters[a]", "JupiterTest.letters[b]", "JupiterTest.letters[b]"),
            ran(),
        )
    }

    @Test
    fun aRerunOfTheFailedTestSeesItPassOnceTheCauseIsGone() {
        Files.createFile(failSwitch)
        val fails = discover().test("io.github.uilens.kmp.fixture.MixedTest#fails")
        val first = run(fails.id).filterIsInstance<TestEvent.Finished>().single().result
        Files.delete(failSwitch)
        val second = run(fails.id).filterIsInstance<TestEvent.Finished>().single().result
        assertEquals(TestStatus.Failed to TestStatus.Passed, first.status to second.status)
        assertTrue(second.artifacts.isEmpty())
        assertEquals(listOf("MixedTest.fails", "MixedTest.fails"), ran())
    }

    @Test
    fun cancellingARunLeavesNoProcessBehind() {
        Files.createFile(hangSwitch)
        val hangs = discover().test("io.github.uilens.kmp.fixture.HangsTest#hangs")
        val before = childProcesses()
        runBlocking {
            withTimeout(TIMEOUT) {
                // Collecting until the test has started, then no further: that cancels the run.
                adapter.run(setOf(hangs.id)).first { it is TestEvent.Started }
            }
        }
        val after = childProcesses() - before
        assertTrue(after.isEmpty(), "Processes left behind: $after")
        assertEquals(listOf("HangsTest.hangs"), ran())
    }

    @Test
    fun aProcessThatCannotStartIsReportedAsSuch() {
        val broken = ProcessTestAdapter(setup().copy(java = work.resolve("no-java").toString()))
        val events = runBlocking { broken.run(setOf(TestId("[engine:junit-vintage]"))).toList() }
        val failure = events.single() as TestEvent.RunFailed
        assertTrue(failure.message.startsWith("Could not start the tests"), failure.message)
    }

    @Test
    fun aClasspathWithoutTheProbeIsReportedWithTheOutputOfTheProcess() {
        val broken = ProcessTestAdapter(setup(classpath = listOf(work.toString())))
        val failure = runBlocking { broken.discover().toList() }.single() as TestEvent.RunFailed
        assertTrue(failure.message.contains("ProbeKt"), failure.message)
    }

    @Test
    fun aBuildThatFailsStopsTheRunBeforeItStarts() {
        val broken =
            ProcessTestAdapter(
                setup(build = listOf(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-version-that-does-not-exist")),
            )
        val failure = runBlocking { broken.run(setOf(TestId("x"))).toList() }.single() as TestEvent.RunFailed
        assertTrue(failure.message.startsWith("Could not compile the tests"), failure.message)
        assertTrue(ran().isEmpty())
    }

    private fun childProcesses(): Set<Long> =
        ProcessHandle
            .current()
            .descendants()
            .filter { it.isAlive }
            .map { it.pid() }
            .toList()
            .toSet()
}

private const val TIMEOUT = 60_000L
