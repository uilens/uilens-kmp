# Tokens

Colours, type and sizes of the catalog window. The names in the first column are the names of the variables and styles in the Figma file; the code column is the property of `ManagerColors` or `ManagerType` in `uilens-manager/src/commonMain/kotlin/io/github/uilens/kmp/manager/Theme.kt`.

Colours are `RRGGBB`; "α" is the opacity of a colour that is not opaque. Sizes are in dp, type in sp.

## Colours

| Figma variable | Light | Dark | Code | Used for |
| --- | --- | --- | --- | --- |
| `bg/editor` | `FFFFFF` | `1F1F24` | `editor` | The story column: header, toolbar |
| `bg/chrome-2` | `F4F5F7` | `1B1D22` | `chrome` | Sidebar, controls panel, actions panel, status line |
| `bg/elevated` | `FFFFFF` α 0.97 | `262B37` α 0.97 | `elevated` | What opens over the rest: the options of a select |
| `bg/fill` | `000000` α 0.05 | `FFFFFF` α 0.078 | `fill` | Search field, position cells, nine-point cells |
| `bg/fill-subtle` | `000000` α 0.03 | `FFFFFF` α 0.05 | `fillSubtle` | Value fields, the select |
| `bg/fill-medium` | `FFFFFF` α 0.122 | `FFFFFF` α 0.122 | `fillMedium` | The container of a row of segments |
| `bg/fill-medium-2` | `000000` α 0.08 | `FFFFFF` α 0.122 | `fillChip` | A chip that is off |
| `bg/fill-strong` | `000000` α 0.11 | `FFFFFF` α 0.141 | `fillStrong` | The picked segment |
| `bg/selection-2` | `007AFF` α 0.20 | `0A84FF` α 0.239 | `selection` | The selected tree row, a picked cell, a chip that is on |
| `border/subtle` | `000000` α 0.12 | `FFFFFF` α 0.122 | `border` | Hairlines between parts, the outline of a field and of a swatch |
| `border/strong` | `000000` α 0.18 | `FFFFFF` α 0.161 | `borderStrong` | The outline of a button, a switch that is off |
| `text/primary` | `1D2129` | `EEF2F8` | `text` | Text |
| `text/secondary` | `5C6577` | `A3ADBF` | `muted` | Paths, counts, tags, hints, the status line, icons |
| `text/tertiary` | `3A4252` | `C9D1DE` | `tertiary` | The label of a chip that is off |
| `text/ghost` | `8F959F` | `8A8F99` | `ghost` | The placeholder of the search field |
| `accent/default` | `0873E0` | `0873E0` | `accent` | A switch that is on, the picked option, the picked swatch's outline, the slider |
| `accent/ink-2` | `0A64C2` | `6CB6FF` | `accentInk` | The accent as text on the chrome: the label of a chip that is on, the `Loading` mark |
| `text/on-accent` | `FFFFFF` | `FFFFFF` | `onAccent` | Text and the knob on `accent` |
| `status/ok-2` | `1F9D5C` | `4FD98F` | `ok` | The dot of the status line |
| `status/error-2` | `D92D42` | `FF8E9A` | `error` | Errors, the `Error` mark, a late render |
| `status/busy` | `6A5CD8` | `BCB2FF` | `busy` | The mark of a state a project added |

### State marks

`ManagerColors.of(state)` gives the colour. A state UILens KMP knows is written as a name, a project's own as the project wrote it.

| State | Written | Colour |
| --- | --- | --- |
| Default | no mark | |
| Loading | `Loading` | `accent/ink-2` |
| Empty | `Empty` | `text/secondary` |
| Error | `Error` | `status/error-2` |
| A project's own, such as `offline` | `offline` | `status/busy` |

### Colours that are not variables

They do not change with the theme.

