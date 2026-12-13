---
status: in progress
priority: P1
complexity: 2
readiness: 100%
agent: Claude Code / claude-fable-5-2
---

# T1.10. Canvas mode and actions panel

The canvas is the first of the display modes: the component alone, with no platform around it. This task adds it together with the panel that shows what the component reported.

- Canvas settings in a toolbar: background (light, dark, transparent checkerboard, custom colour), a grid with a chosen step, the component's position on the canvas (centre, left, right, top, bottom), and zoom.
- The settings are view state of the manager, not args of the story, and are remembered per story.
- Actions panel: the log from T1.4 with name, arguments and order, and a clear button.

Done when a story can be placed on any background with the grid on, and clicking a component in it adds a row to the actions panel.

Needs T1.8.

Check: UI tests switch each canvas setting and assert it; a click on the sample button appears in the actions panel.

## Execution plan

1. `uilens-manager`: `CanvasSettings` (background, custom colour, grid and its step, position, zoom) and `CanvasState`, which keeps them per story. `ManagerState` owns it and writes it to the `ManagerStore` with the rest of the snapshot.
2. `Canvas`: the story on the background the settings ask for, with the grid under it, at the position, and at the zoom. Zoom is a larger density for the story, not a scaled layer.
3. `CanvasToolbar` between the story header and the canvas: one group for each setting, built from the parts the controls panel already has.
4. `ActionsPanel` under the canvas: the calls of the story on show from the host's `ActionLog`, with a clear button. `ActionLog.clear(story)` in `uilens-runtime` for it.
5. Tests: the state and the store in common code; UI tests that switch every setting and read the canvas back as pixels and bounds; a click in a story that adds a row to the panel; a click on the sample button in `uilens-desktop`.

Verify: `./gradlew build`, `./gradlew -p samples/design-system build`, and the manager rendered to images and looked at.
