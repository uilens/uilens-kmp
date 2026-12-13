package io.github.uilens.kmp.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class StoryIdTest {
    private val title = TitlePath.parse("Design System/Buttons/PrimaryButton")

    @Test
    fun joinsTheTitlePathAndTheStoryName() {
        assertEquals("design-system/buttons/primary-button--default", StoryId.of(title, "Default").value)
    }

    @Test
    fun splitsCamelCaseNamesIntoWords() {
        assertEquals("design-system/buttons/primary-button--pressed-dark-large", StoryId.of(title, "PressedDarkLarge").value)
        assertEquals("font-scale13", slug("FontScale13"))
        assertEquals("v2-layout", slug("V2Layout"))
    }

    @Test
    fun doesNotDependOnHowTheTitleIsSpaced() {
        assertEquals(StoryId.of(title, "Default"), StoryId.of(TitlePath.parse(" Design System / Buttons / PrimaryButton "), "Default"))
        assertEquals(StoryId.of(title, "Default"), StoryId.of(TitlePath.parse("Design  System/Buttons/Primary button"), "default"))
    }

    @Test
    fun keepsLettersOfAnyAlphabet() {
        assertEquals("кнопки/основная--по-умолчанию", StoryId.of(TitlePath.parse("Кнопки/Основная"), "По умолчанию").value)
    }

    @Test
    fun keepsGroupsApartThatDifferOnlyInWhereTheySplit() {
        val nested = StoryId.of(TitlePath.parse("Forms/Text Field"), "Default")
        val flat = StoryId.of(TitlePath.parse("Forms Text/Field"), "Default")
        assertEquals("forms/text-field--default", nested.value)
        assertEquals("forms-text/field--default", flat.value)
    }

    @Test
    fun rejectsATitleWithAnEmptySegment() {
        assertFailsWith<IllegalArgumentException> { TitlePath.parse("Buttons//PrimaryButton") }
        assertFailsWith<IllegalArgumentException> { TitlePath.parse("") }
        assertFailsWith<IllegalArgumentException> { TitlePath(listOf("Buttons", " Padded ")) }
        assertFailsWith<IllegalArgumentException> { TitlePath(listOf("Buttons/Primary")) }
    }

    @Test
    fun rejectsANameWithNothingToBuildAnIdFrom() {
        assertFailsWith<IllegalArgumentException> { StoryId.of(title, "!!!") }
        assertFailsWith<IllegalArgumentException> { TitlePath.parse("Buttons/---") }
    }

    @Test
    fun splitsATitleIntoGroupsAndComponent() {
        assertEquals(listOf("Design System", "Buttons"), title.groups)
        assertEquals("PrimaryButton", title.component)
        assertEquals("Design System/Buttons/PrimaryButton", title.toString())
    }
}
