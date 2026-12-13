package io.github.uilens.kmp.sample

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class ButtonVariant { Primary, Secondary, Danger }

/**
 * @param loading shows a spinner next to the text and ignores clicks, for the time the action
 * the button started is still running.
 */
@Composable
fun AcmeButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.Primary,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val colors = AcmeTheme.colors
    val container =
        when (variant) {
            ButtonVariant.Primary -> colors.primary
            ButtonVariant.Secondary -> colors.surface
            ButtonVariant.Danger -> colors.error
        }
    val content = if (variant == ButtonVariant.Secondary) colors.text else colors.onPrimary
    Row(
        modifier
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .clip(ButtonShape)
            .background(container)
            .then(if (variant == ButtonVariant.Secondary) Modifier.border(1.dp, colors.outline, ButtonShape) else Modifier)
            .clickable(enabled = enabled && !loading, role = Role.Button, onClick = onClick)
            .defaultMinSize(minWidth = 64.dp, minHeight = 40.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (loading) Spinner(content)
        BasicText(text, style = AcmeTheme.typography.label.copy(color = content))
    }
}

/** An arc that keeps turning: something is in progress and its length is not known. */
@Composable
fun Spinner(
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 16.dp,
) {
    val turn by rememberInfiniteTransition().animateFloat(
        initialValue = 0f,
        targetValue = FULL_TURN,
        animationSpec = infiniteRepeatable(tween(durationMillis = 900, easing = LinearEasing)),
    )
    Canvas(modifier.size(size)) {
        drawArc(color, startAngle = turn, sweepAngle = SPINNER_SWEEP, useCenter = false, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
    }
}

private val ButtonShape = RoundedCornerShape(8.dp)
private const val FULL_TURN = 360f
private const val SPINNER_SWEEP = 270f
