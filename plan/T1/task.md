---
status: in progress
priority: P0
complexity: 4
readiness: 100%
agent: Claude Code / claude-fable-5-2
---

# T1. Core and desktop catalog

Every other task builds on the story model, the runtime that hosts a story, and a client to look at it. This task delivers those, so a project can declare stories and browse them on the desktop.

Scope (`research.md` §3.2, §3.3 and §7, phase 0):

- `uilens-core`: the story model (story, meta, args, arg types, tags) and the index schema.
- `uilens-runtime`: the story host, the decorator chain and the action logger.
- `uilens-ksp` and `uilens-gradle-plugin`: discover stories, generate the index and the per-target registry, add the stories source set and a run task.
- `uilens-desktop`: sidebar with navigation, search, groups and tags; state variants such as loading, empty and error; a controls panel for text, boolean, enum, number or range, colour and alignment.
- Canvas mode with a background and a grid.
- Code hot reload on the desktop.
- Render-time telemetry for a property change.

Done when a sample design system can be browsed and its properties edited live in the desktop app, and the telemetry shows a property change rendering in under 100 ms.

## Execution plan

The work is split into subtasks, each sized for one change. T1 closes when all of them are closed.

| Subtask | What | Needs |
| --- | --- | --- |
| T1.1 | Gradle build, version catalog, CI | — |
| T1.2 | `uilens-core`: story model and index schema | T1.1 |
| T1.3 | `uilens-runtime`: story DSL and args state | T1.2 |
| T1.4 | `uilens-runtime`: story host, decorators, action log | T1.3 |
| T1.5 | `uilens-ksp`: story discovery, index and registry | T1.3 |
| T1.6 | `uilens-gradle-plugin`: stories source set and tasks | T1.5 |
| T1.7 | Sample design system with stories | T1.4, T1.6 |
| T1.8 | `uilens-desktop`: window, sidebar, search, story view | T1.7 |
| T1.9 | Controls panel | T1.8 |
| T1.10 | Canvas mode and actions panel | T1.8 |
| T1.11 | Hot reload and render-time telemetry | T1.9 |
| T1.12 | End-to-end tests | T1.11 |
| T1.13 | The catalog as designed, and `design/` | T1.12 |

T1.4 and T1.5 can run in parallel, and so can T1.9 and T1.10.

Names follow the workspace's Kotlin packages: Gradle group `io.github.uilens.kmp`, package `io.github.uilens.kmp`, plugin id `io.github.uilens.kmp`. `research.md` uses `dev.uilens` as a placeholder.

Check: run the desktop app against the sample project, change each kind of control, and read the render time from the telemetry.
