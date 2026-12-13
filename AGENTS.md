# UILens KMP — instructions for agents

**What this is.** UILens KMP is a UI component explorer and testbed for Kotlin Multiplatform, in the spirit of Storybook (JS) and Widgetbook (Flutter). It shows components and whole pages in isolation from business logic, lets the user change their properties live, and runs pure UI tests against them, on desktop, web and mobile.

If an `AGENTS.md` or `CLAUDE.md` exists higher in the tree, follow it too; on conflict, ask the creator.

## Status

The Gradle build exists. `uilens-core` holds the story model and the index schema, and `uilens-runtime` the DSL that declares stories, the state of their args and the `StoryHost` that shows one; `uilens-ksp` finds the stories at build time and generates the registry, and the Gradle plugin `io.github.uilens.kmp` wires all of it into a project. `samples/design-system` is a small UI kit with stories that uses UILens KMP as a project would. The desktop app shows the catalog: a sidebar with the stories as a tree, search, a tag filter, the picked story on a canvas whose background, grid, position and zoom are set from a toolbar, a panel that edits the story's args while it runs, a panel that lists the actions the story reported, and a status line with the time a changed arg took to show. `uilensRun` starts it under Compose Hot Reload. The window is built as it is designed in Figma, in a light and a dark theme; `design/` describes the design. The next phase is in `plan/`. The repository is `uilens/uilens-kmp` on GitHub. The licence is Apache-2.0. `research.md` holds the report, and `research/` holds the notes behind it, each fact with its source.

The creator chose the stack: option A in `research.md` §5, where UILens KMP renders stories itself and agents stream their own render. Stories are discovered with KSP2 and a delegate DSL, without a Kotlin compiler plugin. Decisions and the questions still open are in `plan/README.md`. Anything else in `research.md` is a recommendation until the creator confirms it.

## Build

```sh
./gradlew build
```

It compiles, tests and lints every module for every target the host can build: jvm, wasmJs and android everywhere, iOS on macOS only. `mise install` provides the JDK. The Android SDK is found through `ANDROID_HOME`.

The end-to-end tests are part of the build:

- `EndToEndTest` in `uilens-gradle-plugin` builds a project that names the plugin as a user's project would, from `build/test-repo`, and runs `uilensRun` on it. The catalog opens its real window, so the build needs a display; CI runs it under `xvfb-run -a`. The system property `uilens.walk=true` makes the desktop app show every story in turn, print `UILens KMP: <story> drawn in <time>` for each, and exit, with code 1 when a story was not drawn. Only tests set it.
- Its hot reload test needs the home of a JetBrains Runtime in the Gradle property `uilens.jbr` or in `UILENS_JBR` (`mise where java@jetbrains-25`). Without it the test is skipped on a developer's machine and fails where `CI` is set.
- `EndToEndTest` in the sample opens the catalog the window shows on the sample's generated registry and uses it as a user would. It renders off screen.

The build includes the workspace's `shared-settings` package (repositories, ktlint, detekt). `settings.gradle.kts` finds it in a `packages/` directory above the repository, or where `SHARED_SETTINGS_DIR` points.

Known issue: `shared-settings` writes its detekt config into `build/` while Gradle configures the build, so after `./gradlew clean` a build that reuses the configuration cache fails on `detekt` with a missing `detekt.yml`. Run that one build with `--no-configuration-cache`. The fix belongs in `shared-settings`.

Every multiplatform library module is named `uilens-<role>` and applies the `uilens.kmp-library` convention plugin from `build-logic/`, which sets the targets, turns warnings into errors and adds the linters. A module that declares or calls composables applies `uilens.compose-library` instead; its tests are compiled for wasmJs and not run there, because Compose UI on wasmJs needs a browser. A module that runs only on the build's JVM, such as the KSP processor, applies `uilens.jvm-library`. Versions live in `gradle/libs.versions.toml`.

`samples/design-system` is a Gradle build of its own that includes this one, so `./gradlew build` does not touch it:

```sh
./gradlew -p samples/design-system build uilensIndex   # its tests render every story
./gradlew -p samples/design-system uilensRun           # the desktop app on its stories
```

`uilensRun` uses hot reload when it finds a JetBrains Runtime (`README.md`, "Hot reload") and runs plain, with a warning, when it does not. The sample has a `gradlew` of its own that runs the repository's wrapper there: Compose Hot Reload starts `./gradlew` in the root of a build to recompile.

