---
status: in progress
priority: P0
complexity: 3
readiness: 100%
agent: Claude Code / claude-fable-5-2
---

# T1.3. uilens-runtime: story DSL and args state

A user declares stories in Kotlin. This task delivers the DSL from `research.md` §3.3 and the state that holds a story's current arg values.

- `Meta` as the base of a stories object, with `val X by story { … }` and `val p by arg(default)` delegates, an optional explicit control, and a state variant per story.
- Arg values live in observable state per story instance: read by the story body, set from outside by name, and reset to defaults. Setting a value of the wrong type is rejected with an error the UI can show.
- Arg types are inferred from the default value for strings, booleans, numbers, enums, colours and alignments.
- `action("name")` returns a callback that reports its calls; the log itself is T1.4.

Done when a stories object written as in `research.md` §3.3 compiles in common code, and changing an arg from outside recomposes only that story.

Needs T1.2.

Check: Compose UI tests declare a story, change each kind of arg from outside and assert the new output; a wrong-typed value is rejected.

## Execution plan

1. Build: a `uilens.compose-library` convention plugin (the multiplatform one plus the Compose Gradle and compiler plugins) and the `uilens-runtime` module on top of `uilens-core`.
2. `Meta.kt`: `Meta`, `story { }` with its property delegate, `Story`, `Decorator` (declared here because `Meta` and `story` take them; applying them is T1.4).
3. `ArgsState.kt`: the observable arg values of one story instance, with set by name, reset and `ArgRejectedException`.
4. `StoryScope.kt`: `arg(default, control)` for each inferred type and `action(name)`.
5. `StoryInstance.kt`: one running story, its args and where its actions are reported.
6. Verify: `MetaTest` in common code on every target; `StoryArgsTest` as Compose UI tests on jvm; `./gradlew build`.
