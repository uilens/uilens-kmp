# Design

The catalog window of UILens KMP is designed in Figma. This folder describes that design for an agent that has no Figma at hand, and links every screen for one that has.

- File: [UILens KMP](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP), page "Catalog window". File key `6kv8BFiELyQpeqB5UZDx2S`.
- Built on the Pyrlyn UIkit: its colour variables, its type styles and its components.
- Two themes, light and dark. Every screen exists in both.
- Drawn at 1320×860, the size the desktop app opens its window at.

| File | Holds |
| --- | --- |
| [`tokens.md`](tokens.md) | Colours in both themes, type, the sizes used more than once, and the name each has in the code |
| [`components.md`](components.md) | Every part of the window: what it is made of, its sizes and states, and the file that draws it |
| [`screens.md`](screens.md) | The twenty screens, each with a link to its light and its dark frame, and how to get the same screen in the running catalog |

## Frame index for agents

[GitHub project: uilens/uilens-kmp](https://github.com/uilens/uilens-kmp)
· [Figma design file](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP)
· [Detailed reproduction steps](screens.md)

All frames below describe the catalog on the **Catalog window** page. Use the matching theme and story state when reviewing code or screenshot evidence. These are design references, not claims that an unimplemented state has shipped.

| Screen / state | Use it to review | Light | Dark |
| --- | --- | --- | --- |
| 0. Button / Default | Baseline catalog: tree, preview canvas and editable controls. | [4:139](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=4-139) | [4:374](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=4-374) |
| 1. Button / Loading · search | Loading story and search filtering. | [13:733](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=13-733) | [13:940](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=13-940) |
| 2. Button / Disabled · select open | Disabled story and an opened control dropdown. | [13:1028](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=13-1028) | [13:1278](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=13-1278) |
| 3. Card / Default · grid, custom background, colour picker | Grid, custom canvas background and colour picker. | [13:1377](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=13-1377) | [13:1664](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=13-1664) |
| 4. Card / Layout · alignment, read-only arg, zoom | Alignment control, read-only argument and viewport zoom. | [13:1791](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=13-1791) | [13:2110](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=13-2110) |
| 5. Text Field / Default · actions, background not a colour | Action log and the non-colour background option. | [13:2256](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=13-2256) | [13:2550](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=13-2550) |
| 6. Text Field / Error · tag filter | Validation error and tag filtering. | [13:2667](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=13-2667) | [13:2873](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=13-2873) |
| 7. Text Field / Empty · checkerboard | Empty input and transparency checkerboard. | [13:2961](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=13-2961) | [13:3193](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=13-3193) |
| 8. Contacts / Default | Full sample page with normal data and interactive controls. | [11:345](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=11-345) | [11:639](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=11-639) |
| 9. A whole window as the story | Complete window as an isolated story, including window chrome. | [11:784](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=11-784) | [11:1067](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=11-1067) |
| 10. Contacts / Loading · no args | Loading page when a story exposes no arguments. | [14:1943](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=14-1943) | [14:2181](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=14-2181) |
| 11. Contacts / Empty | Empty-data Contacts page, distinct from an empty catalog. | [14:2285](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=14-2285) | [14:2496](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=14-2496) |
| 12. Contacts / Error · changed arg, late render | Error-state page, controls update and slow-render indicator. | [14:2589](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=14-2589) | [14:2845](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=14-2845) |
| 13. Contacts / Offline · read-only arg | Offline view with a read-only argument. | [14:2952](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=14-2952) | [14:3211](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=14-3211) |
| 14. Search without a match | Search query has no matching stories. | [14:3328](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=14-3328) | [14:3529](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=14-3529) |
| 15. Empty project | Project opened without any registered stories. | [14:3610](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=14-3610) | [14:3742](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=14-3742) |
| Control sheets | Reference for individual control states, labels, and focus styling. | [6:259](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=6-259) | [6:463](https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=6-463) |

## How to use it

- Changing how the catalog looks: read `components.md` for the part, take colours and type from `tokens.md`, and open the frame from `screens.md` that shows the part in use. In the code the colours are `ManagerColors` and the type is `ManagerType`, both in `uilens-manager/src/commonMain/kotlin/io/github/uilens/kmp/manager/Theme.kt`. A part does not name a colour of its own: it takes one from the theme.
- A link to a frame is `https://www.figma.com/design/6kv8BFiELyQpeqB5UZDx2S/UILens-KMP?node-id=<id>` with the `:` of the node id written as `-`. With the Figma MCP server, pass the file key and the node id as they are in `screens.md`.
- The design and the code show the same catalog: the stories of `samples/design-system`. A change to those stories that the tree shows (a story added, renamed or removed) is made in the frames too.
- When the design changes, change these files in the same pull request as the code. When the code has to differ from the design, add the difference to the list below and say why.
- To look at the code next to a frame, run `./gradlew -p samples/design-system uilensRun` and follow the steps `screens.md` gives for the frame.

## Where the code differs from the design

| What | Design | Code | Why |
| --- | --- | --- | --- |
| Typefaces | Inter, and Roboto Mono for code | The platform's own sans-serif and monospace faces, at the design's sizes, weights and line heights | The manager ships no font files |
| Window frame | A window with round corners (26) and the three window buttons at the top of the sidebar | On macOS the content is drawn under a transparent title bar and the sidebar leaves 20 free at its top; the buttons and the corners are the system's. On other systems the window keeps the system's title bar and the sidebar starts with the heading | A window draws its own buttons only by giving up the system's behaviour |
| Keyboard's place in the tree | Not drawn | The row the arrow keys are on has a 1 outline in `accent` while it is not the selected row | The tree is used from the keyboard, and the place has to be seen |
| Row under the pointer | Not drawn | A tree row under the pointer is filled with `fill` | The same |
| Shadow of the options of a select | Two shadows: 0/16 blur 40 black 40 %, 0/1 blur 3 black 24 % | One elevation shadow of 16 | Foundation draws one shadow for an elevation |
| Colour wheel and its two bars | Drawn in the kit's look | Drawn by `colorpicker-compose`, with the design's sizes, a hairline in `border` round the bars and ring thumbs | The wheel is a library's; only what it lets be set is set |
| Faces of the sample's stories | Inter | The platform's face | The same as for the manager |
| A popup of a screen | Not drawn | Opens at its anchor at every zoom, drawn at the screen's own density: the same size as the screen only at 1:1 px | A popup is a layer of the window, outside the scaled screen; scaling it too would need its own window per zoom |
| The Tests panel's images | Small copies of the screen | The PNG files the test wrote, scaled to 96 high | The design has no images to show |

## What the design does not say

Nothing here is drawn in a frame. The code decides, and a later design may replace it.

- Scrolling: the tree, the controls and the actions scroll without a visible bar.
- Focus in a text field: the caret alone.
- Windows narrower than the design: the toolbar and the panels scroll; nothing reflows.
