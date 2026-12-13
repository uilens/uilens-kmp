package io.github.uilens.kmp.manager

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.drop

internal const val SEARCH_TAG = "search"
internal const val CLEAR_SEARCH_TAG = "clear-search"
internal const val TREE_TAG = "tree"

/**
 * Where the user looks for a story: the search field, the tags to narrow by, and the tree.
 *
 * @param windowButtons the room to leave above all of it for the buttons of a window that
 * draws them over its content.
 */
@Composable
internal fun Sidebar(
    state: ManagerState,
    searchFocus: FocusRequester,
    modifier: Modifier = Modifier,
    windowButtons: Dp = 0.dp,
) {
    val treeFocus = remember { FocusRequester() }
    Column(modifier.background(ManagerTheme.colors.chrome).padding(Inset), Arrangement.spacedBy(SidebarGap)) {
        if (windowButtons > 0.dp) Spacer(Modifier.height(windowButtons))
        Label(ManagerTheme.parts.heading, style = ManagerType.heading)
        SearchField(state, searchFocus)
        if (state.allTags.isNotEmpty()) TagFilter(state)
        Tree(state, treeFocus, Modifier.weight(1f).fillMaxWidth())
    }
    // The arrow keys work as soon as the window is up, without a click first.
    LaunchedEffect(treeFocus) { treeFocus.requestFocus() }
}

@Composable
private fun SearchField(
    state: ManagerState,
    focus: FocusRequester,
) {
    val colors = ManagerTheme.colors
    val look = ManagerTheme.parts.search
    var focused by remember { mutableStateOf(false) }
    val textStyle = ManagerType.small.copy(fontSize = look.textSize)
    BasicTextField(
        state = state.search,
        modifier =
            Modifier
                .fillMaxWidth()
                .focusRequester(focus)
                .onFocusChanged { focused = it.isFocused }
                // The tree is driven from here too: the user types, then walks the matches.
                .onPreviewKeyEvent { state.navigate(it) }
                .testTag(SEARCH_TAG),
        textStyle = textStyle.copy(color = look.text),
        lineLimits = TextFieldLineLimits.SingleLine,
        cursorBrush = SolidColor(colors.accent),
        decorator = { field ->
            val empty = state.search.text.isEmpty()
            val shape = RoundedCornerShape(look.corner)
            val ring = look.focus?.takeIf { focused }
            Row(
                Modifier
                    .height(look.height)
                    .clip(shape)
                    .background(look.fill)
                    .border(if (ring != null) FocusRing else Hairline, ring ?: look.border, shape)
                    .padding(horizontal = SearchPadding),
                Arrangement.spacedBy(SearchGap),
                Alignment.CenterVertically,
            ) {
                if (!look.iconAtEnd) SearchIcon(look.icon)
                Box(Modifier.weight(1f)) {
                    if (empty) Label("Search stories and tags", style = textStyle, color = look.placeholder)
                    field()
                }
                if (!empty) {
                    ClearSearch(colors.tertiary, state.search::clearText)
                } else {
                    look.shortcut?.let { KeyHint(it, look) }
                    if (look.iconAtEnd) SearchIcon(look.icon)
                }
            }
        },
    )
    LaunchedEffect(state) {
        snapshotFlow { state.search.text.toString() }.drop(1).collect { state.highlightFirstMatch() }
    }
}

@Composable
private fun SearchIcon(color: Color) {
    Canvas(Modifier.size(IconSize)) {
        val stroke = Stroke(SearchStroke.toPx(), cap = StrokeCap.Round)
        val lens = size.width * LENS
        drawCircle(color, lens, Offset(size.width * LENS_AT, size.height * LENS_AT), style = stroke)
        val from = size.width * (LENS_AT + LENS * DIAGONAL)
        drawLine(color, Offset(from, from), Offset(size.width * HANDLE_END, size.height * HANDLE_END), stroke.width, StrokeCap.Round)
    }
}

/** The key that goes to the search field, written in a small box at its end. */
@Composable
private fun KeyHint(
    key: String,
    look: SearchLook,
) {
    val shape = RoundedCornerShape(KeyHintCorner)
    Label(
        key,
        Modifier
            .clip(shape)
            .background(look.fill)
            .border(Hairline, look.border, shape)
            .padding(horizontal = KeyHintPadding, vertical = KeyHintPaddingY)
            .clearAndSetSemantics {},
        ManagerType.code.copy(fontSize = KeyHintText, lineHeight = KeyHintLine),
        look.placeholder,
    )
}

