package io.github.uilens.kmp.manager

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.uilens.kmp.core.StoryId
import io.github.uilens.kmp.runtime.RenderSample
import io.github.uilens.kmp.runtime.RenderTelemetry
import io.github.uilens.kmp.runtime.medianTime
import kotlin.time.Duration

internal const val RENDER_STATUS_TAG = "render-status"

/** The line at the foot of the manager: how fast [story] shows an arg that was changed. */
@Composable
internal fun StatusLine(
    telemetry: RenderTelemetry,
    story: StoryId,
    modifier: Modifier = Modifier,
) {
    val colors = ManagerTheme.colors
    val status = renderStatus(telemetry.of(story))
    Row(
        modifier.height(StatusHeight).background(colors.chrome).padding(horizontal = Inset),
        Arrangement.spacedBy(DotGap),
        Alignment.CenterVertically,
    ) {
        // No dot until there is a time to judge.
        if (status.measured) Box(Modifier.size(DotSize).background(if (status.late) colors.error else colors.ok, CircleShape))
        Label(
            status.text,
            Modifier.testTag(RENDER_STATUS_TAG),
            ManagerType.caption,
            if (status.late) colors.error else colors.muted,
        )
    }
}

/**
 * What the status line says about the samples of one story.
 *
 * @param late the story is over [RenderTelemetry.BUDGET]. The text says so too: the colour of
 * the line is not the only sign.
 * @param measured there is a sample to speak of.
 */
internal data class RenderStatus(
    val text: String,
    val late: Boolean,
    val measured: Boolean = true,
)

internal fun renderStatus(samples: List<RenderSample>): RenderStatus {
    val last = samples.lastOrNull()?.time
    val median = samples.medianTime()
    if (last == null || median == null) return RenderStatus("Render: no arg changed yet", late = false, measured = false)
    val changes = if (samples.size == 1) "1 change" else "${samples.size} changes"
    val text = "Render: ${last.inMilliseconds()} · median ${median.inMilliseconds()} of $changes"
    val budget = RenderTelemetry.BUDGET
    // One slow frame among fast ones is named as well: it is the one the person just saw.
    val late = last > budget || median > budget
    return RenderStatus(if (late) "$text · over the ${budget.inWholeMilliseconds} ms budget" else text, late)
}

/** As `4.2 ms`. Written out by hand: common code has no number formatting. */
internal fun Duration.inMilliseconds(): String {
    val tenths = (inWholeMicroseconds + ROUNDING) / MICROSECONDS_IN_A_TENTH
    return "${tenths / TENTHS}.${tenths % TENTHS} ms"
}

private const val MICROSECONDS_IN_A_TENTH = 100
private const val ROUNDING = MICROSECONDS_IN_A_TENTH / 2
private const val TENTHS = 10
private val StatusHeight = 24.dp
private val DotSize = 7.dp
private val DotGap = 6.dp
