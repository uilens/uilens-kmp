package io.github.uilens.kmp.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline

/*
 * The tests of a project as UILens KMP shows them, whatever engine runs them. An adapter turns the
 * engine's own tree and events into these; the catalog knows nothing else about the engine.
 * They are also what an adapter's child process writes, one event per line.
 */

/**
 * Identifies a test or a group of tests, as the engine does: for JUnit it is the unique id, so a
 * parameterised invocation and two tests of the same name in different classes have ids of their
 * own, and the same test keeps its id between runs.
 */
@Serializable
@JvmInline
public value class TestId(
    public val value: String,
) {
    init {
        require(value.isNotBlank()) { "A test id must not be blank" }
    }

    override fun toString(): String = value
}

/**
 * A test or a group of them.
 *
 * @param parent the group this is in; null at the top of the tree.
 * @param isTest a test that runs, rather than a group of tests.
 * @param stories the stories the test is about, as it says itself; empty when it says nothing.
 * @param location where the test is declared, such as a class and a method, for a person to find it.
 */
@Serializable
public data class TestNode(
    val id: TestId,
    val name: String,
    val parent: TestId? = null,
    val isTest: Boolean = true,
    val stories: List<StoryId> = emptyList(),
    val location: String? = null,
)

/** Where a test stands. Every state has a word and a glyph of its own, so none is told by colour alone. */
@Serializable
public enum class TestStatus(
    public val word: String,
    public val glyph: String,
) {
    NotRun("Not run", "○"),
    Queued("Queued", "◷"),
    Running("Running", "▶"),
    Passed("Passed", "✓"),
    Failed("Failed", "✕"),
    Skipped("Skipped", "⊘"),
    Cancelled("Cancelled", "■"),
    ;

    /** The run of the test is over, one way or another. */
    public val isFinal: Boolean get() = this == Passed || this == Failed || this == Skipped || this == Cancelled
}

/** What an image of a screenshot check is. */
@Serializable
public enum class ArtifactRole { Expected, Actual, Diff, Other }

/** A file a test left behind, such as an image of a screenshot check. */
@Serializable
public data class TestArtifact(
    val role: ArtifactRole,
    val path: String,
    val name: String = role.name.lowercase(),
)

/** A box of pixels in an image: [left] and [top] are in it, [right] and [bottom] are just past it. */
@Serializable
public data class PixelBox(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    init {
        require(left in 0..<right && top in 0..<bottom) { "An empty or turned box: $left,$top to $right,$bottom" }
    }

    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

/**
 * How far an image is from its golden.
 *
 * @param changed the pixels that differ by more than the check allows a channel to move.
 * @param total the pixels of the image.
 * @param box the smallest box round every changed pixel; null when none changed.
 */
@Serializable
public data class DiffMetrics(
    val changed: Long,
    val total: Long,
    val box: PixelBox? = null,
) {
    init {
        require(changed in 0..total) { "$changed of $total pixels cannot have changed" }
    }

    /** The share of the pixels that changed, from 0 to 1. */
    val ratio: Double get() = if (total == 0L) 0.0 else changed.toDouble() / total
}

/**
 * How one run of a test ended.
 *
 * @param message why it failed or was skipped.
 * @param trace the stack trace of a failure, as the engine printed it.
 * @param metrics how far the image of a failed screenshot check is from its golden.
 */
@Serializable
public data class TestResult(
    val status: TestStatus,
    val durationMillis: Long = 0,
    val message: String? = null,
    val trace: String? = null,
    val artifacts: List<TestArtifact> = emptyList(),
    val metrics: DiffMetrics? = null,
) {
    init {
        require(status.isFinal) { "A result is final, not $status" }
    }
}

/** What an adapter reports while it discovers or runs tests. */
@Serializable
public sealed interface TestEvent {
    /** The tests the engine found. */
    @Serializable
    @SerialName("discovered")
    public data class Discovered(
        val nodes: List<TestNode>,
    ) : TestEvent

    /**
     * A test the engine made while it ran, such as an invocation of a parameterised JUnit
     * Jupiter test: those are known only once their template runs.
     */
    @Serializable
    @SerialName("registered")
    public data class Registered(
        val node: TestNode,
    ) : TestEvent

    @Serializable
    @SerialName("started")
    public data class Started(
        val id: TestId,
    ) : TestEvent

    @Serializable
    @SerialName("finished")
    public data class Finished(
        val id: TestId,
        val result: TestResult,
    ) : TestEvent

    /** The engine could not start or broke off: no result follows for the tests still waiting. */
    @Serializable
    @SerialName("failed-to-run")
    public data class RunFailed(
        val message: String,
    ) : TestEvent

    /** Every test that was asked for has a result. */
    @Serializable
    @SerialName("done")
    public data object Done : TestEvent
}

/**
 * An assertion error that carries files for the catalog to show, such as the expected, the
 * actual and the diff image of a screenshot check, and how far the images are apart. An adapter
 * finds it in a failure, or in the causes of one.
 */
public open class TestArtifactsError(
    message: String,
    public val artifacts: List<TestArtifact>,
    public val metrics: DiffMetrics? = null,
) : AssertionError(message)
