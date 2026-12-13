# T1.12. Done

PR: https://github.com/uilens/uilens-kmp/pull/14

## What was done

Three end-to-end tests, each one level further out than the last.

- **The catalog on the sample.** `EndToEndTest` in `samples/design-system` opens `Catalog`, the composable the window of `uilensRun` shows, on the sample's generated registry, and uses it as a user would: finds a story by search and by tag and picks it; changes a text, a switch, a select, a number, a colour, a range and an alignment and sees the story change; clicks in a story and reads the call in the actions panel; sets the background, the grid, the zoom and the position; reads the render time in the status line; closes the catalog and finds the selection and the background kept by the next run. It renders off screen.
- **The whole chain from Gradle.** `EndToEndTest` in `uilens-gradle-plugin` writes a fresh project that names its plugins with versions, as a user's `build.gradle.kts` does, and gets the UILens KMP plugin from a repository. `build uilensIndex uilensRun` runs on it: the index has the project's stories, and `uilensRun` starts the real application in a process of its own, which opens its window, shows every story, reports each one drawn and exits. The test reads those lines and the state file the application left.
- **Hot reload.** The same project under `uilensRun` with a JetBrains Runtime. The test waits for the story to be composed, rewrites the story's file and waits for the running application to compose what the file says now. The evidence is a line the story prints with its process id: the same process before and after.

What the tests needed from the code:

- `uilens-desktop`: `Catalog(registry, stateFile)` is public. With the system property `uilens.walk=true` the application shows every story in turn, waits until the telemetry has timed a drawing of it, prints `UILens KMP: <story> drawn in <time>` and `UILens KMP: walked N stories, M not drawn`, and exits, with code 1 when a story was not drawn in 10 seconds.
- The plugin and its marker are published to `build/test-repo` before the plugin's tests, next to the modules that were there already.
- CI: the Linux build runs under `xvfb-run -a`, and `UILENS_JBR` names the JetBrains Runtime that `mise.toml` now pins (`jetbrains-25`).

## Where this differs from the task

- T1 does not close here. After this task was written the creator added T1.13, the catalog as designed, to T1; the report that closes T1 is written there.
- The walk is a switch in the desktop application that nothing but a test turns on. The plugin has no task or property for it: the test's project sets the system property on the run task itself. A check of this kind for users is the `uilensCheck` idea in `ideas.md`.
- A display is now needed to build: the walk test opens a real window and fails without one. It is not skipped, in CI or on a developer's machine.
- The hot reload test is skipped on a developer's machine that has no JetBrains Runtime named in `uilens.jbr` or `UILENS_JBR`. Where `CI` is set, a missing runtime fails it.
- Hot reload is checked for a change in a story's body. A renamed story is a different matter, tried once with the same test: the generated registry is reloaded, the catalog still holds the story it had, and the composition fails with a `NoSuchMethodError`, which Compose Hot Reload shows in the window. That is how T1.11 left it. It is not fixed here; `ideas.md` has it.
- The hot reload test proves the change by what the story prints, not by the window's pixels.
- `CatalogTest` of the sample is gone: its one check, a click listed in the actions panel, is a test of `EndToEndTest` now.
- T1.11 left the JetBrains Runtime out of `mise.toml`. It is pinned there now, second after the JDK that runs Gradle, because CI has to run the hot reload test.
- Compose Hot Reload compiles the edit with its own Gradle build, started through `./gradlew` of the project, in the usual Gradle user home and not in TestKit's. The test's project has a `gradlew` that runs the repository's wrapper.

## How it was checked

- `./gradlew build -Puilens.jbr=<JetBrains Runtime 25.0.2>` on macOS: every target compiles with warnings as errors, ktlint and detekt pass, all tests pass. The two tests of the plugin's `EndToEndTest` take about 13 seconds each on this machine once the fixture's dependencies are downloaded.
- `./gradlew -p samples/design-system build uilensIndex`: `EndToEndTest` 8 tests, `RenderTimeTest` 1, `StoriesTest` 4.
- `DesktopTest`: the walk reports every story of a registry and succeeds; with an index that names a story the registry does not have it reports that story as not drawn and fails.
- Broken on purpose, then restored:
  - the plain run without the state file argument: the Gradle test failed, no `manager.json`;
  - the sidebar filter matching every story: the sample's test failed on the search;
  - the hot reload test with the tools of Compose Hot Reload switched off (`compose.reload.devToolsEnabled=false`), which is what recompiles an edit: no reload, the test failed after its five minutes. The test runs them headless instead.
- Not checked on this machine: the Linux build under `xvfb-run`, and the JetBrains Runtime that mise installs. CI is where both run first.

## What was reused

- Looked in the project and in `packages/` first: no other project of the workspace has end-to-end tests of a Gradle plugin or of a Compose window to share.
- The Gradle tests extend `FixtureTest`, the TestKit fixture of the plugin's other tests, which learned to take the plugin from the test repository instead of the test's classpath. The repository itself is the one `UILensPluginTest` already used.
- The walk waits on `RenderTelemetry` from T1.11: a story is drawn when the telemetry has a sample for it. There is no second way to know that a story was shown.
- The sample's test finds its way by the test tags the manager already had for its own tests, and uses `runComposeUiTest` as they do.
- No new dependency. Xvfb comes with the runner image; the JetBrains Runtime comes through mise.

## Sources

Read on 2026-12-02.

- Xvfb 2:21.1.22-1ubuntu1.3 is in the `ubuntu-26.04` runner image (version 20261122.9.1): https://github.com/actions/runner-images/blob/main/images/ubuntu/Ubuntu2604-Readme.md
- The properties of Compose Hot Reload (`compose.reload.jbr.binary`, `devToolsEnabled`, `devToolsHeadless`, `logStdout`) and the recompiler that starts `./gradlew`: https://github.com/JetBrains/compose-hot-reload at tag `v1.3.0` (`properties.yaml`, `hot-reload-devtools/…/GradleRecompiler.kt`)
- `jetbrains-25` resolves to 25.0.5.1-b635.102: `mise ls-remote java`, mise 2026.9.11
