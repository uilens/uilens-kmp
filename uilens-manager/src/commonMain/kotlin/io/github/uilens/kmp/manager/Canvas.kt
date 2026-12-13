package io.github.uilens.kmp.manager

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.github.skydoves.colorpicker.compose.AlphaTile
import io.github.uilens.kmp.core.StoryId
import io.github.uilens.kmp.core.Viewport
import kotlinx.serialization.Serializable
import kotlin.math.floor
import kotlin.math.roundToInt

internal const val CANVAS_TAG = "canvas"

/** The test tags of the canvas toolbar. */
internal object CanvasTag {
    const val TOOLBAR = "canvas-toolbar"

    /** The field for the colour of the custom background. */
    const val COLOR = "background-colour"
    const val COLOR_ERROR = "background-colour-error"
    const val GRID = "grid"

    /** The name the select of the grid step goes by: its box and its options are tagged with it. */
    const val GRID_STEP = "grid-step"
    const val ZOOM_OUT = "zoom-out"
    const val ZOOM = "zoom"
    const val ZOOM_IN = "zoom-in"

    /** Fits a screen into the canvas. */
    const val FIT = "zoom-fit"

    /** One pixel of a screen on one pixel of the display. */
    const val PIXELS = "zoom-pixels"

    /** The size and pixel ratio of a screen. */
    const val VIEWPORT = "viewport"

    /** The frame a screen is drawn in on the canvas. */
    const val SCREEN = "screen"

    fun background(background: CanvasBackground): String = "background:${background.name}"

    fun position(position: CanvasPosition): String = "position:${position.name}"
}

/** What is behind a story on the canvas. */
@Serializable
internal enum class CanvasBackground { Light, Dark, Checkerboard, Custom }

/** Where on the canvas a story sits. */
@Serializable
internal enum class CanvasPosition(
    val alignment: Alignment,
) {
    Center(Alignment.Center),
    Left(Alignment.CenterStart),
    Right(Alignment.CenterEnd),
    Top(Alignment.TopCenter),
    Bottom(Alignment.BottomCenter),
}

/**
 * How the zoom of a screen is chosen: a story with a viewport is laid out once at its size, and
 * the zoom only says how large that layout is drawn.
 */
@Serializable
internal enum class ZoomMode {
    /** [CanvasSettings.zoom] percent: at 100 one dp of the screen is one dp of the catalog (logical 1:1). */
    Percent,

    /** As large as the canvas lets the whole screen be, without stretching it. */
    Fit,

    /** One device pixel of the screen on one physical pixel of the display (physical 1:1). */
    Pixels,
}

/**
 * How the canvas shows one story. This is view state of the manager: the story does not see it
 * and its args do not change with it.
 *
 * @param custom the colour of [CanvasBackground.Custom], as ARGB.
 * @param gridStep the distance between the lines of the grid, in dp of the story.
 * @param zoom in percent.
 * @param zoomMode null for the default of the story: [ZoomMode.Fit] for a screen, a story with a
 * viewport, and [ZoomMode.Percent] for a component, which has only that.
 */
@Serializable
internal data class CanvasSettings(
    val background: CanvasBackground = CanvasBackground.Light,
    val custom: Int = DEFAULT_CUSTOM,
    val grid: Boolean = false,
    val gridStep: Int = DEFAULT_GRID_STEP,
    val position: CanvasPosition = CanvasPosition.Center,
    val zoom: Int = DEFAULT_ZOOM,
    val zoomMode: ZoomMode? = null,
) {
    /** The zoom mode in effect for a story, with or without a [viewport]. */
    fun zoomModeFor(viewport: Viewport?): ZoomMode =
        when {
            viewport == null -> ZoomMode.Percent
            else -> zoomMode ?: ZoomMode.Fit
        }

    /** The colour behind the story, or null for the tiles that stand for nothing behind it. */
    val fill: Color?
        get() =
            when (background) {
                CanvasBackground.Light -> Color.White
                CanvasBackground.Dark -> DarkFill
                CanvasBackground.Checkerboard -> null
                CanvasBackground.Custom -> Color(custom)
            }

    /** These settings with the numbers the toolbar does not offer put back to the default. */
    fun usable(): CanvasSettings =
        copy(
            gridStep = gridStep.takeIf { it in GridSteps } ?: DEFAULT_GRID_STEP,
            zoom = zoom.takeIf { it in ZoomLevels } ?: DEFAULT_ZOOM,
        )
}

