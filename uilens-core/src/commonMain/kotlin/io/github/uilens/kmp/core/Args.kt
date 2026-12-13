package io.github.uilens.kmp.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The type of value a story arg holds. */
@Serializable
public sealed interface ArgType {
    @Serializable
    @SerialName("text")
    public data object Text : ArgType

    @Serializable
    @SerialName("boolean")
    public data object Boolean : ArgType

    @Serializable
    @SerialName("integer")
    public data object Integer : ArgType

    @Serializable
    @SerialName("decimal")
    public data object Decimal : ArgType

    /** One of [options], the names of an enum's entries in declaration order. */
    @Serializable
    @SerialName("enum")
    public data class Enum(
        val options: List<String>,
    ) : ArgType {
        init {
            require(options.isNotEmpty()) { "An enum arg needs at least one option" }
            require(options.toSet().size == options.size) { "Enum options repeat: $options" }
        }
    }

    @Serializable
    @SerialName("color")
    public data object Color : ArgType

    @Serializable
    @SerialName("alignment")
    public data class Alignment(
        val axis: AlignmentAxis,
    ) : ArgType

    /** A type UILens KMP has no control for. The arg is listed with [typeName] and cannot be edited. */
    @Serializable
    @SerialName("other")
    public data class Other(
        val typeName: String,
    ) : ArgType
}

/** Whether an alignment arg places content along one axis or on the nine-point grid. */
@Serializable
public enum class AlignmentAxis {
    @SerialName("horizontal")
    Horizontal,

    @SerialName("vertical")
    Vertical,

    @SerialName("both")
    Both,
}

/** The editor the controls panel shows for an arg. */
@Serializable
public sealed interface Control {
    /** Whether this control can edit an arg of [type]. */
    public fun accepts(type: ArgType): Boolean

    @Serializable
    @SerialName("text")
    public data object Text : Control {
        override fun accepts(type: ArgType): Boolean = type is ArgType.Text
    }

    @Serializable
    @SerialName("boolean")
    public data object Switch : Control {
        override fun accepts(type: ArgType): Boolean = type is ArgType.Boolean
    }

    @Serializable
    @SerialName("enum")
    public data object Select : Control {
        override fun accepts(type: ArgType): Boolean = type is ArgType.Enum
    }

    @Serializable
    @SerialName("number")
    public data object Number : Control {
        override fun accepts(type: ArgType): Boolean = type.isNumber
    }

    /** A slider from [min] to [max] that moves in multiples of [step]. All three must be finite. */
    @Serializable
    @SerialName("range")
    public data class Range(
        val min: Double,
        val max: Double,
        val step: Double,
    ) : Control {
        init {
            require(min.isFinite() && max.isFinite() && step.isFinite()) { "Range bounds and step must be finite" }
            require(min < max) { "A range needs min < max, got $min..$max" }
            require(step > 0 && step <= max - min) { "A range step must fit in $min..$max, got $step" }
        }

        override fun accepts(type: ArgType): Boolean = type.isNumber
    }

    @Serializable
    @SerialName("color")
    public data object Color : Control {
        override fun accepts(type: ArgType): Boolean = type is ArgType.Color
    }

    @Serializable
    @SerialName("alignment")
    public data object Alignment : Control {
        override fun accepts(type: ArgType): Boolean = type is ArgType.Alignment
    }

    /** Shows the value without editing it. Fits every type, and is all an [ArgType.Other] can have. */
    @Serializable
    @SerialName("readonly")
    public data object ReadOnly : Control {
        override fun accepts(type: ArgType): Boolean = true
    }

    public companion object {
        /** The control an arg of [type] gets when its declaration names none. */
        public fun defaultFor(type: ArgType): Control =
            when (type) {
                ArgType.Text -> Text
                ArgType.Boolean -> Switch
                ArgType.Integer, ArgType.Decimal -> Number
                is ArgType.Enum -> Select
                ArgType.Color -> Color
                is ArgType.Alignment -> Alignment
                is ArgType.Other -> ReadOnly
            }
    }
}

private val ArgType.isNumber: Boolean get() = this is ArgType.Integer || this is ArgType.Decimal

/** One arg of a story: its name in the story's code, its type and the control that edits it. */
@Serializable
public data class ArgSpec(
    val name: String,
    val type: ArgType,
    val control: Control = Control.defaultFor(type),
) {
    init {
        require(name.isNotBlank()) { "An arg name must not be blank" }
        require(control.accepts(type)) { "Arg \"$name\": control $control cannot edit a value of type $type" }
    }
}
