# T1. Done

Closed by its subtasks. Each has its own report in `plan/T1.<n>/done.md`.

| Subtask | What | PR |
| --- | --- | --- |
| T1.1 | Gradle build, version catalog, CI | https://github.com/uilens/uilens-kmp/pull/1 |
| T1.2 | `uilens-core`: story model and index schema | https://github.com/uilens/uilens-kmp/pull/3 |
| T1.3 | `uilens-runtime`: story DSL and args state | https://github.com/uilens/uilens-kmp/pull/4 |
| T1.4 | `uilens-runtime`: story host, decorators, action log | https://github.com/uilens/uilens-kmp/pull/5 |
| T1.5 | `uilens-ksp`: story discovery, index and registry | https://github.com/uilens/uilens-kmp/pull/6 |
| T1.6 | `uilens-gradle-plugin`: stories source set and tasks | https://github.com/uilens/uilens-kmp/pull/7 |
| T1.7 | Sample design system with stories | https://github.com/uilens/uilens-kmp/pull/9 |
| T1.8 | `uilens-desktop`: window, sidebar, search, story view | https://github.com/uilens/uilens-kmp/pull/10 |
| T1.9 | Controls panel | https://github.com/uilens/uilens-kmp/pull/11 |
| T1.10 | Canvas mode and actions panel | https://github.com/uilens/uilens-kmp/pull/12 |
| T1.11 | Hot reload and render-time telemetry | https://github.com/uilens/uilens-kmp/pull/13 |
| T1.12 | End-to-end tests | https://github.com/uilens/uilens-kmp/pull/14 |
| T1.13 | The catalog as designed, and `design/` | https://github.com/uilens/uilens-kmp/pull/15 |

## What there is now

A project applies the Gradle plugin `io.github.uilens.kmp`, writes stories in `src/commonStories/kotlin` with the `Meta` DSL, and gets `uilensIndex` and `uilensRun`. `uilensRun` opens a desktop window with the stories as a tree, search, a tag filter, the picked story on a canvas with a background, a grid, a position and a zoom, a controls panel for text, boolean, enum, number, range, colour and alignment args, an actions panel, and a status line with the time a changed property took to show. Under Compose Hot Reload a change in a story's code shows in the open window. The window is built as the creator had it designed in Figma, in a light and a dark theme, and `design/` describes that design with a link to every screen.

## How the task's check was met

- The sample design system (`samples/design-system`) is browsed and its properties edited in the desktop application: `EndToEndTest` of the sample does it on every kind of control, and `EndToEndTest` of the Gradle plugin starts the real application from a fresh project.
- A property change renders in under 100 ms: `RenderTimeTest` changes every arg of every sample story and fails over that budget. Medians on the machine it was written on were between 0.6 and 1.5 ms by kind of control (`plan/T1.11/done.md`).

## Left out of T1

- Android has no stories source set yet.
- Hot reload follows a change in a story's body or in a component. A story renamed while the catalog runs breaks its composition until a restart (`plan/T1.12/done.md`); adding and removing a story were not tried.
- The render time ends when the story's drawing commands are made, not when the pixels are on the screen.
