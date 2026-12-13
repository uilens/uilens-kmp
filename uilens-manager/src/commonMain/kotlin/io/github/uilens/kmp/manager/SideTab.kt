package io.github.uilens.kmp.manager

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** The panels that share the place on the right of the canvas. */
internal enum class SideTab(
    val title: String,
) {
    Controls("Controls"),
    Tests("Tests"),
}

internal fun sideTabTag(tab: SideTab): String = "tab:${tab.name}"

/** The tabs in the header of the panel on the right. */
@Composable
internal fun RowScope.SideTabs(
    selected: SideTab,
    onSelect: (SideTab) -> Unit,
) {
    val colors = ManagerTheme.colors
    Row(Modifier.weight(1f), Arrangement.spacedBy(SideTabGap), Alignment.CenterVertically) {
        for (tab in SideTab.entries) {
            val on = tab == selected
            Label(
                tab.title,
                Modifier
                    .clip(TabShape)
                    .background(if (on) colors.fillChip else Color.Transparent)
                    .selectable(on, role = Role.Tab) { onSelect(tab) }
                    .padding(horizontal = TabPadding, vertical = TabPaddingVertical)
                    .testTag(sideTabTag(tab)),
                ManagerType.callout,
                if (on) colors.text else colors.muted,
            )
        }
    }
}

private val SideTabGap = 4.dp
private val TabPadding = 8.dp
private val TabPaddingVertical = 3.dp
private val TabShape = RoundedCornerShape(6.dp)
