package io.github.uilens.kmp.manager

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.uilens.kmp.core.ArtifactRole
import io.github.uilens.kmp.core.StoryId
import io.github.uilens.kmp.core.TestArtifact
import io.github.uilens.kmp.core.TestEvent
import io.github.uilens.kmp.core.TestId
import io.github.uilens.kmp.core.TestNode
import io.github.uilens.kmp.core.TestResult
import io.github.uilens.kmp.core.TestStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * A test engine as the catalog uses it. An adapter is thin: it turns the engine's own tree and
 * events into [TestEvent]s and does not run tests itself.
 *
 * Both flows are cold: collecting one starts the work, and cancelling the collector cancels it.
 * An adapter that cannot start reports [TestEvent.RunFailed] rather than throwing.
 */
public interface TestAdapter {
    /** What the panel calls the engine, such as "JUnit Platform". */
    public val name: String

    /** Finds the tests: one [TestEvent.Discovered], then [TestEvent.Done]. */
    public fun discover(): Flow<TestEvent>

    /**
     * Runs exactly [ids], tests or groups, and nothing else: [TestEvent.Discovered] with the
     * tree as it is now, then [TestEvent.Started] and [TestEvent.Finished] for each test, then
     * [TestEvent.Done].
     */
    public fun run(ids: Set<TestId>): Flow<TestEvent>

    /**
     * Writes [actual], the image a failed screenshot check made, over [golden], the image it was
     * checked against, because the user asked for it. A run never writes a golden; this is the
     * only way the catalog changes one.
     *
     * @return null when the golden was written; otherwise why it was not, for the user to read.
     */
    public suspend fun acceptGolden(
        golden: TestArtifact,
        actual: TestArtifact,
    ): String? = "$name does not change goldens"
}

/** Where the user's "Accept as golden" on a test stands. */
internal sealed interface Acceptance {
    data object Writing : Acceptance

    data object Written : Acceptance

    data class Refused(
        val reason: String,
    ) : Acceptance
}

/** The golden and the actual image of a failed screenshot check in [result], when it has both. */
internal fun goldenPair(result: TestResult?): Pair<TestArtifact, TestArtifact>? {
    val artifacts = result?.takeIf { it.status == TestStatus.Failed }?.artifacts.orEmpty()
    val golden = artifacts.firstOrNull { it.role == ArtifactRole.Expected }
    val actual = artifacts.firstOrNull { it.role == ArtifactRole.Actual }
    return if (golden != null && actual != null) golden to actual else null
}

/** The user's "Accept as golden" on each test, and the writing of it through [adapter]. */
@Stable
internal class Acceptances(
    private val adapter: TestAdapter,
    private val scope: CoroutineScope,
) {
    private val states = mutableStateMapOf<TestId, Acceptance>()

    operator fun get(id: TestId): Acceptance? = states[id]

    /**
     * Writes the actual image of the failed screenshot check [id], whose result is [result],
     * over its golden, once. The result stays as it was: it is the next run that says whether
     * the screen now matches.
     */
    fun accept(
        id: TestId,
        result: TestResult?,
    ) {
        val (golden, actual) = goldenPair(result) ?: return
        if (states[id] == Acceptance.Writing || states[id] == Acceptance.Written) return
        states[id] = Acceptance.Writing
        scope.launch { states[id] = adapter.acceptGolden(golden, actual)?.let(Acceptance::Refused) ?: Acceptance.Written }
    }

    fun forget(id: TestId) {
        states -= id
    }

    fun keepOnly(ids: Set<TestId>) {
        states.keys.retainAll(ids)
    }
}

/**
 * The tests the panel shows: the tree an adapter found, where each test stands, the results of
 * the last run, and the row that is selected. One run at a time.
 *
 * @param scope where discovery and runs are collected; cancelled with the panel.
 */
