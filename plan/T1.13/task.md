---
status: in progress
priority: P1
complexity: 3
readiness: 100%
agent: Claude Code / claude-fable-5-2
---

# T1.13. The catalog as designed

The creator had the catalog designed in Figma, on the Pyrlyn UIkit, and asked for two things: the catalog built as it is designed, and the design described in the repository for agents, with a link to every screen. Until now the manager had colours and sizes of its own, picked while it was written.

- `design/` describes the design for an agent that has no Figma at hand: where the file is, the colours and the type in both themes, every part of the window with its sizes, and every screen with a link to its frame, light and dark.
- `uilens-manager` uses those colours, type and sizes, in the light and in the dark theme, for every part the design shows: the sidebar with the search field, the tags and the tree, the story header, the canvas toolbar, the actions panel, the status line, and the controls panel with each kind of control.
- On macOS the desktop app has no title bar of its own: the window's buttons sit at the top of the sidebar, as designed.
- The sample has the story the design calls "a whole window as the story": the contacts screen inside an application window with a title bar and its close, minimise and zoom buttons.
- Closes T1: update its readiness and write its closing report.

Done when the catalog on the sample, rendered at the size of the design, reads as the frames in Figma in both themes, and `design/` names every frame.

Needs T1.12.

Check: render the catalog on the sample at 1320×860 in both themes, compare with the frames linked from `design/screens.md`; `./gradlew build` and `./gradlew -p samples/design-system build`; CI.

## Execution plan

1. `design/`: `README.md` (what the design is, how an agent uses it, where it differs from the code on purpose), `tokens.md`, `components.md`, `screens.md`.
2. `uilens-manager`, `Theme.kt`: the colours and the type under the names the design gives them; one outlined button, one chip, one field box for the whole manager.
3. `uilens-manager`, part by part: sidebar (room for the window's buttons, search field with its icon and clear button, chips, tree rows), story header, canvas toolbar (the grid step is always there, as designed), actions panel, status line with its dot, controls panel and each control.
4. `uilens-desktop`: on macOS the content is drawn under a transparent title bar and the manager leaves room for the buttons.
5. `samples/design-system`: `AcmeWindow` and its story.
6. The frames in Figma get the new story in their trees, so that the design and the code show the same catalog.
7. Tests: the ones that looked at what is changed on purpose; a look at the rendered catalog next to the frames.
8. Docs, this task's report, and the report that closes T1.

Verify: the manager's and the sample's tests; the rendered catalog next to the frames; `./gradlew build` and the sample build; CI.
