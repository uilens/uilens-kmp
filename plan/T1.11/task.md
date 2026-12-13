---
status: in progress
priority: P1
complexity: 3
readiness: 100%
agent: Claude Code / claude-fable-5-2
---

# T1.11. Hot reload and render-time telemetry

Two promises of the brief are checked here: code changes show without a rebuild where possible, and a property change renders in under 100 ms.

- `uilensRun` starts the desktop app with Compose Hot Reload, so editing a story or a component updates the running app. The run falls back to a normal start, with a warning, when hot reload cannot be used.
- Telemetry: the time from an arg change to the frame that shows it, measured in the app, shown in a status area and available to tests.
- A performance test on the sample that fails when the median time for a property change goes over 100 ms.
- Closes T1: update its readiness and write its closing report.

Done when editing a sample story's code updates the open app without restarting it, and the telemetry reads under 100 ms for every control kind on the sample.

Needs T1.9.

Check: edit a story while `uilensRun` is up and watch it change; the performance test passes locally and in CI.

## Execution plan

1. `uilens-gradle-plugin`: `uilensRun` becomes a task that picks one of two runs when the build is planned. `uilensRunHot` is a `ComposeHotRun` of Compose Hot Reload on the stories compilation, in auto reload mode; `uilensRunPlain` is the run there was. The plain one is picked, and says why, when the hot reload plugin is not applied, cannot be reached, or finds no JetBrains Runtime. `-Puilens.hotReload=false` picks it without a word.
2. `uilens-runtime`: `RenderTelemetry` on `StoryHostState`. `ArgsState` reports each change, `StoryHost` reports each time the story was drawn, and the time between the first change not yet shown and the drawing is one sample.
3. `uilens-manager`: a status line under the canvas with the last time and the median for the story on show, marked when over the budget of 100 ms.
4. `samples/design-system`: a test that changes every arg of every story a number of times through the catalog and fails when the median for a control kind is over 100 ms.
5. Docs, `toolchain.md`, this task's report, and the report that closes T1.

Verify: TestKit tests for the three ways `uilensRun` goes; unit and UI tests for the telemetry and the status line; the sample's performance test; `./gradlew build` and the sample build; `uilensRun` on the sample with a story edited while it is up.
