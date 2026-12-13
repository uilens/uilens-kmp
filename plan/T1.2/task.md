---
status: in progress
priority: P0
complexity: 3
readiness: 100%
agent: Claude Code / claude-fable-5-2
---

# T1.2. uilens-core: story model and index schema

The catalog, the KSP processor, the clients and later the agents all need one shared description of a story. This task defines it.

- The model in common code: story id, title path (groups), tags, state variant (default, loading, empty, error or custom), meta (shared settings of a stories file), and arg types with their control kind (text, boolean, enum, number, range, colour, alignment).
- Stable story ids derived from the title path and the story name, so links and goldens survive reordering.
- The index schema: a serializable list of entries that describes every story without running it, with a schema version. Serialization through kotlinx.serialization.
- No Compose dependency in this module.

Done when the model and the index round-trip through JSON on every target and reject an index with an unknown schema version.

Check: common tests for id derivation, JSON round-trip and the version check pass on all targets.

## Execution plan

1. `gradle/libs.versions.toml`, `build-logic/`: kotlinx.serialization (JSON) and the Kotlin serialization compiler plugin; explicit API mode for every library module.
2. `uilens-core/src/commonMain`: `TitlePath`, `StoryId` (derived from the title path and the story name), `StoryState`, `ArgType`, `Control`, `ArgSpec`, `StoriesMeta`, `StoryEntry`, `StoryIndex` with `encode` and `decode`.
3. `uilens-core/src/commonTest`: id derivation, JSON round-trip, the schema version check, and what the model rejects.
4. `toolchain.md` rows.
5. Verify: `./gradlew build` on macOS (jvm, android host test, wasmJs, iOS simulator), then the pull request's CI.
