package io.github.uilens.kmp.manager

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import io.github.uilens.kmp.core.Control
import io.github.uilens.kmp.runtime.Arg
import kotlin.math.floor
import kotlin.math.round

/**
 * The value of this range at [fraction] of the way along it, moved to the nearest step. The
 * last step is the one that still fits under the maximum.
 */
internal fun Control.Range.valueAt(fraction: Float): Double {
    val last = floor((max - min) / step + 1 / PRECISION)
    val steps = round(fraction.coerceIn(0f, 1f) * (max - min) / step).coerceAtMost(last)
    // Steps such as 0.1 do not add up exactly; without this the value reads 0.30000000000000004.
    return round((min + steps * step) * PRECISION) / PRECISION
}

/** How far along this range [value] is, from 0 to 1. A value outside the range sits at its end. */
internal fun Control.Range.fractionOf(value: Double): Float = ((value - min) / (max - min)).toFloat().coerceIn(0f, 1f)

/** A slider over the range, and a field next to it for a value typed exactly. */
@Composable
internal fun RangeControl(
    arg: Arg<*>,
    range: Control.Range,
    offer: (Any?) -> Unit,
) {
    val name = arg.spec.name
    val value = (arg.value as? Number)?.toDouble() ?: range.min
    Row(horizontalArrangement = Arrangement.spacedBy(ControlGap), verticalAlignment = Alignment.CenterVertically) {
        Slider(range, value, Modifier.weight(1f).testTag(ControlTag.slider(name)), offer)
        ValueField(
            arg::value,
            arg.value.toString(),
            Modifier.width(NumberWidth).testTag(ControlTag.input(name)),
        ) { offer(numberOrText(it)) }
    }
}

@Composable
internal fun Slider(
    range: Control.Range,
    value: Double,
    modifier: Modifier = Modifier,
    onChange: (Double) -> Unit,
) {
    val colors = ManagerTheme.colors
    val change by rememberUpdatedState(onChange)
    val fraction = range.fractionOf(value)
    Box(
        modifier
            .height(SliderHeight)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), range.min.toFloat()..range.max.toFloat())
                setProgress { asked ->
                    change(range.valueAt(range.fractionOf(asked.toDouble())))
                    true
                }
            }.pointerInput(range) {
                val thumb = ThumbRadius.toPx()
                // The thumb stays inside the track, so the ends of the range are half a thumb in.
                val at = { x: Float -> range.valueAt((x - thumb) / (size.width - 2 * thumb)) }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    change(at(down.position.x))
                    drag(down.id) { moved ->
                        change(at(moved.position.x))
                        moved.consume()
                    }
                }
            }.drawBehind {
                val thumb = ThumbRadius.toPx()
                val y = size.height / 2
                val x = thumb + fraction * (size.width - 2 * thumb)
                drawLine(colors.border, Offset(thumb, y), Offset(size.width - thumb, y), TrackWidth.toPx(), StrokeCap.Round)
                drawLine(colors.accent, Offset(thumb, y), Offset(x, y), TrackWidth.toPx(), StrokeCap.Round)
                drawCircle(colors.accent, thumb, Offset(x, y))
            },
    )
}

private const val PRECISION = 1e9
private val SliderHeight = 24.dp
private val ThumbRadius = 7.dp
private val TrackWidth = 4.dp
private val NumberWidth = 72.dp
