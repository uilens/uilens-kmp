package io.github.uilens.kmp.sample

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.uilens.kmp.annotations.UILensStories
import io.github.uilens.kmp.core.Control
import io.github.uilens.kmp.runtime.Meta

@UILensStories(title = "Design System/Card", tags = ["component", "layout"])
object CardStories : Meta(decorators = listOf(Themed, Padded)) {
    val Default by story {
        val title by arg("Storage")
        val accent by arg(Color(0xFF3355FF))
        val elevation by arg(2f, Control.Range(min = 0.0, max = 16.0, step = 1.0))
        AcmeCard(CardSize, title, accent = accent, elevation = elevation.dp) {
            BasicText("12.4 GB of 50 GB used", style = AcmeTheme.typography.body.copy(color = AcmeTheme.colors.text))
        }
    }

    val Layout by story(tags = listOf("alignment")) {
        val titleAlignment by arg(Alignment.CenterHorizontally)
        val contentAlignment by arg(Alignment.Center)
        val rowAlignment by arg(Alignment.Bottom)
        // No control edits a shape: the panel lists the arg and the story keeps this value.
        val shape by arg(CutCornerShape(12.dp))
        AcmeCard(CardSize, "Layout", titleAlignment, shape = shape, contentAlignment = contentAlignment) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = rowAlignment) {
                BasicText("Tall", style = AcmeTheme.typography.title.copy(color = AcmeTheme.colors.text))
                BasicText("short", style = AcmeTheme.typography.label.copy(color = AcmeTheme.colors.muted))
            }
        }
    }
}

private val CardSize = Modifier.size(width = 320.dp, height = 180.dp)
