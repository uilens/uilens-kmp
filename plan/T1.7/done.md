# T1.7. Done

PR: https://github.com/uilens/uilens-kmp/pull/9

## What was done

- `samples/design-system`: a small design system, "Acme", written on Compose Foundation only, and its stories.
  - Components in `commonMain`: a theme (light and dark), `AcmeButton`, `AcmeTextField`, `AcmeCard` and the screen `ContactsScreen`.
  - Stories in `commonStories`: 13 stories in 4 objects. Between them they use every control UILens KMP has (text, switch, select, number, range, colour, alignment, read-only), the four built-in states, two custom states (`disabled`, `offline`), tags, decorators and an action.
- The sample is a Gradle build of its own that includes the repository as a composite build, the way a project that uses UILens KMP would. It takes the plugin `io.github.uilens.kmp` and the libraries from the included build and the versions from the repository's catalog.
- Targets: jvm, wasmJs, iosArm64, iosSimulatorArm64. Android is left out because the plugin gives it no stories yet (see `plan/T1.6/done.md`).
- CI builds the sample after the main build: `build uilensIndex compileStoriesKotlinWasmJs` on Linux and the two iOS story compilations on macOS.
- `AGENTS.md` and `README.md` say how to build and run the sample.

## Where this differs from the task

- The sample is not a module of the root build. A module would get the plugin from the same build that makes it, which Gradle does not allow without publishing first; and a separate build is what a user has. The price is a second Gradle invocation, locally and in CI: `./gradlew -p samples/design-system …`.
- The test renders the stories with `composeIndex` from `uilens-desktop`, the off-screen scene `uilensIndex` uses, and not with `runComposeUiTest`. It is the same path the catalog takes, and one renderer is enough. For that the sample's `jvmTest` is associated with the `stories` compilation.
- No lifecycle task compiles the stories of the targets other than the JVM, so CI names those tasks. A task of the plugin that compiles the stories of every target would be better; it is noted in `ideas.md`.
- The sample has no ktlint or detekt plugin: those come from the workspace's `shared-settings`, which a project that uses UILens KMP does not have. The sources pass `ktlint` 1.8.0 with the repository's `.editorconfig`, run by hand.

## What it found

The first run of the sample's test listed the stories in a different order than the files have: KSP gives the files in no promised order. The processor now sorts the stories objects by title (`plan/T1.5/done.md`).

## How it was checked

- `./gradlew -p samples/design-system build uilensIndex compileStoriesKotlinWasmJs compileStoriesKotlinIosSimulatorArm64 compileStoriesKotlinIosArm64` on macOS: passes with warnings as errors; `uilensIndex` reports 13 stories.
- `StoriesTest` (3 tests): every story renders through `StoryHost` without a failure; the registry lists the 13 ids in title order; the stories cover every control kind and every state.
- The 13 stories rendered to images and looked at: the themes, the states of the screen and the error of the text field are what the stories say.
- `./gradlew -p samples/design-system uilensRun`: the window opens and stays up.
- `./gradlew build` in the root still passes.

## What was reused

- Looked in the project and in `packages/` first. The workspace has three Compose UI kits, `kotlin-glass`, `kotlin-fluent` and `kotlin-adwaita`. The sample does not use them: they build for jvm and wasmJs only and bring Material 3, and the sample has to be a project anyone can build from this repository alone.
- `composeIndex`, `StoryHost` and the generated registry do all the work of the test; the sample adds no rendering code.
- The repository's version catalog, so the sample cannot drift from the versions UILens KMP is built with.
