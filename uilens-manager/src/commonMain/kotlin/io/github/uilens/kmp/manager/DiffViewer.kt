package io.github.uilens.kmp.manager

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import io.github.uilens.kmp.core.Control
import io.github.uilens.kmp.core.DiffMetrics
import io.github.uilens.kmp.core.PixelBox
import kotlin.math.max
import kotlin.math.min

/** How the viewer shows a screenshot against its golden. */
internal enum class DiffMode(
    val label: String,
) {
    SideBySide("Side by side"),
    Overlay("Overlay"),
    Swipe("Swipe"),
    Diff("Diff"),
}

/** The images of a failed screenshot check, read; [diff] is missing when the sizes differ. */
internal class DiffImages(
    val golden: ImageBitmap,
    val actual: ImageBitmap,
    val diff: ImageBitmap?,
)

/**
 * The golden and the actual image of a failed screenshot check at full size, over the whole
 * window: side by side, one over the other, with a line to swipe, or the diff alone. They are
 * shown at a zoom where one pixel of the image is one of the screen at 100%, and the box round
 * the change is outlined in each. Esc or Close shuts it.
 *
 * @param accept the "Accept as golden" of the test, so it can be given here too.
 */
@Composable
internal fun DiffViewer(
    name: String,
    images: DiffImages,
    metrics: DiffMetrics?,
    initial: DiffMode,
    onClose: () -> Unit,
    accept: @Composable () -> Unit,
) {
    val colors = ManagerTheme.colors
    var mode by remember { mutableStateOf(if (images.diff == null && initial == DiffMode.Diff) DiffMode.SideBySide else initial) }
    // Null is "fit": the images fill the room the viewer has.
    var zoom by remember { mutableStateOf<Int?>(null) }
    var mix by remember { mutableFloatStateOf(HALF) }
    var jumps by remember { mutableIntStateOf(0) }
    val focus = remember { FocusRequester() }
    Popup(popupPositionProvider = WholeWindow, onDismissRequest = onClose, properties = PopupProperties(focusable = true)) {
        Column(
            Modifier
                .fillMaxSize()
                .background(colors.chrome)
                .semantics { paneTitle = "Compare with golden" }
                .focusRequester(focus)
                .focusable()
                .onKeyEvent { event ->
                    (event.type == KeyEventType.KeyDown && event.key == Key.Escape).also { if (it) onClose() }
                }.testTag(TestsTag.VIEWER),
        ) {
            Row(
                Modifier.fillMaxWidth().height(HeaderHeight).padding(horizontal = Inset),
                Arrangement.spacedBy(ViewerGap),
                Alignment.CenterVertically,
            ) {
                Label("Compare with golden", style = ManagerType.callout)
                Label(name, Modifier.weight(1f), ManagerType.small, colors.muted)
                accept()
                OutlinedButton("Close", Modifier.testTag(TestsTag.VIEWER_CLOSE), onClose)
            }
            Rule()
            ViewerToolbar(
                modes = DiffMode.entries.filter { it != DiffMode.Diff || images.diff != null },
                mode = mode,
                mix = mix,
                zoom = zoom,
                canJump = metrics?.box != null,
                onMode = { mode = it },
                onMix = { mix = it },
                onZoom = { zoom = it },
                onJump = { jumps++ },
            )
            metrics?.let { Label(it.text(), Modifier.padding(horizontal = Inset).testTag(TestsTag.VIEWER_METRICS), ManagerType.small) }
            Spacer(Modifier.height(ViewerToolbarPadding))
            Rule()
            DiffCanvas(images, metrics?.box, mode, mix, zoom, jumps, Modifier.weight(1f).fillMaxWidth()) { zoom = it }
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

/** How the images are compared, how the two are mixed, the jump to the change, and the zoom. */
@Composable
private fun ViewerToolbar(
    modes: List<DiffMode>,
    mode: DiffMode,
    mix: Float,
    zoom: Int?,
    canJump: Boolean,
    onMode: (DiffMode) -> Unit,
    onMix: (Float) -> Unit,
    onZoom: (Int?) -> Unit,
    onJump: () -> Unit,
) {
    val colors = ManagerTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Inset, vertical = ViewerToolbarPadding),
        Arrangement.spacedBy(ViewerGap),
        Alignment.CenterVertically,
    ) {
        Segments(MODE_CONTROL, modes.map { it.label to it }, mode) { onMode(it as DiffMode) }
        if (mode == DiffMode.Overlay || mode == DiffMode.Swipe) {
            Label(
                if (mode ==
                    DiffMode.Overlay
                ) {
                    "Actual over golden"
                } else {
                    "Golden | actual"
                },
                style = ManagerType.small,
                color = colors.muted,
            )
            Slider(MixRange, mix * PERCENT.toDouble(), Modifier.width(MixWidth).testTag(ControlTag.slider(MIX_CONTROL))) {
                onMix((it / PERCENT).toFloat())
            }
            Label("${(mix * PERCENT).toInt()}%", style = ManagerType.small)
        }
        Spacer(Modifier.weight(1f))
        if (canJump) OutlinedButton("Jump to change", Modifier.testTag(TestsTag.VIEWER_JUMP), onJump)
        ZoomButtons(zoom, onZoom)
    }
}

@Composable
private fun ZoomButtons(
    zoom: Int?,
    onZoom: (Int?) -> Unit,
) {
    val at = zoom ?: DEFAULT_ZOOM
    OutlinedButton("−", Modifier.semantics { contentDescription = "Zoom out" }.testTag(TestsTag.VIEWER_ZOOM_OUT)) {
        onZoom(ZoomLevels.lastOrNull { it < at } ?: ZoomLevels.first())
    }
    Label(zoom?.let { "$it%" } ?: "Fit", Modifier.width(ZoomLabelWidth).testTag(TestsTag.VIEWER_ZOOM), ManagerType.small)
    OutlinedButton("+", Modifier.semantics { contentDescription = "Zoom in" }.testTag(TestsTag.VIEWER_ZOOM_IN)) {
        onZoom(ZoomLevels.firstOrNull { it > at } ?: ZoomLevels.last())
    }
    if (zoom != null) OutlinedButton("Fit", Modifier.testTag(TestsTag.VIEWER_FIT)) { onZoom(null) }
}

/** The images as the [mode] lays them out, scrolled in both directions when they do not fit. */
@Composable
private fun DiffCanvas(
    images: DiffImages,
    box: PixelBox?,
    mode: DiffMode,
    mix: Float,
    zoom: Int?,
    jumps: Int,
    modifier: Modifier,
    onZoom: (Int) -> Unit,
) {
    val colors = ManagerTheme.colors
    val density = LocalDensity.current
    val horizontal = rememberScrollState()
    val vertical = rememberScrollState()
    BoxWithConstraints(modifier.background(colors.editor)) {
        val padding = with(density) { CanvasPadding.toPx() }
        val room = Size(constraints.maxWidth - 2 * padding, constraints.maxHeight - 2 * padding - with(density) { CaptionRoom.toPx() })
        val content = contentSize(images, mode, with(density) { ViewerGap.toPx() })
        val fit = min(room.width / content.width, room.height / content.height).coerceIn(MIN_FIT, MAX_FIT)
        // Pixels of the screen per pixel of the image.
        val scale = zoom?.let { it / PERCENT } ?: fit
        LaunchedEffect(jumps) {
            if (jumps == 0 || box == null) return@LaunchedEffect
            // The box is looked at closely, at the zoom where it takes most of the room.
            val target = closeZoom(box, room)
            val now = max(zoom ?: 0, target)
            if (now != zoom) onZoom(now)
            // The zoom is laid out first, so that the scroll knows how far it reaches.
            withFrameNanos {}
            val scaleNow = now / PERCENT
            horizontal.animateScrollTo(centred(box.left, box.width, scaleNow, padding, constraints.maxWidth))
            vertical.animateScrollTo(centred(box.top, box.height, scaleNow, padding, constraints.maxHeight))
        }
        Box(
            Modifier
                .fillMaxSize()
                .verticalScroll(vertical)
                .horizontalScroll(horizontal)
                .padding(CanvasPadding),
        ) {
            DiffLayout(images, box, mode, mix, scale)
        }
    }
}

/** The largest zoom at which [box] still takes no more than part of the [room]. */
private fun closeZoom(
    box: PixelBox,
    room: Size,
): Int =
    ZoomLevels.lastOrNull { it / PERCENT * box.width <= room.width * JUMP_SHARE && it / PERCENT * box.height <= room.height * JUMP_SHARE }
        ?: ZoomLevels.first()

/** The scroll that puts the middle of a span of the image in the middle of the [room]. */
private fun centred(
    start: Int,
    length: Int,
    scale: Float,
    padding: Float,
    room: Int,
): Int = ((start + length / 2f) * scale + padding - room / 2f).toInt().coerceAtLeast(0)

@Composable
private fun DiffLayout(
    images: DiffImages,
    box: PixelBox?,
    mode: DiffMode,
    mix: Float,
    scale: Float,
) {
    when (mode) {
        DiffMode.SideBySide -> {
            Row(horizontalArrangement = Arrangement.spacedBy(ViewerGap)) {
                Captioned("Golden") { Picture(images.golden, "Golden", scale, box) }
                Captioned("Actual") { Picture(images.actual, "Actual", scale, box) }
            }
        }

        DiffMode.Overlay -> {
            Box {
                Picture(images.golden, "Golden", scale, null)
                Picture(images.actual, "Actual", scale, box, alpha = mix)
            }
        }

        DiffMode.Swipe -> {
            Box {
                Picture(images.golden, "Golden", scale, null)
                Picture(images.actual, "Actual", scale, box, from = mix)
            }
        }

        DiffMode.Diff -> {
            images.diff?.let { Picture(it, "Diff", scale, box) }
        }
    }
}

@Composable
private fun Captioned(
    caption: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(CaptionGap)) {
        Label(caption, style = ManagerType.caption, color = ManagerTheme.colors.muted)
        content()
    }
}

