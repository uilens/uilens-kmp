package io.github.uilens.kmp.sample

import io.github.uilens.kmp.annotations.UILensStories
import io.github.uilens.kmp.core.Control
import io.github.uilens.kmp.core.StoryState
import io.github.uilens.kmp.core.Viewport
import io.github.uilens.kmp.runtime.Meta

/** A whole screen: laid out on a phone of 390 × 844 dp at 3x, whatever the zoom of the catalog. */
@UILensStories(title = "Design System/Screens/Contacts", tags = ["screen"])
object ContactsScreenStories : Meta(decorators = listOf(Themed), viewport = Phone) {
    val Default by story {
        val count by arg(12, Control.Range(min = 1.0, max = MAX_CONTACTS, step = 1.0))
        ContactsScreen(ContactsState.Loaded(fakeContacts(count)), onRetry = action("onRetry"), onOpen = action1("onOpen"))
    }

    val Loading by story(state = StoryState.Loading) {
        ContactsScreen(ContactsState.Loading, onRetry = action("onRetry"), onOpen = action1("onOpen"))
    }

    val Empty by story(state = StoryState.Empty) {
        ContactsScreen(ContactsState.Loaded(emptyList()), onRetry = action("onRetry"), onOpen = action1("onOpen"))
    }

    val Error by story(state = StoryState.Error) {
        val message by arg("Could not reach the server")
        ContactsScreen(ContactsState.Failed(message), onRetry = action("onRetry"), onOpen = action1("onOpen"))
    }

    val Offline by story(state = StoryState.custom("offline")) {
        // Read-only: the saved copy is what it is, the panel shows how many contacts it has.
        val saved by arg(3, Control.ReadOnly)
        ContactsScreen(ContactsState.Loaded(fakeContacts(saved), offline = true), onRetry = action("onRetry"), onOpen = action1("onOpen"))
    }
}

internal const val MAX_CONTACTS = 200.0

/** A phone screen, as the contacts screen is designed for. */
internal val Phone = Viewport(width = 390, height = 844, density = 3f)
