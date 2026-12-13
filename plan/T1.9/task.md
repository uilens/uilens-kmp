---
status: in progress
priority: P0
complexity: 3
readiness: 100%
agent: Claude Code / claude-fable-5-2
---

# T1.9. Controls panel

Live property editing is the core of the product. This task adds the side panel that edits a story's args.

- One control per kind: text field, switch, select for enums, number field, range slider, colour picker with hex input, alignment picker (start, centre, end and the nine-point grid).
- The panel is generated from the story's arg types; an arg without a known control is shown read-only with its type.
- A change applies to the running story at once, without a rebuild. Reset one arg or all of them.
- Invalid input (a malformed colour, a number out of range) is shown at the control and not applied.

Done when every arg of the sample's stories can be changed from the panel and the story updates as the user types or drags.

Needs T1.8.

Check: UI tests change each control kind and assert the rendered story; invalid input leaves the story unchanged.

## Execution plan

1. Look for a ready colour picker and for controls that can be reused; decide what is written here.
2. `uilens-manager`: `ControlsPanel` next to the canvas, built from `ArgsState.all` of the story on show. One control for each `Control` kind: text field, switch, select, number field, range slider with a number field, colour (hex field and wheel), alignment (three segments or the nine-point grid), and a read-only row with the type.
3. Input goes to the arg through `ArgsState.set`; a value the arg turns down is shown under the control with the reason the arg gives, and the story keeps its value. Reset for one arg and for all.
4. Tests: the pure parts (hex codes, range steps, number text) in `commonTest`; UI tests in `jvmTest` that change each control kind and read the rendered story, and that check invalid input leaves it unchanged; one test of the desktop catalog.
5. `AGENTS.md`, `README.md`, `toolchain.md`, the closing report.

Verify: `./gradlew build`; `./gradlew -p samples/design-system build uilensIndex`; the panel rendered to images in both themes and looked at.
