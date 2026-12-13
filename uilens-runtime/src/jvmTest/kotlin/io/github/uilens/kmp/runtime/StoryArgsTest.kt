package io.github.uilens.kmp.runtime

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.uilens.kmp.core.AlignmentAxis
import io.github.uilens.kmp.core.ArgType
import io.github.uilens.kmp.core.Control
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

private enum class Size { Small, Medium, Large }

private class Shape(
    val corners: Int,
)

/** Written the way `research.md` §3.3 shows a stories object, with text standing in for a component. */
private object ButtonStories : Meta() {
    var defaultCompositions = 0
    var plainCompositions = 0

    val Default by story {
        val text by arg("Continue")
        val enabled by arg(true)
        val size by arg(Size.Medium)
        val lines by arg(1)
        val weight by arg(1.5f)
        val elevation by arg(4.0, control = Control.Range(min = 0.0, max = 24.0, step = 0.5))
        val tint by arg(Color.Red, control = Control.Color)
        val anchor by arg(Alignment.Center)
        val side by arg(Alignment.Start)
        val shape by arg(Shape(corners = 4))
        SideEffect { defaultCompositions++ }
        BasicText(
            "$text|$enabled|$size|$lines|$weight|$elevation|${tint == Color.Blue}|${anchor == Alignment.TopEnd}|" +
                "${side == Alignment.End}|${shape.corners}",
            Modifier.testTag("default").clickable(onClick = action("onClick")),
        )
    }

    val Plain by story {
        val text by arg("Plain")
        val onChange = action1<String>("onChange")
        SideEffect { plainCompositions++ }
        BasicText(text, Modifier.testTag("plain").clickable { onChange(text) })
    }
}

@OptIn(ExperimentalTestApi::class)
class StoryArgsTest {
    @Test
    fun rendersTheDefaultsAndDescribesTheArgs() =
        runComposeUiTest {
            val instance = StoryInstance(ButtonStories.Default)
            setContent { instance.Content() }

            onNodeWithTag("default").assertTextEquals("Continue|true|Medium|1|1.5|4.0|false|false|false|4")
            assertEquals(
                listOf("text", "enabled", "size", "lines", "weight", "elevation", "tint", "anchor", "side", "shape"),
                instance.args.all.map { it.spec.name },
            )
            assertEquals(
                listOf(
                    ArgType.Text to Control.Text,
                    ArgType.Boolean to Control.Switch,
                    ArgType.Enum(listOf("Small", "Medium", "Large")) to Control.Select,
                    ArgType.Integer to Control.Number,
                    ArgType.Decimal to Control.Number,
                    ArgType.Decimal to Control.Range(min = 0.0, max = 24.0, step = 0.5),
                    ArgType.Color to Control.Color,
                    ArgType.Alignment(AlignmentAxis.Both) to Control.Alignment,
                    ArgType.Alignment(AlignmentAxis.Horizontal) to Control.Alignment,
                    ArgType.Other("Shape") to Control.ReadOnly,
                ),
                instance.args.all.map { it.spec.type to it.spec.control },
            )
        }

    @Test
    fun aChangeFromOutsideOfEachKindOfArgShowsInTheStory() =
        runComposeUiTest {
            val instance = StoryInstance(ButtonStories.Default)
            setContent { instance.Content() }
            waitForIdle()

            instance.args.set("text", "Pay")
            instance.args.set("enabled", false)
            // A select control sends the entry's name; code may pass the entry itself.
            instance.args.set("size", "Large")
            instance.args.set("lines", 3)
            instance.args.set("weight", 2)
            instance.args.set("elevation", 8.5)
            instance.args.set("tint", Color.Blue)
            instance.args.set("anchor", Alignment.TopEnd)
            instance.args.set("side", Alignment.End)

            onNodeWithTag("default").assertTextEquals("Pay|false|Large|3|2.0|8.5|true|true|true|4")

            instance.args.set("size", Size.Small)
            // A slider sends doubles, also to a whole-number arg.
            instance.args.set("lines", 2.0)
            onNodeWithTag("default").assertTextEquals("Pay|false|Small|2|2.0|8.5|true|true|true|4")
        }

