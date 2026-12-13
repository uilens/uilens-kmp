---
status: in progress
priority: P0
complexity: 2
readiness: 100%
agent: Claude Code / claude-fable-5-2
---

# T1.7. Sample design system with stories

Every check from here on needs real components to look at. This task adds a sample project that uses UILens KMP the way a user would.

- `samples/design-system`: a small Compose Multiplatform UI kit with a theme, a button, a text field, a card, and a list screen with loading, empty and error states driven by fake data.
- Stories for each of them, written against the public DSL only, covering every control kind and every state variant.
- The sample applies the Gradle plugin from the build, not a published version.

Done when `uilensIndex` on the sample lists all stories and the minimal host renders each one.

Needs T1.4 and T1.6.

Check: a test renders every story of the sample through `StoryHost` and fails on the first one that throws.

## Execution plan

1. `samples/design-system` as a build of its own that includes the repository (`includeBuild("../..")`, for the plugin and for the libraries) and reads its version catalog. Targets: jvm, wasmJs, iosArm64, iosSimulatorArm64.
2. The kit in `commonMain`, on Compose Foundation alone: theme, button, text field, card, contacts screen with a state type.
3. Stories in `commonStories`: one object per component, every control kind and every state between them; the contacts come from a fake series.
4. A JVM test that renders every story through `StoryHost` with the off-screen renderer of `uilens-desktop`, and checks the list of stories and the coverage of controls and states.
5. CI builds the sample after the main build: on Linux `build`, `uilensIndex` and the wasmJs stories, on macOS the iOS stories.

Verify: `./gradlew -p samples/design-system build uilensIndex` and the stories compilations of the other targets; look at the rendered stories.
