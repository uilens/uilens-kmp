package io.github.uilens.kmp.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A surface that groups related content under an optional title. It takes the space it is given,
 * so size it with [modifier].
 *
 * @param accent the colour of the stripe along the top edge.
 * @param contentAlignment where the content sits when the card is larger than it.
 */
@Composable
fun AcmeCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    titleAlignment: Alignment.Horizontal = Alignment.Start,
    accent: Color = AcmeTheme.colors.primary,
    shape: Shape = CardShape,
    elevation: Dp = 2.dp,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = AcmeTheme.colors
    Column(
        modifier
            .shadow(elevation, shape)
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.outline, shape),
    ) {
        Box(Modifier.fillMaxWidth().height(4.dp).background(accent))
        if (title != null) {
            BasicText(
                title,
                Modifier.align(titleAlignment).padding(start = 16.dp, top = 12.dp, end = 16.dp),
                AcmeTheme.typography.title.copy(color = colors.text),
            )
        }
        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment, content = content)
    }
}

private val CardShape = RoundedCornerShape(12.dp)