    @Test
    fun aValueOfTheWrongTypeIsRejectedAndTheStoryKeepsItsValue() =
        runComposeUiTest {
            val instance = StoryInstance(ButtonStories.Default)
            setContent { instance.Content() }
            waitForIdle()

            val rejected =
                mapOf(
                    "text" to 5,
                    "enabled" to "yes",
                    "size" to "Huge",
                    "lines" to 2.5,
                    "weight" to "heavy",
                    "elevation" to 25.0,
                    "tint" to "#ff0000",
                    "anchor" to Alignment.Start,
                    "side" to Alignment.Center,
                    "shape" to Shape(corners = 8),
                    "missing" to 1,
                )
            for ((name, value) in rejected) {
                val error = assertFailsWith<ArgRejectedException>("$name = $value") { instance.args.set(name, value) }
                assertEquals(name, error.arg)
                assertTrue(error.reason.isNotBlank())
            }

            assertEquals(
                "\"Huge\" is not one of Small, Medium, Large",
                runCatching {
                    instance.args.set("size", "Huge")
                }.exceptionOrNull()?.let { (it as ArgRejectedException).reason },
            )
            onNodeWithTag("default").assertTextEquals("Continue|true|Medium|1|1.5|4.0|false|false|false|4")
        }

    @Test
    fun resetPutsArgsBackToTheirDefaults() =
        runComposeUiTest {
            val instance = StoryInstance(ButtonStories.Default)
            setContent { instance.Content() }
            waitForIdle()

            instance.args.set("text", "Pay")
            instance.args.set("lines", 3)
            assertEquals(false, instance.args["text"]?.isDefault)

            instance.args.reset("text")
            onNodeWithTag("default").assertTextEquals("Continue|true|Medium|3|1.5|4.0|false|false|false|4")

            instance.args.resetAll()
            onNodeWithTag("default").assertTextEquals("Continue|true|Medium|1|1.5|4.0|false|false|false|4")
            assertTrue(instance.args.all.all { it.isDefault })
        }

    @Test
    fun changingAnArgRecomposesOnlyThatStory() =
        runComposeUiTest {
            val default = StoryInstance(ButtonStories.Default)
            val plain = StoryInstance(ButtonStories.Plain)
            setContent {
                Column {
                    default.Content()
                    plain.Content()
                }
            }
            waitForIdle()
            val defaultBefore = ButtonStories.defaultCompositions
            val plainBefore = ButtonStories.plainCompositions

            default.args.set("text", "Pay")
            waitForIdle()

            assertEquals(defaultBefore + 1, ButtonStories.defaultCompositions)
            assertEquals(plainBefore, ButtonStories.plainCompositions)
        }

    @Test
    fun twoInstancesOfOneStoryKeepTheirOwnValues() =
        runComposeUiTest {
            val first = StoryInstance(ButtonStories.Plain)
            val second = StoryInstance(ButtonStories.Plain)
            setContent { first.Content() }
            waitForIdle()

            first.args.set("text", "Changed")

            onNodeWithTag("plain").assertTextEquals("Changed")
            assertEquals(emptyList(), second.args.all)
        }

    @Test
    fun actionsReportTheirCalls() =
        runComposeUiTest {
            val calls = mutableListOf<ActionCall>()
            val default = StoryInstance(ButtonStories.Default) { calls += it }
            val plain = StoryInstance(ButtonStories.Plain) { calls += it }
            setContent {
                Column {
                    default.Content()
                    plain.Content()
                }
            }

            onNodeWithTag("default").performClick()
            onNodeWithTag("plain").performClick()
            onNodeWithTag("default").performClick()

            assertEquals(
                listOf(ActionCall("onClick"), ActionCall("onChange", listOf("Plain")), ActionCall("onClick")),
                calls,
            )
        }
}
