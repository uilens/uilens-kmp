package io.github.uilens.kmp.desktop

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.use
import io.github.uilens.kmp.core.StoryIndex
import io.github.uilens.kmp.runtime.StoryFailure
import io.github.uilens.kmp.runtime.StoryHost
import io.github.uilens.kmp.runtime.StoryHostState
import io.github.uilens.kmp.runtime.StoryRegistry

/** The index of a registry, and the stories that could not be composed for it. */
public class ComposedIndex(
    public val index: StoryIndex,
    public val failures: List<StoryFailure>,
)

/**
 * Composes every story of [registry] once, off screen, and returns the index with the arg types.
 *
 * A story declares its args while it composes, so they are not known before. A story that throws
 * is still listed, with the args it declared before it failed.
 */
public fun composeIndex(registry: StoryRegistry): ComposedIndex {
    val state = StoryHostState(registry)
    val failures = mutableListOf<StoryFailure>()
    for (story in registry.stories) {
        // One scene per story: stories are laid out and drawn too, and one must not take the
        // space, or the failure, of another.
        ImageComposeScene(SCENE_WIDTH, SCENE_HEIGHT) {
            StoryHost(state, story.id, failed = { failures += it })
        }.use { it.render() }
    }
    return ComposedIndex(state.index(), failures.distinctBy { it.story })
}

private const val SCENE_WIDTH = 1280
private const val SCENE_HEIGHT = 800
