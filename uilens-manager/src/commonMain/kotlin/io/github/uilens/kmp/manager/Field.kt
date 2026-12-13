package io.github.uilens.kmp.manager

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The box every input of the manager sits in.
 *
 * @param fill what is behind the input; the search field is one step darker than the rest.
 */
@Composable
internal fun FieldBox(
    modifier: Modifier = Modifier,
    fill: Color = ManagerTheme.colors.fillSubtle,
    padding: Dp = FieldPadding,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier
            .height(FieldHeight)
            .clip(FieldShape)
            .background(fill)
            .border(Hairline, ManagerTheme.colors.border, FieldShape)
            .padding(horizontal = padding),
        Alignment.CenterStart,
        content = content,
    )
}

/**
 * A text input for a value kept elsewhere. [text] is that value as the field writes it, and
 * [onEdit] gets what the user types, whether it makes a value or not.
 *
 * @param value reads the value where it is kept. It is called right after [onEdit] too, so it
 * has to read the state itself and not a copy taken when the field was composed.
 */
@Composable
internal fun ValueField(
    value: () -> Any?,
    text: String,
    modifier: Modifier = Modifier,
    onEdit: (String) -> Unit,
) {
    val colors = ManagerTheme.colors
    val field = remember { TextFieldState(text) }
    val edit by rememberUpdatedState(onEdit)
    val read by rememberUpdatedState(value)
    // The value the text of this field stands for. When another one is kept, it was changed
    // from elsewhere and the field shows that. While the two agree the user's text is left
    // alone: "1." is not rewritten to "1.0" under the caret.
    var own by remember { mutableStateOf(value()) }
    // What this field wrote itself, the text it starts with included: that is not the user's
    // input, and handing it on would set the value to the one it has.
    var written by remember { mutableStateOf<String?>(text) }
    val kept = value()
    LaunchedEffect(kept) {
        if (kept != own) {
            own = kept
            if (field.text.toString() != text) {
                written = text
                field.setTextAndPlaceCursorAtEnd(text)
            }
        }
    }
    LaunchedEffect(field) {
        snapshotFlow { field.text.toString() }.collect { typed ->
            if (typed != written) edit(typed)
            written = null
            own = read()
        }
    }
    BasicTextField(
        state = field,
        modifier = modifier,
        textStyle = ManagerType.body.copy(color = colors.text),
        lineLimits = TextFieldLineLimits.SingleLine,
        cursorBrush = SolidColor(colors.accent),
        decorator = { inner -> FieldBox { inner() } },
    )
}

/**
 * What the text of a number input stands for: a number when it is one, and the text itself when
 * it is not, for the arg to turn down and say why.
 */
internal fun numberOrText(text: String): Any {
    val trimmed = text.trim()
    return trimmed.toLongOrNull() ?: trimmed.toDoubleOrNull()?.takeIf { it.isFinite() } ?: text
}

internal val FieldShape = RoundedCornerShape(6.dp)
internal val FieldHeight = 28.dp
private val FieldPadding = 8.dp
