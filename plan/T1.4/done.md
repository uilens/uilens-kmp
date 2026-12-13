# T1.4. Done

Pull request: https://github.com/uilens/uilens-kmp/pull/5

## What was done

`uilens-runtime` can now put a story on screen:

- `StoryRegistry` is the interface generated code will implement (T1.5): the stories of a project in catalog order, found by id. `RegisteredStory` joins a story with its title path, id, tags and decorators. `Meta.registered(title, tags)` turns a stories object into registry entries, and `StoryRegistry(list)` is a ready registry that rejects a repeated id. `registry.index()` gives the `StoryIndex` of T1.2.
- `StoryHost(state, id)` renders one story with its current args inside its decorators: those of the stories object first, then the story's own, outermost first.
- `StoryHostState` keeps one running instance per story, so arg values survive while another story is shown, and owns the `ActionLog`.
- `ActionLog` collects the calls reported by `action(…)` with their story, name, arguments and a running number. It is Compose state, keeps the last 200 calls by default, and can be cleared.
- A story that throws while composing is replaced by a message with its id and the reason; the caller can pass its own placeholder and receives the `StoryFailure`. An id the registry does not have is shown the same way. The story is tried again when one of its args changes or is reset.

## How a failing story is contained

Compose has no error boundary. An exception thrown inside a composition leaves the `Recomposer` in an error state it never leaves, and every composition under it stops updating (checked in the source of `Recomposer.processCompositionError`, https://github.com/androidx/androidx/blob/androidx-main/compose/runtime/runtime/src/commonMain/kotlin/androidx/compose/runtime/Recomposer.kt, read on 2026-12-02; a `try`/`catch` around a composable call does not compile). Catching the exception of a subcomposition is therefore not enough.

So the host composes a story twice. First as a dry run: in a composition of its own that no recomposer drives, with a discarding applier, whose changes are abandoned. Nothing is emitted and no effect starts. Only when the dry run passes does the story compose for real. After an arg change the host runs the dry run again before the story recomposes, because it reads the args' version above the story.

What this does not catch, and `StoryHost` says so in its documentation: an exception thrown later when the story recomposes on state of its own, during layout or drawing, in an effect or an event handler, and in content that composes during layout (items of a lazy list, `BoxWithConstraints`). Containing those needs the story in a scene of its own with its own recomposer, which is platform code; it is noted in `ideas.md`.

`ControlledComposition(applier, parent)`, which the dry run uses, is marked `@TestOnly` in the Compose runtime. It is the only public way to compose without applying.

## What was reused

- `StoryEntry`, `StoryIndex`, `StoryId` and `TitlePath` from `uilens-core`; `StoryInstance` and `ArgsState` from T1.3. The registry adds no second description of a story.
- Compose's own `mutableStateListOf` for the log.
- Nothing in the workspace's `packages/` hosts stories or logs actions.

## How it was checked

- `./gradlew build` on macOS arm64.
- `StoryHostTest` (7 Compose UI tests, jvm): decorator order; args kept while another story is shown; logged actions with the cap; a throwing story shows its error and its neighbour still reacts to arg changes; a story broken by an arg change shows the error, its neighbour goes on, and it comes back when the arg is fixed or reset; the caller's placeholder gets the failure and an unknown id is reported; the dry run runs none of the story's effects.
- `StoryRegistryTest` (4 tests) on jvm, android (host test) and the iOS simulator: ids, tags and decorators of registered stories, lookup and index, a repeated id, the log's cap and numbering.
- CI for the pull request passes on both runners.
