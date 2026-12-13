# T2.1. Done

A story can declare a `Viewport`; the canvas lays the screen out in it under its own density and draws it through one scale on both axes, so zoom, Fit and a window resize never change its layout, line breaks or export size. 100% is one logical pixel per logical pixel, "1:1 px" one screen pixel per display pixel; the canvas scrolls when the screen is bigger. Component stories keep their zoom. A popup of a screen matches it only at 1:1 px (`design/README.md`).

PR: https://github.com/uilens/uilens-kmp/pull/18 (commit "T2.1: lay a screen out at its own viewport and zoom it as one image").

Checked:

- `ViewportTest` in `uilens-manager` (6 tests).
- `ScreenTest` in `samples/design-system`: the contacts screen at 390×844 @3x at 100, 75, 50, 125, 150, 200%, Fit, 1:1 px and after a window resize keeps the size and line count of its message and the size and place of its button, has one scale on both axes, takes a click at the computed point on the same button, looks the same after a resize, and matches its goldens (macOS).
- `./gradlew build` and `./gradlew -p samples/design-system build`.
- Figma revision 2 of the catalog file: the screen at Fit and at 100% scrolled, light and dark (`design/screens.md` 16, 17).