@Stable
internal class TestsState(
    val adapter: TestAdapter,
    private val scope: CoroutineScope,
) {
    /** The tests as the adapter found them last. */
    var tree: TestTree by mutableStateOf(TestTree(emptyList()))
        private set

    val nodes: List<TestNode> get() = tree.nodes

    private val statuses = mutableStateMapOf<TestId, TestStatus>()
    private val results = mutableStateMapOf<TestId, TestResult>()
    val acceptances = Acceptances(adapter, scope)

    var selected: TestId? by mutableStateOf(null)
        private set

    /** Why the last discovery or run could not happen; null when it could. */
    var problem: String? by mutableStateOf(null)
        private set

    var discovering: Boolean by mutableStateOf(false)
        private set

    var collapsed: Set<TestId> by mutableStateOf(emptySet())
        private set

    private var job: Job? = null

    var running: Boolean by mutableStateOf(false)
        private set

    // The row and the time of the last click, to tell a double click: a click selects at once.
    private var lastClick: Pair<TestId, TimeMark>? = null

    fun result(id: TestId): TestResult? = results[id]

    /** Where [id] stands; for a group, what its tests add up to. */
    fun status(id: TestId): TestStatus {
        val node = tree.node(id)
        return when {
            node == null -> TestStatus.NotRun
            node.isTest -> statuses[id] ?: TestStatus.NotRun
            else -> combined(tree.testsUnder(id).map { statuses[it.id] ?: TestStatus.NotRun })
        }
    }

    /** A click on the row of [id]: it selects the row, and a second one soon after runs it. */
    fun click(id: TestId) {
        val last = lastClick
        if (last != null && last.first == id && last.second.elapsedNow() < DoubleClick) {
            lastClick = null
            run(setOf(id))
        } else {
            lastClick = id to TimeSource.Monotonic.markNow()
            selected = id
        }
    }

    fun toggle(id: TestId) {
        collapsed = if (id in collapsed) collapsed - id else collapsed + id
    }

    /** Opens or folds the selected group, as the right and left arrows do. */
    fun fold(open: Boolean) {
        val node = tree.node(selected)
        if (node != null && !node.isTest && (node.id in collapsed) == open) toggle(node.id)
    }

    /** Moves the selection [by] rows, as the arrow keys do. */
    fun move(by: Int) {
        val rows = tree.rows(collapsed)
        if (rows.isEmpty()) return
        val at = rows.indexOfFirst { it.node.id == selected }
        val next = if (at < 0) 0 else (at + by).coerceIn(0, rows.lastIndex)
        selected = rows[next].node.id
    }

    /** Finds the tests again; a run in progress keeps going. */
    fun discover() {
        if (discovering) return
        discovering = true
        scope.launch {
            try {
                adapter.discover().collect { apply(it, asked = emptySet()) }
            } finally {
                discovering = false
            }
        }
    }

    /**
     * Runs [ids] and only them. A failed test keeps its golden: the adapter reports, it never
     * records. Nothing happens while another run is going.
     */
    fun run(ids: Set<TestId>) {
        if (running || ids.isEmpty()) return
        val asked = ids.flatMap { tree.testsUnder(it) }.map { it.id }.toSet()
        problem = null
        for (id in asked) {
            statuses[id] = TestStatus.Queued
            results -= id
            acceptances.forget(id)
        }
        running = true
        job =
            scope.launch {
                try {
                    adapter.run(ids).collect { apply(it, asked) }
                } finally {
                    running = false
                    // A test still waiting when the run ends was cancelled, or never started
                    // because the engine could not.
                    finishWaiting(asked, if (problem == null) TestStatus.Cancelled else TestStatus.NotRun)
                }
            }
    }

    fun cancel() {
        job?.cancel()
    }

    private fun finishWaiting(
        asked: Set<TestId>,
        status: TestStatus,
    ) {
        for (id in asked) {
            if (statuses[id] == TestStatus.Queued || statuses[id] == TestStatus.Running) {
                statuses[id] = status
                if (status.isFinal) results[id] = TestResult(status)
            }
        }
    }

    private fun apply(
        event: TestEvent,
        asked: Set<TestId>,
    ) {
        when (event) {
            is TestEvent.Discovered -> {
                tree = TestTree(event.nodes)
                // Results of tests that are gone are dropped; those of the rest stay.
                val known = event.nodes.map { it.id }.toSet()
                statuses.keys.retainAll(known + asked)
                results.keys.retainAll(known + asked)
                acceptances.keepOnly(known)
                if (selected !in known) selected = null
            }

            is TestEvent.Registered -> {
                if (tree.node(event.node.id) == null) tree = TestTree(nodes + event.node)
            }

            is TestEvent.Started -> {
                statuses[event.id] = TestStatus.Running
            }

            is TestEvent.Finished -> {
                statuses[event.id] = event.result.status
                results[event.id] = event.result
            }

            is TestEvent.RunFailed -> {
                problem = event.message
            }

            // The end of the run is the end of the flow; the tests still waiting are seen to there.
            TestEvent.Done -> {}
        }
    }
}

