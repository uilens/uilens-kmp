package io.github.uilens.kmp.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.github.uilens.kmp.manager.Manager
import io.github.uilens.kmp.manager.ManagerState
import io.github.uilens.kmp.manager.ManagerStore
import io.github.uilens.kmp.runtime.StoryHostState
import io.github.uilens.kmp.runtime.StoryRegistry
import io.github.uilens.kmp.runtime.rememberStoryHostState
import java.nio.file.Path
import kotlin.system.exitProcess

/**
 * Opens the catalog on the stories of a project. Arguments: the name of the generated registry
 * and, to remember the selection between runs, the file to keep it in.
 *
 * With the system property `uilens.walk` set to `true` nobody has to be at the window: the
 * application shows every story in turn, says so, and exits, with 1 when a story was not drawn.
 */
public fun main(arguments: Array<String>) {
    if (arguments.size !in 1..2) {
        System.err.println("Usage: <registry object> [state file]")
        exitProcess(2)
    }
    val registry = loadRegistry(arguments[0])
    val store = arguments.getOrNull(1)?.let { FileStore(Path.of(it), ::warn) } ?: ManagerStore.None
    val walk = System.getProperty(WALK_PROPERTY) == "true"
    var complete = true
    // The exit is made below, where a walk that failed can give its own code.
    application(exitProcessOnExit = false) {
        Window(onCloseRequest = ::exitApplication, state = rememberWindowState(size = WindowSize), title = "UILens KMP") {
            val buttons = remember(window) { window.drawUnderTitleBar() }
            Catalog(registry, store, buttons) { state, host ->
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
 * @param onOpen runs next to the catalog once it is on show, with what the catalog is made of.
 */
@Composable
internal fun Catalog(
    registry: StoryRegistry,
    store: ManagerStore,
    windowButtons: Dp = 0.dp,
    onOpen: suspend (ManagerState, StoryHostState) -> Unit = { _, _ -> },
) {
    val host = rememberStoryHostState(registry)
    val state = remember(registry, store) { ManagerState(registry.index(), store, ::warn) }
    Manager(state, host, windowButtons = windowButtons)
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

private fun warn(message: String) {
    System.err.println("UILens KMP: $message")
}

// The size the design is drawn at.
private val WindowSize = DpSize(1320.dp, 860.dp)
private val WindowButtons = 20.dp
