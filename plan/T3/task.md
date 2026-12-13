---
status: todo
priority: P1
complexity: 4
readiness: 0%
agent:
---

# T3. Tests and CI

Stories are only a testbed if they can be tested. This task turns stories into screenshot and interaction tests that give the same result on every run and work headless in CI.

Scope (`research.md` §7, phase 2, and Q1, Q2):

- Modes (fixed sets of global settings) and scenarios (a story plus steps and assertions).
- Screenshot checks on the off-screen Skia raster path for JVM, the iOS simulator and Wasm, with image comparison against goldens, written as assertions inside the project's own tests and run by their own engines through thin adapters, not by a runner of UILens KMP's own (the decision in `plan/README.md`). The Tests panel and the adapter for the desktop JVM are T3.1.
- A bridge to Roborazzi for Android, which renders differently from the Skia targets.
- A determinism kit: bundled fonts, pinned font rasterization, no network font fallback, an explicit clock, pinned density.
- Gradle tasks to record and verify goldens. Goldens are kept per platform and per host OS.
- Import of existing `@Preview` functions as stories.

Done when record and verify are green on Linux CI for JVM and Android, and on macOS CI for the iOS simulator, and a second run on the same host produces identical images.

Needs T1 and T2.

Check: record goldens, run verify twice in CI, and change one pixel-visible property to see verify fail.
