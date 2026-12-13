package io.github.uilens.kmp.manager

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.uilens.kmp.core.StoryId
import io.github.uilens.kmp.core.Viewport

/**
 * The settings of the canvas for [story]: what is behind it, the grid, where it sits, how large it is.
 *
 * @param viewport the screen the story is laid out on; with one the zoom can also fit the screen
 * or show it pixel for pixel.
 */
@Composable
internal fun CanvasToolbar(
    canvas: CanvasState,
    story: StoryId,
    modifier: Modifier = Modifier,
    viewport: Viewport? = null,
) {
    val settings = canvas.of(story)
    val change = { to: CanvasSettings -> canvas.change(story, to) }
    Row(
        modifier
            .fillMaxWidth()
            .height(HeaderHeight)
            // A narrow window keeps every setting in reach.
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Inset)
            .testTag(CanvasTag.TOOLBAR),
        Arrangement.spacedBy(GroupGap),
        Alignment.CenterVertically,
    ) {
        Backgrounds(settings, { canvas.of(story).custom }, change)
        Row(horizontalArrangement = Arrangement.spacedBy(ItemGap), verticalAlignment = Alignment.CenterVertically) {
            Chip("Grid", settings.grid, Modifier.testTag(CanvasTag.GRID)) { change(settings.copy(grid = it)) }
            // There with the grid off too: the step can be set before the grid is put on.
            Box(Modifier.width(StepWidth)) {
                SelectControl(CanvasTag.GRID_STEP, GridSteps.map { it.toString() }, settings.gridStep.toString()) {
                    change(settings.copy(gridStep = it.toInt()))
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(ItemGap)) {
            for (position in CanvasPosition.entries) {
                Cell(CanvasTag.position(position), position.name, position.alignment, settings.position == position) {
                    change(settings.copy(position = position))
                }
            }
        }
        Zoom(settings, viewport, change)
    }
}

/**
 * The four backgrounds, and for the custom one the field its colour is typed in.
 *
 * @param custom reads the custom colour where it is kept, for the field.
 */
@Composable
private fun Backgrounds(
    settings: CanvasSettings,
    custom: () -> Int,
    onChange: (CanvasSettings) -> Unit,
) {
    val colors = ManagerTheme.colors
    var rejected by remember { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(ItemGap), verticalAlignment = Alignment.CenterVertically) {
        for (background in CanvasBackground.entries) {
            val picked = settings.background == background
            Box(
                Modifier
                    .size(SwatchSize)
                    .clip(SwatchShape)
                    .border(if (picked) PickedBorder else Hairline, if (picked) colors.accent else colors.border, SwatchShape)
                    .selectable(picked, role = Role.RadioButton) { onChange(settings.copy(background = background)) }
                    .semantics { contentDescription = background.name }
                    .testTag(CanvasTag.background(background)),
            ) {
                when (background) {
                    CanvasBackground.Checkerboard -> Checkerboard(Modifier.fillMaxSize(), SwatchSize / 2)

                    // Every colour, for the one that is typed: it says what the swatch is for
                    // whatever colour is set, and the field next to it says which one that is.
                    CanvasBackground.Custom -> Box(Modifier.fillMaxSize().background(Brush.sweepGradient(Rainbow)))

                    else -> Box(Modifier.fillMaxSize().background(settings.copy(background = background).fill ?: Color.Transparent))
                }
            }
        }
        if (settings.background == CanvasBackground.Custom) {
            ValueField(custom, Color(settings.custom).toHex(), Modifier.width(ColorWidth).testTag(CanvasTag.COLOR)) { typed ->
                val color = parseHex(typed)
                rejected = color == null
                if (color != null) onChange(settings.copy(custom = color.toArgb()))
            }
            // The canvas keeps the last colour that was one; this says why it did not change.
            if (rejected) Label("Not a colour", Modifier.testTag(CanvasTag.COLOR_ERROR), ManagerType.caption, colors.error)
        }
    }
}

/**
 * One step down, one step up, and the zoom itself, which goes back to 100% when clicked. For a
 * screen also Fit, "1:1 px" and the size of the screen: 100% is one dp of the screen on one dp of
 * the catalog (logical 1:1), "1:1 px" one pixel of the screen on one pixel of the display.
 */
@Composable
private fun Zoom(
    settings: CanvasSettings,
    viewport: Viewport?,
    onChange: (CanvasSettings) -> Unit,
) {
    val mode = settings.zoomModeFor(viewport)
    val percent = { zoom: Int -> onChange(settings.copy(zoom = zoom, zoomMode = viewport?.let { ZoomMode.Percent })) }
    // From Fit or 1:1 px a step starts at the percent that was set last.
    val at = ZoomLevels.indexOf(settings.zoom)
    val step = { by: Int -> percent(ZoomLevels[(at + by).coerceIn(0, ZoomLevels.lastIndex)]) }
    val label = if (mode == ZoomMode.Percent) "${settings.zoom}%" else "100%"
    Row(horizontalArrangement = Arrangement.spacedBy(ItemGap), verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton("−", Modifier.semantics { contentDescription = "Zoom out" }.testTag(CanvasTag.ZOOM_OUT)) { step(-1) }
        OutlinedButton(
            label,
            Modifier
                .semantics { contentDescription = if (mode == ZoomMode.Percent) "Zoom ${settings.zoom}%, back to 100%" else "Zoom to 100%" }
                .testTag(CanvasTag.ZOOM),
        ) { percent(DEFAULT_ZOOM) }
        OutlinedButton("+", Modifier.semantics { contentDescription = "Zoom in" }.testTag(CanvasTag.ZOOM_IN)) { step(1) }
        if (viewport != null) {
            Chip("Fit", mode == ZoomMode.Fit, Modifier.testTag(CanvasTag.FIT)) {
                onChange(settings.copy(zoomMode = if (it) ZoomMode.Fit else ZoomMode.Percent))
            }
            Chip(
                "1:1 px",
                mode == ZoomMode.Pixels,
                Modifier
                    .semantics {
                        contentDescription = "One screen pixel per display pixel"
                    }.testTag(CanvasTag.PIXELS),
            ) {
                onChange(settings.copy(zoomMode = if (it) ZoomMode.Pixels else ZoomMode.Percent))
            }
            Label(viewport.toString(), Modifier.testTag(CanvasTag.VIEWPORT), ManagerType.caption, ManagerTheme.colors.muted)
        }
    }
}

private val GroupGap = 16.dp
private val ItemGap = 4.dp
private val SwatchSize = 22.dp
private val SwatchShape = RoundedCornerShape(6.dp)
private val Rainbow = listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
private val PickedBorder = 2.dp
private val ColorWidth = 96.dp
private val StepWidth = 64.dp
