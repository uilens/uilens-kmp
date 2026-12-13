package io.github.uilens.kmp.runtime

import androidx.compose.runtime.Stable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import io.github.uilens.kmp.core.AlignmentAxis
import io.github.uilens.kmp.core.ArgSpec
import io.github.uilens.kmp.core.ArgType
import io.github.uilens.kmp.core.Control
import kotlin.properties.ReadOnlyProperty
import kotlin.reflect.KProperty

/**
 * What a story body can call: [arg] to declare a value the catalog can change, and [action] to
 * make a callback whose calls the catalog shows.
 *
 * The type of an arg comes from its default value. Strings, booleans, numbers, enums, colours
 * and alignments get a control; an arg of any other type is listed and cannot be edited.
 */
@Stable
@Suppress("TooManyFunctions") // One `arg` overload per type that has a control.
public class StoryScope internal constructor(
    private val args: ArgsState,
    private val onAction: (ActionCall) -> Unit,
) {
    private val callbacks = mutableMapOf<String, Any>()

    public fun arg(
        default: String,
        control: Control? = null,
    ): ArgDeclaration<String> = declaration(ArgType.Text, control, default) { it as? String }

    public fun arg(
        default: Boolean,
        control: Control? = null,
    ): ArgDeclaration<Boolean> = declaration(ArgType.Boolean, control, default) { it as? Boolean }

    public fun arg(
        default: Int,
        control: Control? = null,
    ): ArgDeclaration<Int> =
        declaration(ArgType.Integer, control, default) { it.wholeNumber(Int.MIN_VALUE.toLong()..Int.MAX_VALUE)?.toInt() }

    public fun arg(
        default: Long,
        control: Control? = null,
    ): ArgDeclaration<Long> = declaration(ArgType.Integer, control, default) { it.wholeNumber(Long.MIN_VALUE..Long.MAX_VALUE) }

    public fun arg(
        default: Float,
        control: Control? = null,
    ): ArgDeclaration<Float> = declaration(ArgType.Decimal, control, default) { (it as? Number)?.toFloat() }

    public fun arg(
        default: Double,
        control: Control? = null,
    ): ArgDeclaration<Double> = declaration(ArgType.Decimal, control, default) { (it as? Number)?.toDouble() }

    /** An enum arg. It also accepts the name of an entry, which is what a select control sends. */
    public inline fun <reified T : Enum<T>> arg(
        default: T,
        control: Control? = null,
    ): ArgDeclaration<T> = enumArg(default, enumValues<T>().toList(), control)

    public fun arg(
        default: Color,
        control: Control? = null,
    ): ArgDeclaration<Color> = declaration(ArgType.Color, control, default) { it as? Color }

    public fun arg(
        default: Alignment,
        control: Control? = null,
    ): ArgDeclaration<Alignment> = declaration(ArgType.Alignment(AlignmentAxis.Both), control, default) { it as? Alignment }

    public fun arg(
        default: Alignment.Horizontal,
        control: Control? = null,
    ): ArgDeclaration<Alignment.Horizontal> =
        declaration(ArgType.Alignment(AlignmentAxis.Horizontal), control, default) { it as? Alignment.Horizontal }

    public fun arg(
        default: Alignment.Vertical,
        control: Control? = null,
    ): ArgDeclaration<Alignment.Vertical> =
        declaration(ArgType.Alignment(AlignmentAxis.Vertical), control, default) { it as? Alignment.Vertical }

    /**
     * An arg of a type UILens KMP has no control for: it shows in the panel and cannot be edited, so
     * the story always gets [default].
     */
    public fun <T> arg(default: T): ArgDeclaration<T> {
        val typeName = default?.let { it::class.simpleName } ?: "null"
        return declaration(ArgType.Other(typeName), null, default) { null }
    }

    /** A callback that reports each of its calls to the catalog under [name]. */
    public fun action(name: String): () -> Unit = callback("0:$name") { { onAction(ActionCall(name)) } }

    /** As [action], for a callback that takes one argument. */
    public fun <A> action1(name: String): (A) -> Unit = callback("1:$name") { { a: A -> onAction(ActionCall(name, listOf(a))) } }

    /** As [action], for a callback that takes two arguments. */
    public fun <A, B> action2(name: String): (A, B) -> Unit =
        callback("2:$name") { { a: A, b: B -> onAction(ActionCall(name, listOf(a, b))) } }

    @PublishedApi
    internal fun <T : Enum<T>> enumArg(
        default: T,
        entries: List<T>,
        control: Control?,
    ): ArgDeclaration<T> =
        declaration(ArgType.Enum(entries.map { it.name }), control, default) { raw ->
            entries.firstOrNull { it == raw || it.name == raw }
        }

    /** [convert] returns null for a value that is not of the arg's type. */
    private fun <T> declaration(
        type: ArgType,
        control: Control?,
        default: T,
        convert: (Any?) -> T?,
    ): ArgDeclaration<T> = ArgDeclaration(args, type, control ?: Control.defaultFor(type), default, convert)

    // The same callback instance on every recomposition, so passing it down does not make the
    // component under it recompose.
    @Suppress("UNCHECKED_CAST")
    private fun <F : Any> callback(
        key: String,
        create: () -> F,
    ): F = callbacks.getOrPut(key, create) as F
}

