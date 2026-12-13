package io.github.uilens.kmp.core

import kotlinx.serialization.Serializable

/**
 * The screen a story is designed for: a story with a viewport is laid out at exactly this size
 * and this density, whatever the catalog's zoom, its window or the display it is on.
 *
 * @param width in dp, the logical pixels of the screen.
 * @param height in dp.
 * @param density the device pixels in one dp: the pixel ratio (DPR) of the screen, as 3 for a
 * phone with a 3x display. A screenshot of the story is `width × density` by `height × density`
 * pixels.
 */
@Serializable
public data class Viewport(
    val width: Int,
    val height: Int,
    val density: Float = 1f,
) {
    init {
        require(width in 1..MAX_SIZE && height in 1..MAX_SIZE) { "A viewport is 1 to $MAX_SIZE dp on each side, not $width×$height" }
        require(density > 0f && density <= MAX_DENSITY) { "The density of a viewport is above 0 and at most $MAX_DENSITY, not $density" }
    }

    /** The size of a screenshot of the story, in device pixels. */
    val pixelWidth: Int get() = (width * density).toInt()
    val pixelHeight: Int get() = (height * density).toInt()

    override fun toString(): String = "$width×$height @${density.formatDensity()}x"

    public companion object {
        // Large enough for a desktop window, small enough that a screenshot fits in memory.
        public const val MAX_SIZE: Int = 8192
        public const val MAX_DENSITY: Float = 4f
    }
}

private fun Float.formatDensity(): String = if (this == toInt().toFloat()) toInt().toString() else toString()
