---
status: todo
priority: P1
complexity: 4
readiness: 0%
agent:
---

# T2. Environment and simulated modes

A component has to be seen under different themes, locales and screens, and inside a phone or an OS window, without leaving the desktop app. This task adds the global settings and the simulated mobile and desktop modes.

Scope (`research.md` §7, phase 1, and Q3, Q5):

- A globals toolbar: theme, locale and RTL, font scale, density, viewport.
- UILens KMP's own locals for theme, locale and insets, with an adapter to Compose Multiplatform, because it has no public override for them in common code.
- A device catalog with frames UILens KMP draws itself: screen size, pixel ratio, safe areas, cutouts, system bars, orientation. Apple's device artwork may not be embedded.
- Desktop window chrome drawn for macOS, Windows and Linux: title bar, close, minimize and maximize buttons, menu, focused and inactive states, window size, HiDPI scale, light and dark OS theme.

The first piece, a screen story laid out at a fixed viewport and pixel ratio and shown at any zoom without changing its layout, is T2.1.

Done when one story renders in a phone frame, a tablet frame and a desktop window frame, and every toggle above changes the result.

Needs T1.

Check: open one story in each frame and switch every toggle; the fake safe areas and cutouts move the content as the device data says.
