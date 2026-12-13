package io.github.uilens.kmp.manager

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.uilens.kmp.core.StoryEntry
import io.github.uilens.kmp.runtime.StoryHost
import io.github.uilens.kmp.runtime.StoryHostState

internal const val HEADER_TAG = "story-header"

/**
 * The catalog: the sidebar with the stories of [state] and the one that is picked, which runs in
 * this process through [host], on the canvas, with the panel that edits its args, the panel
 * that lists what it reported, and the line that says how fast it shows a changed arg.
 *
 * @param windowButtons the room to leave at the top of the sidebar for the buttons of a window
 * that draws them over its content, as a window on a Mac can; none by default.
 */
@Composable
public fun Manager(
    state: ManagerState,
    host: StoryHostState,
    modifier: Modifier = Modifier,
    windowButtons: Dp = 0.dp,
) {
    ManagerShell(state, modifier, host = host, windowButtons = windowButtons) { StoryHost(host, it.id) }
}

/**
 * The manager around any way of showing a story. A client whose stories run elsewhere shows
 * them through [story] as it can.
 *
 * @param host where the stories run when they run in this process: the panels show its args
 * and its action log, and the status line its render times. Without it there are none of these.
 */
@Composable
internal fun ManagerShell(
    state: ManagerState,
    modifier: Modifier = Modifier,
    dark: Boolean = isSystemInDarkTheme(),
    host: StoryHostState? = null,
    windowButtons: Dp = 0.dp,
    story: @Composable (StoryEntry) -> Unit,
) {
    ManagerTheme(dark) {
        val colors = ManagerTheme.colors
        val searchFocus = remember { FocusRequester() }
        val shown = state.selectedStory
        Row(
            modifier
                .fillMaxSize()
                .background(colors.editor)
                .onPreviewKeyEvent { event -> event.isSearchShortcut.also { if (it) searchFocus.requestFocus() } },
        ) {
            Sidebar(state, searchFocus, Modifier.width(SidebarWidth).fillMaxHeight(), windowButtons)
            Box(Modifier.width(Hairline).fillMaxHeight().background(colors.border))
            Column(Modifier.weight(1f).fillMaxHeight()) {
                if (shown == null) {
                    Label("This project has no stories yet.", Modifier.padding(Inset), color = colors.muted)
                } else {
                    StoryHeader(shown)
                    Rule()
                    // The toolbar starts again with each story: text typed in it is about that story.
                    key(shown.id) { CanvasToolbar(state.canvas, shown.id, viewport = shown.viewport) }
                    Rule()
                    Canvas(state.canvas.of(shown.id), Modifier.weight(1f).fillMaxWidth(), shown.viewport) { story(shown) }
                    host?.let {
                        Rule()
                        ActionsPanel(it.actions, shown.id, Modifier.fillMaxWidth().height(ActionsHeight))
                        Rule()
                        StatusLine(it.telemetry, shown.id, Modifier.fillMaxWidth())
                    }
                }
            }
            shown?.let { host?.instance(it.id) }?.let { running ->
                Box(Modifier.width(Hairline).fillMaxHeight().background(colors.border))
                ControlsPanel(running.args, Modifier.width(PanelWidth).fillMaxHeight())
            }
        }
    }
}

/** Says which story is on show: where it is filed, its name, its state and its tags. */
@Composable
private fun StoryHeader(story: StoryEntry) {
    val colors = ManagerTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .height(HeaderHeight)
            .padding(horizontal = Inset)
            .testTag(HEADER_TAG),
        Arrangement.spacedBy(HeaderGap),
        Alignment.CenterVertically,
    ) {
        Label(story.title.segments.joinToString(" / "), color = colors.muted)
        Label(story.name, style = ManagerType.callout)
        StateMark(story, colors.of(story.state))
        Label(story.tags.joinToString(" ") { "#$it" }, Modifier.weight(1f), ManagerType.caption, colors.muted)
    }
}

/** Ctrl+K, or Cmd+K on a Mac, goes to the search field from anywhere in the manager. */
private val KeyEvent.isSearchShortcut: Boolean
    get() = type == KeyEventType.KeyDown && key == Key.K && (isCtrlPressed || isMetaPressed)

private val SidebarWidth = 280.dp
private val PanelWidth = 300.dp
private val ActionsHeight = 180.dp
private val HeaderGap = 8.dp
