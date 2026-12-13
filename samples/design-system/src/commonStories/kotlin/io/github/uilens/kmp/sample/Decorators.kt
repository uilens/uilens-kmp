package io.github.uilens.kmp.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.uilens.kmp.runtime.Decorator

/** Every Acme component reads the theme, so every story is shown inside it. */
internal val InTheme = Decorator { content -> AcmeTheme(content = content) }

/** The theme, and behind the component the background a screen of the application gives it. */
internal val Themed =
    Decorator { content ->
        InTheme.Decorate {
            Box(Modifier.background(AcmeTheme.colors.background)) { content() }
        }
    }

/** Room around a component that would otherwise touch the edges of the canvas. */
internal val Padded =
    Decorator { content ->
        Box(Modifier.padding(24.dp)) { content() }
    }
