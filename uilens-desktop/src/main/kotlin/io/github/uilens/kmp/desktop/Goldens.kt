package io.github.uilens.kmp.desktop

import io.github.uilens.kmp.core.ArtifactRole
import io.github.uilens.kmp.core.TestArtifact
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.InvalidPathException
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardCopyOption

/**
 * Writes the actual image of a failed screenshot check over its golden, for the catalog's
 * "Accept as golden". The two paths come from the project's test process, so they are not taken
 * on trust: only a PNG file is copied, only onto a PNG golden that is already there, and only
 * inside [project], the directory the tests run in. The golden is replaced in one move, so that a
 * failure halfway leaves the old one.
 *
 * @return null when the golden was written; otherwise why it was not.
 */
internal fun acceptGolden(
    project: Path?,
    golden: TestArtifact,
    actual: TestArtifact,
): String? {
    val target = path(golden.path)
    val source = path(actual.path)
    return when {
        golden.role != ArtifactRole.Expected || actual.role != ArtifactRole.Actual -> {
            "Only an actual image is written, over its golden"
        }

        project == null -> {
            "The directory of the project is not known, so no golden is written"
        }

        target == null -> {
            "The golden's path cannot be read: ${golden.path}"
        }

        source == null -> {
            "The actual image's path cannot be read: ${actual.path}"
        }

        else -> {
            try {
                refusal(project, target, source) ?: replace(target, source)
            } catch (failure: IOException) {
                "The golden could not be written: ${failure.message ?: failure.javaClass.simpleName}"
            }
        }
    }
}

private fun path(text: String): Path? =
    try {
        Path.of(text).takeIf { it.isAbsolute }
    } catch (_: InvalidPathException) {
        null
    }

private fun refusal(
    project: Path,
    target: Path,
    source: Path,
): String? {
    val root = project.toRealPath()
    return when {
        !target.isPng() || !source.isPng() -> "Only PNG images are written"

        !Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS) || !hasPngSignature(source) -> "$source is not a PNG image"

        Files.size(source) > MAX_IMAGE_BYTES -> "$source is larger than a screenshot can be"

        // The check named a golden that is there; one that is not, or a link, is not that golden.
        !Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS) -> "There is no golden at $target to replace"

        !target.toRealPath().startsWith(root) -> "$target is outside the project, $root"

        else -> null
    }
}

private fun replace(
    target: Path,
    source: Path,
): String? {
    val temporary = Files.createTempFile(target.parent, ".${target.fileName}", ".tmp")
    try {
        Files.copy(source, temporary, StandardCopyOption.REPLACE_EXISTING)
        try {
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING)
        }
    } finally {
        Files.deleteIfExists(temporary)
    }
    return null
}

private fun Path.isPng(): Boolean = fileName?.toString()?.endsWith(".png", ignoreCase = true) == true

private fun hasPngSignature(file: Path): Boolean =
    Files.newInputStream(file).use { input -> input.readNBytes(PngSignature.size).contentEquals(PngSignature) }

private val PngSignature = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

// A screenshot of the largest viewport at the highest density is far below this.
private const val MAX_IMAGE_BYTES = 256L * 1024 * 1024
