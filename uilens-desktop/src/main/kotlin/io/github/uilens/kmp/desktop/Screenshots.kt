package io.github.uilens.kmp.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import io.github.uilens.kmp.core.ArtifactRole
import io.github.uilens.kmp.core.DiffMetrics
import io.github.uilens.kmp.core.PixelBox
import io.github.uilens.kmp.core.StoryId
import io.github.uilens.kmp.core.TestArtifact
import io.github.uilens.kmp.core.TestArtifactsError
import io.github.uilens.kmp.core.Viewport
import io.github.uilens.kmp.runtime.StoryHost
import io.github.uilens.kmp.runtime.StoryHostState
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import java.nio.file.Files
import java.nio.file.Path
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Renders the story [id] of [host] off screen at [viewport], as PNG bytes: `width × density` by
 * `height × density` pixels, laid out under the viewport's density with a font scale of 1, as
 * the catalog lays a screen out at any zoom. The args are the ones [host] holds.
 *
 * @param viewport by default the story's own; a story without one needs it given.
 */
public fun renderStory(
    host: StoryHostState,
    id: StoryId,
    viewport: Viewport? = host.registry[id]?.story?.viewport,
): ByteArray {
    requireNotNull(host.registry[id]) { "No story with the id \"$id\"" }
    val screen = requireNotNull(viewport) { "The story \"$id\" has no viewport; give one to render it" }
    return ImageComposeScene(screen.pixelWidth, screen.pixelHeight, Density(screen.density, 1f)) {
        Box(Modifier.fillMaxSize()) { StoryHost(host, id) }
    }.use { scene -> scene.render().encodeToData(EncodedImageFormat.PNG)!!.bytes }
}

/**
 * Compares the story [id] of [host], rendered at its viewport, with its golden image, pixel for
 * pixel. Goldens are kept per host OS, because text is rasterised differently on each.
 *
 * A golden is written only when [record] is true; a mismatch never changes it. On a mismatch the
 * actual image and a diff are written to [output] and a [TestArtifactsError] carries all three,
 * with how many pixels changed and where, for the catalog's Tests panel to show.
 *
 * @param goldens the directory of the goldens of every OS; this one's are in `goldens/<os>`.
 * @param name the file name of the golden, without `.png`; by default the story id.
 * @param tolerance how much of a change still passes; none by default.
 * @return false when there is no golden for this OS and none was recorded: the caller decides
 * whether that is a skip or a failure.
 * @throws TestArtifactsError when the images differ.
 */
public fun checkStoryScreenshot(
    host: StoryHostState,
    id: StoryId,
    goldens: Path,
    output: Path,
    name: String = id.value.replace('/', '_'),
    record: Boolean = System.getProperty(RECORD_PROPERTY) == "true",
    tolerance: ScreenshotTolerance = ScreenshotTolerance.Exact,
): Boolean {
    val golden = goldens.resolve(hostOs()).resolve("$name.png")
    val actual = renderStory(host, id)
    if (record) {
        Files.createDirectories(golden.parent)
        Files.write(golden, actual)
    }
    val difference = if (record || !Files.exists(golden)) null else difference(Files.readAllBytes(golden), actual, tolerance)
    if (difference == null) return record || Files.exists(golden)
    Files.createDirectories(output)
    val actualFile = output.resolve("$name.actual.png")
    val diffFile = output.resolve("$name.diff.png")
    Files.write(actualFile, actual)
    difference.image?.let { Files.write(diffFile, it) }
    throw TestArtifactsError(
        "The screenshot of $id differs from its golden: ${difference.summary}",
        // Absolute: the catalog that shows them does not run in the directory of the tests.
        listOfNotNull(
            TestArtifact(ArtifactRole.Expected, golden.toAbsolutePath().toString()),
            TestArtifact(ArtifactRole.Actual, actualFile.toAbsolutePath().toString()),
            difference.image?.let { TestArtifact(ArtifactRole.Diff, diffFile.toAbsolutePath().toString()) },
        ),
        difference.metrics,
    )
}

/**
 * How far a screenshot may be from its golden and still pass.
 *
 * @param channel how far a colour or alpha channel of a pixel may move, from 0 to 255, before the
 * pixel counts as changed: antialiasing that differs between GPUs moves a channel a little.
 * @param ratio the share of the pixels, from 0 to 1, that may change before the check fails.
 */
