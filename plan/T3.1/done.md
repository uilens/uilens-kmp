# T3.1. Done

A Tests tab next to Controls lists the project's tests as a tree and runs a test, a group, the tests of the story on show (`@StoryTest`) or all of them, with each status as a glyph and a word, the time, the failure and, for a screenshot check, the golden, actual and diff images. The tests run on their own engine: `ProcessTestAdapter` compiles them with the project's wrapper and starts the probe of `uilens-junit`, which runs the JUnit Platform Launcher in a child JVM on the project's test classpath and writes its events as JSON lines. A rerun selects exactly one unique id; Cancel goes through a cancellation token and then kills the JVM and its children. `checkStoryScreenshot` never records unless `uilens.record` is set. Only desktop JVM tests are run; JUnit 4 tests use the Vintage engine, which JUnit 6 deprecates.

PR: https://github.com/uilens/uilens-kmp/pull/18 (commit "T3.1: run the project's own tests from a Tests panel").

Checked:

- `TestsPanelTest` in `uilens-manager` (10 tests) on the scripted adapter, in both themes and from the keyboard.
- `ProcessTestAdapterTest` in `uilens-desktop` (9 tests) on real JUnit 4 and Jupiter fixture classes: parameterised and same-named tests, a rerun of one test or one invocation, a failed start, a failed build, a cancel that leaves no process.
- `LiveTestsPanelTest` (`-Puilens.liveSetup=…/samples/design-system/build/uilens/tests.json`), light and dark: the `TestsPanelDemo` group ends failed (screenshot diff shown as images), passed and skipped; the group folds and unfolds; with the cause removed, a rerun of only the failed test turns it passed and leaves the others as they were.
- `UILensRunTest`: `uilensRun` writes the test setup without running the tests first.
- `./gradlew build` and `./gradlew -p samples/design-system build uilensIndex uilensTestSetup`.
- Figma revision 2: the Tests panel running and a failed screenshot check with its diff, light and dark (`design/screens.md` 18, 19).
