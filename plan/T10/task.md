---
status: in progress
priority: P1
complexity: 4
readiness: 100%
agent: Claude Code / claude-opus-5-5
---

# T10. A look for each platform

The Figma file now has a page for each platform the catalog runs on: macOS, Windows, Linux and the web. They share the layout and differ in the window's frame, the surfaces, the search field, the main button of a panel and the switch. The catalog draws the macOS look everywhere. This task draws each platform's own.

Done means:

- `Manager` takes a `ManagerLook` (`MacOS`, `Windows`, `Linux`, `Web`); the desktop app picks it from the system it runs on.
- Each look takes its surfaces, hairlines, accent, sidebar heading, search field, panel button and switch from its page, in light and dark.
- The web look has its own app bar. On the desktop the system keeps the window's frame and its title is "UILens", as the pages draw it.
- `design/` links the four pages and lists where a look differs from its page.

## Execution plan

1. `uilens-manager/…/Look.kt`: `ManagerLook` and the per-look palette and parts; `ManagerTheme(dark, look)`.
2. `Sidebar.kt` (heading, search field), `Theme.kt` (panel button), `Choices.kt` (switch), `Manager.kt` (web app bar, the `look` parameter).
3. `uilens-desktop/…/Main.kt`: the look from `os.name`, the title "UILens".
4. UI tests: each look composes in both themes; the web bar shows only in the web look; the switch keeps its role and state.
5. Screenshots of the four looks in light and dark next to their Figma frames. Docs: `design/README.md`, `tokens.md`, `components.md`.

Check: `./gradlew build` passes and the look screenshots match the frames of each page.
