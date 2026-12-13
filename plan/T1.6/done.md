# T1.6. Done

PR: https://github.com/uilens/uilens-kmp/pull/7

## What was done

- `uilens-gradle-plugin`: the plugin `io.github.uilens.kmp`. Applied to a Kotlin Multiplatform project it
  - creates the source set `commonStories` with `uilens-runtime` on it;
  - gives every target but Android a compilation `stories`, associated with `main`, so stories see the project's code, internal declarations included, and no artifact of the project contains them;
  - applies KSP and adds the UILens KMP processor to each of those compilations;
  - registers `uilensIndex`, which writes `build/uilens/index.json`, and `uilensRun`, which opens a window on the stories. Both run on the JVM target.
- The block `uilens { }` has `registry` (the name of the generated object) and `indexFile`. The name of the source set is the Gradle property `uilens.storiesSourceSet`, because the source set has to exist while the build script is read, before the block could be.
- `uilens-desktop`: `composeIndex`, which composes every story once off screen and returns the index with the arg types and the stories that failed; the entry point `uilensIndex` runs; and the minimal window `uilensRun` opens, a list of stories next to the one that is picked. T1.8 replaces the window.
- The build has a version, `0.1.0-dev` in `gradle.properties`. The plugin adds the UILens KMP libraries of its own version.
- The modules are published to `build/test-repo` before the plugin's tests run (`publishToTestRepository` in `build-logic`).

## How stories join the source set hierarchy

`<target>Stories` has to depend on `commonStories`. An explicit `dependsOn` does that, and it is what Storytale's plugin does (https://github.com/Kotlin/Storytale/blob/main/modules/gradle-plugin/src/main/kotlin/org/jetbrains/compose/storytale/plugin/JvmMultiplatformTasks.kt, read on 2026-12-02). But one explicit edge makes the Kotlin plugin skip its default hierarchy for the whole project and warn "Default Kotlin Hierarchy Template Not Applied Correctly": the project loses `iosMain`, `nativeMain` and the like. The first version of this plugin did that to a scratch project.

The rule is in `setupDefaultKotlinHierarchy` (https://github.com/JetBrains/kotlin/blob/v2.5.0/libraries/tools/kotlin-gradle-plugin/src/common/kotlin/org/jetbrains/kotlin/gradle/plugin/hierarchy/defaultKotlinHierarchySetup.kt, read on 2026-12-02): the default template is applied only when no template was applied and no source set has a `dependsOn` edge, and it covers the `main` and `test` compilations only. So the plugin applies the default template itself and then the same template for the `stories` compilations. The project keeps its hierarchy and the stories get one too (`iosStories`, `nativeStories`).

What this costs, and the plugin's documentation should say when it has some:

- A project that sets `kotlin.mpp.applyDefaultHierarchyTemplate=false` is left alone; the Kotlin plugin then links `<target>Stories` to `commonStories` by name.
- A project with its own template, or with a target named like a group of the default template (`linuxX64("linux")`), gets the default template as well.

## Where this differs from the task

- "A project that applies only the plugin": the project also applies Kotlin Multiplatform and the two Compose plugins, as any Compose project does. UILens KMP does not apply them for the user, so the versions stay the project's.
- Android has no `stories` compilation. Its compilations belong to build variants; stories reach Android with the mobile agent (T4).
- `uilensIndex` composes the stories to learn their args (see `plan/T1.5/done.md`), so it compiles the JVM target and runs it.

## How it was checked

- `./gradlew build` on macOS: every module, every target, ktlint, detekt.
- `UILensPluginTest` (6 tests, Gradle TestKit, each on a project written to a temporary directory):
  - `uilensIndex` writes the index with title, tags and arg types; the second run reuses the configuration cache and the task is up to date;
  - the jar of the JVM target holds the component and no story or UILens KMP class;
  - `registry` and `indexFile` are honoured;
  - with iOS targets added, the project has `iosMain`, `commonStories` and `iosStories`, and the Kotlin plugin does not warn about the hierarchy;
  - a project without Kotlin Multiplatform fails with a message that says what to apply.
- `DesktopTest` (3 tests): the index of a registry with a failing story, the lookup of a registry by name, and the window showing the story that is clicked.
- By hand: a project with jvm, wasmJs, iosArm64 and iosSimulatorArm64 that includes this build as a composite. `uilensIndex`, `compileStoriesKotlinWasmJs` and `compileStoriesKotlinIosSimulatorArm64` pass, and `uilensRun` opens the window and stays up. The TestKit projects have the JVM target only, because only the JVM variants are published to the test repository; the sample of T1.7 covers the other targets in CI.

## What was reused

- Looked in the project and in `packages/` first: `shared-settings` has no publishing or plugin-testing helper.
- `StoryHost` and `StoryHostState.index()` do the work of the index; `uilens-desktop` adds the off-screen scene around them (`ImageComposeScene` from Compose).
- The Kotlin plugin's own hierarchy template and compilation association, and KSP's per-compilation configurations; the plugin declares no task of its own type, both tasks are Gradle's `JavaExec`.
- Gradle TestKit for the tests and `maven-publish` for the test repository.