internal val GridSteps = listOf(4, 8, 10, 16, 20, 24, 32, 40)
internal val ZoomLevels = listOf(25, 50, 75, 100, 125, 150, 200, 300, 400)

/**
 * The settings of the canvas, kept for each story apart. A story nothing was changed for has
 * the default ones.
 *
 * @param changed called after every change, for the owner to write the settings down.
 */
@Stable
internal class CanvasState(
    restored: Map<StoryId, CanvasSettings>,
    private val changed: () -> Unit,
) {
    private val settings = mutableStateMapOf<StoryId, CanvasSettings>().apply { putAll(restored) }

    /** The settings that differ from the default: all there is to write down. */
    val kept: Map<StoryId, CanvasSettings> get() = settings.toMap()

    fun of(story: StoryId): CanvasSettings = settings[story] ?: Default

    fun change(
        story: StoryId,
        to: CanvasSettings,
    ) {
        if (to == Default) settings -= story else settings[story] = to
        changed()
    }
}

/**
 * The canvas: [story] alone on the background, at the place and the size [settings] ask for.
 *
 * @param viewport the screen the story is laid out on; null for a component, which takes the
 * room of the canvas.
 */
@Composable
internal fun Canvas(
    settings: CanvasSettings,
    modifier: Modifier = Modifier,
    viewport: Viewport? = null,
    story: @Composable () -> Unit,
) {
    val fill = settings.fill
    // Clipped, so that a story larger than the canvas does not draw over the panels around it.
    Box(modifier.clipToBounds().testTag(CANVAS_TAG), settings.position.alignment) {
        if (fill == null) {
            Checkerboard(Modifier.matchParentSize(), CheckerTile)
        } else {
            Box(Modifier.matchParentSize().background(fill))
        }
        if (viewport == null) {
            ComponentCanvas(settings, fill, story)
        } else {
            ScreenCanvas(settings, viewport, fill, story)
        }
    }
}

/** A component: laid out in the room of the canvas, at a larger dp when zoomed. */
@Composable
private fun BoxScope.ComponentCanvas(
    settings: CanvasSettings,
    fill: Color?,
    story: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val scale = settings.zoom / PERCENT
    if (settings.grid) {
        // The grid measures the story, so its step grows with the zoom as the story does.
        val line = if ((fill ?: Color.White).luminance() > HALF) GridOnLight else GridOnDark
        Box(Modifier.matchParentSize().drawBehind { drawGrid((settings.gridStep * scale).dp.toPx(), line) })
    }
    // Zoom is a larger dp for a component, not a scaled layer: text stays sharp, a story that
    // fills the canvas goes on filling it, and the popups a story opens are zoomed with it.
    CompositionLocalProvider(LocalDensity provides Density(density.density * scale, density.fontScale), story)
}

/**
 * A screen: measured and laid out once at the size and the density of [viewport], whatever the
 * zoom, the window or the display, and then drawn through one scale on both axes. A zoom that
 * changed the density instead would lay the screen out again at another pixel size, where
 * rounding and text shaping can move a line break.
 *
 * Pointer input goes through the same scale, so a click lands where it is drawn. The canvas
 * scrolls on both axes when the screen is larger than it.
 */
