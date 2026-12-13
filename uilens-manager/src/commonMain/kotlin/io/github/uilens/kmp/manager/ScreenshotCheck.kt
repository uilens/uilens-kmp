package io.github.uilens.kmp.manager

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.uilens.kmp.core.ArtifactRole
import io.github.uilens.kmp.core.DiffMetrics
import io.github.uilens.kmp.core.TestArtifact
import io.github.uilens.kmp.core.TestId
import io.github.uilens.kmp.core.TestNode
import io.github.uilens.kmp.core.TestResult
import kotlin.math.roundToLong

/*
 * What the details of a failed screenshot check add to those of any test: how far the images
 * are apart, the images, and the way to accept the actual one as the golden.
 */

/**
 * What a screenshot check left: how many pixels changed, the images, the viewer that compares
 * them at full size, and "Accept as golden".
 */
@Composable
internal fun ColumnScope.ScreenshotCheck(
    state: TestsState,
    node: TestNode,
    result: TestResult,
    loadImage: ((String) -> ImageBitmap?)?,
) {
    result.metrics?.let { Label(it.text(), Modifier.testTag(TestsTag.METRICS), ManagerType.small, lines = 2) }
    val loaded = remember(result.artifacts, loadImage) { result.artifacts.associateWith { loadImage?.invoke(it.path) } }
    val images = diffImages(loaded)
    var viewing by remember(node.id, result) { mutableStateOf<DiffMode?>(null) }
    if (loaded.isNotEmpty()) Artifacts(loaded, images?.let { { mode: DiffMode -> viewing = mode } })
    if (images != null || goldenPair(result) != null) {
        if (images != null) OutlinedButton("Compare", Modifier.testTag(TestsTag.VIEWER_OPEN)) { viewing = DiffMode.SideBySide }
        AcceptGolden(state, node.id, stacked = true)
    }
    val mode = viewing
    if (mode != null && images != null) {
        DiffViewer(node.name, images, result.metrics, mode, onClose = { viewing = null }) { AcceptGolden(state, node.id) }
    }
}

/** The golden, the actual image and the diff of [loaded], when the first two could be read. */
private fun diffImages(loaded: Map<TestArtifact, ImageBitmap?>): DiffImages? {
    fun image(role: ArtifactRole) = loaded.entries.firstOrNull { it.key.role == role }?.value
    val golden = image(ArtifactRole.Expected)
    val actual = image(ArtifactRole.Actual)
    return if (golden != null && actual != null) DiffImages(golden, actual, image(ArtifactRole.Diff)) else null
}

/**
 * "Accept as golden" for the failed screenshot check [id]: it asks first, and only on a second,
 * explicit click writes the actual image over the golden. Then it says how that went.
 */
@Composable
internal fun AcceptGolden(
    state: TestsState,
    id: TestId,
    modifier: Modifier = Modifier,
    stacked: Boolean = false,
) {
    val colors = ManagerTheme.colors
    val result = state.result(id)
    val (golden, _) = goldenPair(result) ?: return
    var asking by remember(id, result) { mutableStateOf(false) }
    val acceptance = state.acceptances[id]
    val note: (@Composable () -> Unit)? =
        when {
            acceptance == Acceptance.Writing -> {
                { Label("Writing the golden…", Modifier.testTag(TestsTag.ACCEPTANCE), ManagerType.small, colors.muted) }
            }

            acceptance == Acceptance.Written -> {
                {
                    Label(
                        "The golden is written. Run the test again to check it.",
                        Modifier.testTag(TestsTag.ACCEPTANCE),
                        ManagerType.small,
                        lines = 2,
                    )
                }
            }

            asking -> {
                { Label("Write the actual image over ${golden.path.substringAfterLast('/')}?", style = ManagerType.small, lines = 2) }
            }

            else -> {
                (acceptance as? Acceptance.Refused)?.let { refused ->
                    { Label(refused.reason, Modifier.testTag(TestsTag.ACCEPTANCE), ManagerType.small, colors.error, lines = 3) }
                }
            }
        }
    val buttons: @Composable () -> Unit = {
        if (asking) {
            OutlinedButton("Accept", Modifier.testTag(TestsTag.ACCEPT_CONFIRM)) {
                asking = false
                state.acceptances.accept(id, result)
            }
            OutlinedButton("Cancel", Modifier.testTag(TestsTag.ACCEPT_CANCEL)) { asking = false }
        } else if (acceptance == null || acceptance is Acceptance.Refused) {
            OutlinedButton(
                "Accept as golden",
                Modifier.semantics { contentDescription = "Accept the actual image as the golden" }.testTag(TestsTag.ACCEPT),
            ) { asking = true }
        }
    }
    // In the narrow panel the words go above the buttons; in the viewer's header, before them.
    if (stacked) {
        Column(modifier, Arrangement.spacedBy(ArtifactGap)) {
            note?.invoke()
            Row(horizontalArrangement = Arrangement.spacedBy(ArtifactRowGap)) { buttons() }
        }
    } else {
        Row(modifier, Arrangement.spacedBy(ArtifactRowGap), Alignment.CenterVertically) {
            note?.let { Box(Modifier.weight(1f, fill = false)) { it() } }
            buttons()
        }
    }
}

