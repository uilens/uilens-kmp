---
status: in progress
priority: P1
complexity: 4
readiness: 100%
agent: Claude Code / claude-opus-5-5
---

# T3.2. Pixel-diff goldens and a diff viewer

T3.1 shows a failed screenshot check as three small images. That is enough to see that a screen changed, not where or by how much, and a golden that is right to change has to be copied by hand. This task makes a screenshot check measurable and the change reviewable in the catalog.

Done means:

- `checkStoryScreenshot` takes a tolerance: how far a channel may move before a pixel counts as changed, and what share of pixels may change before the check fails. The default is still an exact match.
- A failed check reports the count and the share of changed pixels and the box round them. The metrics travel from the check through the probe to the Tests panel.
- A click on an image of a failed check opens a full-size viewer over the catalog: side by side, overlay with an opacity slider, swipe, and the diff alone; zoom and scroll; a jump to the changed box; Esc closes it.
- "Accept as golden" writes the actual image over the golden only on an explicit click and a confirmation. It copies only PNG files, only onto the golden the check named, and never runs on its own.
- The viewer and the button are drawn in Figma in light and dark, for every platform page, and `design/` describes them.

## Execution plan

1. `uilens-core/…/Tests.kt`: `DiffMetrics(changed, total, box)` on `TestArtifactsError` and `TestResult`; the probe's JSON carries it.
2. `uilens-desktop/…/Screenshots.kt`: `ScreenshotTolerance(channel, ratio)`, metrics and the box in `compare`; the error carries them.
3. `uilens-junit/…/Probe.kt` and `ProcessTestAdapter`: read and write the metrics.
4. `uilens-manager`: `DiffViewer` (modes, zoom, scroll, jump, Esc) opened from an artifact; the metrics line in the details; `TestAdapter.acceptGolden`, with the guard in `ProcessTestAdapter`.
5. Tests: tolerance and metrics in uilens-desktop, the probe round trip in uilens-junit, the viewer and the accept flow in uilens-manager's UI tests, the guard's refusals.
6. Figma: viewer frames on each platform page, light and dark. Docs: `design/`, README.

Check: `./gradlew build` and `./gradlew -p samples/design-system build uilensIndex uilensTestSetup` pass; the live panel test opens the viewer and accepts a golden in a scratch copy.
