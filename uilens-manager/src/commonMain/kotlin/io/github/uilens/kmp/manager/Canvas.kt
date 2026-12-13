package io.github.uilens.kmp.manager

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.github.skydoves.colorpicker.compose.AlphaTile
import io.github.uilens.kmp.core.StoryId
import kotlinx.serialization.Serializable
import kotlin.math.floor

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
 * How the canvas shows one story. This is view state of the manager: the story does not see it
 * and its args do not change with it.
 *
 * @param custom the colour of [CanvasBackground.Custom], as ARGB.
 * @param gridStep the distance between the lines of the grid, in dp of the story.
 * @param zoom in percent.
 */
@Serializable
internal data class CanvasSettings(
    val background: CanvasBackground = CanvasBackground.Light,
    val custom: Int = DEFAULT_CUSTOM,
    val grid: Boolean = false,
    val gridStep: Int = DEFAULT_GRID_STEP,
    val position: CanvasPosition = CanvasPosition.Center,
    val zoom: Int = DEFAULT_ZOOM,
) {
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

/** The canvas: [story] alone on the background, at the place and the size [settings] ask for. */
@Composable
internal fun Canvas(
    settings: CanvasSettings,
    modifier: Modifier = Modifier,
    story: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val scale = settings.zoom / PERCENT
    val fill = settings.fill
    // Clipped, so that a story larger than the canvas does not draw over the panels around it.
    Box(modifier.clipToBounds().testTag(CANVAS_TAG), settings.position.alignment) {
        if (fill == null) {
            Checkerboard(Modifier.matchParentSize(), CheckerTile)
        } else {
            Box(Modifier.matchParentSize().background(fill))
        }
        if (settings.grid) {
            // The grid measures the story, so its step grows with the zoom as the story does.
            val line = if ((fill ?: Color.White).luminance() > HALF) GridOnLight else GridOnDark
            Box(Modifier.matchParentSize().drawBehind { drawGrid((settings.gridStep * scale).dp.toPx(), line) })
        }
        // Zoom is a larger dp for the story, not a scaled layer: text stays sharp, a story that
        // fills the canvas goes on filling it, and the popups a story opens are zoomed with it.
        CompositionLocalProvider(LocalDensity provides Density(density.density * scale, density.fontScale), story)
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
private val CheckerDark = Color(0xFFC9CBD1)
