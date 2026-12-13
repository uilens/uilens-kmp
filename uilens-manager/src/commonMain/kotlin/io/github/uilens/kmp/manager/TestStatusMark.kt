package io.github.uilens.kmp.manager

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.uilens.kmp.core.TestStatus

/** The glyph of a status in its colour; read out as its word. */
@Composable
internal fun StatusGlyph(
    status: TestStatus,
    modifier: Modifier = Modifier,
) {
    Label(
        status.glyph,
        modifier.width(GlyphWidth).semantics { contentDescription = status.word },
        ManagerType.smallStrong,
        statusColor(status),
    )
}

@Composable
internal fun statusColor(status: TestStatus): Color {
    val colors = ManagerTheme.colors
    return when (status) {
        TestStatus.Passed -> colors.ok
        TestStatus.Failed -> colors.error
        TestStatus.Running, TestStatus.Queued -> colors.accentInk
        TestStatus.NotRun, TestStatus.Skipped, TestStatus.Cancelled -> colors.muted
    }
}

/** How long a test took, as a person reads it. */
internal fun duration(millis: Long): String =
    if (millis < MILLIS_PER_SECOND) "$millis ms" else "${millis / MILLIS_PER_SECOND}.${millis % MILLIS_PER_SECOND / TENTH} s"

private val GlyphWidth = 14.dp
private const val MILLIS_PER_SECOND = 1000
private const val TENTH = 100
