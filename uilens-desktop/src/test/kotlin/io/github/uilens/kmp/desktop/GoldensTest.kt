package io.github.uilens.kmp.desktop

import io.github.uilens.kmp.core.ArtifactRole
import io.github.uilens.kmp.core.TestArtifact
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.readBytes
import kotlin.io.path.writeBytes
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private val Signature = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

class GoldensTest {
    private val root: Path = Files.createTempDirectory("uilens-goldens")
    private val project: Path = root.resolve("project").createDirectories()
    private val golden: Path = project.resolve("goldens/macos/screen.png").also { it.parent.createDirectories() }
    private val outside: Path = root.resolve("out").createDirectories()
    private val old = Signature + byteArrayOf(1, 2, 3)
    private val new = Signature + byteArrayOf(4, 5, 6, 7)

    init {
        golden.writeBytes(old)
    }

    private fun actual(
        name: String = "screen.actual.png",
        bytes: ByteArray = new,
    ): Path = outside.resolve(name).also { it.writeBytes(bytes) }

    private fun accept(
        target: Path = golden,
        source: Path = actual(),
        directory: Path? = project,
    ): String? =
        acceptGolden(
            directory,
            TestArtifact(ArtifactRole.Expected, target.toString()),
            TestArtifact(ArtifactRole.Actual, source.toString()),
        )

    @Test
    fun theActualImageReplacesTheGolden() {
        assertNull(accept())

        assertContentEquals(new, golden.readBytes())
        assertEquals(listOf("screen.png"), Files.list(golden.parent).use { files -> files.map { it.fileName.toString() }.toList() })
    }

    @Test
    fun onlyPngImagesAreWritten() {
        assertNotNull(accept(source = actual("screen.actual.txt")))
        assertNotNull(accept(source = actual(bytes = "not an image".toByteArray())))
        val text = project.resolve("notes.txt").also { it.writeBytes(old) }
        assertNotNull(accept(target = text))
        assertContentEquals(old, golden.readBytes())
    }

    @Test
    fun aGoldenOutsideTheProjectOrNotThereIsNotWritten() {
        val stray = outside.resolve("stray.png").also { it.writeBytes(old) }
        assertEquals("$stray is outside the project, ${project.toRealPath()}", accept(target = stray))
        assertContentEquals(old, stray.readBytes())

        assertNotNull(accept(target = project.resolve("goldens/macos/missing.png")))
        assertNotNull(accept(target = project.resolve("goldens/../../out/stray.png")))
        assertContentEquals(old, stray.readBytes())
    }

    @Test
    fun aLinkInThePlaceOfTheGoldenIsNotFollowed() {
        val stray = outside.resolve("stray.png").also { it.writeBytes(old) }
        val link = Files.createSymbolicLink(project.resolve("goldens/macos/link.png"), stray)

        assertNotNull(accept(target = link))
        assertContentEquals(old, stray.readBytes())
    }

    @Test
    fun withoutTheProjectsDirectoryOrWithTheRolesTurnedNothingIsWritten() {
        assertNotNull(accept(directory = null))
        assertNotNull(
            acceptGolden(
                project,
                TestArtifact(ArtifactRole.Actual, actual().toString()),
                TestArtifact(ArtifactRole.Expected, golden.toString()),
            ),
        )
        assertNotNull(
            acceptGolden(
                project,
                TestArtifact(ArtifactRole.Expected, "goldens/screen.png"),
                TestArtifact(ArtifactRole.Actual, actual().toString()),
            ),
        )
        assertContentEquals(old, golden.readBytes())
    }
}
