package io.github.uilens.kmp.manager

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The platform the catalog dresses for. The design has a page for each (`design/README.md`):
 * they share the layout and differ in the surfaces, the search field, the main button of a
 * panel, the switch and, on the web, a bar of the catalog's own above it all.
 */
public enum class ManagerLook {
    MacOS,
    Windows,
    Linux,
    Web,
}

/** The parts of the catalog that a look draws its own way, in one theme. */
internal class LookParts(
    /** The first line of the sidebar. */
    val heading: String,
    val search: SearchLook,
    val panelButton: ButtonLook,
    val switch: SwitchLook,
    /** The bar of the catalog's own over the whole window; only the web has one. */
    val appBar: AppBarLook?,
)

internal data class SearchLook(
    val height: Dp,
    val corner: Dp,
    val fill: Color,
    val border: Color,
    val text: Color,
    val placeholder: Color,
    val icon: Color,
    val textSize: TextUnit,
    /** Windows puts the lens at the end of the field, the others before the text. */
    val iconAtEnd: Boolean = false,
    /** The key the web look writes in the field as a hint; the key itself works in every look. */
    val shortcut: String? = null,
    /** The outline of the field while it has the caret; without one, the caret alone shows it. */
    val focus: Color? = null,
)

/** The main button of a panel, such as "Reset all". */
internal sealed interface ButtonLook {
    /** A word in a pill-shaped outline, like every other button of the catalog. */
    data object Outline : ButtonLook

    /** A word in a colour, with no outline. */
    class Text(
        val color: Color,
        val corner: Dp,
    ) : ButtonLook

    /** A word on a filled box with an outline. */
    class Box(
        val fill: Color,
        val border: Color,
        val corner: Dp,
    ) : ButtonLook
}

internal data class SwitchLook(
    val width: Dp,
    val height: Dp,
    val knob: Dp,
    val on: Color,
    val off: Color,
    val knobOn: Color,
    val knobOff: Color,
    /** The outline of the track when it is off, if it has one. */
    val offBorder: Color? = null,
    /** Windows writes the state next to the switch. */
    val stateLabel: Color? = null,
)

internal class AppBarLook(
    val fill: Color,
    val border: Color,
    val name: Color,
    val context: Color,
)

internal val LocalLookParts = staticCompositionLocalOf { MacOSLight.parts }

/** The colours of [look] in one theme: the macOS ones, with the surfaces its page gives it. */
internal fun lookColors(
    look: ManagerLook,
    dark: Boolean,
): ManagerColors = theme(look, dark).colors

/** The parts of [look] in one theme, as its page in the design draws them. */
internal fun lookParts(
    look: ManagerLook,
    dark: Boolean,
): LookParts = theme(look, dark).parts

private fun theme(
    look: ManagerLook,
    dark: Boolean,
): LookTheme =
    when (look) {
        ManagerLook.MacOS -> if (dark) MacOSDark else MacOSLight
        ManagerLook.Windows -> if (dark) WindowsDark else WindowsLight
        ManagerLook.Linux -> if (dark) LinuxDark else LinuxLight
        ManagerLook.Web -> if (dark) WebDark else WebLight
    }

private class LookTheme(
    val colors: ManagerColors,
    parts: (ManagerColors) -> LookParts,
) {
    val parts = parts(colors)
}

// Each page fills the window, its panels and its hairlines from its own variables and keeps the
// macOS ones for what sits on them. A translucent page surface is flattened onto the window colour
// it lies on, since the catalog has nothing behind its window to show through.
private class LookColors(
    base: ManagerColors,
    override val editor: Color,
    override val chrome: Color,
    override val border: Color = base.border,
    override val accent: Color = base.accent,
) : ManagerColors by base

private fun macOSParts(colors: ManagerColors) =
    LookParts(
        heading = "UILens",
        search = SearchLook(28.dp, 6.dp, colors.fill, colors.border, colors.text, colors.ghost, colors.muted, 12.sp),
        panelButton = ButtonLook.Outline,
        switch = SwitchLook(36.dp, 20.dp, 16.dp, colors.accent, colors.borderStrong, colors.onAccent, colors.onAccent),
        appBar = null,
    )

private val MacOSLight = LookTheme(LightManagerColors, ::macOSParts)
private val MacOSDark = LookTheme(DarkManagerColors, ::macOSParts)

private val WindowsInk = Color(0xFF1B1B1B)

// The page draws the field in its light colours in both themes.
private val WindowsSearch =
    SearchLook(
        height = 32.dp,
        corner = 4.dp,
        fill = Color.White.copy(alpha = 0.7f),
        border = Color.Black.copy(alpha = 0.1f),
        text = WindowsInk,
        placeholder = Color(0xFF5D5D5D),
        icon = Color(0xFF5D5D5D),
        textSize = 14.sp,
        iconAtEnd = true,
    )
