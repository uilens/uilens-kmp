package io.github.uilens.kmp.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * A window of the Acme desktop application, drawn by the application itself: the title bar with
 * its close, minimise and zoom buttons, and under it a screen.
 */
@Composable
fun AcmeWindow(
    title: String,
    onClose: () -> Unit,
    onMinimise: () -> Unit,
    onZoom: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = AcmeTheme.colors
    Column(modifier.shadow(WindowElevation, WindowShape).background(colors.background).border(1.dp, colors.outline, WindowShape)) {
        Row(
            Modifier.fillMaxWidth().height(TitleBarHeight).background(colors.surface).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(Modifier.width(ButtonsWidth), Arrangement.spacedBy(ButtonGap)) {
                WindowButton("Close", CloseColor, onClose)
                WindowButton("Minimise", MinimiseColor, onMinimise)
                WindowButton("Zoom", ZoomColor, onZoom)
            }
            BasicText(
                title,
                Modifier.weight(1f),
                AcmeTheme.typography.label.copy(color = colors.text, textAlign = TextAlign.Center),
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
            )
            // As wide as the buttons, so that the title sits in the middle of the window.
            Spacer(Modifier.width(ButtonsWidth))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.outline))
        Box(Modifier.weight(1f)) { content() }
    }
}

@Composable
private fun WindowButton(
    name: String,
    color: Color,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(ButtonSize)
            .clip(CircleShape)
            .background(color)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = name },
    )
}

private val WindowShape = RoundedCornerShape(12.dp)
private val WindowElevation = 24.dp
private val TitleBarHeight = 36.dp
private val ButtonSize = 12.dp
private val ButtonGap = 8.dp
private val ButtonsWidth = ButtonSize * 3 + ButtonGap * 2

// The colours of the buttons do not follow the theme: a window has them the same in both.
private val CloseColor = Color(0xFFFF5F57)
private val MinimiseColor = Color(0xFFFEBC2E)
private val ZoomColor = Color(0xFF28C840)
