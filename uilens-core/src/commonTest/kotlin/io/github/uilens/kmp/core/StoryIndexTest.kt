package io.github.uilens.kmp.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StoryIndexTest {
    private val meta = StoriesMeta(TitlePath.parse("Design System/Buttons/PrimaryButton"), tags = listOf("ds", "smoke"))

    // One arg of every type and every control kind.
    private val allArgs =
        listOf(
            ArgSpec("text", ArgType.Text),
            ArgSpec("enabled", ArgType.Boolean),
            ArgSpec("size", ArgType.Enum(listOf("Small", "Medium", "Large"))),
            ArgSpec("lines", ArgType.Integer),
            ArgSpec("elevation", ArgType.Decimal, Control.Range(min = 0.0, max = 24.0, step = 0.5)),
            ArgSpec("tint", ArgType.Color),
            ArgSpec("iconSide", ArgType.Alignment(AlignmentAxis.Horizontal)),
            ArgSpec("anchor", ArgType.Alignment(AlignmentAxis.Both)),
            ArgSpec("shape", ArgType.Other("androidx.compose.ui.graphics.Shape")),
            ArgSpec("label", ArgType.Text, Control.ReadOnly),
        )

    private val index =
        StoryIndex(
            listOf(
                StoryEntry(meta, "Default", args = allArgs),
                StoryEntry(meta, "Loading", state = StoryState.Loading),
                StoryEntry(meta, "Empty", state = StoryState.Empty),
                StoryEntry(meta, "Failed", state = StoryState.Error, tags = listOf("smoke", "slow")),
                StoryEntry(TitlePath.parse("Screens/Orders"), "Offline", state = StoryState.custom("offline")),
            ),
        )

    @Test
    fun roundTripsThroughJson() {
        assertEquals(index, StoryIndex.decode(index.encode()))
    }

    @Test
    fun writesIdsStatesAndKindsAsPlainStrings() {
        val text = index.encode()
        assertTrue("\"schemaVersion\": 1" in text, text)
        assertTrue("\"id\": \"design-system/buttons/primary-button--default\"" in text, text)
        assertTrue("\"state\": \"loading\"" in text, text)
        assertTrue("\"state\": \"offline\"" in text, text)
        for (kind in listOf("text", "boolean", "enum", "number", "range", "color", "alignment")) {
            assertTrue("\"type\": \"$kind\"" in text, "no control or type of kind $kind in $text")
        }
    }

    @Test
    fun mergesTheTagsOfTheFileAndTheStory() {
        assertEquals(listOf("ds", "smoke", "slow"), index.stories.single { it.name == "Failed" }.tags)
    }

    @Test
    fun marksOnlyAProjectsOwnStatesAsCustom() {
        assertFalse(StoryState.Loading.isCustom)
        assertTrue(StoryState.custom("offline").isCustom)
        assertEquals(StoryState.Error, StoryState.custom("error"))
        assertFailsWith<IllegalArgumentException> { StoryState.custom("Not A Slug") }
    }

    @Test
    fun rejectsAnUnknownSchemaVersion() {
        val newer = index.encode().replace("\"schemaVersion\": 1", "\"schemaVersion\": 2")
        assertEquals(2, assertFailsWith<UnsupportedSchemaVersionException> { StoryIndex.decode(newer) }.found)
    }

    @Test
    fun rejectsAnotherVersionEvenWhenTheRestDoesNotParse() {
        val other = """{"schemaVersion": 7, "stories": "moved elsewhere"}"""
        assertEquals(7, assertFailsWith<UnsupportedSchemaVersionException> { StoryIndex.decode(other) }.found)
    }

    @Test
    fun rejectsAMissingOrMistypedSchemaVersion() {
        assertEquals(null, assertFailsWith<UnsupportedSchemaVersionException> { StoryIndex.decode("""{"stories": []}""") }.found)
        assertFailsWith<UnsupportedSchemaVersionException> { StoryIndex.decode("""{"schemaVersion": "1", "stories": []}""") }
    }

    @Test
    fun rejectsTextThatIsNotAnIndex() {
        assertFailsWith<IllegalArgumentException> { StoryIndex.decode("[]") }
        assertFailsWith<IllegalArgumentException> { StoryIndex.decode("not json") }
        assertFailsWith<IllegalArgumentException> { StoryIndex.decode("""{"schemaVersion": 1}""") }
    }

    @Test
    fun rejectsAnIdThatDoesNotFollowFromTheTitleAndName() {
        val forged = index.encode().replace("primary-button--loading", "primary-button--default-2")
        assertFailsWith<IllegalArgumentException> { StoryIndex.decode(forged) }
    }

    @Test
    fun rejectsTwoStoriesWithOneId() {
        assertFailsWith<IllegalArgumentException> {
            StoryIndex(listOf(StoryEntry(meta, "Default"), StoryEntry(meta, "default")))
        }
    }

    @Test
    fun rejectsInfiniteRangeValuesThatCannotBeWrittenToJson() {
        assertFailsWith<IllegalArgumentException> { Control.Range(Double.NEGATIVE_INFINITY, 0.0, 1.0) }
        assertFailsWith<IllegalArgumentException> { Control.Range(0.0, Double.POSITIVE_INFINITY, 1.0) }
        assertFailsWith<IllegalArgumentException> { Control.Range(-Double.MAX_VALUE, Double.MAX_VALUE, Double.POSITIVE_INFINITY) }
    }

    @Test
    fun rejectsAControlThatCannotEditTheArgType() {
        assertFailsWith<IllegalArgumentException> { ArgSpec("text", ArgType.Text, Control.Switch) }
        assertFailsWith<IllegalArgumentException> { ArgSpec("shape", ArgType.Other("Shape"), Control.Text) }
        assertEquals(Control.ReadOnly, ArgSpec("shape", ArgType.Other("Shape")).control)
        assertFailsWith<IllegalArgumentException> { ArgSpec("size", ArgType.Enum(listOf("S")), Control.Range(0.0, 1.0, 0.1)) }
        assertFailsWith<IllegalArgumentException> { Control.Range(min = 1.0, max = 1.0, step = 0.1) }
        assertFailsWith<IllegalArgumentException> { Control.Range(min = 0.0, max = 1.0, step = 2.0) }
        assertFailsWith<IllegalArgumentException> { ArgType.Enum(listOf("A", "A")) }
    }

    @Test
    fun rejectsAStoryThatDeclaresAnArgTwice() {
        assertFailsWith<IllegalArgumentException> {
            StoryEntry(meta, "Default", args = listOf(ArgSpec("text", ArgType.Text), ArgSpec("text", ArgType.Boolean)))
        }
    }
}
