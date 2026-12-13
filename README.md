# UILens KMP

A UI component explorer and testbed for Kotlin Multiplatform, in the spirit of Storybook (JS) and Widgetbook (Flutter).

UILens KMP shows UI components and whole pages in isolation from business logic, with mocked data. You change their properties live in a side panel and run pure UI tests against them, on desktop, web and mobile.

## Status

Early stage. The Gradle build is in place and `uilens-core` defines the story model and the index, `uilens-runtime` the Kotlin DSL that declares stories and the host that renders one, `uilens-ksp` finds the stories at build time, and a Gradle plugin wires them into a project; a desktop app browses them: a tree of the stories, search, a tag filter, the picked story on a canvas with a choice of background, a grid, position and zoom, a controls panel that changes the story's properties while it runs, an actions panel that lists the callbacks the story called, a Tests panel that runs the project's own tests, and a status line with the time a changed property took to show. The app runs under Compose Hot Reload, so a change in a story's code shows without a restart. [research.md](research.md) is the technical report: how Storybook, Widgetbook and JetBrains Storytale are built, a proposed architecture, stack options, risks and an MVP plan. The plan is tracked as tasks in [plan/](plan/README.md).

## Use it in a project

Nothing is published yet; a project can include this repository as a composite build. UILens KMP is a Gradle plugin for a Compose Multiplatform project:

```kotlin
plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
    id("io.github.uilens.kmp")
}
```

Stories go in `src/commonStories/kotlin`. They see the project's code and are not part of what the project publishes.

```kotlin
@UILensStories(title = "Design System/Buttons/Primary Button", tags = ["ds"])
object PrimaryButtonStories : Meta() {
    val Default by story {
        val text by arg("Continue")
        val enabled by arg(true)
        PrimaryButton(text, enabled = enabled, onClick = action("onClick"))
    }
}
```

| Task | Does |
| --- | --- |
| `uilensIndex` | Writes the list of stories with their args to `build/uilens/index.json` |
| `uilensRun` | Opens the catalog of the stories in a desktop window, with hot reload when the build can use it |

[samples/design-system](samples/design-system) is a complete project set up this way: a small UI kit and stories for it. From this repository, `./gradlew -p samples/design-system uilensRun` opens them.

### Hot reload

