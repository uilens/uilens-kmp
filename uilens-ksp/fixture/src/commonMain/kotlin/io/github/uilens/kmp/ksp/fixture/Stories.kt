package io.github.uilens.kmp.ksp.fixture

import androidx.compose.foundation.text.BasicText
import io.github.uilens.kmp.annotations.UILensIgnore
import io.github.uilens.kmp.annotations.UILensStories
import io.github.uilens.kmp.core.StoryState
import io.github.uilens.kmp.runtime.Meta

enum class Size { Small, Medium, Large }

@UILensStories(title = "Fixture/Buttons/Primary Button", tags = ["ds", "smoke"])
object PrimaryButtonStories : Meta() {
    val Default by story {
        val text by arg("Continue")
        val enabled by arg(true)
        val size by arg(Size.Medium)
        BasicText("$text $enabled $size")
    }

    val Loading by story(state = StoryState.Loading, tags = listOf("slow")) {
        BasicText("…")
    }

    @UILensIgnore
    @Suppress("ObjectPropertyNaming") // An ignored property needs no letters or digits for an id.
    val `---` by story {}

    @UILensIgnore
    val Draft by story {
        BasicText("not ready")
    }
}

object Screens {
    @UILensStories(title = "Fixture/Screens/Say \"hi\" for $5")
    internal object Greeting : Meta() {
        val Empty by story(state = StoryState.Empty) {}
    }
}

@UILensIgnore
object Scratch : Meta() {
    val Anything by story {}
}