@Composable
private fun BoxScope.ScreenCanvas(
    settings: CanvasSettings,
    viewport: Viewport,
    fill: Color?,
    story: @Composable () -> Unit,
) {
    BoxWithConstraints(Modifier.matchParentSize()) {
        val editor = LocalDensity.current
        val room = DpSize(maxWidth, maxHeight)
        val zoom = screenZoom(settings.zoomModeFor(viewport), settings.zoom, viewport, editor.density, room.width, room.height)
        val shown = DpSize(viewport.width.dp * zoom, viewport.height.dp * zoom)
        // From a device pixel of the screen to a pixel of the catalog.
        val scale = zoom * editor.density / viewport.density
        val line = if ((fill ?: Color.White).luminance() > HALF) GridOnLight else GridOnDark
        Box(
            Modifier
                .fillMaxSize()
                .horizontalScroll(rememberScrollState())
                .verticalScroll(rememberScrollState()),
        ) {
            Box(Modifier.sizeIn(minWidth = room.width, minHeight = room.height).padding(ScreenInset), settings.position.alignment) {
                Layout(
                    content = {
                        // The screen's own density: its layout is the same on every display.
                        CompositionLocalProvider(LocalDensity provides Density(viewport.density, 1f)) {
                            Box(Modifier.fillMaxSize()) { story() }
                        }
                    },
                    modifier =
                        Modifier
                            .size(shown)
                            .clipToBounds()
                            .drawWithContent {
                                drawContent()
                                // Over the screen, which draws its own background; a step of the screen.
                                if (settings.grid) drawGrid(settings.gridStep * viewport.density * scale, line)
                            }.semantics { contentDescription = "Screen $viewport at ${(zoom * PERCENT).roundToInt()}%" }
                            .testTag(CanvasTag.SCREEN),
                ) { measurables, constraints ->
                    val screen = measurables.single().measure(Constraints.fixed(viewport.pixelWidth, viewport.pixelHeight))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        screen.placeWithLayer(0, 0) {
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(0f, 0f)
                        }
                    }
                }
            }
        }
    }
}

/**
 * How many dp of the catalog one dp of the screen takes.
 *
 * @param editorDensity the pixels in one dp of the catalog, as the display gives them.
 */
internal fun screenZoom(
    mode: ZoomMode,
    percent: Int,
    viewport: Viewport,
    editorDensity: Float,
    width: Dp,
    height: Dp,
): Float =
    when (mode) {
        ZoomMode.Percent -> {
            percent / PERCENT
        }

        ZoomMode.Pixels -> {
            viewport.density / editorDensity
        }

        ZoomMode.Fit -> {
            val free = { side: Dp -> (side - ScreenInset * 2).coerceAtLeast(1.dp) }
            minOf(free(width) / viewport.width.dp, free(height) / viewport.height.dp)
        }
    }

/** The tiles that stand for nothing behind a story. */
@Composable
internal fun Checkerboard(
    modifier: Modifier,
    tile: Dp,
) {
    AlphaTile(modifier, tileOddColor = CheckerDark, tileEvenColor = Color.White, tileSize = tile)
}

private fun DrawScope.drawGrid(
    step: Float,
    color: Color,
) {
    // A line through the middle of a pixel fills that pixel; one on the edge between two is a blur over both.
    val at = { line: Int -> floor(line * step) + HALF }
    var line = 1
    while (line * step < size.width) {
        drawLine(color, Offset(at(line), 0f), Offset(at(line), size.height))
        line++
    }
    line = 1
    while (line * step < size.height) {
        drawLine(color, Offset(0f, at(line)), Offset(size.width, at(line)))
        line++
    }
}

private val Default = CanvasSettings()
private const val DEFAULT_CUSTOM = 0xFF808080.toInt()
private const val DEFAULT_GRID_STEP = 8
internal const val DEFAULT_ZOOM = 100
private const val PERCENT = 100f
private const val HALF = 0.5f
private val DarkFill = Color(0xFF1C1C1E)

// Tinted, not grey: a grey line is lost on the tiles and on a grey background.
private val GridOnLight = Color(0x4D0873E0)
private val GridOnDark = Color(0x666CB6FF)
private val CheckerTile: Dp = 11.dp

// The room around a screen, so that its edge is seen against the canvas.
private val ScreenInset = 16.dp
private val CheckerDark = Color(0xFFC9CBD1)
