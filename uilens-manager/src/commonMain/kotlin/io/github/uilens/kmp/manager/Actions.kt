package io.github.uilens.kmp.manager

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.uilens.kmp.core.StoryId
import io.github.uilens.kmp.runtime.ActionCall
import io.github.uilens.kmp.runtime.ActionLog
import io.github.uilens.kmp.runtime.LoggedAction

internal const val ACTIONS_TAG = "actions"
internal const val CLEAR_ACTIONS_TAG = "clear-actions"

/** The test tag of the row for the call the log counted as [sequence]. */
internal fun actionTag(sequence: Long): String = "action:$sequence"

/**
 * What the story [story] reported through its actions, the last call on top. The number of a row
 * is the place of its call among all the calls of the session, those of other stories included.
 */
@Composable
internal fun ActionsPanel(
    log: ActionLog,
    story: StoryId,
    modifier: Modifier = Modifier,
) {
    val colors = ManagerTheme.colors
    val calls = log.entries.filter { it.story == story }.asReversed()
    Column(modifier.background(colors.chrome).testTag(ACTIONS_TAG)) {
        PanelHeader("Actions") {
            if (calls.isNotEmpty()) OutlinedButton("Clear", Modifier.testTag(CLEAR_ACTIONS_TAG)) { log.clear(story) }
        }
        if (calls.isEmpty()) Label("Nothing reported yet.", Modifier.padding(Inset), color = colors.muted)
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(top = RowPadding)) {
            items(calls, key = { it.sequence }) { ActionRow(it) }
        }
    }
}

@Composable
private fun ActionRow(action: LoggedAction) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(RowHeight)
            .padding(horizontal = Inset)
            // One node for a screen reader: the number and the call read together.
            .semantics(mergeDescendants = true) {}
            .testTag(actionTag(action.sequence)),
        Arrangement.spacedBy(Inset),
        Alignment.CenterVertically,
    ) {
        Label("#${action.sequence}", style = ManagerType.caption, color = ManagerTheme.colors.muted)
        Label(action.call.text(), Modifier.weight(1f), ManagerType.code)
    }
}

/** A call as code would write it: the name, then the arguments in brackets, texts in quotes. */
internal fun ActionCall.text(): String =
    name + arguments.joinToString(prefix = "(", postfix = ")") { if (it is String) "\"$it\"" else display(it) }

private val RowPadding = 4.dp
private val RowHeight = 26.dp
