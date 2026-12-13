package io.github.uilens.kmp.sample

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.uilens.kmp.annotations.UILensStories
import io.github.uilens.kmp.core.Control
import io.github.uilens.kmp.runtime.Meta

/**
 * A story does not have to be one component: this one is a whole window of the application, with
 * its title bar and buttons. It is filed with the stories of the screen the window shows, and is
 * an object of its own because it takes the theme without the background the others stand on:
 * that would show behind the round corners of the window.
 */
@UILensStories(title = "Design System/Screens/Contacts", tags = ["screen"])
object ContactsWindowStories : Meta(decorators = listOf(InTheme)) {
    val Window by story {
        val count by arg(6, Control.Range(min = 1.0, max = MAX_CONTACTS, step = 1.0))
        AcmeWindow(
            title = "Acme Contacts",
            onClose = action("onClose"),
            onMinimise = action("onMinimise"),
            onZoom = action("onZoom"),
            Modifier.size(width = 400.dp, height = 480.dp),
        ) {
            ContactsScreen(ContactsState.Loaded(fakeContacts(count)), onRetry = action("onRetry"), onOpen = action1("onOpen"))
        }
    }
}