`uilensRun` starts the catalog under [Compose Hot Reload](https://github.com/JetBrains/compose-hot-reload), which the Compose Multiplatform plugin brings with it. Save a change in a story or in a component, and the open window shows it. It needs:

- a JetBrains Runtime. Compose Hot Reload takes the one whose `java` is named in `compose.reload.jbr.binary`, one among the JDKs Gradle knows, or the one of the IDE that started the build. With `compose.reload.jbr.autoProvisioningEnabled=true` in `gradle.properties` it downloads one;
- the Gradle wrapper (`./gradlew`) in the root of the build, which it runs to compile the change.

Without a JetBrains Runtime the catalog opens all the same: `uilensRun` says why there is no hot reload, and a change shows after a restart. `-Puilens.hotReload=false` asks for that plain run. `compose.reload.build.continuous=false` keeps hot reload and waits for the `reload` task instead of following each saved file.

### Screens

A story of a whole screen gives its viewport: the size in dp and the pixel ratio of the device it is designed for.

```kotlin
@UILensStories(title = "Design System/Screens/Contacts")
object ContactsScreenStories : Meta(viewport = Viewport(width = 390, height = 844, density = 3f)) {
    val Default by story { ContactsScreen(/* … */) }
}
```

The catalog lays such a story out once at that size and density, with a font scale of 1, and only then draws it at the zoom, at one scale on both axes. No zoom or window size changes its line breaks, its breakpoints or the size of a screenshot of it; a click lands where it is drawn, and the canvas scrolls when the screen is larger than it. The toolbar has Fit, the whole screen in the canvas; a percent, where 100 % is one dp of the screen on one dp of the catalog (logical 1:1); and 1:1 px, one pixel of the screen on one pixel of the display, which on a Retina display at 2x is 150 % for a 3x screen. A story without a viewport is a component and is shown as before. A popup of a screen is a layer of the window: it opens at its anchor at every zoom and is drawn at the screen's own density, so it matches the screen in size at 1:1 px only.

`renderStory` renders a screen story off screen at its viewport, and `checkStoryScreenshot` compares it with a golden in `goldens/<os>/`, writing the actual image and a diff on a mismatch; a golden is written only when the test runs with `uilens.record=true`. By default every pixel must match; `tolerance = ScreenshotTolerance(channel = 2, ratio = 0.001)` lets a colour channel move by 2 before a pixel counts as changed and lets 0.1 % of the pixels change. A mismatch reports how many pixels changed, their share and the box round them.

### Tests

`uilensRun` shows a Tests panel next to the controls when the project has JVM tests. It runs them with their own engine, the JUnit Platform in a separate JVM, so the same tests run from the IDE, from `./gradlew jvmTest` and from the catalog, and the panel shows the engine's own events: the tree of classes and tests, a status for each (not run, queued, running, passed, failed, skipped, cancelled, each with its own mark), the time, the failure and its trace, and for a screenshot check how many pixels changed and where, with the golden, the actual image and the diff. Compare, or a click on an image, opens them at full size over the window: side by side, the actual image over the golden with an opacity slider, a swipe between the two, or the diff alone, with zoom, scrolling, the change outlined and a jump to it; Esc closes it. Accept as golden writes the actual image over the golden, only after a second, explicit click; a run never does. The catalog copies a PNG only, onto a golden that is already there inside the project. A test tied to a story with `@StoryTest("design-system/button--default")`, or one in a class tied so, is listed under that story; "Run story" runs those, "Run all" runs everything, and Run on a selected test runs exactly that one, a single invocation of a parameterized test included. Enter or a double click runs the selected row. Before a run the tests are compiled again with the project's wrapper; Cancel stops the run and its JVM. JUnit 4 tests, which Compose UI tests of a multiplatform project are, run on the Vintage engine, which JUnit 6 deprecates.

To drive the panel on the sample's real tests (a run of a group, then a rerun of the one test that failed, in both themes), write the sample's test setup and give it to the desktop module's tests; the screenshots land in `uilens-desktop/build/uilens/live`:

```sh
./gradlew -p samples/design-system uilensTestSetup
./gradlew :uilens-desktop:test --tests '*LiveTestsPanelTest' -Puilens.liveSetup=$PWD/samples/design-system/build/uilens/tests.json
```

### Looks

The catalog is drawn in the look of the system it runs on: macOS, Windows or Linux, as the Figma file's platform pages draw them, and the web look in a browser. `./gradlew uilensRun -Puilens.look=windows` (or `macos`, `linux`, `web`) shows another, to check a page on any machine. The design and how the code differs from it are in [`design/`](design/README.md).

### Render time

The line at the foot of the catalog gives the time the story on show took to show its last changed property, and the median over its changes; it is marked when that goes over 100 ms. The time runs from the change to the end of the story's next drawing. `StoryHostState.telemetry` holds the same samples for a test.

Android has no stories source set yet. The plugin applies the Kotlin plugin's default source set hierarchy to the project and to the stories; a project that turned it off with `kotlin.mpp.applyDefaultHierarchyTemplate=false` is left as it is.

## Renaming an earlier checkout

UILens KMP was previously named KStage. Update the Git remote to
`https://github.com/uilens/uilens-kmp.git`, use `io.github.uilens.kmp` for the Gradle plugin
and Kotlin imports, and replace the old Gradle commands with `uilensIndex` and `uilensRun`.
An existing manager selection under `build/kstage/manager.json` is read when the new file
does not exist; subsequent changes are written only under `build/uilens/`.

## Build

```sh
./gradlew build
```

This compiles, tests and lints every module for jvm, wasmJs and android, and for iOS on macOS. It needs:

- a JDK, which `mise install` provides;
- a display: the end-to-end tests of the Gradle plugin open the catalog's window. Where there is none, `xvfb-run -a ./gradlew build` gives the build one;
- the Android SDK, found through `ANDROID_HOME`;
- Xcode, for the iOS targets;
- a checkout of [pyrlyn/packages](https://github.com/pyrlyn/packages) for the shared Gradle settings, either in a `packages/` directory above this repository or wherever `SHARED_SETTINGS_DIR` points.

One test runs the catalog under hot reload, edits a story and waits for the open application to show the edit. It needs the home of a JetBrains Runtime, in the Gradle property `uilens.jbr` or in `UILENS_JBR`, and is skipped without it. `mise install` provides that runtime too:

```sh
UILENS_JBR="$(mise where java@jetbrains-25)" ./gradlew build
```

## What it will do

- **Catalog.** Browse pages and UI-kit components, with navigation, search, groups and state variants such as loading, empty and error.
- **Controls panel.** Change colour, size, alignment, text, boolean and enum properties, theme, locale and font scale without a rebuild where possible.
- **Pure UI tests.** Screenshot tests against goldens and interaction tests. A component renders in a test the way it renders in the real app.
- **Two clients.** A native desktop app and a web app.

## Display modes

| Mode | Shows |
| --- | --- |
| Canvas | The component alone, on a background with a grid |
| Web | A browser container with viewport size, DPR, storage, cookies, user agent, network and media preferences |
| Desktop | An OS window with its title bar, buttons, menus and tray, for macOS, Windows or Linux |
| Mobile | A device frame with safe areas, cutouts, orientation and system bars, or the component inside a real Android Emulator or iOS Simulator |

## Agents

An agent is installed on a desktop or a mobile device, physical or emulated, from the main app. It builds or loads the component, renders it, takes input and runs tests on its own machine. Only the window image is streamed to the main app. Connections are discovered on the local network or made over the internet, and are paired, authenticated and encrypted.

## Documents

| File | Holds |
| --- | --- |
| [research.md](research.md) | The research report and its sources |
| [research/](research/) | Research notes per topic |
| [plan/](plan/README.md) | Tasks |
| [roadmap.md](roadmap.md) | Approved work not yet planned |
| [ideas.md](ideas.md) | Ideas not yet approved |
| [toolchain.md](toolchain.md) | Programs and packages used |
| [design/](design/README.md) | The design of the catalog window, with links to its screens in Figma |

## License

Apache License 2.0 — see [LICENSE](LICENSE).
