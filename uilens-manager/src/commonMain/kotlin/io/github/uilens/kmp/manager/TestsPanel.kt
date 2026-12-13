package io.github.uilens.kmp.manager

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.github.uilens.kmp.core.ArtifactRole
import io.github.uilens.kmp.core.StoryId
import io.github.uilens.kmp.core.TestArtifact
import io.github.uilens.kmp.core.TestId
import io.github.uilens.kmp.core.TestNode
import io.github.uilens.kmp.core.TestStatus

/**
 * The tests of the project as [adapter] finds them: a tree of groups and tests, where each
 * stands, and the details of the selected one. A test or a group runs from the button, with
 * Enter, or with a double click; the tests of [story] and all the tests run from the toolbar.
 *
 * @param loadImage reads an image a test left, such as the diff of a screenshot check; without
 * it the panel shows the file's path.
 */
@Composable
internal fun TestsPanel(
    adapter: TestAdapter,
    story: StoryId,
    modifier: Modifier = Modifier,
    title: @Composable RowScope.() -> Unit = { Label("Tests", Modifier.weight(1f), ManagerType.callout) },
    loadImage: ((String) -> ImageBitmap?)? = null,
) {
    val scope = rememberCoroutineScope()
    val state = remember(adapter, scope) { TestsState(adapter, scope) }
    LaunchedEffect(state) { state.discover() }
    TestsPanel(state, story, modifier, title, loadImage)
}

@Composable
internal fun TestsPanel(
    state: TestsState,
    story: StoryId,
    modifier: Modifier = Modifier,
    title: @Composable RowScope.() -> Unit = { Label("Tests", Modifier.weight(1f), ManagerType.callout) },
    loadImage: ((String) -> ImageBitmap?)? = null,
) {
    val colors = ManagerTheme.colors
    var onlyStory by remember { mutableStateOf(false) }
    val storyTests = state.tree.testsOf(story)
    Column(modifier.background(colors.chrome).testTag(TestsTag.PANEL)) {
        PanelHeader(title) {
            if (state.running) {
                OutlinedButton("Cancel", Modifier.testTag(TestsTag.CANCEL)) { state.cancel() }
            } else {
                OutlinedButton("Reload", Modifier.semantics { contentDescription = "Find the tests again" }.testTag(TestsTag.RELOAD)) {
                    state.discover()
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Inset, vertical = ToolbarPadding),
            Arrangement.spacedBy(TabGap),
            Alignment.CenterVertically,
        ) {
            OutlinedButton("Run story (${storyTests.size})", Modifier.testTag(TestsTag.RUN_STORY)) {
                state.run(storyTests.map { it.id }.toSet())
            }
            OutlinedButton("Run all", Modifier.testTag(TestsTag.RUN_ALL)) {
                state.run(
                    state.tree
                        .childrenOf(null)
                        .map { it.id }
                        .toSet(),
                )
            }
            Chip("This story", onlyStory, Modifier.testTag(TestsTag.ONLY_STORY)) { onlyStory = it }
        }
        Rule()
        state.problem?.let { problem ->
            Label(problem, Modifier.padding(Inset).testTag(TestsTag.PROBLEM), ManagerType.small, colors.error, lines = PROBLEM_LINES)
            Rule()
        }
        val shown = if (onlyStory) storyTests.map { it.id }.toSet() else null
        TestTree(state, shown, Modifier.weight(1f).fillMaxWidth())
        Rule()
        TestDetails(state, loadImage, Modifier.fillMaxWidth().heightIn(max = DetailsHeight))
    }
}

/**
 * The rows of the tree. It is one stop for the Tab key: the arrows move the selection, left and
 * right fold a group, Enter runs what is selected.
 *
 * @param only the tests to show with their groups; null for all.
 */
@Composable
private fun TestTree(
    state: TestsState,
    only: Set<TestId>?,
    modifier: Modifier,
) {
    val colors = ManagerTheme.colors
    val focus = remember { FocusRequester() }
    val list = rememberLazyListState()
    val rows = state.tree.rows(state.collapsed).filter { row -> only == null || state.tree.testsUnder(row.node.id).any { it.id in only } }
    LaunchedEffect(state.selected) {
        val at = rows.indexOfFirst { it.node.id == state.selected }
        if (at >= 0) list.animateScrollToItem(at)
    }
    Box(modifier) {
        LazyColumn(
            Modifier
                .fillMaxSize()
                .focusRequester(focus)
                .focusable()
                .onKeyEvent { state.onKey(it) }
                .testTag(TestsTag.TREE),
            list,
        ) {
            items(rows, key = { it.node.id.value }) { row -> TestLine(row, state) { focus.requestFocus() } }
        }
        val empty =
            when {
                state.discovering && state.nodes.isEmpty() -> "Looking for tests…"
                state.nodes.isEmpty() -> "No tests found."
                rows.isEmpty() -> "No test is about this story."
                else -> null
            }
        empty?.let { Label(it, Modifier.padding(Inset), color = colors.muted) }
    }
}

private fun TestsState.onKey(event: KeyEvent): Boolean {
    val action = if (event.type == KeyEventType.KeyDown) keyAction(event.key) else null
    action?.invoke()
    return action != null
}

private fun TestsState.keyAction(key: Key): (() -> Unit)? =
    when (key) {
        Key.DirectionDown -> {
            { move(1) }
        }

        Key.DirectionUp -> {
            { move(-1) }
        }

        Key.DirectionRight -> {
            { fold(open = true) }
        }

        Key.DirectionLeft -> {
            { fold(open = false) }
        }

        Key.Enter, Key.NumPadEnter -> {
            { selected?.let { run(setOf(it)) } }
        }

        else -> {
            null
        }
    }

@Composable
private fun TestLine(
    row: TestRow,
    state: TestsState,
    focusTree: () -> Unit,
) {
    val colors = ManagerTheme.colors
    val node = row.node
    val selected = node.id == state.selected
    val status = state.status(node.id)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(LineShape)
            .background(if (selected) colors.selection else Color.Transparent)
            // The tree takes the keys; a row that took the focus would take them away from it.
            .focusProperties { canFocus = false }
            .clickable {
                state.click(node.id)
                focusTree()
            }.semantics(mergeDescendants = true) {
                this.selected = selected
                stateDescription = status.word
            }.height(LineHeight)
            .padding(start = LinePadding + Indent * row.depth, end = LinePadding)
            .testTag(TestsTag.row(node.id)),
        Arrangement.spacedBy(LineGap),
        Alignment.CenterVertically,
    ) {
        if (!node.isTest) {
            Box(Modifier.clickable(role = Role.Button) { state.toggle(node.id) }.testTag(TestsTag.fold(node.id))) {
                Chevron(node.id !in state.collapsed, colors.muted)
            }
        }
        StatusGlyph(status, Modifier.testTag(TestsTag.status(node.id)))
        Label(node.name, Modifier.weight(1f), if (node.isTest) ManagerType.body else ManagerType.callout)
        if (node.isTest) {
            state.result(node.id)?.takeIf { it.status != TestStatus.Cancelled }?.let {
                Label(duration(it.durationMillis), style = ManagerType.caption, color = colors.muted)
            }
        } else {
            Label(
                state.tree
                    .testsUnder(node.id)
                    .size
                    .toString(),
                style = ManagerType.caption,
                color = colors.muted,
            )
        }
    }
}