| What | Colour | Code |
| --- | --- | --- |
| Canvas background Light | `FFFFFF` | `CanvasSettings.fill` in `Canvas.kt` |
| Canvas background Dark | `1C1C1E` | `DarkFill` in `Canvas.kt` |
| Checkerboard | tiles of 11, `C9CBD1` on `FFFFFF` | `Checkerboard` in `Canvas.kt` |
| Grid lines on a light background | `0873E0` α 0.30 | `Canvas.kt` |
| Grid lines on a dark background | `6CB6FF` α 0.40 | `Canvas.kt` |
| Thumbs of the colour wheel and its bars | `FFFFFF` ring | `ColorControl.kt` |

## Type

The kit's face is Inter, and Roboto Mono for code. The code keeps the size, the line height and the weight, and uses the platform's faces.

| Figma style | Size / line | Weight | Code | Used for |
| --- | --- | --- | --- | --- |
| `Text/Body` semibold | 15 / 18 | 600 | `heading` | "UILens KMP" at the top of the sidebar |
| `Text/Callout` medium | 13 / 15.6 | 500 | `callout` | Group rows, the selected story row, the story's name in the header, panel titles, arg names |
| `UI/Body` | 13 / 18 | 400 | `body` | Story rows, values, the path in the header, hints |
| `UI/Small` | 12 / 16 | 400 | `small` | The text of the search field |
| `UI/Small` emphasized | 12 / 16 | 600 | `smallStrong` | Button labels |
| `UI/Caption` | 11 / 14 | 400 | `caption` | Counts, state marks, tags, action numbers, the status line, errors |
| `UI/Caption` bold | 11 / 14 | 700 | `captionBold` | Chips |
| `Code/Body` | 12 / 18 | 400, monospace | `code` | The calls in the actions panel |

## Sizes

| What | Size | Code |
| --- | --- | --- |
| Window | 1320 × 860 | `WindowSize` in `uilens-desktop/…/Main.kt` |
| Sidebar width | 280 | `Manager.kt` |
| Controls panel width | 300 | `Manager.kt` |
| Actions panel height | 180 | `Manager.kt` |
| Padding of a panel | 12 | `Inset` |
| Hairline | 1 | `Hairline` |
| Header of a panel, story header, toolbar | 40 high | `HeaderHeight` |
| Field | 28 high, corner 6 | `FieldBox` in `Field.kt` |
| Tree row | 28 high, corner 6 | `TreeRow.kt` |
| Outlined button | 24 high, pill | `OutlinedButton` |
| Chip | 18 high, pill | `Chip` in `Sidebar.kt` |
| Status line | 24 high | `Status.kt` |
| Corner of small parts: fields, rows, cells, swatches, options | 6 | |
| Corner of the segments' container | 8 | |

## Looks

The colours above are those of the macOS page, the reference look. Each other page swaps the surfaces, the hairline and the accent and keeps the rest; in the code they are `LookColors` in `Look.kt`, which delegate every other colour to the macOS ones. A translucent surface of a page is flattened onto the colour under it (see "Where the code differs from the design" in `README.md`).

| Look | Page colours | `editor` | `chrome` | `border` | `accent` |
| --- | --- | --- | --- | --- | --- |
| Windows light | window `F3F3F3`, panels `FFFFFF` at 50 % | `F3F3F3` | `F9F9F9` (the panel flattened on the window) | `000000` at 5.8 % | `0873E0` |
| Windows dark | window `202020`, panels `3A3A3A` at 30 % | `202020` | `282828` (flattened) | `FFFFFF` at 7 % | `6CB6FF` |
| Linux light | frame `E9F0EE` with glass fills | `D6DDDB` (flattened) | `CCD2D1` (flattened) | macOS's | macOS's |
| Linux dark | frame `0F191C` with glass fills | `2C3537` (flattened) | `3B4345` (flattened) | macOS's | macOS's |
| Web light | paper `FFFFFF`, paper-2 `F6F7F9`, line `E4E6EB` | `FFFFFF` | `F6F7F9` | `E4E6EB` | `335C8C` |
| Web dark | paper `121418`, paper-2 `16191E`, line `262A31` | `121418` | `16191E` | `262A31` | `A9C8EE` |

The web page's ink is `16181D` / `E6E4E0`, ink-2 `5A606B` / `A3A8B2`, ink-3 `717780` / `787E8A`.