public data class ScreenshotTolerance(
    val channel: Int = 0,
    val ratio: Double = 0.0,
) {
    init {
        require(channel in 0..BYTE) { "A channel moves from 0 to 255, not $channel" }
        require(ratio in 0.0..1.0) { "A share of the pixels is from 0 to 1, not $ratio" }
    }

    public companion object {
        /** Every pixel the same as in the golden. */
        public val Exact: ScreenshotTolerance = ScreenshotTolerance()
    }
}

/** The system property that has [checkStoryScreenshot] write goldens instead of comparing. */
public const val RECORD_PROPERTY: String = "uilens.record"

/** The name of this OS among the goldens: `macos`, `linux` or `windows`. */
public fun hostOs(): String {
    val name = System.getProperty("os.name").lowercase()
    return when {
        name.startsWith("mac") -> "macos"
        name.startsWith("windows") -> "windows"
        else -> "linux"
    }
}

private class Difference(
    val summary: String,
    val image: ByteArray?,
    val metrics: DiffMetrics?,
)

/** How two PNG images differ, with an image of where; null when they are within [tolerance]. */
private fun difference(
    expectedPng: ByteArray,
    actualPng: ByteArray,
    tolerance: ScreenshotTolerance,
): Difference? {
    val expected = pixels(expectedPng)
    val actual = pixels(actualPng)
    if (expected.width != actual.width || expected.height != actual.height) {
        return Difference("the size is ${actual.width}×${actual.height}, the golden's ${expected.width}×${expected.height}", null, null)
    }
    return compare(expected, actual, tolerance)
}

private fun compare(
    expected: Pixels,
    actual: Pixels,
    tolerance: ScreenshotTolerance,
): Difference? {
    var changed = 0L
    val box = BoxBuilder()
    val out = ByteArray(expected.bytes.size)
    for (pixel in 0 until expected.width * expected.height) {
        val at = pixel * BYTES_PER_PIXEL
        val same =
            (0 until BYTES_PER_PIXEL).all {
                abs((expected.bytes[at + it].toInt() and BYTE) - (actual.bytes[at + it].toInt() and BYTE)) <= tolerance.channel
            }
        if (!same) {
            changed++
            box.add(pixel % expected.width, pixel / expected.width)
        }
        // A changed pixel in red; the rest a pale copy of the golden, to see where it is.
        val faded = { channel: Int -> (FADE_BASE + (expected.bytes[at + channel].toInt() and BYTE) / FADE_DIVISOR).toByte() }
        out[at] = if (same) faded(0) else 0
        out[at + 1] = if (same) faded(1) else 0
        out[at + 2] = if (same) faded(2) else BYTE.toByte()
        out[at + ALPHA] = BYTE.toByte()
    }
    val total = expected.width.toLong() * expected.height
    val metrics = DiffMetrics(changed, total, box.build())
    if (changed == 0L || metrics.ratio <= tolerance.ratio) return null
    val bitmap = Bitmap().apply { allocPixels(info(expected.width, expected.height)) }
    bitmap.installPixels(out)
    val diff = Image.makeFromBitmap(bitmap).encodeToData(EncodedImageFormat.PNG)?.bytes
    return Difference("$changed of $total pixels differ", diff, metrics)
}

/** The smallest box round the pixels added to it. */
private class BoxBuilder {
    private var left = Int.MAX_VALUE
    private var top = Int.MAX_VALUE
    private var right = Int.MIN_VALUE
    private var bottom = Int.MIN_VALUE

    fun add(
        x: Int,
        y: Int,
    ) {
        left = min(left, x)
        top = min(top, y)
        right = max(right, x + 1)
        bottom = max(bottom, y + 1)
    }

    fun build(): PixelBox? = if (right < 0) null else PixelBox(left, top, right, bottom)
}

private class Pixels(
    val width: Int,
    val height: Int,
    val bytes: ByteArray,
)

private fun pixels(png: ByteArray): Pixels {
    val image = Image.makeFromEncoded(png)
    val bitmap = Bitmap().apply { allocPixels(info(image.width, image.height)) }
    image.readPixels(bitmap)
    return Pixels(image.width, image.height, requireNotNull(bitmap.readPixels()) { "The image cannot be read" })
}

// BGRA, unpremultiplied: the same layout for the golden, the actual image and the diff.
private fun info(
    width: Int,
    height: Int,
) = ImageInfo.makeN32(width, height, ColorAlphaType.UNPREMUL)

private const val BYTES_PER_PIXEL = 4
private const val ALPHA = 3
private const val BYTE = 0xFF
private const val FADE_BASE = 192
private const val FADE_DIVISOR = 4