/** What the selected test or group is, how it ended, and the button that runs it again. */
@Composable
private fun TestDetails(
    state: TestsState,
    loadImage: ((String) -> ImageBitmap?)?,
    modifier: Modifier,
) {
    val colors = ManagerTheme.colors
    val node = state.tree.node(state.selected)
    Column(
        modifier
            .verticalScroll(rememberScrollState())
            .padding(Inset)
            .testTag(TestsTag.DETAILS),
        Arrangement.spacedBy(DetailGap),
    ) {
        if (node == null) {
            Label("Select a test to see how it ran.", color = colors.muted)
            return@Column
        }
        val status = state.status(node.id)
        val result = state.result(node.id)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LineGap)) {
            StatusGlyph(status)
            Label(status.word, Modifier.weight(1f), ManagerType.callout, statusColor(status))
            val again = status != TestStatus.NotRun
            OutlinedButton(
                if (again) "Rerun" else "Run",
                Modifier.semantics { contentDescription = "${if (again) "Rerun" else "Run"} ${node.name}" }.testTag(TestsTag.RUN_SELECTED),
            ) { state.run(setOf(node.id)) }
        }
        Label(node.name, style = ManagerType.callout, lines = 2)
        node.location?.let { Label(it, style = ManagerType.caption, color = colors.muted, lines = 2) }
        if (node.isTest) {
            result?.let { Label("Took ${duration(it.durationMillis)}", style = ManagerType.small, color = colors.muted) }
        } else {
            Label(groupSummary(state, node), style = ManagerType.small, color = colors.muted)
        }
        result?.message?.let {
            Label(
                it,
                Modifier.testTag(TestsTag.MESSAGE),
                ManagerType.small,
                if (status ==
                    TestStatus.Failed
                ) {
                    colors.error
                } else {
                    colors.text
                },
                lines = MESSAGE_LINES,
            )
        }
        result?.artifacts?.takeIf { it.isNotEmpty() }?.let { Artifacts(it, loadImage) }
        result?.trace?.let {
            Label(
                it.lineSequence().take(TRACE_LINES).joinToString("\n"),
                style = ManagerType.code,
                color = colors.muted,
                lines = TRACE_LINES,
            )
        }
    }
}

private fun groupSummary(
    state: TestsState,
    group: TestNode,
): String {
    val counts =
        state.tree
            .testsUnder(group.id)
            .groupingBy { state.status(it.id) }
            .eachCount()
    if (counts.isEmpty()) return "No tests yet; they are found when the group runs."
    return TestStatus.entries.filter { it in counts }.joinToString(" · ") { "${counts[it]} ${it.word.lowercase()}" }
}

/** The images of a screenshot check side by side, each with its role under it. */
@Composable
private fun ColumnScope.Artifacts(
    artifacts: List<TestArtifact>,
    loadImage: ((String) -> ImageBitmap?)?,
) {
    val colors = ManagerTheme.colors
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(LineGap)) {
        for (artifact in artifacts.sortedBy { it.role.ordinal }) {
            Column(Modifier.weight(1f).testTag(TestsTag.artifact(artifact.role)), Arrangement.spacedBy(ArtifactGap)) {
                val image = remember(artifact.path) { loadImage?.invoke(artifact.path) }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(ArtifactHeight)
                        .clip(ArtifactShape)
                        .border(Hairline, colors.border, ArtifactShape)
                        .background(colors.editor)
                        .clickable(enabled = false) {},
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

private val TabGap = 4.dp
private val ToolbarPadding = 8.dp
private val LineHeight = 28.dp
private val LinePadding = 8.dp
private val LineGap = 6.dp
private val Indent = 14.dp
private val LineShape = RoundedCornerShape(6.dp)
private val DetailsHeight = 320.dp
private val DetailGap = 6.dp
private val ArtifactGap = 4.dp
private val ArtifactHeight = 96.dp
private val ArtifactShape = RoundedCornerShape(6.dp)
private const val PROBLEM_LINES = 6
private const val MESSAGE_LINES = 4
private const val TRACE_LINES = 8
