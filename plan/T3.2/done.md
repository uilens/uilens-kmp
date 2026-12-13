# T3.2. Done

`checkStoryScreenshot` takes a `ScreenshotTolerance(channel, ratio)`; the default is still an exact match. A failed check reports `DiffMetrics`: the changed pixels, all of them, their share and the box round them, carried by `TestArtifactsError` through the probe's JSON to `TestResult`. The Tests panel shows them under the message, and Compare or a click on an image opens `DiffViewer` over the window: side by side, overlay with an opacity slider, swipe, or the diff alone, with zoom (Fit, 25 %–400 %), scrolling, the change outlined, a jump to it, and Esc to close. Accept as golden asks once more and only then writes, through `TestAdapter.acceptGolden`; `ProcessTestAdapter` copies a PNG of at most 256 MiB, never through a link, onto a golden that already exists inside the project, by a temporary file and an atomic move. A run never writes a golden.

Commit: "T3.2: compare a failed screenshot with its golden and accept it" on branch `t3.2-diff-viewer`, in the same PR as T10.

Checked:

- `ScreenshotsTest` in `uilens-desktop`: the metrics and the box of a real mismatch, the channel and ratio tolerances, refused ranges.
- `GoldensTest`: a copy onto the golden; refused for a file that is not a PNG, a target outside the project, a link, an unknown project and swapped roles.
- `ProcessTestAdapterTest`: the metrics arrive from a real JUnit run.
- `TestsPanelTest` in `uilens-manager`: the metrics line, the two-click accept and a refusal, no accept for a passed test, the viewer's modes, zoom and jump, the diff image opening Diff mode, Esc and Close, accepting from the viewer, the number formats.
- `DiffShotsTest` in the sample (`UILENS_LOOK_SHOTS=1`): a real failed check of the contacts screen, the panel and the viewer in every mode, in every look and theme, compared by eye with the Figma frames.
- `./gradlew :uilens-core:check :uilens-junit:check :uilens-manager:check :uilens-desktop:check :uilens-gradle-plugin:check` and the sample's `check` pass.
- Figma: on each platform page, "04 · Test runner" has the metrics and accept state and the diff viewer, light and dark (`design/screens.md` 20, 21; `design/README.md` lists every page's frames).

Not done: `LiveTestsPanelTest` does not open the viewer or accept a golden. Accepting there would write into the sample's own goldens, and a scratch copy of the sample for it is left for later; `DiffShotsTest` drives the viewer on a real failure instead.
