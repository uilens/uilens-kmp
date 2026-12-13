---
status: in progress
priority: P1
complexity: 4
readiness: 100%
agent: Claude Code / claude-fable-5-2
---

# T1.12. End-to-end tests

The tests so far check each part against a stand-in for its neighbours. Nothing checks that the parts work as one: that a project which applies the plugin gets an application that opens, that the application does for the sample what a user would do in it, and that an edit in a story reaches the application while it runs. These three are what the creator asked to have tested from end to end.

- The catalog on the sample: the content of the window `uilensRun` opens, on the registry generated for `samples/design-system`, used the way a user would use it: pick a story, search and filter by tag, change each kind of control and see the story change, click and see the action, change the canvas, read the render time, restart and find the selection kept.
- The whole chain from Gradle: a project in a directory of its own applies the plugin as a user would, from a repository, builds, writes its index, and `uilensRun` starts the real application as a process of its own, which shows every story and closes itself.
- Hot reload: the same kind of project under `uilensRun` with Compose Hot Reload; a story file is edited and the process that is already running shows the edit.
- Closes T1: update its readiness and write its closing report.

Done when the three run with `./gradlew build` and the sample build, locally and in CI.

Needs T1.11.

Check: `./gradlew build` and `./gradlew -p samples/design-system build`; CI is green with the hot reload test run, not skipped.

## Execution plan

1. `uilens-desktop`: `Catalog(registry, stateFile)` becomes public, so the sample's test opens what the window shows. A walk, started with `-Duilens.walk=true`: the application shows every story in turn, waits until the window has drawn each, reports, and exits with 1 when a story failed or was not drawn.
2. `samples/design-system`: `EndToEndTest` drives `Catalog` on the generated registry through the path above.
3. `uilens-gradle-plugin`: the plugin and its marker are published to the test repository next to the libraries. `EndToEndTest` builds a project that names the plugins with versions and resolves them from repositories, with no class path injected: one test runs `uilensIndex` and `uilensRun` with the walk, one starts `uilensRun` under hot reload, edits the story and waits for the process to print what the edit prints.
4. CI: the Linux build runs under `xvfb-run`, because the application needs a display; a JetBrains Runtime from `mise.toml` is handed to the build for the hot reload test.
5. Docs, `toolchain.md`, this task's report, and the report that closes T1.

Verify: the new tests pass locally (the hot reload one against the JetBrains Runtime already on this machine) and fail when the thing they check is broken; `./gradlew build` and the sample build; CI.
