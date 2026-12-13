# T1.13. Done

PR: https://github.com/uilens/uilens-kmp/pull/15

## What was done

- **`design/`**, four files for an agent that has no Figma at hand. `README.md` says where the file is, how to use the description, where the code differs from the design and why, and what the design does not say. `tokens.md` has every colour in both themes with its name in Figma and in the code, the type and the sizes. `components.md` goes through the window part by part, with the file that draws each part. `screens.md` lists the 16 screens, each with a link to its light and its dark frame, the story it shows and the steps that bring the catalog to it.
- **`uilens-manager`** takes its colours, type and sizes from the design, in a light and a dark theme that follow the system: the sidebar with the search field, its icon and its clear button, the tag chips and the tree; the story header; the canvas toolbar; the actions panel; the status line with its dot; the controls panel and each kind of control. `Theme.kt` holds the colours and the type under the names the design gives them.
- **`uilens-desktop`**: on macOS the content is drawn under a transparent title bar, and the sidebar leaves room for the window's buttons. The window opens at 1320×860, the size of the frames.
- **The sample** has the story the design calls "a whole window as the story": `Contacts / Window`, the contacts screen inside `AcmeWindow`, a window with a title bar and its close, minimise and zoom buttons, each of which reports an action.
- **Figma**: the trees of the frames got the `Window` story and its counts, so that the design and the code show the same catalog.
- `AGENTS.md` has the rule that a change to how the manager looks starts from `design/` and changes it in the same pull request. This task closes T1: `plan/T1/done.md`.

## Where this differs from the design

`design/README.md` has the table with the reasons. In short: the platform's typefaces instead of Inter and Roboto Mono; the system's window buttons and corners on macOS, and the system's title bar elsewhere; an outline for the keyboard's place in the tree and a fill for the row under the pointer, which the design does not draw; one shadow under the options of a select; the colour wheel as `colorpicker-compose` draws it, with ring thumbs; the sample's own faces inside the stories.

Decided where the design and the code disagreed:

- A state UILens KMP knows is written with a capital (`Loading`, `Empty`, `Error`), as designed; a project's own state is written as the project wrote it.
- The selected row has its fill and no outline.
- The grid step is always in the toolbar, as designed, also while the grid is off.
- The window story has one control, `count`, as its frame shows.

## How it was checked

- The catalog on the sample was rendered off screen at 1320×860 for each of the 16 screens, in both themes, and put next to the frames from Figma. What differed and is not in the table above was changed in the code, or in Figma where the code was right (the trees).
- The real window on macOS, started with `uilensRunPlain` on the sample: the window's buttons sit in the free row at the top of the sidebar, with the heading under them. Other systems were not looked at; there the window keeps the system's title bar.
- `./gradlew build -Puilens.jbr=<JetBrains Runtime 25.0.2>` and `./gradlew -p samples/design-system build uilensIndex compileStoriesKotlinWasmJs` on macOS: warnings as errors, ktlint and detekt pass, all tests pass, the end-to-end tests of T1.12 among them.
- Tests that looked at what changed on purpose were changed with it: the state marks, the clear button of the search field, the counts with the new story, the index of the sample the manager is tested against.

## What was reused

- Looked in the project and in `packages/` first: there is no shared Compose theme or widget package in the workspace to take the kit from, and the manager stays on Compose Foundation alone, as T1.8 decided.
- The manager already had one text, one field and one choice composable; they were restyled in place, and the outlined button and the chip became one composable each instead of a look repeated per panel.
- The colour picker is still `colorpicker-compose`, the library T1.9 took; only what it lets be set was set.
- `AcmeWindow` is built from the sample's own theme and its `InTheme` decorator.
- No new dependency.
