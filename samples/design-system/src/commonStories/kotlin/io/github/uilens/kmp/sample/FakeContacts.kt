package io.github.uilens.kmp.sample

private val FirstNames = listOf("Ada", "Grace", "Alan", "Edsger", "Barbara", "Donald", "Margaret", "Dennis")
private val LastNames = listOf("Lovelace", "Hopper", "Turing", "Dijkstra", "Liskov", "Knuth", "Hamilton", "Ritchie")

/** The first [count] of a fixed series of contacts: the same call always gives the same people. */
internal fun fakeContacts(count: Int): List<Contact> =
    List(count.coerceAtLeast(0)) { index ->
        val first = FirstNames[index % FirstNames.size]
        // Shifted by one every time the first names start over, so that the pairs do not repeat at once.
        val last = LastNames[(index + index / FirstNames.size) % LastNames.size]
        Contact("$first $last", "${first.lowercase()}.${last.lowercase()}$index@example.com")
    }
