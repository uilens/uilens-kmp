package io.github.uilens.kmp.sample

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import uilens.generated.UILensRegistry
import io.github.uilens.kmp.core.StoryId
import io.github.uilens.kmp.manager.Manager
import io.github.uilens.kmp.manager.ManagerLook
import io.github.uilens.kmp.manager.ManagerState
import io.github.uilens.kmp.runtime.StoryHostState
import org.jetbrains.skia.EncodedImageFormat
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test

private const val WIDTH = 1320
private const val HEIGHT = 860
private const val SCALE = 2f

/**
 * Every look of the catalog in both themes, at the size the design draws it, for a review next to
 * the platform pages of the Figma file: once as it opens, once with an arg changed, which brings up
 * the main button of the controls. Only with the environment variable UILENS_LOOK_SHOTS set; the
 * screenshots go to build/uilens/looks.
 */
class LookShotsTest {
    @Test
    fun everyLookInBothThemes() {
        if (System.getenv("UILENS_LOOK_SHOTS").isNullOrEmpty()) return
        val shots = Files.createDirectories(Path.of("build/uilens/looks"))
        for (look in ManagerLook.entries) {
            for (dark in listOf(false, true)) {
                val host = StoryHostState(UILensRegistry)
                val state = ManagerState(UILensRegistry.index())
                val scene =
                    ImageComposeScene((WIDTH * SCALE).toInt(), (HEIGHT * SCALE).toInt(), Density(SCALE)) {
                        Manager(state, host, dark = dark, look = look)
                    }
                val name = "${look.name.lowercase()}-${if (dark) "dark" else "light"}"
                fun shoot(suffix: String) {
                    // The first frames compose the story and the panels it brings.
                    repeat(3) { scene.render() }
                    val png = checkNotNull(scene.render().encodeToData(EncodedImageFormat.PNG)).bytes
                    Files.write(shots.resolve("$name-$suffix.png"), png)
                }
                shoot("1-default")
                checkNotNull(host.instance(StoryId("design-system/button--default"))).args.set("enabled", false)
                shoot("2-changed")
                scene.close()
            }
        }
    }
}
