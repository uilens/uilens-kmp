package io.github.uilens.kmp.manager

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.uilens.kmp.core.StoryState

/**
 * The colours of the manager's own UI, under the names the design gives them (`design/tokens.md`).
 * A story is drawn with its own; nothing here reaches it.
 */
internal interface ManagerColors {
    /** Behind the story column. */
    val editor: Color

    /** Behind the sidebar and the panels. */
    val chrome: Color

    /** Behind what opens over the rest, such as the options of a select. */
    val elevated: Color

    val fill: Color
    val fillSubtle: Color
    val fillMedium: Color
    val fillChip: Color
    val fillStrong: Color
    val selection: Color

    val border: Color
    val borderStrong: Color

    val text: Color
    val muted: Color
    val tertiary: Color
    val ghost: Color

    val accent: Color

    /** The accent where it is text or a mark on the chrome, and has to be read. */
    val accentInk: Color
    val onAccent: Color

    val ok: Color
    val error: Color
    val busy: Color

    /** The colour a story of [state] is marked with. */
    fun of(state: StoryState): Color =
        when (state) {
            StoryState.Loading -> accentInk
            StoryState.Empty -> muted
            StoryState.Error -> error
            else -> busy
        }
}

internal object LightManagerColors : ManagerColors {
    override val editor = Color(0xFFFFFFFF)
    override val chrome = Color(0xFFF4F5F7)
    override val elevated = Color(0xFFFFFFFF).copy(alpha = 0.97f)
    override val fill = Color.Black.copy(alpha = 0.05f)
    override val fillSubtle = Color.Black.copy(alpha = 0.03f)
    override val fillMedium = Color.White.copy(alpha = 0.122f)
    override val fillChip = Color.Black.copy(alpha = 0.08f)
    override val fillStrong = Color.Black.copy(alpha = 0.11f)
    override val selection = Color(0xFF007AFF).copy(alpha = 0.20f)
    override val border = Color.Black.copy(alpha = 0.12f)
    override val borderStrong = Color.Black.copy(alpha = 0.18f)
    override val text = Color(0xFF1D2129)
    override val muted = Color(0xFF5C6577)
    override val tertiary = Color(0xFF3A4252)
    override val ghost = Color(0xFF8F959F)
    override val accent = Color(0xFF0873E0)
    override val accentInk = Color(0xFF0A64C2)
    override val onAccent = Color(0xFFFFFFFF)
    override val ok = Color(0xFF1F9D5C)
    override val error = Color(0xFFD92D42)
    override val busy = Color(0xFF6A5CD8)
}

internal object DarkManagerColors : ManagerColors {
    override val editor = Color(0xFF1F1F24)
    override val chrome = Color(0xFF1B1D22)
    override val elevated = Color(0xFF262B37).copy(alpha = 0.97f)
    override val fill = Color.White.copy(alpha = 0.078f)
    override val fillSubtle = Color.White.copy(alpha = 0.05f)
    override val fillMedium = Color.White.copy(alpha = 0.122f)
    override val fillChip = Color.White.copy(alpha = 0.122f)
    override val fillStrong = Color.White.copy(alpha = 0.141f)
    override val selection = Color(0xFF0A84FF).copy(alpha = 0.239f)
    override val border = Color.White.copy(alpha = 0.122f)
    override val borderStrong = Color.White.copy(alpha = 0.161f)
    override val text = Color(0xFFEEF2F8)
    override val muted = Color(0xFFA3ADBF)
    override val tertiary = Color(0xFFC9D1DE)
    override val ghost = Color(0xFF8A8F99)
    override val accent = Color(0xFF0873E0)
    override val accentInk = Color(0xFF6CB6FF)
    override val onAccent = Color(0xFFFFFFFF)
    override val ok = Color(0xFF4FD98F)
    override val error = Color(0xFFFF8E9A)
    override val busy = Color(0xFFBCB2FF)
}

private val LocalManagerColors = staticCompositionLocalOf<ManagerColors> { LightManagerColors }

internal object ManagerTheme {
    val colors: ManagerColors
        @Composable
        @ReadOnlyComposable
        get() = LocalManagerColors.current

