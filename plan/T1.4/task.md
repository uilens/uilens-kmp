---
status: in progress
priority: P0
complexity: 3
readiness: 100%
agent: Claude Code / claude-fable-5-2
---

# T1.4. uilens-runtime: story host, decorators and action log

Something has to put a story on screen the same way in the desktop app, in tests and later on agents. This task delivers that host.

- `StoryHost`: a composable that renders one story from a registry by id with its current args.
- The decorator chain: decorators from the meta and the story wrap the story, outermost first, in a fixed order.
- The action log: calls reported by `action(…)` are collected with their name and arguments, capped in size, and observable by a UI.
- A story that throws while composing shows an error in its place and does not take the host down.
- The registry interface that generated code implements (T1.5).

Done when a hand-written registry of two stories renders through `StoryHost` with decorators applied in order, and a failing story leaves the other one usable.

Needs T1.3.

Check: Compose UI tests assert the decorator order, the logged actions and the error placeholder.

## Execution plan

1. `StoryRegistry.kt`: `RegisteredStory` (a story with its title, id, tags and decorators), the `StoryRegistry` interface, a list-backed registry and `Meta.registered(title, tags)`.
2. `ActionLog.kt`: an observable log of the last calls, with their story, name, arguments and order.
3. `StoryHost.kt`: `StoryHostState` (one running instance per story, the action log), `StoryHost`, the decorator chain, the failure placeholder.
4. `DryRun.kt`: how a failing story is kept away from the composition that shows the others.
5. Verify: `StoryRegistryTest` in common code; `StoryHostTest` as Compose UI tests on jvm; `./gradlew build`.
