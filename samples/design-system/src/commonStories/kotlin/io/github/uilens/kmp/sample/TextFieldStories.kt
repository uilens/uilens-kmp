package io.github.uilens.kmp.sample

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.uilens.kmp.annotations.UILensStories
import io.github.uilens.kmp.core.StoryState
import io.github.uilens.kmp.runtime.Meta
import kotlinx.coroutines.flow.drop

@UILensStories(title = "Design System/Text Field", tags = ["component", "input"])
object TextFieldStories : Meta(decorators = listOf(Themed, Padded)) {
    val Default by story {
        val label by arg("Name")
        val placeholder by arg("Ada Lovelace")
        val enabled by arg(true)
        val maxLength by arg(40)
        val state = rememberTextFieldState()
        val typed = action1<String>("onType")
        // The field has no callback: what is typed into it on the canvas is read from its state.
        LaunchedEffect(state) {
            snapshotFlow { state.text.toString() }.drop(1).collect { typed(it) }
        }
        AcmeTextField(state, FieldWidth, label, placeholder, enabled = enabled, maxLength = maxLength)
    }

    val Error by story(state = StoryState.Error) {
        val value by arg("ada@")
        val error by arg("Enter a complete email address")
        AcmeTextField(remember(value) { TextFieldState(value) }, FieldWidth, label = "Email", error = error)
    }

    val Empty by story(state = StoryState.Empty) {
        val placeholder by arg("name@example.com")
        AcmeTextField(rememberTextFieldState(), FieldWidth, label = "Email", placeholder = placeholder)
    }
}

private val FieldWidth = Modifier.width(280.dp)