private val WindowsButton = ButtonLook.Text(Color(0xFF005EB8), 4.dp)
private val WindowsSwitch =
    SwitchLook(
        width = 40.dp,
        height = 20.dp,
        knob = 12.dp,
        on = Color(0xFF005FB8),
        off = Color.White,
        knobOn = Color.White,
        knobOff = Color(0xFF515151),
        offBorder = Color(0xFF767676),
        stateLabel = WindowsInk,
    )

private val WindowsLight =
    LookTheme(
        LookColors(LightManagerColors, Color(0xFFF3F3F3), Color(0xFFF9F9F9), Color.Black.copy(alpha = 0.058f), Color(0xFF0873E0)),
    ) { LookParts("Stories", WindowsSearch, WindowsButton, WindowsSwitch, appBar = null) }
private val WindowsDark =
    LookTheme(
        LookColors(DarkManagerColors, Color(0xFF202020), Color(0xFF282828), Color.White.copy(alpha = 0.07f), Color(0xFF6CB6FF)),
    ) { LookParts("Stories", WindowsSearch, WindowsButton, WindowsSwitch.copy(stateLabel = Color.White), appBar = null) }

private val LinuxInk = Color(0xFF000006).copy(alpha = 0.8f)
private val LinuxSearch =
    SearchLook(
        height = 38.dp,
        corner = 9.dp,
        fill = Color.Black.copy(alpha = 0.28f),
        border = Color.White.copy(alpha = 0.1f),
        text = LinuxInk,
        placeholder = LinuxInk,
        icon = Color(0xFFECF1FA).copy(alpha = 0.55f),
        textSize = 13.sp,
        focus = Color(0xFF3DDCB0),
    )
private val LinuxDarkInk = Color(0xFFF1F4FA)
private val LinuxButton = ButtonLook.Text(Color(0xFF2663A6), 8.dp)
private val LinuxSwitch = SwitchLook(46.dp, 26.dp, 20.dp, Color(0xFF008467), Color(0xFF737373), Color.White, Color.White)

private val LinuxLight =
    LookTheme(LookColors(LightManagerColors, Color(0xFFD6DDDB), Color(0xFFCCD2D1))) {
        LookParts("Stories", LinuxSearch, LinuxButton, LinuxSwitch, appBar = null)
    }
private val LinuxDark =
    LookTheme(LookColors(DarkManagerColors, Color(0xFF2C3537), Color(0xFF3B4345))) {
        LookParts("Stories", LinuxSearch.copy(text = LinuxDarkInk, placeholder = LinuxDarkInk), LinuxButton, LinuxSwitch, appBar = null)
    }

private class WebInk(
    val ink: Color,
    val second: Color,
    val third: Color,
)

// The sizes of the web's parts; their colours come from the theme they are drawn in.
private val Unset = Color.Unspecified
private val WebSearch = SearchLook(34.dp, 8.dp, Unset, Unset, Unset, Unset, Unset, 13.5.sp, shortcut = "/")
private val WebButtonCorner = 8.dp
private val WebSwitch = SwitchLook(34.dp, 20.dp, 14.dp, Unset, Unset, Unset, Unset)

private fun webParts(ink: WebInk): (ManagerColors) -> LookParts =
    { colors ->
        val paper = colors.editor
        val line = colors.border
        LookParts(
            heading = "Stories",
            search =
                WebSearch.copy(
                    fill = paper,
                    border = line,
                    text = ink.ink,
                    placeholder = ink.third,
                    icon = ink.third,
                    focus = colors.accent,
                ),
            panelButton = ButtonLook.Box(paper, line, WebButtonCorner),
            switch = WebSwitch.copy(on = ink.ink, off = colors.borderStrong, knobOn = paper, knobOff = paper),
            appBar = AppBarLook(paper, line, ink.ink, ink.second),
        )
    }

private val WebLight =
    LookTheme(
        LookColors(LightManagerColors, Color.White, Color(0xFFF6F7F9), Color(0xFFE4E6EB), Color(0xFF335C8C)),
        webParts(WebInk(Color(0xFF16181D), Color(0xFF5A606B), Color(0xFF717780))),
    )
private val WebDark =
    LookTheme(
        LookColors(DarkManagerColors, Color(0xFF121418), Color(0xFF16191E), Color(0xFF262A31), Color(0xFFA9C8EE)),
        webParts(WebInk(Color(0xFFE6E4E0), Color(0xFFA3A8B2), Color(0xFF787E8A))),
    )
