package io.github.uilens.kmp.manager

import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import io.github.uilens.kmp.core.Control
import io.github.uilens.kmp.runtime.ActionCall
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private enum class Size { Small, Large }

class ControlValuesTest {
    @Test
    fun aColourIsWrittenAsItsHexCodeWithTheAlphaOnlyWhenItIsNotOpaque() {
        assertEquals("#FF0000", Color.Red.toHex())
        assertEquals("#0A0B0C", Color(0xFF0A0B0C).toHex())
        assertEquals("#80112233", Color(0x80112233).toHex())
        assertEquals("#00000000", Color.Transparent.toHex())
    }

    @Test
    fun aHexCodeIsReadWithOrWithoutTheHashAndInEitherCase() {
        assertEquals(Color(0xFF00FF7F), parseHex("#00FF7F"))
        assertEquals(Color(0xFF00FF7F), parseHex(" 00ff7f "))
        assertEquals(Color(0x80112233), parseHex("#80112233"))
    }

    @Test
    fun textThatIsNotAHexCodeNamesNoColour() {
        for (text in listOf("", "#", "#12", "#12345", "#1234567", "#GG0000", "red", "+1234567", "#123456789")) {
            assertNull(parseHex(text), text)
        }
    }

    @Test
    fun theTextOfANumberFieldIsANumberWhenItIsOne() {
        assertEquals(7L, numberOrText("7"))
        assertEquals(-3L, numberOrText(" -3 "))
        assertEquals(2.25, numberOrText("2.25"))
        assertEquals("abc", numberOrText("abc"))
        assertEquals("", numberOrText(""))
        assertEquals("NaN", numberOrText("NaN"))
    }

    @Test
    fun aRangeGivesTheValueOnTheNearestStep() {
        val range = Control.Range(0.0, 16.0, 2.0)

        assertEquals(0.0, range.valueAt(0f))
        assertEquals(16.0, range.valueAt(1f))
        assertEquals(8.0, range.valueAt(0.5f))
        assertEquals(8.0, range.valueAt(0.55f))
        assertEquals(10.0, range.valueAt(0.6f))
        assertEquals(0.0, range.valueAt(-1f))
        assertEquals(16.0, range.valueAt(2f))
    }

    @Test
    fun theStepsOfARangeAddUpWithoutRoundingNoise() {
        val range = Control.Range(0.0, 1.0, 0.1)

        assertEquals(0.3, range.valueAt(0.3f))
        assertEquals(0.7, range.valueAt(0.7f))
    }

    @Test
    fun theLastStepOfARangeIsTheOneThatFitsUnderTheMaximum() {
        assertEquals(9.0, Control.Range(0.0, 10.0, 3.0).valueAt(1f))
    }

    @Test
    fun aValueSitsOnTheRangeWhereItIsAndAtAnEndWhenItIsOutside() {
        val range = Control.Range(10.0, 20.0, 1.0)

        assertEquals(0.5f, range.fractionOf(15.0))
        assertEquals(0f, range.fractionOf(-4.0))
        assertEquals(1f, range.fractionOf(99.0))
    }

    @Test
    fun aValueIsShownByItsNameWhereItHasOne() {
        assertEquals("Large", display(Size.Large))
        assertEquals("#0000FF", display(Color.Blue))
        assertEquals("BottomEnd", display(Alignment.BottomEnd))
        assertEquals("Start", display(Alignment.Start))
        assertEquals("Bottom", display(Alignment.Bottom))
        assertEquals("42", display(42))
        assertEquals("null", display(null))
    }

    @Test
    fun aCallIsWrittenAsCodeWouldWriteIt() {
        assertEquals("onClick()", ActionCall("onClick").text())
        assertEquals("onPick(\"red\", 40, Large, null)", ActionCall("onPick", listOf("red", 40, Size.Large, null)).text())
        assertEquals("onTint(#0000FF)", ActionCall("onTint", listOf(Color.Blue)).text())
    }
}
