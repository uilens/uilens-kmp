package io.github.uilens.kmp.fixture

import io.github.uilens.kmp.annotations.StoryTest
import io.github.uilens.kmp.core.ArtifactRole
import io.github.uilens.kmp.core.DiffMetrics
import io.github.uilens.kmp.core.PixelBox
import io.github.uilens.kmp.core.TestArtifact
import io.github.uilens.kmp.core.TestArtifactsError
import org.junit.Assume
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.nio.file.Files
import java.nio.file.Path

/*
 * Tests the adapter's tests discover and run. None of them is run by Gradle's test task.
 */

/** A file the tests below leave a line in each time they run, for the adapter's tests to count. */
internal fun ran(name: String) {
    val log = System.getProperty("uilens.fixtureLog") ?: return
    Files.writeString(Path.of(log), "$name\n", java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND)
}

/** A JUnit 4 group of a passing, a failing and a skipped test, about one story. */
@StoryTest("kit/button--default")
class MixedTest {
    @org.junit.Test
    fun passes() {
        ran("MixedTest.passes")
    }

    /** Fails while the switch file exists, with the images of a screenshot check. */
    @org.junit.Test
    fun fails() {
        ran("MixedTest.fails")
        val switch = System.getProperty("uilens.fixtureFail") ?: return
        if (Files.exists(Path.of(switch))) {
            throw TestArtifactsError(
                "The screenshot differs in 12 pixels",
                listOf(
                    TestArtifact(ArtifactRole.Expected, "/goldens/expected.png"),
                    TestArtifact(ArtifactRole.Actual, "/out/actual.png"),
                    TestArtifact(ArtifactRole.Diff, "/out/diff.png"),
                ),
                FixtureMetrics,
            )
        }
    }

    @org.junit.Test
    fun skipped() {
        ran("MixedTest.skipped")
        Assume.assumeTrue("Needs goldens for this system", false)
    }
}

/** A JUnit 4 test with the same method name as one in [MixedTest]. */
class OtherTest {
    @org.junit.Test
    @StoryTest("kit/card--default")
    fun passes() {
        ran("OtherTest.passes")
    }
}

/** A parameterised JUnit 4 test: one test per parameter, each with an id of its own. */
@RunWith(Parameterized::class)
class SquaresTest(
    private val number: Int,
) {
    @org.junit.Test
    fun square() {
        ran("SquaresTest.square[$number]")
        check(number * number >= number)
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun numbers(): List<Int> = (1..PARAMETERS).toList()
    }
}

/** A parameterised JUnit Jupiter test, which the same probe runs through another engine. */
class JupiterTest {
    @ParameterizedTest
    @ValueSource(strings = ["a", "b"])
    fun letters(letter: String) {
        ran("JupiterTest.letters[$letter]")
    }
}

/** Runs until it is cancelled, while the switch file exists. */
class HangsTest {
    @org.junit.Test
    fun hangs() {
        ran("HangsTest.hangs")
        val switch = System.getProperty("uilens.fixtureHang") ?: return
        while (Files.exists(Path.of(switch))) Thread.sleep(HANG_STEP)
    }
}

private const val HANG_STEP = 50L
private const val PARAMETERS = 3

private val FixtureMetrics = DiffMetrics(12, 800, PixelBox(4, 2, 10, 4))