/** An arg that has no name yet; delegating a local property to it names and declares it. */
public class ArgDeclaration<T> internal constructor(
    private val args: ArgsState,
    private val type: ArgType,
    private val control: Control,
    private val default: T,
    private val convert: (Any?) -> T?,
) {
    public operator fun provideDelegate(
        thisRef: Any?,
        property: KProperty<*>,
    ): ReadOnlyProperty<Any?, T> {
        val spec = ArgSpec(property.name, type, control)
        if (type is ArgType.Other) {
            // Such a default is often a new object on every recomposition, with no equality to
            // tell that nothing changed. The arg is declared once for the panel to list, and
            // the story reads the default it has just passed.
            if (args.find(spec.name)?.spec != spec) args.declare(spec, default) { raw -> accept(spec, raw) }
            return ReadOnlyProperty { _, _ -> default }
        }
        val arg = args.declare(spec, default) { raw -> accept(spec, raw) }
        return ReadOnlyProperty { _, _ -> arg.value }
    }

    private fun accept(
        spec: ArgSpec,
        raw: Any?,
    ): T {
        val value = if (control == Control.ReadOnly) null else convert(raw)
        val reason =
            when {
                control == Control.ReadOnly -> {
                    "it is read-only"
                }

                value == null -> {
                    "${describe(raw)} is not ${expected()}"
                }

                control is Control.Range && !control.contains(value as Number) -> {
                    "$value is outside ${control.min}..${control.max}"
                }

                else -> {
                    return value
                }
            }
        throw ArgRejectedException(spec.name, reason)
    }

    private fun expected(): String =
        when (type) {
            ArgType.Text -> "text"
            ArgType.Boolean -> "true or false"
            ArgType.Integer -> "a whole number"
            ArgType.Decimal -> "a number"
            is ArgType.Enum -> "one of ${type.options.joinToString()}"
            ArgType.Color -> "a colour"
            is ArgType.Alignment -> "an alignment"
            is ArgType.Other -> "a ${type.typeName}"
        }

    private fun describe(raw: Any?): String = if (raw is String) "\"$raw\"" else raw.toString()
}

// A decimal endpoint such as 0.1 can round outwards when the arg stores it as a Float.
private fun Control.Range.contains(value: Number): Boolean =
    if (value is Float) {
        value.isFinite() && value in min.toFloat()..max.toFloat()
    } else {
        value.toDouble() in min..max
    }

/** This value as a whole number inside [range], or null when it is not one. */
private fun Any?.wholeNumber(range: LongRange): Long? {
    val whole =
        when (this) {
            is Long -> this

            is Int -> toLong()

            is Short -> toLong()

            is Byte -> toLong()

            // A slider sends doubles; 3.0 is a whole number, 3.5 is not.
            // Long.MAX_VALUE rounds up to 2^63 in both formats, so a round trip alone can
            // mistake a saturated conversion for an exact one.
            is Double -> toLong().takeIf { this < -Long.MIN_VALUE.toDouble() && it.toDouble() == this }

            is Float -> toLong().takeIf { this < -Long.MIN_VALUE.toFloat() && it.toFloat() == this }

            else -> null
        }
    return whole?.takeIf { it in range }
}
