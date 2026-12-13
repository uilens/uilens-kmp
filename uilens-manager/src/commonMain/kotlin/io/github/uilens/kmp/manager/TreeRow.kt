package io.github.uilens.kmp.manager

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.uilens.kmp.core.StoryEntry
import io.github.uilens.kmp.core.StoryState

/** One line of the tree. [focusTree] is called on a click, so that the arrow keys go on from there. */
@Composable
internal fun TreeRow(
    row: CatalogRow,
    state: ManagerState,
    focusTree: () -> Unit,
) {
    when (row) {
        is GroupRow -> {
            TreeLine(row, state, selected = false, Modifier.clickable(null, null) { state.toggle(row.path).also { focusTree() } }) {
                Chevron(row.expanded, ManagerTheme.colors.muted)
                Label(row.name, Modifier.weight(1f), ManagerType.callout)
                Label(row.stories.toString(), style = ManagerType.caption, color = ManagerTheme.colors.muted)
            }
        }

        is StoryRow -> {
            val selected = row.story.id == state.selected
            TreeLine(row, state, selected, Modifier.selectable(selected, null, null) { state.select(row.story.id).also { focusTree() } }) {
                Label(row.story.name, Modifier.weight(1f), if (selected) ManagerType.callout else ManagerType.body)
                StateMark(row.story, ManagerTheme.colors.of(row.story.state))
            }
        }
    }
}

@Composable
private fun TreeLine(
    row: CatalogRow,
    state: ManagerState,
    selected: Boolean,
    click: Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = ManagerTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val fill =
        when {
            selected -> colors.selection
            hovered -> colors.fill
            else -> Color.Transparent
        }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(LineShape)
            .background(fill)
            // The selected row is where the keys start from, and its fill already says so.
            .border(Hairline, if (row.key == state.highlighted && !selected) colors.accent else Color.Transparent, LineShape)
            .hoverable(interaction)
            // The tree is one stop for the Tab key and the arrows walk inside it. A row that took
            // the focus itself would take the arrow keys away from the tree.
            .focusProperties { canFocus = false }
            .then(click)
            .height(LineHeight)
            .padding(start = LinePadding + Indent * row.depth, end = LinePadding)
            .testTag(row.key),
        Arrangement.spacedBy(LineGap),
        Alignment.CenterVertically,
        content,
    )
}

/** The name of the state a story shows. A story of the default state has no mark. */
@Composable
internal fun StateMark(
    story: StoryEntry,
    color: Color,
    modifier: Modifier = Modifier,
) {
    if (story.state != StoryState.Default) {
        Label(story.state.label, modifier.testTag("state:${story.id}"), ManagerType.caption, color)
    }
}

/** A state UILens KMP knows is written as a name; a project's own is written as the project wrote it. */
private val StoryState.label: String get() = if (isCustom) name else name.replaceFirstChar { it.uppercase() }

/** A small arrow: it points down when [expanded], and right when not. */
@Composable
internal fun Chevron(
    expanded: Boolean,
    color: Color,
) {
    Canvas(Modifier.size(ChevronSize).rotate(if (expanded) 0f else -QUARTER_TURN)) {
        val arrow =
            Path().apply {
                moveTo(size.width * CHEVRON_SIDE, size.height * CHEVRON_TOP)
                lineTo(size.width / 2, size.height * (1 - CHEVRON_TOP))
                lineTo(size.width * (1 - CHEVRON_SIDE), size.height * CHEVRON_TOP)
            }
        drawPath(arrow, color, style = Stroke(ChevronStroke.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

private val LineHeight = 28.dp
private val LinePadding = 8.dp
private val LineGap = 6.dp
private val Indent = 14.dp
private val LineShape = RoundedCornerShape(6.dp)
private val ChevronSize = 16.dp
private val ChevronStroke = 2.dp
private const val QUARTER_TURN = 90f
private const val CHEVRON_SIDE = 0.25f
private const val CHEVRON_TOP = 0.375f
