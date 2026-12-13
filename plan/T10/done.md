# T10. Done

`Manager` takes a `ManagerLook` (`MacOS`, `Windows`, `Linux`, `Web`) and draws the platform pages of the Figma file: each look brings its surfaces, hairline and accent (`LookColors`, which delegate every other colour to the macOS ones) and its parts (`LookParts`: the sidebar heading, the search field, the main button of a panel, the switch and, for the web, the app bar with "/" to search). The desktop app takes the look of the system it runs on, keeps the system's window frame and is titled "UILens"; `-Puilens.look=<look>` on `uilensRun` picks another. Translucent surfaces of the Windows and Linux pages are flattened onto the colour under them, as Compose draws no system backdrop.

Commit: "T10: draw each platform's look" on branch `t3.2-diff-viewer`, in the same PR as T3.2.

Checked:

- `LookTest` in `uilens-manager`: each look heads the sidebar as its page does and only the web look has an app bar; "/" moves to the search field and is text inside it; the Windows switch writes its state and a click on the word toggles it, the other switches write no word; each look keeps the text colours and changes only its surfaces.
- `SystemLookTest` in `uilens-desktop`: the look follows `os.name` and the `uilens.look` property, and an unknown value falls back to the system's.
- `LookShotsTest` in the sample (`UILENS_LOOK_SHOTS=1`): the four looks in both themes, compared by eye with Button / Default of each page.
- `./gradlew :uilens-core:check :uilens-junit:check :uilens-manager:check :uilens-desktop:check :uilens-gradle-plugin:check` and the sample's `check` pass.
- `design/` describes the four pages, the look colours (`tokens.md`), the platform parts (`components.md`) and where the code differs from them (`README.md`).
