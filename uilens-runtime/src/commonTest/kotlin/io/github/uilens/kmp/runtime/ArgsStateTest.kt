package io.github.uilens.kmp.runtime

import io.github.uilens.kmp.core.Control
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ArgsStateTest {
    @Test
    fun resettingAnUnknownArgDoesNotInvalidateTheStory() {
        val args = ArgsState { error("Unexpected change to $it") }
        val before = args.version
        args.reset("missing")
        assertEquals(before, args.version)
    }

    @Test
    fun aLongArgRejectsFloatingPointOverflowWithoutClamping() {
        val args = ArgsState()
        with(StoryScope(args) {}) {
            val count by arg(0L)
            args.set("count", Long.MIN_VALUE.toDouble())
            assertEquals(Long.MIN_VALUE, count)
            val pastMax = -Long.MIN_VALUE.toDouble()
            assertFailsWith<ArgRejectedException> { args.set("count", pastMax) }
            assertFailsWith<ArgRejectedException> { args.set("count", pastMax.toFloat()) }
            assertEquals(Long.MIN_VALUE, count)
            args.set("count", Long.MAX_VALUE)
            assertEquals(Long.MAX_VALUE, count)
        }
    }

    @Test
    fun aFloatRangeAcceptsBothDecimalEndpoints() {
        val args = ArgsState()
        with(StoryScope(args) {}) {
            val ratio by arg(0f, Control.Range(-0.1, 0.1, 0.1))
            args.set("ratio", 0.1)
            assertEquals(0.1f, ratio)
            args.set("ratio", -0.1f)
            assertEquals(-0.1f, ratio)
            assertFailsWith<ArgRejectedException> { args.set("ratio", 0.11) }
            assertEquals(-0.1f, ratio)
        }
    }
}
