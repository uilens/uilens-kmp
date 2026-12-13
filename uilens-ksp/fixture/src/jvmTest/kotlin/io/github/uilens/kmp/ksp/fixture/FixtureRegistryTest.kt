package io.github.uilens.kmp.ksp.fixture

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.uilens.kmp.core.ArgSpec
import io.github.uilens.kmp.core.ArgType
import io.github.uilens.kmp.core.StoryEntry
import io.github.uilens.kmp.core.StoryIndex
import io.github.uilens.kmp.core.StoryState
import io.github.uilens.kmp.core.TitlePath
import io.github.uilens.kmp.runtime.StoryHost
import io.github.uilens.kmp.runtime.StoryHostState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

private val Button = TitlePath.parse("Fixture/Buttons/Primary Button")
private val Greeting = TitlePath.parse("Fixture/Screens/Say \"hi\" for $5")

class FixtureRegistryTest {
    @Test
    fun ignoredStoriesDoNotNeedACatalogId() {
        assertTrue(PrimaryButtonStories.stories.any { it.name == "---" })
        assertFalse(FixtureRegistry.stories.any { it.story.name == "---" })
    }

    @Test
    fun theGeneratedRegistryListsEveryStoryThatIsNotIgnored() {
        assertEquals(
            listOf(
                StoryEntry(Button, "Default", tags = listOf("ds", "smoke")),
                StoryEntry(Button, "Loading", tags = listOf("ds", "smoke", "slow"), state = StoryState.Loading),
                StoryEntry(Greeting, "Empty", state = StoryState.Empty),
            ),
            FixtureRegistry.index().stories,
        )
        assertSame(PrimaryButtonStories.Default, FixtureRegistry.stories.first().story)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun theIndexListsTheArgTypesOnceTheStoriesHaveComposed() =
        runComposeUiTest {
            val state = StoryHostState(FixtureRegistry)
            setContent { FixtureRegistry.stories.forEach { StoryHost(state, it.id) } }
            waitForIdle()

            val index = state.index()

            assertEquals(
                listOf(
                    StoryEntry(
                        Button,
                        "Default",
                        tags = listOf("ds", "smoke"),
                        args =
                            listOf(
                                ArgSpec("text", ArgType.Text),
                                ArgSpec("enabled", ArgType.Boolean),
                                ArgSpec("size", ArgType.Enum(listOf("Small", "Medium", "Large"))),
                            ),
                    ),
                    StoryEntry(Button, "Loading", tags = listOf("ds", "smoke", "slow"), state = StoryState.Loading),
                    StoryEntry(Greeting, "Empty", state = StoryState.Empty),
                ),
                index.stories,
            )
            assertEquals(index, StoryIndex.decode(index.encode()))
        }
}