    /** The parts the look of the catalog draws its own way. */
    val parts: LookParts
        @Composable
        @ReadOnlyComposable
        get() = LocalLookParts.current
}

@Composable
internal fun ManagerTheme(
    dark: Boolean,
    look: ManagerLook = ManagerLook.MacOS,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalManagerColors provides lookColors(look, dark),
        LocalLookParts provides lookParts(look, dark),
        content = content,
    )
}

/**
 * The sizes, weights and line heights of the design. The faces are the platform's own: the
 * design's Inter and Roboto Mono are not shipped with the manager.
 */
internal object ManagerType {
    val heading = TextStyle(fontSize = 15.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold)
    val callout = TextStyle(fontSize = 13.sp, lineHeight = 15.6.sp, fontWeight = FontWeight.Medium)
    val body = TextStyle(fontSize = 13.sp, lineHeight = 18.sp)
    val small = TextStyle(fontSize = 12.sp, lineHeight = 16.sp)
    val smallStrong = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold)
    val caption = TextStyle(fontSize = 11.sp, lineHeight = 14.sp)
    val captionBold = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold)
    val code = TextStyle(fontSize = 12.sp, lineHeight = 18.sp, fontFamily = FontFamily.Monospace)
}

/** The manager's text, cut with an ellipsis when it does not fit in [lines]. */
@Composable
internal fun Label(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = ManagerType.body,
    color: Color = ManagerTheme.colors.text,
    lines: Int = 1,
) {
    BasicText(text, modifier, style, overflow = TextOverflow.Ellipsis, maxLines = lines, color = { color })
}

/** The line between two parts of the manager that are one above the other. */
@Composable
internal fun Rule(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(Hairline).background(ManagerTheme.colors.border))
}

/** The top of a panel: what it is, and to the right of that the [button] that acts on all of it. */
@Composable
internal fun PanelHeader(
    title: String,
    button: @Composable () -> Unit = {},
) {
    PanelHeader({ Label(title, Modifier.weight(1f), ManagerType.callout) }, button)
}

/** The top of a panel with a [title] of its own, such as the tabs of the panels that share a place. */
@Composable
internal fun PanelHeader(
    title: @Composable RowScope.() -> Unit,
    button: @Composable () -> Unit = {},
) {
    Row(Modifier.fillMaxWidth().height(HeaderHeight).padding(horizontal = Inset), verticalAlignment = Alignment.CenterVertically) {
        title()
        button()
    }
    Rule()
}

/** The one button of the manager: a word in an outline. */
@Composable
internal fun OutlinedButton(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = ManagerTheme.colors
    Label(
        text,
        modifier
            .height(ButtonHeight)
            .clip(CircleShape)
            .border(Hairline, colors.borderStrong, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = ButtonPadding)
            .wrapContentHeight(),
        ManagerType.smallStrong,
    )
}

/** The main button of a panel, such as "Reset all", in the way the look draws it. */
@Composable
internal fun PanelButton(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    when (val look = ManagerTheme.parts.panelButton) {
        ButtonLook.Outline -> {
            OutlinedButton(text, modifier, onClick)
        }

        is ButtonLook.Text -> {
            val shape = RoundedCornerShape(look.corner)
            Label(
                text,
                modifier
                    .height(PanelButtonHeight)
                    .clip(shape)
                    .clickable(role = Role.Button, onClick = onClick)
                    .padding(horizontal = Inset)
                    .wrapContentHeight(),
                ManagerType.body.copy(fontSize = PanelButtonText),
                look.color,
            )
        }

        is ButtonLook.Box -> {
            val shape = RoundedCornerShape(look.corner)
            Label(
                text,
                modifier
                    .height(PanelButtonHeight)
                    .clip(shape)
                    .background(look.fill)
                    .border(Hairline, look.border, shape)
                    .clickable(role = Role.Button, onClick = onClick)
                    .padding(horizontal = Inset)
                    .wrapContentHeight(),
                ManagerType.callout,
            )
        }
    }
}

internal val Inset = 12.dp
internal val Hairline = 1.dp
internal val HeaderHeight = 40.dp
internal val ButtonHeight = 24.dp
private val ButtonPadding = 10.dp
private val PanelButtonHeight = 30.dp
private val PanelButtonText = 14.sp