/**
 * One image at [scale], its pixels kept square rather than smoothed. Only the part right of
 * [from], a share of its width, is drawn, with the line of the swipe there.
 */
@Composable
private fun Picture(
    image: ImageBitmap,
    name: String,
    scale: Float,
    box: PixelBox?,
    alpha: Float = 1f,
    from: Float = 0f,
) {
    val colors = ManagerTheme.colors
    val density = LocalDensity.current
    val width = with(density) { (image.width * scale).toDp() }
    val height = with(density) { (image.height * scale).toDp() }
    Image(
        image,
        name,
        Modifier
            .size(width, height)
            .drawWithContent {
                clipRect(left = size.width * from) { this@drawWithContent.drawContent() }
                if (from > 0f) {
                    val x = size.width * from
                    drawLine(colors.accent, Offset(x, 0f), Offset(x, size.height), SwipeLine.toPx())
                }
                box?.let {
                    drawRect(
                        colors.error,
                        Offset(it.left * scale, it.top * scale),
                        Size(it.width * scale, it.height * scale),
                        style = Stroke(BoxLine.toPx()),
                    )
                }
            }.testTag(TestsTag.picture(name)),
        alpha = alpha,
        filterQuality = FilterQuality.None,
    )
}

/** The size of what [mode] lays out, in pixels of the images. */
private fun contentSize(
    images: DiffImages,
    mode: DiffMode,
    gap: Float,
): Size {
    val width = max(images.golden.width, images.actual.width).toFloat()
    val height = max(images.golden.height, images.actual.height).toFloat()
    return when (mode) {
        DiffMode.SideBySide -> Size(images.golden.width + images.actual.width + gap, height)
        DiffMode.Diff -> images.diff?.let { Size(it.width.toFloat(), it.height.toFloat()) } ?: Size(width, height)
        else -> Size(width, height)
    }
}

/** The viewer covers the window, wherever the panel that opens it is. */
private object WholeWindow : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset = IntOffset.Zero
}

internal const val MODE_CONTROL = "diff-mode"
internal const val MIX_CONTROL = "diff-mix"
private val MixRange = Control.Range(0.0, 100.0, 1.0)
private val MixWidth = 160.dp
private val ViewerGap = 8.dp
private val ViewerToolbarPadding = 8.dp
private val ZoomLabelWidth = 40.dp
private val CanvasPadding = 24.dp
private val CaptionRoom = 20.dp
private val CaptionGap = 6.dp
private val SwipeLine = 2.dp
private val BoxLine = 2.dp
private const val HALF = 0.5f
private const val PERCENT = 100f
private const val MIN_FIT = 0.05f
private const val MAX_FIT = 4f
private const val JUMP_SHARE = 0.6f