/** The cross at the end of the search field that empties it. */
@Composable
private fun ClearSearch(
    color: Color,
    onClick: () -> Unit,
) {
    Canvas(
        Modifier
            .size(IconSize)
            // The caret stays in the field: the user clears and types on.
            .focusProperties { canFocus = false }
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Clear" }
            .testTag(CLEAR_SEARCH_TAG),
    ) {
        val near = size.width * CROSS
        val far = size.width - near
        drawLine(color, Offset(near, near), Offset(far, far), ClearStroke.toPx(), StrokeCap.Round)
        drawLine(color, Offset(far, near), Offset(near, far), ClearStroke.toPx(), StrokeCap.Round)
    }
}

@Composable
private fun TagFilter(state: ManagerState) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(ChipGap), verticalArrangement = Arrangement.spacedBy(ChipGap)) {
        for (tag in state.allTags) {
            Chip(tag, tag in state.tags, Modifier.testTag("tag:$tag")) { state.toggleTag(tag) }
        }
    }
}

/** A small label that is on or off. */
@Composable
internal fun Chip(
    text: String,
    on: Boolean,
    modifier: Modifier = Modifier,
    onToggle: (Boolean) -> Unit,
) {
    val colors = ManagerTheme.colors
    Label(
        text,
        modifier
            .height(ChipHeight)
            .clip(CircleShape)
            .background(if (on) colors.selection else colors.fillChip)
            .toggleable(on, role = Role.Checkbox, onValueChange = onToggle)
            .padding(horizontal = ChipPadding)
            .wrapContentHeight(),
        ManagerType.captionBold,
        if (on) colors.accentInk else colors.tertiary,
    )
}

@Composable
private fun Tree(
    state: ManagerState,
    focus: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val list = rememberLazyListState()
    val rows = state.rows
    LaunchedEffect(state.highlighted) {
        list.reveal(state.rows.indexOfFirst { it.key == state.highlighted })
    }
    // The list is there even when it is empty: it is what holds the keyboard focus.
    Box(modifier) {
        LazyColumn(
            Modifier
                .fillMaxSize()
                .focusRequester(focus)
                .focusable()
                .onKeyEvent { state.navigate(it) || state.foldOn(it) }
                .testTag(TREE_TAG),
            list,
        ) {
            items(rows, key = { it.key }) { row -> TreeRow(row, state) { focus.requestFocus() } }
        }
        if (rows.isEmpty()) {
            Label(
                if (state.index.stories.isEmpty()) "No stories yet." else "No story matches.",
                Modifier.padding(EmptyPadding),
                color = ManagerTheme.colors.muted,
            )
        }
    }
}

/** Scrolls just far enough for the row [index] to be seen; a row already in view is left where it is. */
private suspend fun LazyListState.reveal(index: Int) {
    val visible = layoutInfo.visibleItemsInfo
    if (index < 0 || visible.isEmpty()) return
    val first = visible.first().index
    val last = visible.last().index
    when {
        index <= first -> scrollToItem(index)
        index >= last -> scrollToItem((index - (last - first) + 1).coerceAtLeast(0))
    }
}

/** The keys that walk the tree. They are the same in the search field and in the tree itself. */
private fun ManagerState.navigate(event: KeyEvent): Boolean {
    val action: (() -> Unit)? =
        when (event.key) {
            Key.DirectionDown -> ({ move(1) })
            Key.DirectionUp -> ({ move(-1) })
            Key.Enter, Key.NumPadEnter -> ::activate
            Key.Escape -> search::clearText
            else -> null
        }
    if (event.type != KeyEventType.KeyDown || action == null) return false
    action()
    return true
}

/** Left and right fold and unfold. Not in the search field, where they move the caret. */
private fun ManagerState.foldOn(event: KeyEvent): Boolean {
    val open = event.key == Key.DirectionRight
    val handled = event.type == KeyEventType.KeyDown && (open || event.key == Key.DirectionLeft)
    if (handled) fold(open)
    return handled
}

private val SidebarGap = 10.dp
private val FocusRing = 2.dp
private val KeyHintCorner = 4.dp
private val KeyHintPadding = 5.dp
private val KeyHintPaddingY = 2.dp
private val KeyHintText = 10.5.sp
private val KeyHintLine = 13.sp
private val SearchPadding = 10.dp
private val SearchGap = 8.dp
private val IconSize = 16.dp
private val SearchStroke = 1.2.dp
private val ClearStroke = 2.dp
private const val LENS = 0.28f
private const val LENS_AT = 0.44f
private const val DIAGONAL = 0.707f
private const val HANDLE_END = 0.84f
private const val CROSS = 0.31f
private val ChipHeight = 18.dp
private val ChipGap = 6.dp
private val ChipPadding = 8.dp
private val EmptyPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
