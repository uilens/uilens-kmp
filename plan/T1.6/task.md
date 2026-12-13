---
status: in progress
priority: P0
complexity: 3
readiness: 100%
agent: Claude Code / claude-fable-5-2
---

# T1.6. uilens-gradle-plugin: stories source set and tasks

Adopting UILens KMP should take one plugin line. This task writes the Gradle plugin that wires everything from T1.2–T1.5 into a user's project.

- Plugin id `io.github.uilens.kmp` with a `uilens { }` extension.
- Creates the stories source set (`commonStories` by default) that depends on the project's common code and on `uilens-runtime`, and keeps it out of the project's release artifacts.
- Applies KSP with the UILens KMP processor to that source set.
- Tasks: `uilensIndex` writes the index; `uilensRun` starts the desktop app against the project (the app itself is T1.8; until then the task runs a minimal host window).
- Works with the Gradle configuration cache.

Done when a project that applies only the plugin and adds one stories file gets an index from `uilensIndex`, and its release artifacts contain no story classes.

Needs T1.5.

Check: Gradle TestKit tests apply the plugin to a fixture project, run `uilensIndex` twice with the configuration cache, and inspect the release jar.

## Execution plan

1. `uilens-desktop` (JVM): the index writer that composes every story off screen, and a minimal window that lists the stories and shows one. The plugin's tasks run these.
2. `uilens-gradle-plugin`: `UILensPlugin` and `UILensExtension`. For each target but Android it adds a `stories` compilation associated with `main`, joins it to `commonStories` through the Kotlin plugin's hierarchy template, and adds the processor to it. On the JVM target it registers `uilensIndex` and `uilensRun`.
3. A version for the build (`gradle.properties`), which the plugin puts on the libraries it adds.
4. A repository under `build/` that the modules are published to, so that TestKit fixture builds resolve them as a user's build does.
5. TestKit tests: the index, the second run with the configuration cache, the contents of the jar, the extension, the source set hierarchy, the error without Kotlin Multiplatform.

Verify: `./gradlew build`; by hand, a scratch project with jvm, wasmJs and iOS targets that includes this build, and `uilensRun` on it.
