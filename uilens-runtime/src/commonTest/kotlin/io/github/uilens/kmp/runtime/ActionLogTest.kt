package io.github.uilens.kmp.runtime

import io.github.uilens.kmp.core.StoryId
import kotlin.test.Test
import kotlin.test.assertEquals

private val Button = StoryId("kit/button--default")
private val Inbox = StoryId("kit/screens/inbox--default")

class ActionLogTest {
    @Test
    fun clearingAStoryDropsItsCallsAndKeepsTheOthersAndTheNumbering() {
        val log = ActionLog()
        log.record(Button, ActionCall("onClick"))
        log.record(Inbox, ActionCall("onOpen", listOf(7)))
        log.record(Button, ActionCall("onClick"))

        log.clear(Button)

        // Copied: off the JVM a snapshot list is not equal to a plain list of the same elements.
        assertEquals(listOf(LoggedAction(2, Inbox, ActionCall("onOpen", listOf(7)))), log.entries.toList())
        log.record(Button, ActionCall("onClick"))
        assertEquals(listOf(2L, 4L), log.entries.map { it.sequence })
    }
}
