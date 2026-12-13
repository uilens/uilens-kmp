package io.github.uilens.kmp.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

data class Contact(
    val name: String,
    val email: String,
)

/** What the contacts screen has to show. */
sealed interface ContactsState {
    data object Loading : ContactsState

    /** @param offline the contacts are a saved copy: the server could not be reached. */
    data class Loaded(
        val contacts: List<Contact>,
        val offline: Boolean = false,
    ) : ContactsState

    data class Failed(
        val message: String,
    ) : ContactsState
}

@Composable
fun ContactsScreen(
    state: ContactsState,
    onRetry: () -> Unit,
    onOpen: (Contact) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AcmeTheme.colors
    Column(modifier.fillMaxSize().background(colors.background)) {
        BasicText("Contacts", Modifier.padding(16.dp), AcmeTheme.typography.title.copy(color = colors.text))
        when (state) {
            ContactsState.Loading -> {
                Message { Spinner(colors.primary, size = 32.dp) }
            }

            is ContactsState.Failed -> {
                Message {
                    BasicText(state.message, style = AcmeTheme.typography.body.copy(color = colors.error))
                    AcmeButton("Try again", onRetry)
                }
            }

            is ContactsState.Loaded -> {
                if (state.offline) OfflineBanner()
                if (state.contacts.isEmpty()) {
                    Message { BasicText("No contacts yet", style = AcmeTheme.typography.body.copy(color = colors.muted)) }
                } else {
                    Contacts(state.contacts, onOpen)
                }
            }
        }
    }
}

@Composable
private fun Contacts(
    contacts: List<Contact>,
    onOpen: (Contact) -> Unit,
) {
    val colors = AcmeTheme.colors
    LazyColumn(Modifier.fillMaxSize()) {
        items(contacts, key = { it.email }) { contact ->
            Column(Modifier.fillMaxWidth().clickable { onOpen(contact) }.padding(horizontal = 16.dp, vertical = 10.dp)) {
                BasicText(contact.name, style = AcmeTheme.typography.body.copy(color = colors.text))
                BasicText(contact.email, style = AcmeTheme.typography.label.copy(color = colors.muted))
            }
        }
    }
}

@Composable
private fun OfflineBanner() {
    val colors = AcmeTheme.colors
    BasicText(
        "Offline. Showing saved contacts.",
        Modifier.fillMaxWidth().background(colors.outline).padding(horizontal = 16.dp, vertical = 8.dp),
        AcmeTheme.typography.label.copy(color = colors.text),
    )
}

/** What the screen shows in place of the list, in the middle of the space the list would take. */
@Composable
private fun Message(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            content()
        }
    }
}
