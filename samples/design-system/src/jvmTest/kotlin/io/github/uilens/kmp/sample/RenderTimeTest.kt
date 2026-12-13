package io.github.uilens.kmp.sample

import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.uilens.kmp.core.AlignmentAxis
import io.github.uilens.kmp.core.ArgType
import io.github.uilens.kmp.core.Control
import io.github.uilens.kmp.manager.Manager
import io.github.uilens.kmp.manager.ManagerState
import io.github.uilens.kmp.runtime.Arg
import io.github.uilens.kmp.runtime.RenderSample
import io.github.uilens.kmp.runtime.RenderTelemetry
import io.github.uilens.kmp.runtime.StoryHostState
import io.github.uilens.kmp.runtime.medianTime
import uilens.generated.UILensRegistry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The promise that a changed property shows in under 100 ms, held against every story of the
 * sample: each arg that can be edited is changed a number of times in the catalog, and the
 * catalog's own telemetry says how long each change took to show.
 */
@OptIn(ExperimentalTestApi::class)
class RenderTimeTest {
    @Test
    fun aChangedArgShowsWithinTheBudgetForEveryKindOfControl() =
        runComposeUiTest {
            val host = StoryHostState(UILensRegistry)
            val state = ManagerState(UILensRegistry.index())
            setContent { Manager(state, host) }
            val samples = mutableMapOf<String, MutableList<RenderSample>>()

            for (story in UILensRegistry.index().stories) {
                state.select(story.id)
                waitForIdle()
                val args = checkNotNull(host.instance(story.id)).args
                for (arg in args.all.filter { it.spec.control != Control.ReadOnly }) {
                    host.telemetry.clear()
                    repeat(CHANGES) {
                        args.set(arg.spec.name, arg.anotherValue())
                        waitForIdle()
                    }
                    val measured = host.telemetry.samples.toList()
                    assertEquals(
                        List(CHANGES) { story.id to arg.spec.name },
                        measured.map { it.story to it.arg },
                        "Each change of ${story.id} ${arg.spec.name} is one sample",
                    )
                    samples.getOrPut(arg.spec.control.kind) { mutableListOf() } += measured
                }
                // A value that breaks the story would time the error message, not the story.
                assertTrue(onAllNodes(hasText("failed:", substring = true)).fetchSemanticsNodes().isEmpty(), "${story.id} failed")
            }

            val medians = samples.mapValues { (_, times) -> checkNotNull(times.medianTime()) }
            println("Median time to show a changed arg, by control: " + medians.entries.joinToString { "${it.key} ${it.value}" })
            assertEquals(setOf("text", "switch", "select", "number", "range", "color", "alignment"), medians.keys)
            val late = medians.filterValues { it > RenderTelemetry.BUDGET }
            assertTrue(late.isEmpty(), "Over the budget of ${RenderTelemetry.BUDGET}: $late")
        }

    private companion object {
        // Enough for the median to leave out the first changes, which run before the JIT has
        // compiled the story.
        const val CHANGES = 15
    }
}

/** A value the arg accepts that is not the one it has, so that setting it changes what is drawn. */
private fun Arg<*>.anotherValue(): Any {
    val control = spec.control
    return when (val type = spec.type) {
        ArgType.Text -> if (value == default) "$default!" else checkNotNull(default)
        ArgType.Boolean -> value != true
        ArgType.Integer, ArgType.Decimal -> (value as Number).anotherNumber(control as? Control.Range)
        is ArgType.Enum -> type.options.otherThan((value as Enum<*>).name)
        ArgType.Color -> listOf(Color.Magenta, Color.Cyan).otherThan(value)
        is ArgType.Alignment -> type.axis.alignments().otherThan(value)
        is ArgType.Other -> error("${spec.name} cannot be edited")
    }
}

private fun <T : Any> List<T>.otherThan(current: Any?): T = first { it != current }

/** The next step of the slider, back at its start after the end; one more or one less without a slider. */
private fun Number.anotherNumber(range: Control.Range?): Double {
    val current = toDouble()
    return when {
        range == null -> if (current.toLong() % 2 == 0L) current + 1 else current - 1
        current + range.step <= range.max -> current + range.step
        else -> range.min
    }
}

private fun AlignmentAxis.alignments(): List<Any> =
    when (this) {
        AlignmentAxis.Horizontal -> listOf(Alignment.Start, Alignment.End)
        AlignmentAxis.Vertical -> listOf(Alignment.Top, Alignment.Bottom)
        AlignmentAxis.Both -> listOf(Alignment.TopStart, Alignment.BottomEnd)
    }