/**
 * The images of a screenshot check side by side, each with its role under it. A click on one
 * opens it at full size with [open], when the images can be compared.
 */
@Composable
private fun ColumnScope.Artifacts(
    loaded: Map<TestArtifact, ImageBitmap?>,
    open: ((DiffMode) -> Unit)?,
) {
    val colors = ManagerTheme.colors
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(ArtifactRowGap)) {
        for ((artifact, image) in loaded.entries.sortedBy { it.key.role.ordinal }) {
            Column(Modifier.weight(1f).testTag(TestsTag.artifact(artifact.role)), Arrangement.spacedBy(ArtifactGap)) {
                val mode = if (artifact.role == ArtifactRole.Diff) DiffMode.Diff else DiffMode.SideBySide
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(ArtifactHeight)
                        .clip(ArtifactShape)
                        .border(Hairline, colors.border, ArtifactShape)
                        .background(colors.editor)
                        .clickable(enabled = open != null && image != null, role = Role.Button) { open?.invoke(mode) }
                        .semantics { if (open != null) contentDescription = "Open ${artifact.role.name.lowercase()} at full size" },
                    Alignment.Center,
                ) {
                    if (image != null) {
                        Image(image, artifact.role.name, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    } else {
                        Label(
                            artifact.path.substringAfterLast('/'),
                            Modifier.padding(ArtifactGap),
                            ManagerType.caption,
                            colors.muted,
                            lines = 3,
                        )
                    }
                }
                Label(artifact.role.name, style = ManagerType.caption, color = colors.muted)
            }
        }
    }
}

/** How many pixels changed, their share, and the box round them, for a person to read. */
internal fun DiffMetrics.text(): String {
    val where = box?.let { " · in ${it.width}×${it.height} at ${it.left},${it.top}" }.orEmpty()
    return "${grouped(changed)} of ${grouped(total)} pixels differ (${percent(ratio)})$where"
}

/** A count with its thousands apart, so that 2962440 reads as 2,962,440. */
internal fun grouped(count: Long): String =
    count
        .toString()
        .reversed()
        .chunked(GROUP)
        .joinToString(",")
        .reversed()

/** A share as a percentage to two places; a change too small for that is not shown as none. */
internal fun percent(ratio: Double): String {
    val hundredths = (ratio * HUNDREDTHS_OF_WHOLE).roundToLong()
    if (ratio > 0 && hundredths == 0L) return "under 0.01%"
    return "${hundredths / HUNDREDTHS}.${(hundredths % HUNDREDTHS).toString().padStart(2, '0')}%"
}

private val ArtifactRowGap = 6.dp
private val ArtifactGap = 4.dp
private val ArtifactHeight = 96.dp
private val ArtifactShape = RoundedCornerShape(6.dp)
private const val HUNDREDTHS_OF_WHOLE = 10_000
private const val HUNDREDTHS = 100
private const val GROUP = 3
