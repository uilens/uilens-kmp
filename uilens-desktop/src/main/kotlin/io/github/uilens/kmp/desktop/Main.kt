package io.github.uilens.kmp.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.github.uilens.kmp.manager.Manager
import io.github.uilens.kmp.manager.ManagerLook
import io.github.uilens.kmp.manager.ManagerState
import io.github.uilens.kmp.manager.ManagerStore
import io.github.uilens.kmp.manager.TestAdapter
import io.github.uilens.kmp.runtime.StoryHostState
import io.github.uilens.kmp.runtime.StoryRegistry
import io.github.uilens.kmp.runtime.rememberStoryHostState
import kotlinx.serialization.SerializationException
import org.jetbrains.skia.Image
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import kotlin.system.exitProcess

/**
 * Opens the catalog on the stories of a project. Arguments: the name of the generated registry,
 * to remember the selection between runs the file to keep it in, and for the Tests panel the
 * file the Gradle plugin writes with how to run the project's tests.
 *
 * With the system property `uilens.walk` set to `true` nobody has to be at the window: the
 * application shows every story in turn, says so, and exits, with 1 when a story was not drawn.
 */
public fun main(arguments: Array<String>) {
    if (arguments.size !in 1..MAX_ARGUMENTS) {
        System.err.println("Usage: <registry object> [state file] [test setup file]")
        exitProcess(2)
    }
    val registry = loadRegistry(arguments[0])
    val store = arguments.getOrNull(1)?.let { FileStore(Path.of(it), ::warn) } ?: ManagerStore.None
    val tests = arguments.getOrNull(2)?.let { testAdapter(Path.of(it)) }
    val walk = System.getProperty(WALK_PROPERTY) == "true"
    var complete = true
    // The exit is made below, where a walk that failed can give its own code.
    application(exitProcessOnExit = false) {
        Window(onCloseRequest = ::exitApplication, state = rememberWindowState(size = WindowSize), title = "UILens") {
            val buttons = remember(window) { window.drawUnderTitleBar() }
            Catalog(registry, store, buttons, tests) { state, host ->
                if (walk) {
                    complete = walk(state, host, report = ::println)
                    exitApplication()
                }
            }
        }
    }
    exitProcess(if (complete) 0 else 1)
}

/**
 * The manager on the stories of [registry], which run in this process: what the window of the
 * application shows.
 *
 * @param stateFile where the selection is kept between runs; null keeps nothing.
 */
@Composable
public fun Catalog(
    registry: StoryRegistry,
    stateFile: Path? = null,
) {
    Catalog(registry, remember(stateFile) { stateFile?.let { FileStore(it, ::warn) } ?: ManagerStore.None })
}

/**
 * @param windowButtons the room the window's own buttons take at the top of the catalog.
 * @param tests the project's tests for the Tests panel; none leaves the panel out.
 * @param onOpen runs next to the catalog once it is on show, with what the catalog is made of.
 */
@Composable
internal fun Catalog(
    registry: StoryRegistry,
    store: ManagerStore,
    windowButtons: Dp = 0.dp,
    tests: TestAdapter? = null,
    onOpen: suspend (ManagerState, StoryHostState) -> Unit = { _, _ -> },
) {
    val host = rememberStoryHostState(registry)
    val state = remember(registry, store) { ManagerState(registry.index(), store, ::warn) }
    val look = remember { systemLook(System.getProperty("os.name").orEmpty(), System.getProperty(LOOK_PROPERTY)) }
    Manager(state, host, windowButtons = windowButtons, tests = tests, loadImage = ::loadImage, look = look)
    LaunchedEffect(state, host) { onOpen(state, host) }
}

/**
 * On a Mac, has the window draw the catalog under its title bar, which keeps only its three
 * buttons: the design puts them at the top of the sidebar. Elsewhere the window keeps the title
 * bar the system gives it.
 *
 * @return the room the catalog has to leave for those buttons.
 */
private fun ComposeWindow.drawUnderTitleBar(): Dp {
    if (!System.getProperty("os.name").startsWith("Mac")) return 0.dp
    // Read by the JDK's own window on macOS; any other JDK ignores them.
    rootPane.putClientProperty("apple.awt.fullWindowContent", true)
    rootPane.putClientProperty("apple.awt.transparentTitleBar", true)
    rootPane.putClientProperty("apple.awt.windowTitleVisible", false)
    return WindowButtons
}

/**
 * The look of the system named [osName], or the one [chosen] names (`macos`, `windows`, `linux`
 * or `web`, as the system property `uilens.look` gives it) to see another look on this machine.
 */
internal fun systemLook(
    osName: String,
    chosen: String? = null,
): ManagerLook {
    chosen?.let { name -> ManagerLook.entries.firstOrNull { it.name.equals(name, ignoreCase = true) } }?.let { return it }
    return when {
        osName.startsWith("Mac") -> ManagerLook.MacOS
        osName.startsWith("Windows") -> ManagerLook.Windows
        else -> ManagerLook.Linux
    }
}

/** The adapter on the setup the plugin wrote; none, with a warning, when it cannot be read. */
private fun testAdapter(setup: Path): TestAdapter? =
    try {
        ProcessTestAdapter(TestSetup.read(setup))
    } catch (failure: IOException) {
        warn("no Tests panel: $setup cannot be read (${failure.message})")
        null
    } catch (failure: SerializationException) {
        warn("no Tests panel: $setup is not a test setup (${failure.message})")
        null
    }

/** An image a test left, for the Tests panel; null when it is gone or is not an image. */
internal fun loadImage(path: String): ImageBitmap? =
    try {
        Image.makeFromEncoded(Files.readAllBytes(Path.of(path))).toComposeImageBitmap()
    } catch (_: IOException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

private fun warn(message: String) {
    System.err.println("UILens KMP: $message")
}

// The size the design is drawn at.
private val WindowSize = DpSize(1320.dp, 860.dp)
private val WindowButtons = 20.dp
private const val MAX_ARGUMENTS = 3
private const val LOOK_PROPERTY = "uilens.look"
