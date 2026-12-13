package io.github.uilens.kmp.manager

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.uilens.kmp.core.ArgType
import io.github.uilens.kmp.core.Control
import io.github.uilens.kmp.runtime.Arg
import io.github.uilens.kmp.runtime.ArgRejectedException
import io.github.uilens.kmp.runtime.ArgsState

internal const val CONTROLS_TAG = "controls"
internal const val RESET_ALL_TAG = "reset-all"

/** The test tags of what the panel shows for the arg `name`. */
internal object ControlTag {
    /** The input of the arg: its field, its switch, or the box of its select. */
    fun input(name: String): String = "control:$name"

    fun slider(name: String): String = "slider:$name"

    fun swatch(name: String): String = "swatch:$name"

    fun picker(name: String): String = "picker:$name"

    /** One of the values a select or an alignment control offers. */
    fun option(
        name: String,
        option: String,
    ): String = "option:$name:$option"

    fun error(name: String): String = "error:$name"

    fun reset(name: String): String = "reset:$name"
}

/**
 * What the panel keeps on top of the args it edits: why the last input for an arg was turned
 * down, and how many times the args were reset.
 */
@Stable
internal class ControlsState(
    val args: ArgsState,
) {
    private val errors = mutableStateMapOf<String, String>()

    private val resets = mutableStateMapOf<String, Int>()

    fun resetsOf(name: String): Int = resets[name] ?: 0

    /** Whether there is anything a reset would undo. */
    val changed: Boolean get() = errors.isNotEmpty() || args.all.any { !it.isDefault }

    fun isChanged(arg: Arg<*>): Boolean = !arg.isDefault || arg.spec.name in errors

    fun errorOf(name: String): String? = errors[name]

    /**
     * Gives [value] to the arg [name]. A value the arg turns down leaves the story as it is, and
     * the reason is kept for the control to show.
     */
    fun offer(
        name: String,
        value: Any?,
    ) {
        try {
            args.set(name, value)
            errors -= name
        } catch (rejected: ArgRejectedException) {
            errors[name] = rejected.reason
        }
    }

    fun reset(name: String) {
        args.reset(name)
        errors -= name
        resets[name] = resetsOf(name) + 1
    }

    fun resetAll() {
        args.resetAll()
        errors.clear()
        for (arg in args.all) resets[arg.spec.name] = resetsOf(arg.spec.name) + 1
    }
}

/** The panel that edits the args of the story on show, one control for each arg. */
@Composable
internal fun ControlsPanel(
    args: ArgsState?,
    modifier: Modifier = Modifier,
    title: @Composable RowScope.() -> Unit = { Label("Controls", Modifier.weight(1f), ManagerType.callout) },
) {
    val colors = ManagerTheme.colors
    if (args == null) {
        // The story did not start, so it has no args to edit; its tests can still be run.
        Column(modifier.background(colors.chrome).testTag(CONTROLS_TAG)) {
            PanelHeader(title)
            Label("This story is not running.", Modifier.padding(Inset), color = colors.muted)
        }
        return
    }
    val controls = remember(args) { ControlsState(args) }
    Column(modifier.background(colors.chrome).testTag(CONTROLS_TAG)) {
        PanelHeader(title) {
            if (controls.changed) OutlinedButton("Reset all", Modifier.testTag(RESET_ALL_TAG), controls::resetAll)
        }
        if (args.all.isEmpty()) Label("This story has no args.", Modifier.padding(Inset), color = colors.muted)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(Inset), Arrangement.spacedBy(ArgGap)) {
            // Recreate only reset fields so the others keep their edits, including rejected text.
            for (arg in args.all) key(arg, controls.resetsOf(arg.spec.name)) { ArgRow(arg, controls) }
        }
    }
}

@Composable
private fun ArgRow(
    arg: Arg<*>,
    controls: ControlsState,
) {
    val name = arg.spec.name
    val error = ManagerTheme.colors.error
    Column(verticalArrangement = Arrangement.spacedBy(ControlGap)) {
        Row(Modifier.height(NameHeight), verticalAlignment = Alignment.CenterVertically) {
            Label(name, Modifier.weight(1f), ManagerType.callout)
            if (controls.isChanged(arg)) OutlinedButton("Reset", Modifier.testTag(ControlTag.reset(name))) { controls.reset(name) }
        }
        ArgControl(arg) { controls.offer(name, it) }
        controls.errorOf(name)?.let { reason ->
            BasicText(reason, Modifier.testTag(ControlTag.error(name)), ManagerType.caption, color = { error })
        }
    }
}

/** The control the declaration of [arg] asks for. [offer] gives the arg what the user enters. */
@Composable
private fun ArgControl(
    arg: Arg<*>,
    offer: (Any?) -> Unit,
) {
    val name = arg.spec.name
    val input = Modifier.testTag(ControlTag.input(name))
    when (val control = arg.spec.control) {
        Control.Text -> ValueField(arg::value, arg.value.toString(), input.fillMaxWidth(), offer)
        Control.Switch -> SwitchControl(arg.value == true, input, offer)
        Control.Select -> SelectControl(name, (arg.spec.type as? ArgType.Enum)?.options.orEmpty(), display(arg.value), offer)
        Control.Number -> ValueField(arg::value, arg.value.toString(), input.fillMaxWidth()) { offer(numberOrText(it)) }
        is Control.Range -> RangeControl(arg, control, offer)
        Control.Color -> ColorControl(arg, offer)
        Control.Alignment -> AlignmentControl(arg, offer)
        Control.ReadOnly -> ReadOnlyControl(arg, input)
    }
}

/** An arg nothing can edit: its value, and the type the panel has no control for. */
@Composable
private fun ReadOnlyControl(
    arg: Arg<*>,
    modifier: Modifier = Modifier,
) {
    val colors = ManagerTheme.colors
    // One node for a screen reader: the value and its type read together.
    Row(modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, Arrangement.spacedBy(ControlGap), Alignment.CenterVertically) {
        // Two lines: a value that is only shown is often a long one, such as an object written out.
        Label(display(arg.value), Modifier.weight(1f), color = colors.muted, lines = 2)
        Label(arg.spec.type.label, style = ManagerType.caption, color = colors.muted)
    }
}

/** A value as the panel writes it where it is only shown. */
internal fun display(value: Any?): String =
    when (value) {
        is Enum<*> -> value.name
        is Color -> value.toHex()
        else -> alignmentName(value) ?: value.toString()
    }

private val ArgType.label: String
    get() =
        when (this) {
            ArgType.Text -> "text"
            ArgType.Boolean -> "boolean"
            ArgType.Integer -> "integer"
            ArgType.Decimal -> "decimal"
            is ArgType.Enum -> "enum"
            ArgType.Color -> "colour"
            is ArgType.Alignment -> "alignment"
            is ArgType.Other -> typeName
        }

internal val ControlGap = 6.dp
private val ArgGap = 14.dp
private val NameHeight = ButtonHeight