It has no linter of its own; keep it in the style of the modules (`ktlint` with the repository's `.editorconfig` passes on it). Its stories for the other targets are compiled with `compileStoriesKotlinWasmJs`, `compileStoriesKotlinIosSimulatorArm64` and `compileStoriesKotlinIosArm64`, which CI runs.

The version of the build is in `gradle.properties`. The tests of the Gradle plugin run real builds with Gradle TestKit: the modules are first published to `build/test-repo`, and the fixture builds download Kotlin and Compose into TestKit's own Gradle home the first time.

## Where things are

| Path | Holds |
| --- | --- |
| `research.md` | The research report: comparison, architecture, stack options, risks, MVP plan, sources |
| `research/` | Research notes per topic |
| `plan/` | Tasks, one folder per task; `plan/README.md` has the order and the open decisions |
| `roadmap.md` | Approved work not yet in `plan/` |
| `ideas.md` | Ideas the creator has not approved |
| `toolchain.md` | Programs and packages the project uses |
| `design/` | The design of the catalog window for agents: where the Figma file is, colours and type in both themes, every part with its sizes, and every screen with a link to its frame |
| `build-logic/` | Gradle convention plugins |
| `uilens-core/` | The story model and the index schema, a screen's `Viewport`, and the neutral test model the Tests panel shows (`Tests.kt`: test ids, the tree, statuses, results with their images, events); no Compose dependency |
| `uilens-runtime/` | The story DSL (`Meta`, `story`, `arg`, `action`), the state of a running story, the registry interface, `StoryHost`, the action log, and `RenderTelemetry`, which times each changed arg until the host has drawn the story again |
| `uilens-annotations/` | `@UILensStories`, `@UILensIgnore`, and `@StoryTest`, which ties a test or a test class to the stories it checks |
| `uilens-ksp/` | The KSP2 processor that generates the story registry; its tests run KSP on sample sources |
| `uilens-ksp/fixture/` | A multiplatform project that uses the processor as a user's project does; not published |
| `uilens-manager/` | The catalog's own UI in common Compose code, on Foundation: the sidebar tree, search, tag filter, the canvas a story is shown on with its toolbar, the controls panel, which has one control for each kind of arg (the colour wheel is `colorpicker-compose`), the actions panel, the Tests panel (`TestsPanel.kt`, `TestsState.kt`) behind a `TestAdapter`, and the status line with the render times. A story with a viewport is a screen: the canvas lays it out at the viewport's size and density and draws it at one scale (Fit, a percent, or one screen pixel per display pixel), so no zoom changes its layout. `ManagerState` holds what the sidebar shows and the canvas settings of each story, and keeps them in a `ManagerStore`. Its UI tests run on a copy of the sample's index and on stories of their own. Its colours, type and sizes are the design's (`design/`): `ManagerColors` and `ManagerType` in `Theme.kt` hold them for the light and the dark theme, and no part names a colour of its own |
| `uilens-desktop/` | What the plugin runs on the JVM: the index writer and the desktop app, a window with the manager on stories that run in the same process. `Catalog` is what the window shows, public so that a test can open the same thing; `Walk.kt` is the walk through every story that the end-to-end test asks for. `ProcessTestAdapter` runs the project's tests for the Tests panel in a child JVM with the probe of `uilens-junit`; `Screenshots.kt` renders a story at its viewport and checks it against a golden per host OS. `src/fixture/` holds tests of both JUnit styles that the adapter's tests run. `LiveTestsPanelTest` drives the panel on the real tests of samples/design-system and runs only with `-Puilens.liveSetup=<its build/uilens/tests.json>`. On macOS the window draws under a transparent title bar and the manager leaves room for the window's buttons, as designed |
| `uilens-junit/` | The probe: a program the Tests panel starts in a child JVM to discover and run the project's tests through the JUnit Platform Launcher, writing the engines' events as JSON lines and stopping on `cancel` |
| `uilens-gradle-plugin/` | The Gradle plugin `io.github.uilens.kmp`: the stories source set, the processor, `uilensIndex`, `uilensRun` (the desktop app; it keeps the selection in `build/uilens/manager.json`), and `uilensTestSetup`, which writes how the catalog runs the JVM tests (`build/uilens/tests.json`). `uilensRun` picks `uilensRunHot`, a run under Compose Hot Reload, or `uilensRunPlain` when the build cannot use it. `EndToEndTest` runs the whole chain on a fresh project, plain and under hot reload |
| `samples/design-system/` | A sample project: a UI kit (theme, button, text field, card, contacts screen) and its stories, which cover every control kind and every state. Later checks render these stories. `EndToEndTest` goes through the catalog on them: search, tags, every kind of control, actions, canvas settings, the status line and a restart. `ScreenTest` checks the contacts screen at Fit, 50 %, 100 %, 200 %, 1:1 px and after a resize, and its goldens (`src/jvmTest/goldens/<os>`); `TestsPanelDemo` is a group to try the Tests panel on. `RenderTimeTest` changes every arg of every story and fails when the median for a kind of control is over 100 ms. The kit has `AcmeWindow`, an application window with a title bar and its buttons, and the story `Screens / Contacts / Window` shows a whole window as a story |
| `config/detekt/` | The project's detekt overrides |

## Product rules

These come from the creator's brief. Do not relax one without asking.

- **The name is UILens KMP.** Use it for the Gradle plugin, modules (`uilens-<role>`), packages and the agent protocol.
- **Everything is Kotlin.** The core is shared across platforms (KMP). A non-Kotlin part needs the creator's approval and a reason.
- **The agent does the work.** Build or load of the component, render, input and tests run on the agent's machine. Only the window image goes to the main app; input events and property changes go back.
- **No open port without authorization.** An agent accepts nothing but pairing before it is paired, and every agent connection is authenticated and encrypted.
- **A test renders like the real app.** Same fonts, themes, density and renderer. Screenshot tests are deterministic: fonts, animations and time are pinned.
- **Local property changes answer in under 100 ms.** Measure it; do not assume it. `RenderTelemetry` is the measure, and `RenderTimeTest` in the sample holds the budget.
- **The catalog looks as designed.** The creator had the window designed in Figma; `design/` describes it and links every frame. A change to how the manager looks takes its colours, type and sizes from there and changes `design/` in the same pull request. Where the code has to differ, `design/README.md` lists the difference and the reason.
- **Extensible through addons**, as Storybook is.
- **Cheap to adopt.** A Gradle plugin, minimal boilerplate, and a generated catalog where possible.
- **Runs in CI.** Headless render and screenshot tests.

## Tasks

Tasks live in `plan/<id>/task.md`. Read the front matter before taking one, skip a task another agent owns, and write a short execution plan into `task.md` before starting. A task with `done.md` is closed.

The tasks in `plan/` are phases of the MVP and are too large to do in one change. When you claim one, split it into subtasks (`T1.1`, `T1.2`, …) with the creator.

Update `toolchain.md` in the same change that adds a program or a package.
