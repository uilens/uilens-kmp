---
status: in progress
priority: P1
complexity: 4
readiness: 100%
agent: Claude Code / claude-opus-5-5
---

# T2.1. Screens at a fixed viewport, zoom and pixel ratio

A whole screen has to be looked at as it is: laid out once at the size it is designed for, then shown smaller or larger without that layout changing. Today the canvas zooms by giving the story a larger `LocalDensity`, so the story is laid out again at every zoom level: rounding to pixels and text shaping at another pixel size can move a line break, and a screen that fills the canvas takes a new size when the window changes.

Done when:

- A story can declare a viewport: its width and height in dp and its pixel ratio (DPR). The viewport is part of the index.
- A story with a viewport is measured and laid out at exactly that size and that density, whatever the zoom and the window; the canvas then applies one visual scale to both axes.
- Fit scales the screen to the free area without stretching it; 100% is one dp of the screen to one dp of the editor ("logical 1:1"); a separate "1:1 px" puts one pixel of the screen on one physical pixel of the display. The toolbar labels both.
- Zoomed in, the canvas scrolls in both directions; clicks, the caret and selection, the grid and the story's popups line up with what is drawn.
- Zoom does not change the story's args, its line breaks, its breakpoints or the size of a screenshot of it.
- A story without a viewport (a component) behaves as before.

Check: on `Screens / Contacts`, a test lays the screen out at Fit, 50%, 100% and 200% and after a window resize, and compares the sizes and the line count of a reference text, the button a click lands on, and a screenshot taken at the fixed viewport and DPR.

## Execution plan

1. `uilens-core`: `Viewport(width, height, density)` and an optional `viewport` on `StoryEntry`; the index stays schema 1 (the field is optional).
2. `uilens-runtime`: `story(viewport = …)` in the DSL, carried by `RegisteredStory.entry()`.
3. `uilens-manager`: `CanvasSettings` gets a fit mode and a physical 1:1 mode; `Canvas` lays a story with a viewport out at a fixed size under `Density(viewport.density)` and draws it through one `graphicsLayer` scale, inside a canvas that scrolls; the toolbar gets Fit, 1:1 px and the viewport label.
4. `uilens-desktop`: a function that renders a story at its viewport off screen, for screenshots.
5. The sample: the contacts screen stories declare a phone viewport; `ViewportTest` in `uilens-manager` and a screenshot test in the sample.
6. `design/`: the toolbar, the canvas and the new screens; the Figma revision.
