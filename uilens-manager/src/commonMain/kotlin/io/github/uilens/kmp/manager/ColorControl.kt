package io.github.uilens.kmp.manager

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.github.skydoves.colorpicker.compose.AlphaSlider
import com.github.skydoves.colorpicker.compose.AlphaTile
import com.github.skydoves.colorpicker.compose.BrightnessSlider
import com.github.skydoves.colorpicker.compose.HsvColorPicker
import com.github.skydoves.colorpicker.compose.rememberColorPickerController
import io.github.uilens.kmp.runtime.Arg

/** This colour as `#RRGGBB`, or as `#AARRGGBB` when it is not opaque. */
internal fun Color.toHex(): String {
    val argb =
        toArgb()
            .toUInt()
            .toString(HEX)
            .padStart(ARGB_DIGITS, '0')
            .uppercase()
    return "#" + if (argb.startsWith("FF")) argb.drop(2) else argb
}

/** The colour [text] names as `#RRGGBB` or `#AARRGGBB`, with or without the `#`; null when it names none. */
internal fun parseHex(text: String): Color? {
    val digits = text.trim().removePrefix("#")
    val argb = if (digits.length == RGB_DIGITS) "FF$digits" else digits
    val isHex = argb.length == ARGB_DIGITS && argb.all { it in '0'..'9' || it.lowercaseChar() in 'a'..'f' }
    return if (isHex) Color(argb.toUInt(HEX).toInt()) else null
}

/**
 * The colour as eight bits a channel can hold it. What the picker gives is held to that, so that
 * the arg has exactly the colour its hex code names.
 */
private fun Color.eightBit(): Color = Color(toArgb())

/** The colour and its hex code; a click on the colour opens the wheel under them. */
@Composable
internal fun ColorControl(
    arg: Arg<*>,
    offer: (Any?) -> Unit,
) {
    val name = arg.spec.name
    val color = arg.value as? Color ?: Color.Black
    var open by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(ControlGap)) {
        Row(horizontalArrangement = Arrangement.spacedBy(ControlGap), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(SwatchSize)
                    .clip(SwatchShape)
                    .border(Hairline, ManagerTheme.colors.border, SwatchShape)
                    .clickable(role = Role.Button) { open = !open }
                    .testTag(ControlTag.swatch(name)),
            ) {
                // Over tiles, so that a colour that is not opaque shows how much it lets through.
                AlphaTile(Modifier, selectedColor = color, tileSize = TileSize)
            }
            // Text that is not a colour goes to the arg as it is, for the arg to say what is wrong.
            ValueField(arg::value, color.toHex(), Modifier.weight(1f).testTag(ControlTag.input(name))) { offer(parseHex(it) ?: it) }
        }
        if (open) Picker(color, Modifier.testTag(ControlTag.picker(name)), offer)
    }
}

/** The hue and saturation wheel with the brightness and the alpha under it. */
@Composable
private fun Picker(
    color: Color,
    modifier: Modifier = Modifier,
    onPick: (Color) -> Unit,
) {
    val controller = rememberColorPickerController()
    val stroke = with(LocalDensity.current) { ThumbStroke.toPx() }
    // A ring, so that the colour under the thumb is seen through it.
    val ring =
        remember(stroke) {
            Paint().apply {
                style = PaintingStyle.Stroke
                strokeWidth = stroke
                this.color = Color.White
            }
        }
    SideEffect {
        controller.wheelPaint = ring
        controller.wheelRadius = WheelThumb
    }
    // The arg changes from the hex field and from a reset too, and the wheel follows.
    LaunchedEffect(color) {
        if (controller.selectedColor.value.eightBit() != color) controller.selectByColor(color, fromUser = false)
    }
    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(ControlGap), Alignment.CenterHorizontally) {
        Box(Modifier.size(WheelSize)) {
            // Every change of the controller arrives here, those of the two sliders included.
            HsvColorPicker(Modifier, controller, onColorChanged = { if (it.fromUser) onPick(it.color.eightBit()) }, initialColor = color)
        }
        val border = ManagerTheme.colors.border
        BrightnessSlider(
            Modifier.fillMaxWidth().height(BarHeight),
            controller,
            borderRadius = BarHeight / 2,
            borderSize = Hairline,
            borderColor = border,
            initialColor = color,
            wheelRadius = BarThumb,
            wheelPaint = ring,
        )
        AlphaSlider(
            Modifier.fillMaxWidth().height(BarHeight),
            controller,
            borderRadius = BarHeight / 2,
            borderSize = Hairline,
            borderColor = border,
            initialColor = color,
            wheelRadius = BarThumb,
            wheelPaint = ring,
            tileSize = TileSize,
        )
    }
}

private const val HEX = 16
private const val RGB_DIGITS = 6
private const val ARGB_DIGITS = 8
private val SwatchSize = 30.dp
private val SwatchShape = RoundedCornerShape(6.dp)
private val TileSize = 6.dp
private val WheelSize = 180.dp
private val BarHeight = 22.dp
private val BarThumb = 8.dp
private val WheelThumb = 8.dp
private val ThumbStroke = 2.dp
