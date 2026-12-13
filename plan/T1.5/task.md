---
status: in progress
priority: P0
complexity: 4
readiness: 100%
agent: Claude Code / claude-fable-5-2
---

# T1.5. uilens-ksp: story discovery, index and registry

Stories must be found at build time, so the catalog can list them before any story runs. This task writes the KSP2 processor.

- `uilens-annotations`: `@UILensStories(title, tags)` and `@UILensIgnore`.
- `uilens-ksp`: finds annotated stories objects and their `story` properties, and generates a registry per target that implements the interface from T1.4, plus the index file in the schema from T1.2.
- Works with a stories source set that several targets share, without generating a symbol twice. `research/kmp_compose_tooling.md` records this as a known rough edge of KSP2 in multiplatform builds.
- Clear compile errors for a duplicate story id, an annotated declaration that is not an object, and a story outside an annotated object.

Done when a multiplatform test project with stories in a shared source set builds for jvm and wasmJs, and the generated index lists every story with its title path, tags, state and arg types.

Needs T1.3.

Check: processor tests compile sample sources and compare the generated index and registry; each error case fails the build with its message.

## Execution plan

1. `uilens-annotations`: `@UILensStories(title, tags)` and `@UILensIgnore`, for every target; `uilens-runtime` exports them.
2. `build-logic`: `uilens.jvm-library`, the convention for a module that runs on the build's JVM only.
3. `uilens-ksp`: `UILensProcessorProvider` (option `uilens.registry`), `UILensProcessor` (finds the stories objects, reports the errors), `RegistryWriter` (KotlinPoet).
4. Processor tests run KSP2 itself on sample sources: the generated registry, and each error with its message.
5. `uilens-ksp/fixture`: a multiplatform project with stories in the shared source set and the processor on every target; its test reads the generated registry and the index.
6. `StoryHostState.index()`: the index with arg types, which only a composed story can give.

Verify: `./gradlew build` (all targets, the processor tests and the fixture).
