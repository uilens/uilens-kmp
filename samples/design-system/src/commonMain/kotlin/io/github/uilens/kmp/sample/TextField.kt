package io.github.uilens.kmp.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp

/**
 * A single-line field with a label above it.
 *
 * @param error shown under the field, which is outlined in the error colour; null when the value is fine.
 * @param maxLength input that would make the value longer is ignored.
 */
@Composable
fun AcmeTextField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    label: String = "",
    placeholder: String = "",
    error: String? = null,
    enabled: Boolean = true,
    maxLength: Int = Int.MAX_VALUE,
) {
    val colors = AcmeTheme.colors
    val typography = AcmeTheme.typography
    Column(modifier.alpha(if (enabled) 1f else DISABLED_ALPHA), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (label.isNotEmpty()) BasicText(label, style = typography.label.copy(color = colors.muted))
        BasicTextField(
            state = state,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(colors.surface, FieldShape)
                    .border(1.dp, if (error == null) colors.outline else colors.error, FieldShape)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            enabled = enabled,
            inputTransformation = remember(maxLength) { InputTransformation.maxLengthReject(maxLength.coerceAtLeast(0)) },
            textStyle = typography.body.copy(color = colors.text),
            lineLimits = TextFieldLineLimits.SingleLine,
            cursorBrush = SolidColor(colors.primary),
            decorator = { field ->
                Box {
                    if (state.text.isEmpty()) BasicText(placeholder, style = typography.body.copy(color = colors.muted))
                    field()
                }
            },
        )
        if (error != null) BasicText(error, style = typography.label.copy(color = colors.error))
    }
}

private val FieldShape = RoundedCornerShape(8.dp)
