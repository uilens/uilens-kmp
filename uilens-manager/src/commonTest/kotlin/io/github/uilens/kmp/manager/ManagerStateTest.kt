package io.github.uilens.kmp.manager

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import io.github.uilens.kmp.core.StoryId
import io.github.uilens.kmp.core.StoryIndex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private class MemoryStore(
    var text: String? = null,
) : ManagerStore {
    override fun load(): String? = text

    override fun save(text: String) {
        this.text = text
    }
}

private val ButtonLoading = StoryId("kit/button--loading")
private val Inbox = StoryId("kit/screens/inbox--default")

class ManagerStateTest {
    @Test
    fun theFirstStoryIsShownWhenNothingWasPickedBefore() {
        val state = ManagerState(Index)

        assertEquals(StoryId("kit/button--default"), state.selected)
        assertEquals("story:kit/button--default", state.highlighted)
        assertNull(ManagerState(StoryIndex(emptyList())).selected)
    }

    @Test
    fun thePickTheFoldedGroupsAndTheTagsSurviveARestart() {
        val store = MemoryStore()
        val first = ManagerState(Index, store)
        first.select(Inbox)
        first.toggle(listOf("Kit", "Button"))
        first.toggleTag("screen")

        val second = ManagerState(Index, store)

        assertEquals(Inbox, second.selected)
        assertEquals(setOf(listOf("Kit", "Button")), second.collapsed)
        assertEquals(setOf("screen"), second.tags)
        assertEquals("", second.search.text.toString())
    }

    @Test
    fun whatTheProjectNoLongerHasIsDroppedFromTheSavedState() {
        val store = MemoryStore("""{"selected":"kit/gone--default","tags":["gone","mail"]}""")

        val state = ManagerState(Index, store)

        assertEquals(StoryId("kit/button--default"), state.selected)
        assertEquals(setOf("mail"), state.tags)
    }

    @Test
    fun aSavedStateThatCannotBeReadIsReportedAndIgnored() {
        val unknownBackground = """{"canvas":{"kit/button--default":{"background":"Plaid"}}}"""
        for (broken in listOf("not json", """{"selected":""}""", """{"collapsed":3}""", unknownBackground)) {
            val warnings = mutableListOf<String>()

            val state = ManagerState(Index, MemoryStore(broken), warnings::add)

            assertEquals(StoryId("kit/button--default"), state.selected, broken)
            assertEquals(1, warnings.size, broken)
        }
    }

    @Test
    fun aStateWrittenByANewerBuildStillReads() {
        val state = ManagerState(Index, MemoryStore("""{"selected":"kit/button--loading","later":{"zoom":2}}"""))

        assertEquals(ButtonLoading, state.selected)
    }

    @Test
    fun theCanvasSettingsOfEachStorySurviveARestart() {
        val store = MemoryStore()
        val first = ManagerState(Index, store)
        val dark = CanvasSettings(CanvasBackground.Dark, grid = true, gridStep = 16, position = CanvasPosition.Top, zoom = 150)
        first.canvas.change(Inbox, dark)
        first.canvas.change(ButtonLoading, CanvasSettings(CanvasBackground.Custom, custom = 0x80112233.toInt()))

        val second = ManagerState(Index, store)

        assertEquals(dark, second.canvas.of(Inbox))
        assertEquals(0x80112233.toInt(), second.canvas.of(ButtonLoading).custom)
        assertEquals(CanvasSettings(), second.canvas.of(StoryId("kit/button--default")))
    }

    @Test
    fun canvasSettingsPutBackToTheDefaultAreNotKept() {
        val store = MemoryStore()
        val state = ManagerState(Index, store)
        state.canvas.change(Inbox, CanvasSettings(zoom = 200))
        assertEquals(setOf(Inbox), state.canvas.kept.keys)

        state.canvas.change(Inbox, CanvasSettings())

        assertEquals(emptyMap(), state.canvas.kept)
        assertEquals(emptyMap(), ManagerState(Index, store).canvas.kept)
    }

    @Test
    fun savedCanvasSettingsTheToolbarDoesNotOfferGoBackToTheDefault() {
        val saved =
            """{"canvas":{"kit/gone--default":{"zoom":200},""" +
                """"kit/button--loading":{"background":"Dark","zoom":7,"gridStep":-3}}}"""

        val state = ManagerState(Index, MemoryStore(saved))

        assertEquals(mapOf(ButtonLoading to CanvasSettings(CanvasBackground.Dark)), state.canvas.kept)
    }

    @Test
    fun pickingAStoryUnfoldsTheGroupsAboveIt() {
        val state = ManagerState(Index)
        state.toggle(listOf("Kit"))
        state.toggle(listOf("Kit", "Screens"))

        state.select(Inbox)

        assertEquals(emptySet(), state.collapsed)
        state.select(StoryId("kit/missing--default"))
        assertEquals(Inbox, state.selected)
    }

    @Test
    fun theArrowsWalkTheRowsAndStopAtTheEnds() {
        val state = ManagerState(Index)

        state.move(-1)
        assertEquals("group:Kit/Button", state.highlighted)
        repeat(3) { state.move(-1) }
        assertEquals("group:Kit", state.highlighted)
        repeat(20) { state.move(1) }
        assertEquals("story:badge--default", state.highlighted)
    }

    @Test
    fun enterShowsTheHighlightedStoryAndFoldsTheHighlightedGroup() {
        val state = ManagerState(Index)

        state.move(1)
        state.activate()
        assertEquals(ButtonLoading, state.selected)

        state.move(-2)
        state.activate()
        assertEquals(setOf(listOf("Kit", "Button")), state.collapsed)
        assertEquals(ButtonLoading, state.selected)
    }

    @Test
    fun leftAndRightFoldAndUnfoldAndLeftOnAStoryGoesToItsComponent() {
        val state = ManagerState(Index)

        state.fold(open = false)
        assertEquals("group:Kit/Button", state.highlighted)
        state.fold(open = false)
        assertEquals(setOf(listOf("Kit", "Button")), state.collapsed)
        state.fold(open = false)
        assertEquals(setOf(listOf("Kit", "Button")), state.collapsed)
        state.fold(open = true)
        assertEquals(emptySet(), state.collapsed)
    }

    @Test
    fun enterAfterTypingTakesTheFirstMatch() {
        val state = ManagerState(Index)

        state.search.setTextAndPlaceCursorAtEnd("inbox")
        state.highlightFirstMatch()
        state.activate()
        assertEquals(Inbox, state.selected)

        // The highlight is on a row the new text takes away, and nothing has moved it since.
        state.search.setTextAndPlaceCursorAtEnd("badge")
        state.activate()
        assertEquals(StoryId("badge--default"), state.selected)

        state.search.setTextAndPlaceCursorAtEnd("no such story")
        state.move(1)
        state.activate()
        assertEquals(StoryId("badge--default"), state.selected)
    }
}
