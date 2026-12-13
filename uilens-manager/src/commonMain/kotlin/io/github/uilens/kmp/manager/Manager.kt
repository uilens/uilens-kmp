package io.github.uilens.kmp.manager

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.uilens.kmp.core.StoryEntry
import io.github.uilens.kmp.runtime.ArgsState
import io.github.uilens.kmp.runtime.StoryHost
import io.github.uilens.kmp.runtime.StoryHostState

internal const val HEADER_TAG = "story-header"
internal const val APP_BAR_TAG = "app-bar"

/**
 * The catalog: the sidebar with the stories of [state] and the one that is picked, which runs in
 * this process through [host], on the canvas, with the panel that edits its args, the panel
 * that lists what it reported, and the line that says how fast it shows a changed arg.
 *
 * @param windowButtons the room to leave at the top of the sidebar for the buttons of a window
 * that draws them over its content, as a window on a Mac can; none by default.
 * @param tests the project's tests, for the Tests panel next to the controls; none by default.
 * @param loadImage reads an image a test left, such as the diff of a screenshot check.
 * @param dark whether the manager draws in its dark theme; the system's theme by default.
 * @param look the platform the manager dresses for; the macOS look by default.
 */
@Composable
public fun Manager(
    state: ManagerState,
    host: StoryHostState,
    modifier: Modifier = Modifier,
    windowButtons: Dp = 0.dp,
    tests: TestAdapter? = null,
    loadImage: ((String) -> ImageBitmap?)? = null,
    dark: Boolean = isSystemInDarkTheme(),
    look: ManagerLook = ManagerLook.MacOS,
) {
    ManagerShell(
        state,
        modifier,
        dark = dark,
        look = look,
        host = host,
        windowButtons = windowButtons,
        tests = tests,
        loadImage = loadImage,
    ) { StoryHost(host, it.id) }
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
    look: ManagerLook = ManagerLook.MacOS,
    host: StoryHostState? = null,
    windowButtons: Dp = 0.dp,
    tests: TestAdapter? = null,
    loadImage: ((String) -> ImageBitmap?)? = null,
    story: @Composable (StoryEntry) -> Unit,
) {
    ManagerTheme(dark, look) {
        val colors = ManagerTheme.colors
        val searchFocus = remember { FocusRequester() }
        val shown = state.selectedStory
        Column(
            modifier
                .fillMaxSize()
                .background(colors.editor)
                .onPreviewKeyEvent { event -> event.isSearchShortcut.also { if (it) searchFocus.requestFocus() } }
                // After the children: a field that takes the slash as text keeps it.
                .onKeyEvent { event -> event.isSlash.also { if (it) searchFocus.requestFocus() } },
        ) {
            ManagerTheme.parts.appBar?.let { AppBar(it) }
            Row(Modifier.weight(1f).fillMaxWidth()) {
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
                val running = shown?.let { host?.instance(it.id) }
                if (shown != null && tests != null) {
                    Box(Modifier.width(Hairline).fillMaxHeight().background(colors.border))
                    SidePanel(shown, running?.args, tests, loadImage, Modifier.width(PanelWidth).fillMaxHeight())
                } else if (running != null) {
                    Box(Modifier.width(Hairline).fillMaxHeight().background(colors.border))
                    ControlsPanel(running.args, Modifier.width(PanelWidth).fillMaxHeight())
                }
            }
        }
    }
}

/** The bar of the web look over the whole catalog: its name, and what it is. */
@Composable
private fun AppBar(look: AppBarLook) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(AppBarHeight)
            .background(look.fill)
            .padding(horizontal = AppBarPadding)
            .testTag(APP_BAR_TAG),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Label("UILens", Modifier.weight(1f), ManagerType.heading.copy(fontSize = AppBarName), look.name)
        Label("Component explorer", style = ManagerType.small, color = look.context)
    }
    Box(Modifier.fillMaxWidth().height(Hairline).background(look.border))
}

/** The controls of [story] and the project's tests, as two tabs in one place. */
@Composable
private fun SidePanel(
    story: StoryEntry,
    args: ArgsState?,
    tests: TestAdapter,
    loadImage: ((String) -> ImageBitmap?)?,
    modifier: Modifier,
) {
    var tab by rememberSaveable { mutableStateOf(SideTab.Controls) }
    val tabs: @Composable RowScope.() -> Unit = { SideTabs(tab) { tab = it } }
    // The tests stay composed behind the controls, so that a run goes on and its results stay.
    Box(modifier) {
        val shown = { on: SideTab -> if (tab == on) Modifier.fillMaxSize() else Modifier.fillMaxSize().alpha(0f).clearAndSetSemantics {} }
        TestsPanel(
            tests,
            story.id,
            shown(SideTab.Tests).then(
                if (tab ==
                    SideTab.Tests
                ) {
                    Modifier
                } else {
                    Modifier.focusProperties { canFocus = false }
                },
            ),
            tabs,
            loadImage,
        )
        if (tab == SideTab.Controls) ControlsPanel(args, Modifier.fillMaxSize(), tabs)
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

/** The slash, as the web does it, goes to the search field when nothing else takes it. */
private val KeyEvent.isSlash: Boolean
    get() = type == KeyEventType.KeyDown && key == Key.Slash && !isCtrlPressed && !isMetaPressed

private val SidebarWidth = 280.dp
private val AppBarHeight = 48.dp
private val AppBarPadding = 20.dp
private val AppBarName = 14.sp
private val PanelWidth = 300.dp
private val ActionsHeight = 180.dp
private val HeaderGap = 8.dp
