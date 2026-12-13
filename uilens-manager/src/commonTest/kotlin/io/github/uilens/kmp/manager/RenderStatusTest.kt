package io.github.uilens.kmp.manager

import io.github.uilens.kmp.core.StoryId
import io.github.uilens.kmp.runtime.RenderSample
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.microseconds
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class RenderStatusTest {
    private fun samples(times: List<Duration>) = times.map { RenderSample(StoryId("button--primary"), "label", it) }

    @Test
    fun aStoryNobodyChangedSaysSo() {
        assertEquals(RenderStatus("Render: no arg changed yet", late = false, measured = false), renderStatus(emptyList()))
    }

    @Test
    fun theLastTimeAndTheMedianAreGiven() {
        assertEquals(
            RenderStatus("Render: 4.2 ms · median 4.2 ms of 1 change", late = false),
            renderStatus(samples(listOf(4200.microseconds))),
        )
        assertEquals(
            RenderStatus("Render: 3.0 ms · median 9.0 ms of 3 changes", late = false),
            renderStatus(samples(listOf(9.milliseconds, 100.milliseconds, 3.milliseconds))),
        )
    }

    @Test
    fun aStoryOverTheBudgetIsMarkedInWords() {
        val over = "over the 100 ms budget"

        // The frame just seen was slow, though most are fast.
        assertEquals(
            RenderStatus("Render: 100.1 ms · median 2.0 ms of 3 changes · $over", late = true),
            renderStatus(samples(listOf(2.milliseconds, 2.milliseconds, 100_100.microseconds))),
        )
        // The frame just seen was fast, though most are slow.
        assertEquals(
            RenderStatus("Render: 2.0 ms · median 1500.0 ms of 3 changes · $over", late = true),
            renderStatus(samples(listOf(1.5.seconds, 2.seconds, 2.milliseconds))),
        )
    }

    @Test
    fun aTimeIsWrittenInMillisecondsRoundedToATenth() {
        assertEquals("0.0 ms", Duration.ZERO.inMilliseconds())
        assertEquals("0.0 ms", 49.microseconds.inMilliseconds())
        assertEquals("0.1 ms", 50.microseconds.inMilliseconds())
        assertEquals("16.7 ms", 16_666.microseconds.inMilliseconds())
        assertEquals("1000.0 ms", 1.seconds.inMilliseconds())
    }
}