/** The tests an adapter found, with the questions the panel asks of them. */
@Immutable
internal class TestTree(
    val nodes: List<TestNode>,
) {
    private val byId = nodes.associateBy { it.id }
    private val children = nodes.groupBy { it.parent }

    fun childrenOf(id: TestId?): List<TestNode> = children[id].orEmpty()

    fun node(id: TestId?): TestNode? = id?.let(byId::get)

    /** The tests of [id]: itself when it is a test, else every test under it. */
    fun testsUnder(id: TestId): List<TestNode> {
        val node = node(id)
        return when {
            node == null -> emptyList()
            node.isTest -> listOf(node)
            else -> childrenOf(id).flatMap { testsUnder(it.id) }
        }
    }

    /** The tests that say they are about [story], or whose groups say so. */
    fun testsOf(story: StoryId): List<TestNode> =
        nodes.filter { test -> test.isTest && generateSequence(test) { node(it.parent) }.any { story in it.stories } }

    /** The rows as they are shown: a group's children follow it unless it is in [collapsed]. */
    fun rows(collapsed: Set<TestId>): List<TestRow> {
        val rows = mutableListOf<TestRow>()

        fun add(
            parent: TestId?,
            depth: Int,
        ) {
            for (node in childrenOf(parent)) {
                rows += TestRow(node, depth)
                if (!node.isTest && node.id !in collapsed) add(node.id, depth + 1)
            }
        }
        add(null, 0)
        return rows
    }
}

/** One row of the tree of tests. */
internal data class TestRow(
    val node: TestNode,
    val depth: Int,
)

/** What the statuses of the tests of a group add up to: the most pressing one. */
internal fun combined(statuses: List<TestStatus>): TestStatus =
    when {
        statuses.isEmpty() -> TestStatus.NotRun
        TestStatus.Running in statuses -> TestStatus.Running
        TestStatus.Queued in statuses -> TestStatus.Queued
        TestStatus.Failed in statuses -> TestStatus.Failed
        TestStatus.Cancelled in statuses -> TestStatus.Cancelled
        TestStatus.NotRun in statuses -> TestStatus.NotRun
        statuses.all { it == TestStatus.Skipped } -> TestStatus.Skipped
        else -> TestStatus.Passed
    }

/** The test tags of the Tests panel. */
internal object TestsTag {
    const val PANEL = "tests"
    const val TREE = "tests-tree"
    const val RUN_STORY = "tests-run-story"
    const val RUN_ALL = "tests-run-all"
    const val CANCEL = "tests-cancel"
    const val RELOAD = "tests-reload"
    const val ONLY_STORY = "tests-only-story"
    const val PROBLEM = "tests-problem"
    const val DETAILS = "tests-details"
    const val RUN_SELECTED = "tests-run-selected"
    const val MESSAGE = "tests-message"
    const val METRICS = "tests-metrics"
    const val ACCEPT = "tests-accept"
    const val ACCEPT_CONFIRM = "tests-accept-confirm"
    const val ACCEPT_CANCEL = "tests-accept-cancel"
    const val ACCEPTANCE = "tests-acceptance"
    const val VIEWER_OPEN = "tests-viewer-open"
    const val VIEWER = "diff-viewer"
    const val VIEWER_CLOSE = "diff-viewer-close"
    const val VIEWER_JUMP = "diff-viewer-jump"
    const val VIEWER_METRICS = "diff-viewer-metrics"
    const val VIEWER_ZOOM = "diff-viewer-zoom"
    const val VIEWER_ZOOM_IN = "diff-viewer-zoom-in"
    const val VIEWER_ZOOM_OUT = "diff-viewer-zoom-out"
    const val VIEWER_FIT = "diff-viewer-fit"

    /** An image in the viewer: "Golden", "Actual" or "Diff". */
    fun picture(name: String): String = "diff-picture:$name"

    fun row(id: TestId): String = "test:$id"

    fun status(id: TestId): String = "test-status:$id"

    /** The arrow that folds a group. */
    fun fold(id: TestId): String = "test-fold:$id"

    fun artifact(role: ArtifactRole): String = "artifact:${role.name}"
}

private val DoubleClick = 400.milliseconds
