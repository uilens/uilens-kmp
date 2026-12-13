---
status: in progress
priority: P0
complexity: 4
readiness: 100%
agent: Claude Code / claude-fable-5-2
---

# T1.8. uilens-desktop: window, sidebar, search and story view

This is the first client a user sees. This task builds the desktop app's shell and shows a story in it.

- Before writing UI components, look at the workspace's Compose packages (`kotlin-glass`, `kotlin-fluent`, `kotlin-adwaita`) and reuse what fits; say in the report what was reused.
- `uilens-manager`: the manager UI in common Compose code, so the web client (T4) can share it. `uilens-desktop`: the JVM app that hosts it.
- Sidebar built from the index: groups as a tree, stories under their component, state variants marked, tag filter.
- Search over titles and tags, with keyboard navigation.
- The selected story renders in-process in the main area through `StoryHost`. The selection survives a restart.
- `uilensRun` starts this app.

Done when the sample's stories can be browsed, filtered and searched, and selecting one shows it.

Needs T1.7.

Check: UI tests on the manager drive the sidebar and the search against the sample index; `uilensRun` on the sample opens the app with the last story selected.

## Execution plan

1. Survey `kotlin-glass`, `kotlin-fluent` and `kotlin-adwaita` for what the manager needs (tree, search field, chips, theme) and decide what can be reused.
2. `uilens-manager`, a Compose module for every target: the model of the sidebar (`catalogRows`, filter by words and tags) as plain functions; `ManagerState` with the selection, the folded groups, the tags and the keyboard highlight, kept in a `ManagerStore`; the UI (`Sidebar`, `TreeRow`, `Manager`) on Compose Foundation.
3. `uilens-desktop`: the window hosts `Manager` with a `StoryHost` for the picked story; `FileStore` keeps the state in a file. `uilensRun` passes the file.
4. Tests: the model and the state in `commonTest`; UI tests in `jvmTest` on a copy of the sample's index, which a test of the sample keeps true; the desktop app across a restart.
5. `AGENTS.md`, `README.md`, the closing report.

Verify: `./gradlew build`; `./gradlew -p samples/design-system build uilensIndex`; `uilensRun` on the sample by hand.
