# T1.11. Done

PR: https://github.com/uilens/uilens-kmp/pull/13

## What was done

- `uilensRun` starts the catalog under Compose Hot Reload. It is now a task that picks one of two runs when the build is planned:
  - `uilensRunHot`, a `ComposeHotRun` of the hot reload plugin on the stories compilation, in auto reload mode: a saved file is recompiled and shown;
  - `uilensRunPlain`, the run there was.
- The plain run is picked, and says why before it starts, when the Compose Hot Reload plugin is not applied to the project, when its classes cannot be reached from the UILens KMP plugin, and when no JetBrains Runtime is found. The warning names the two properties that give one. `-Puilens.hotReload=false` picks the plain run without a word. The plugin's own `compose.reload.build.continuous=false` keeps hot reload and turns the auto mode off.
- `RenderTelemetry` in `uilens-runtime`, on `StoryHostState.telemetry`: a sample is the time from the first change of an arg not yet shown to the end of the host's next drawing of that story, with the story and the arg. `ArgsState` reports each change, `StoryHost` reports each drawing. A story that is not on show is not timed. The last 200 samples are kept; `medianTime()` gives the median of any of them.
- The manager has a status line at its foot: the last time and the median for the story on show, and "over the 100 ms budget", in the error colour, when either is over it.
- `RenderTimeTest` in the sample opens the catalog on the sample's stories, changes every arg that can be edited 15 times, checks that every change gave a sample, and fails when the median for a kind of control is over 100 ms.
- The sample has a `gradlew` and a `gradlew.bat` that run the repository's wrapper there.

## Where this differs from the task

- The task has this subtask close T1. The creator added T1.12 (end-to-end tests) while this one was in work, so T1 stays open and its closing report moves there.
- The measurement ends when the story's drawing commands for the frame are made, not when the pixels are on the screen: what the platform does with them afterwards, on its render thread or the GPU, is not in it.
- Hot reload needs two things the task does not name, and both come from Compose Hot Reload 1.3.0 itself: a JetBrains Runtime to run the application on, and `./gradlew` in the root of the build, which it starts to recompile. Without the first `uilensRun` falls back. Without the second the application starts under hot reload and its log says that Gradle could not be started; `uilensRun` does not check for the wrapper.
- The sample does not turn on `compose.reload.jbr.autoProvisioningEnabled`: it would download a runtime of about 150 MB on the first `uilensRun`, through a flag the plugin marks experimental and without a checksum. On a machine with no JetBrains Runtime the sample opens without hot reload and says how to get it.
- The JetBrains Runtime is not pinned in `mise.toml`: only hot reload needs it.
- A reset of all args at once is one sample with no arg name.

## How it was checked

- `./gradlew build` on macOS: every target compiles with warnings as errors, ktlint and detekt pass, the tests pass on the JVM, in the browser (wasmJs) and on the iOS simulator.
- `UILensRunTest`, four builds with Gradle TestKit: with a JetBrains Runtime the build plans `uilensRunHot` and the hot reload tasks of the stories, and no plain run; with none it runs plain and warns, the second time from the configuration cache; `uilens.hotReload=false` runs plain and says nothing; a project without the Compose plugin runs plain and says the hot reload plugin is not applied. The plain runs start a program that prints its argument in place of the catalog, and the runtime of the first test is a directory that only reads as one: no test opens a window.
- `RenderTelemetryTest` on a clock the test moves: one sample per drawing, timed from the first change; no sample without a change, for a story that is not on show, or for a change the host never drew; a story shown twice; each story on its own; the capacity; the median.
- `StoryHostTest`: a changed arg is timed until the host has drawn again, also for a story that draws into a layer of its own, and a hidden story is not timed.
- `RenderStatusTest` and `StatusTest`: the text of the status line, the mark over the budget, the rounding, and the line following the story on show in the manager.
- `RenderTimeTest` on this machine, medians by control: text 1.0 ms, switch 1.4 ms, select 1.5 ms, number 0.8 ms, range 1.1 ms, colour 0.6 ms, alignment 0.7 ms. With a story made to sleep 120 ms the test failed with the two kinds of control that story has, as it should.
- The same changes in a real window, once, with a probe that is not in the repository: medians from 1.2 to 2.2 ms, the slowest single change 25.5 ms.
- Hot reload by hand on the sample, with the JetBrains Runtime 25.0.2 this machine had: `./gradlew uilensRun -Pcompose.reload.jbr.binary=…` in `samples/design-system`, then the default text of a button story changed in its file. The running process composed the story with the new text about five seconds later; a line added to the button component was picked up the same way in about nine. The window itself was not looked at: the evidence is a line the story printed, with the same process id before and after.
- The first try of that run was through `./gradlew -p samples/design-system` with no wrapper in the sample: the application started and Compose Hot Reload logged that it could not run `./gradlew`. That is what the sample's `gradlew` is for. `gradlew.bat` was not run: there is no Windows machine here.
- `./gradlew -p samples/design-system build uilensIndex` passes.

## What was reused

- Looked in the project and in `packages/` first: nothing there reloads code or times a frame.
- Hot reload is Compose Hot Reload, not code of UILens KMP: the plugin registers one task of its public type `ComposeHotRun`, as its README shows for a custom run. The Compose Multiplatform plugin 1.13.0 already applies it to the project, so the only new dependency is `hot-reload-gradle-plugin` 1.3.0, compile only, for that type. It is the version the Compose plugin brings.
- The warning repeats what the runtime lookup of Compose Hot Reload reports; the UILens KMP plugin does not look for a runtime itself.
- The telemetry keeps its samples the way `ActionLog` keeps calls, and the clock is `kotlin.time.TimeSource`, with `TestTimeSource` in tests.
- The status line is built from the manager's `Label` and theme. `Control.kind` of the sample's tests is shared by the new test.
- The TestKit fixture of `UILensPluginTest` moved to a base class, `FixtureTest`, which both test classes use.

## Sources

Read on 2026-12-02.

- Compose Hot Reload 1.3.0 is the latest release: https://repo1.maven.org/maven2/org/jetbrains/compose/hot-reload/hot-reload-gradle-plugin/maven-metadata.xml
- The Compose Gradle plugin 1.13.0 depends on it: https://repo1.maven.org/maven2/org/jetbrains/compose/compose-gradle-plugin/1.13.0/compose-gradle-plugin-1.13.0.pom
- `ComposeHotRun`, the custom run task, the JetBrains Runtime lookup and its properties, and the recompiler that starts `./gradlew`: https://github.com/JetBrains/compose-hot-reload at tag `v1.3.0` (`README.md`, `properties.yaml`, `hot-reload-gradle-plugin`, `hot-reload-gradle-core`, `hot-reload-devtools/…/GradleRecompiler.kt`)
