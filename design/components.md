# Components

Every part of the catalog window, from the outside in. Sizes are in dp. Colour and type names are the code names from [`tokens.md`](tokens.md). The files are in `uilens-manager/src/commonMain/kotlin/io/github/uilens/kmp/manager/` unless a path says otherwise.

In Figma the controls are drawn one by one, in every state, on two sheets: [light](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=6-259) (`6:259`) and [dark](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=6-463) (`6:463`).

## Window

`Manager.kt`, `uilens-desktop/src/main/kotlin/io/github/uilens/kmp/desktop/Main.kt`

1320 × 860. Three columns with a hairline between them:

| Column | Width | Fill | Top to bottom |
| --- | --- | --- | --- |
| Sidebar | 280 | `chrome` | window buttons (macOS), heading, search field, tags, tree |
| Story column | the rest | `editor` | story header, hairline, canvas toolbar, hairline, canvas, hairline, actions panel, hairline, status line |
| Controls panel | 300 | `chrome` | header, hairline, the args; with tests, the header holds the tabs "Controls" and "Tests" (see [Tests panel](#tests-panel)) |

The design draws the window with a corner of 26 and the three window buttons (12 each, gap 8) in a row 20 high at the top of the sidebar. On macOS the app draws its content under a transparent title bar, the buttons are the system's, and `Manager(windowButtons = 20.dp)` keeps that row free. Elsewhere the row is not there.

A project without stories has no story column and no controls: the middle shows "This project has no stories yet." in `body`, `muted`, padded 12.

## Sidebar

`Sidebar.kt`

Padding 12, gap 10 between its parts.

- **Heading.** "UILens KMP", `heading`.
- **Search field.** 28 high, corner 6, fill `fill`, outline `border`, padding 10 at the sides, gap 8. A magnifier of 16 in `muted`, then the text in `small`. Empty: "Search stories and tags" in `ghost`. With a query: a cross at the right in `muted` that empties the field and leaves the caret in it.
- **Tags.** Every tag of the project, wrapping, gap 6. A chip is 18 high, a pill, padding 8 at the sides, `captionBold`. Off: fill `fillChip`, label `tertiary`. On: fill `selection`, label `accentInk`. A story passes when it has any of the tags that are on.
- **Tree.** Fills what is left and scrolls. Rows are 28 high, corner 6, padding 8 at the sides, gap 6, and 14 further in for each level.
  - Group row: a chevron (a stroked "v" of 8 × 4, stroke 2, in a box of 16, `muted`; it points right when the group is folded), the name in `callout`, the number of stories under it that pass the filter in `caption`, `muted`, at the right.
  - Story row: the name in `body`, and at the right the state mark in `caption` in the colour of the state. No chevron and no room left for one.
  - Selected story row: fill `selection`, the name in `callout`; the text stays `text` and the mark keeps its colour.
  - Not in the design: a row under the pointer is filled with `fill`; the row the arrow keys are on has an outline of 1 in `accent` unless it is the selected one.
- **Nothing to list.** In place of the tree, `body`, `muted`, padding 8 / 6: "No story matches." for a filter that matches nothing, "No stories yet." for a project without stories.

## Story header

`StoryHeader` in `Manager.kt`

40 high, padding 12 at the sides, gap 8, on `editor`. The path of the story with " / " between the groups in `body`, `muted`; the story's name in `callout`; the state mark, as in the tree; the tags, each with a `#`, in `caption`, `muted`.

## Canvas toolbar

`CanvasToolbar.kt`

40 high, padding 12 at the sides, on `editor`. Four groups with a gap of 16 between them:

1. **Background.** Four swatches of 22, corner 6, gap 4, outline `border`: Light (white), Dark (`1C1C1E`), Checkerboard (the tiles), Custom (a rainbow). The picked one has an outline of 2 in `accent`. With Custom picked, a field 96 wide follows with the colour as `#RRGGBB`; text that is not a colour stays in the field and "Not a colour" is written after it in `caption`, `error`, and the canvas keeps the last colour.
2. **Grid.** A chip "Grid", on or off, and a select 64 wide with the step: 4, 8, 10, 16, 20, 24, 32 or 40. The select is there whether the grid is on or not.
3. **Position.** Five cells of 24, corner 6, gap 4: centre, left, right, top, bottom. Each is filled with `fill` and has a dot of 6 in `muted` where the story would sit. Picked: fill `selection`, dot `accent`.
4. **Zoom.** Three outlined buttons with a gap of 4: "−", the zoom in percent, "+". The middle one puts the zoom back to 100 %. Levels: 25, 50, 75, 100, 125, 150, 200, 300, 400. For a screen (a story with a viewport) two chips follow, "Fit" and "1:1 px", and the viewport in `caption`, `muted`, as `390×844 @3x`. A screen opens at Fit; the middle button then reads "100%" and puts the zoom to 100 %. 100 % is one dp of the screen on one dp of the catalog; "1:1 px" is one pixel of the screen on one pixel of the display, whose percent depends on the display (150 % for a 3x screen on a 2x display).

## Canvas

`Canvas.kt`

Fills the story column between the toolbar and the actions panel. The background is the picked one edge to edge; the grid, when on, is drawn over it in lines of 1 at the step times the zoom. The story sits where the position says and is drawn at the zoom.

A screen is laid out at its viewport's size and density and drawn at one scale, inset 16 from the canvas, where the position says. The grid is drawn over the screen only, at the step in dp of the screen. A screen larger than the canvas scrolls on both axes, without a visible bar.

## Actions panel

`Actions.kt`

180 high, on `chrome`. A header of 40 with "Actions" in `callout` and, while there is something to clear, an outlined button "Clear". Under a hairline, the calls the story reported, the newest first, starting 4 below the hairline. A row is 26 high, padding 12 at the sides, gap 12: `#` and the number of the call in `caption`, `muted`, then the call as `name(arguments)` in `code`. Nothing reported: "Nothing reported yet." in `body`, `muted`, padding 12.

## Status line

`Status.kt`

24 high, padding 12 at the sides, on `chrome`, `caption`. Before any arg was changed: "Render: no arg changed yet" in `muted`, without a dot. After: a dot of 7 in `ok`, gap 6, and "Render: 1.4 ms · median 1.2 ms of 2 changes" in `muted`. A render over the budget of 100 ms: the dot and the text in `error`, and the text ends with "· over the 100 ms budget".

## Controls panel

`Controls.kt`

300 wide, on `chrome`. A header of 40 with "Controls" in `callout` and, while any arg differs from its default or has an input error, an outlined button "Reset all". The args follow with a padding of 12 and a gap of 14 between them, and scroll.

One arg: a row 24 high with the name in `callout` and, while the arg differs from its default or has an input error, an outlined button "Reset". The control sits 6 below it. Reset clears only this field's edits and error. Reset all clears them for every field. What an arg refused is written under its control in `caption`, `error`. A story without args: "This story has no args." in `body`, `muted`, padding 12.

## Tests panel

`TestsPanel.kt`, `TestsState.kt`, `SideTab.kt`, `TestStatusMark.kt`

Takes the place of the controls panel, 300 wide on `chrome`, when the catalog has tests (`uilensRun` on a project with JVM tests). The header of 40 holds the tabs: "Controls" and "Tests" in `callout`, padding 3 / 8, corner 6, gap 4; the picked tab has the fill `fillChip` and `text`, the other is `muted`. On "Tests" the header ends with "Cancel" during a run and "Reload" otherwise.

- **Toolbar.** Padding 8, gap 4: an outlined button "Run story (n)" with the number of tests about the story on show, "Run all", and a chip "This story" that lists only those tests. A problem (the tests did not compile, the JVM did not start or ended early) is written under it in `small`, `error`.
- **Tree.** Rows of 28, corner 6, padding 8 at the sides, gap 6, 14 further in for each level, as the sidebar's. A group (a class, a parameterized test) has a chevron that folds it and its name in `callout`; a test its name in `body`. At the right the time of the last run in `caption`, `muted`, and the status mark: a glyph 14 wide in `smallStrong` — ○ not run, ◷ queued, ▶ running, ✓ passed, ✕ failed, ⊘ skipped, ■ cancelled — in `ok` for passed, `error` for failed, `accentInk` for queued and running, `muted` otherwise. A group shows the worst status under it. Selected: fill `selection`. The keyboard: the arrows move, Left and Right fold and unfold, Enter runs; a double click runs.
- **Details.** Under a hairline, 320 high, padding 12, gap 6, scrolls. The mark and the status word in `callout` in the status colour, and at the right "Run" or "Rerun" for exactly this test or group; the name in `callout`; the class and method in `caption`, `muted`; "Took 1.2 s" in `small`, `muted`, or for a group how many passed, failed and were skipped; the message of a failure in `small`, `error`; the images of a screenshot check (Expected, Actual, Diff), each 96 high, corner 6, outline `border`, on `editor`, with its role in `caption`, `muted`; under the message, for a screenshot check, the metrics in `small` on up to two lines ("2,431 of 2,962,440 pixels differ (0.08%) · in 132×24 at 129,580"); then Compare and Accept as golden (below); then the trace in `code`, `muted`. A click on an image opens it in the diff viewer: the diff alone, the other two side by side. Nothing selected: "Select a test to see how it ran." in `body`, `muted`.
- **Accept as golden.** `AcceptGolden` in `ScreenshotCheck.kt`, only for a failed check that left a golden and an actual image. An outlined button; its click asks "Write the actual image over <golden>.png?" in `small` with Accept and Cancel, the words above the buttons in the panel and before them in the viewer. Only Accept writes, through the adapter; then "Writing the golden…" in `muted`, "The golden is written. Run the test again to check it.", or the reason it was not in `error`. The result of the run stays: only the next run says whether the screen matches.
- **Diff viewer.** `DiffViewer.kt`, a popup over the whole window on `chrome`. A header of 40 (padding 12, gap 8): "Compare with golden" in `callout`, the test in `small`, `muted`, Accept as golden and Close. Under a hairline a toolbar (padding 12 / 8, gap 8): the modes as segments (Side by side, Overlay, Swipe, Diff), for Overlay and Swipe a slider 160 wide with its percent, then at the right Jump to change and the zoom: − , the zoom as a word 40 wide, +, and Fit when another zoom is on. The metrics in `small`, a hairline, then the images on `editor`, padding 24: side by side with "Golden" and "Actual" in `caption`, `muted` over them and 8 between; one over the other for Overlay and Swipe (the swipe line 2 wide in `accent`). Pixels stay square at every zoom. The box of the change is outlined 2 wide in `error`. Esc closes it.

### Outlined button

`OutlinedButton` in `Theme.kt`. The only button of the manager. 24 high, a pill, outline `borderStrong`, padding 10 at the sides, the label in `smallStrong`.

### Field

`Field.kt`. Text and numbers. 28 high, corner 6, fill `fillSubtle`, outline `border`, padding 8 at the sides, the value in `body`.

### Select

`SelectControl` in `Choices.kt`. A field with the picked option and a chevron of 16 at the right. Open, the options are listed under it at least as wide as the field: fill `elevated`, outline `border`, corner 6, a shadow, padding 4, gap 2. An option is 24 high, corner 6, padding 4 / 8, `body`. The picked one: fill `accent`, text `onAccent`.

### Switch

`SwitchControl` in `Choices.kt`, drawn from the look's `SwitchLook` (`Look.kt`). macOS: 36 × 20, a pill; on `accent`, off `borderStrong`, a knob of 16 in `onAccent`, 2 from the edge. Windows: 40 × 20, on `005FB8`, off white with a `767676` outline and a `515151` knob, knob 12, and the word "On" or "Off" at 14 after it, 12 away (a click on the word switches too). Linux: 46 × 26, on `008467`, off `737373`, knob 20. Web: 34 × 20, the track in the page's ink, a knob of 14 in its paper.

## Platform parts

The parts the look changes, all in `Look.kt` and drawn by the part's own file.

| Part | macOS | Windows | Linux | Web |
| --- | --- | --- | --- | --- |
| Sidebar heading | "UILens" | "Stories" | "Stories" | "Stories" |
| Search field | 28 high, corner 6, icon first | 32, corner 4, `FFFFFF` at 70 % with a `000000` 10 % outline, text 14, placeholder `5D5D5D`, the icon at the end; light in both themes, as the page draws it | 38, corner 9, `000000` at 28 % with a white 10 % outline, text 13, a focus ring of 2 in `3DDCB0` | 34, corner 8, paper with a `line` outline, placeholder at 13.5 in ink-3, a "/" key box (corner 4); "/" anywhere moves the focus to it |
| Main button of a panel (Reset all) | Outlined pill | Text, 14, `005EB8`, corner 4 | Text, `2663A6`, corner 8 | A box 30 high, corner 8, paper with a `line` outline |
| App bar | None | None (the system title bar) | None (the system title bar) | 48 high on paper with a `line` under it: "UILens" 14 semibold and "Component explorer" 12 in ink-2 |

The buttons of the panels' headers and toolbars (Clear, Run, Rerun, Compare, Close) stay outlined pills on every page.

### Range

`RangeControl.kt`. A slider 24 high: a round track of 4, `accent` up to the thumb and `border` after it, with a thumb of 14 in `accent`. 6 to the right of it, a field 72 wide with the number.

### Colour

`ColorControl.kt`. A swatch of 30, corner 6, outline `border`, that shows the colour over tiles; next to it a field with the colour as `#RRGGBB`, or `#AARRGGBB` when it is not opaque. A click on the swatch opens the picker under them and another closes it: a wheel of 180 for hue and saturation, then a bar for brightness and a bar for alpha, each 22 high and a pill, with a gap of 6. The thumbs are white rings.

### Alignment

`AlignmentControl` in `Choices.kt`.

- Along one axis, a row of segments: a container with a fill of `fillMedium`, corner 8, padding 2, gap 2; a segment has a padding of 2 / 10, corner 6 and its label in `body`. The picked one: fill `fillStrong` and an outline of 0.5 in `border`.
- On both axes, nine cells in three rows, as the position cells of the toolbar, and 6 to the right of them the name of the picked one in `body`, `muted`.

### Read-only

`ReadOnlyControl` in `Controls.kt`. An arg of a type no control edits: its value in `body`, `muted`, on two lines at most, and the type in `caption`, `muted`.

## The window in the sample

`samples/design-system/src/commonMain/kotlin/io/github/uilens/kmp/sample/Window.kt`

`AcmeWindow` is part of the sample's kit, not of the manager: an application window to show a whole screen in. The story `Design System / Screens / Contacts / Window` shows it at 400 × 480 on the Dark canvas.

Corner 12, fill and outline from the sample's theme (`F6F7F9` and `D5D9E0` in the frame), a shadow. A title bar 36 high on white, padding 12 at the sides: three buttons of 12 with a gap of 8 (close `FF5F57`, minimise `FEBC2E`, zoom `28C840`), the title centred in 13 medium, and at the right as much empty room as the buttons take, so that the title is in the middle of the window. A hairline, then the screen. Each button reports an action.
