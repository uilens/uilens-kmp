package io.github.uilens.kmp.runtime

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.uilens.kmp.core.ArgSpec

/**
 * The args of one story instance and their current values.
 *
 * Everything here is observable Compose state: the story body reads the values, and a controls
 * panel reads [all] and writes through [set].
 */
@Stable
public class ArgsState internal constructor(
    // Told the name of each arg that was given a value, or null when all were reset at once.
    private val onChange: (String?) -> Unit = {},
) {
    private val declared = mutableStateListOf<Arg<*>>()

    // The story body finds its args here, not in the observable list: reading that list while
    // composing would subscribe the story to it, and declaring an arg would then recompose the
    // story that declares it.
    private val byName = mutableMapOf<String, Arg<*>>()

    /** Goes up each time a value is set or reset. A host reads it to learn that the story changed. */
    internal var version by mutableIntStateOf(0)
        private set

    /** The declared args, in the order the story declares them. */
    public val all: List<Arg<*>> get() = declared

    /** The arg called [name], or null when the story has not declared one. */
    public operator fun get(name: String): Arg<*>? = declared.firstOrNull { it.spec.name == name }

    /**
     * Gives the arg [name] a new value.
     *
     * @throws ArgRejectedException when there is no such arg, the arg is read-only, or [value]
     * is not a value of the arg's type. Range endpoints are inclusive at the arg's precision.
     * Whole numbers must fit the declared integer type. The arg keeps its value on rejection.
     */
    public fun set(
        name: String,
        value: Any?,
    ) {
        val arg = this[name] ?: throw ArgRejectedException(name, "the story has no arg \"$name\"")
        arg.set(value)
        version++
        onChange(name)
    }

    /** Puts the arg [name] back to the default its declaration gives; unknown names are ignored. */
    public fun reset(name: String) {
        val arg = this[name] ?: return
        arg.reset()
        version++
        onChange(name)
    }

    /** Puts every arg back to its default. */
    public fun resetAll() {
        declared.forEach { it.reset() }
        version++
        onChange(null)
    }

    /** As [get], without subscribing the composable that calls it. */
    internal fun find(name: String): Arg<*>? = byName[name]

    /**
     * Called by the story body each time it composes. The first call for a name adds the arg;
     * later calls find it, so the value set from outside survives recomposition.
     */
    internal fun <T> declare(
        spec: ArgSpec,
        default: T,
        coerce: (Any?) -> T,
    ): Arg<T> {
        val existing = byName[spec.name]
        if (existing != null && existing.spec == spec && existing.default == default) {
            @Suppress("UNCHECKED_CAST")
            return existing as Arg<T>
        }
        // New, or its declaration changed under a running story (hot reload): the old value may
        // not fit the new type, so the arg starts again from its default.
        val arg = Arg(spec, default, coerce)
        byName[spec.name] = arg
        val index = declared.indexOf(existing)
        if (index >= 0) declared[index] = arg else declared += arg
        return arg
    }
}

/** One arg of a story instance: its description, its default and its current value. */
@Stable
public class Arg<T> internal constructor(
    public val spec: ArgSpec,
    public val default: T,
    private val coerce: (Any?) -> T,
) {
    /** The current value. Reading it in a composable subscribes that composable to changes. */
    public var value: T by mutableStateOf(default)
        private set

    /** Whether the value is the one the declaration gives. */
    public val isDefault: Boolean get() = value == default

    internal fun set(raw: Any?) {
        value = coerce(raw)
    }

    internal fun reset() {
        value = default
    }
}

/** A value offered to an arg was not accepted. [reason] is written to be shown next to the control. */
public class ArgRejectedException(
    public val arg: String,
    public val reason: String,
) : IllegalArgumentException("Arg \"$arg\": $reason")
