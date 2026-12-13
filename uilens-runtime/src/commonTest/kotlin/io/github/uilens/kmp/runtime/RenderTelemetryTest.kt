package io.github.uilens.kmp.runtime

import io.github.uilens.kmp.core.StoryId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource

class RenderTelemetryTest {
    private val clock = TestTimeSource()
    private val telemetry = RenderTelemetry(capacity = 3, clock)
    private val button = StoryId("button--primary")
    private val card = StoryId("card--plain")

    private fun render(
        story: StoryId,
        arg: String?,
        millis: Int,
    ) {
        telemetry.changed(story, arg)
        clock += millis.milliseconds
        telemetry.drawn(story)
    }

    @Test
    fun aChangeOfAStoryOnShowIsTimedUntilTheStoryIsDrawn() {
        telemetry.show(button)

        render(button, "label", 7)

        // toList: off the JVM a state list does not equal a plain one.
        assertEquals(listOf(RenderSample(button, "label", 7.milliseconds)), telemetry.samples.toList())
    }

    @Test
    fun changesBeforeOneDrawingAreOneSampleTimedFromTheFirst() {
        telemetry.show(button)

        telemetry.changed(button, "label")
        clock += 4.milliseconds
        telemetry.changed(button, "enabled")
        clock += 2.milliseconds
        telemetry.drawn(button)
        telemetry.drawn(button)

        assertEquals(listOf(RenderSample(button, "label", 6.milliseconds)), telemetry.samples.toList())
    }

    @Test
    fun aDrawingWithoutAChangeIsNotASample() {
        telemetry.show(button)

        telemetry.drawn(button)
        render(button, null, 1)
        telemetry.drawn(button)

        assertEquals(listOf(RenderSample(button, null, 1.milliseconds)), telemetry.samples.toList())
    }

    @Test
    fun aStoryThatIsNotOnShowIsNotTimed() {
        telemetry.changed(card, "title")
        telemetry.show(card)
        clock += 900.milliseconds
        telemetry.drawn(card)

        assertEquals(emptyList(), telemetry.samples.toList())
    }

    @Test
    fun aChangeTheHostNeverDrewIsDroppedWhenTheStoryLeaves() {
        telemetry.show(card)
        telemetry.changed(card, "title")
        telemetry.hide(card)

        telemetry.show(card)
        clock += 900.milliseconds
        telemetry.drawn(card)

        assertEquals(emptyList(), telemetry.samples.toList())
    }

    @Test
    fun aStoryShownTwiceIsTimedUntilBothHostsLeft() {
        telemetry.show(button)
        telemetry.show(button)
        telemetry.hide(button)

        render(button, "label", 3)
        telemetry.hide(button)
        render(button, "label", 3)

        assertEquals(1, telemetry.samples.size)
    }

    @Test
    fun eachStoryIsTimedOnItsOwn() {
        telemetry.show(button)
        telemetry.show(card)

        telemetry.changed(button, "label")
        clock += 5.milliseconds
        telemetry.changed(card, "title")
        clock += 5.milliseconds
        telemetry.drawn(card)
        telemetry.drawn(button)

        assertEquals(listOf(RenderSample(card, "title", 5.milliseconds)), telemetry.of(card))
        assertEquals(listOf(RenderSample(button, "label", 10.milliseconds)), telemetry.of(button))
    }

    @Test
    fun onlyTheLastSamplesAreKeptAndClearDropsThem() {
        telemetry.show(button)

        (1..4).forEach { render(button, "label", it) }

        assertEquals(listOf(2, 3, 4).map { it.milliseconds }, telemetry.samples.map { it.time })
        telemetry.clear()
        assertEquals(0, telemetry.samples.size)
        assertFailsWith<IllegalArgumentException> { RenderTelemetry(capacity = 0, clock) }
    }

    @Test
    fun theMedianIsTheTimeInTheMiddle() {
        telemetry.show(button)
        assertNull(telemetry.samples.medianTime())

        listOf(9, 1, 80).forEach { render(button, "label", it) }
        assertEquals(9.milliseconds, telemetry.samples.medianTime())

        render(button, "label", 20)
        // 9, 80 and 20 are left; of an even number the later one would be taken.
        assertEquals(20.milliseconds, telemetry.samples.medianTime())
        assertEquals(80.milliseconds, telemetry.samples.take(2).medianTime())
    }
}
