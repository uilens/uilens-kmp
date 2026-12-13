# T1.10. Done

PR: https://github.com/uilens/uilens-kmp/pull/12

## What was done

- The story on show is on a canvas with settings of its own, set from a toolbar between the story header and the canvas:
  - background: light, dark, tiles that stand for nothing behind the story, or a custom colour typed as a hex code;
  - a grid, with its step picked from a list (4 to 40 dp);
  - position: centre, left, right, top or bottom;
  - zoom, from 25% to 400% in nine steps; a click on the number goes back to 100%.
- `CanvasSettings` holds them and `CanvasState` keeps them for each story apart. They are view state of the manager: a story does not see them and its args do not change with them. `ManagerState` owns the state and writes it to the `ManagerStore` with the rest, so the next run shows each story as the last one left it.
- The actions panel under the canvas lists what the story on show reported through its actions: the call as code would write it (`onPick("red", 40)`), with its number in the log, the last call on top. "Clear" drops the calls of that story.
- `ActionLog.clear(story)` in `uilens-runtime` drops the calls of one story and keeps the others.
- `ManagerShell` now takes the host the stories run in, in place of a function that gave the args of a story: both panels read from it. A client without one has the canvas and its toolbar, and no panels.

## Where this differs from the task

- Zoom gives the story a larger dp, it does not scale a drawn layer. Text stays sharp, a story that fills the canvas goes on filling it, and a popup the story opens is zoomed with it. What it does not do is enlarge single pixels: a hairline stays a hairline.
- The grid step and the zoom are picked from fixed lists and not typed. No value can be wrong, so the toolbar needs no place to say so. The custom colour is the one thing that is typed; text that is not a colour is marked next to the field and the canvas keeps the colour it had.
- The custom colour is typed, there is no wheel for it in the toolbar.
- The settings are remembered across runs too, in the same file as the selection. The task asks only for "per story".
- The panel lists the calls of the story on show, not the whole log, and "Clear" clears those. The number of a row is its place among all the calls of the session, so the numbers of one story can have gaps.
- A custom colour that is not opaque lets the manager's window show through; the toolbar does not stop it.

## How it was checked

- `./gradlew build` on macOS: every target compiles with warnings as errors, ktlint and detekt pass, the tests pass on the JVM, in the browser (wasmJs) and on the iOS simulator.
- `CanvasTest`, 12 UI tests that read the canvas back as pixels and the story as bounds: each background is behind the story; a typed colour is applied and text that is not a colour is reported and changes nothing; the grid has a line every step, at another step after one is picked, at twice the distance at 200%, and on a dark background; each position puts the story at that edge; zoom doubles and halves the story, stops at its ends and goes back on a click; the settings of one story are not those of another; a click in a story adds rows with the name, the arguments and the order; clear drops the rows of the story on show only; a client without a host has the canvas and no panels.
- `ManagerStateTest`: the settings of each story survive a restart; settings put back to the default are not kept; a stored step or zoom the toolbar does not offer, and settings of a story the project no longer has, are dropped; a stored background that does not exist is reported with the rest of the unreadable state.
- `ControlValuesTest`: how a call is written. `ActionLogTest` in `uilens-runtime`: clearing one story.
- `CatalogTest` in the sample: a click on the sample's button is listed in the actions panel.
- The manager rendered to images in both themes with each background, the grid, a position and a zoom, and looked at.
- `./gradlew -p samples/design-system build uilensIndex` passes.

## What was reused

- Looked in the project and in `packages/` first; nothing there draws a canvas or lists calls.
- The tiles are `AlphaTile` of `colorpicker-compose`, the library the colour control already uses. It keeps a bitmap as large as the canvas, made again when the canvas is resized.
- The toolbar is built from parts the manager had: the cell of the alignment grid for a position, the select of an enum arg for the grid step, the value field and the hex code functions of the colour control for the custom colour, the text button of the controls panel for zoom. The tag chip of the sidebar became `Chip`, and the grid toggle is one.
- `ValueField` now reads its value through a function instead of from an arg, so the same field serves the toolbar.
- The header of a panel and the line under it are one composable, `PanelHeader`, shared by the controls panel and the actions panel.
- A call's arguments are written by `display`, which the controls panel uses for read-only values.
- The sample's test drives the catalog through `Manager`, so its build now has `uilens-manager` and Compose `ui-test` as test dependencies. Both were already in the project.
