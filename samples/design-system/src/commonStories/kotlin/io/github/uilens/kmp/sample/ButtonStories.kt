package io.github.uilens.kmp.sample

import io.github.uilens.kmp.annotations.UILensStories
import io.github.uilens.kmp.core.StoryState
import io.github.uilens.kmp.runtime.Meta

@UILensStories(title = "Design System/Button", tags = ["component"])
object ButtonStories : Meta(decorators = listOf(Themed, Padded)) {
    val Default by story {
        val text by arg("Continue")
        val variant by arg(ButtonVariant.Primary)
        val enabled by arg(true)
        AcmeButton(text, onClick = action("onClick"), variant = variant, enabled = enabled)
    }

    val Loading by story(state = StoryState.Loading) {
        val text by arg("Saving")
        AcmeButton(text, onClick = action("onClick"), loading = true)
    }

    val Disabled by story(state = StoryState.custom("disabled")) {
        val variant by arg(ButtonVariant.Primary)
        AcmeButton("Continue", onClick = action("onClick"), variant = variant, enabled = false)
    }
}
