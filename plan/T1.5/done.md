# T1.5. Done

PR: https://github.com/uilens/uilens-kmp/pull/6

## What was done

- `uilens-annotations`: `@UILensStories(title, tags)` marks a stories object, `@UILensIgnore` keeps an object or one story out of the catalog. `uilens-runtime` exports the module, so a project needs one dependency.
- `uilens-ksp`: a KSP2 processor. For each target it writes one object that implements `StoryRegistry` from T1.4 and lists the annotated objects by title, and the stories of each in source order. KSP promises no order for the files it reads, so the objects are sorted: the registry is the same on every machine. The name of the object comes from the option `uilens.registry` and is `uilens.generated.UILensRegistry` without it.
- Compile errors, each with the file and line where KSP knows them: a repeated story id (names both stories), `@UILensStories` on a declaration that is not an object, on an object that does not extend `Meta`, on a private object, a title that is not a valid path, a story in an object without the annotation, and an option that is not a package and a name.
- `uilens-ksp/fixture`: a multiplatform project that uses the processor as a user's project does. Its stories are in `commonMain`, and the registry is generated for jvm, wasmJs, android and both iOS targets.
- `StoryHostState.index()` in `uilens-runtime`: the index with the args of the stories the host has composed.
- `uilens.jvm-library` in `build-logic`: the convention for a module that runs on the build's JVM.

## Where this differs from the task

The task asks the processor to generate the index file with the arg types. It generates the registry only, and the index is built from the registry:

- KSP reads declarations, not function bodies. It sees `val Default by story { … }` as a property of type `Story`; the `state` and `tags` passed to `story(…)` and the `arg(…)` calls inside the body are expressions, and KSP processors "can't examine expressions or statements" (https://kotlinlang.org/docs/ksp-overview.html, read on 2026-12-02). An index written by the processor could hold the title, the tags of the object and the story names, and nothing else.
- The registry has the rest. `registry.index()` gives title path, tags and state without running a story, and `StoryHostState.index()` adds the arg types once the stories have composed. The fixture test checks both and that the result survives the JSON round trip of T1.2.
- The index as a file is the `uilensIndex` task of T1.6, which runs the generated registry on the JVM and writes that JSON.

Reading the arguments of `story(…)` at build time needs a compiler plugin, which the creator ruled out (`plan/README.md`).

## A shared source set

KSP is added per target (`kspJvm`, `kspWasmJs`, …) and not to `kspCommonMainMetadata`. The output of the metadata run would join the shared source set, and each target would then see the registry twice. With per-target runs each target compiles its own copy and common code cannot name the registry; the entry point of each platform passes it on. T1.6 does this wiring for the user.

## How it was checked

- `./gradlew build` on macOS: every module on jvm, wasmJs, android and iOS, ktlint and detekt.
- `UILensProcessorTest` (7 tests) runs KSP2 on sources in a temporary directory and compares the generated file and the error messages word for word. One of them gives the same objects in two file layouts and expects the order of the titles both times.
- `FixtureRegistryTest` (2 tests, JVM): the generated registry lists the stories that are not ignored, with title path, tags and state; after composing them through `StoryHost` the index lists the arg types (text, boolean, enum with its options).
- The fixture compiles the generated registry for all five targets, which is the check for the shared source set.

## What was reused

- Looked in the project and in `packages/` first: nothing there generates Kotlin or reads symbols.
- `TitlePath` and `StoryId` from `uilens-core` validate titles and build ids in the processor, so the build and the run cannot disagree about an id.
- `Meta.registered(…)` from T1.4 builds the entries; the generated code only calls it.
- KotlinPoet (`kotlinpoet-ksp`) writes the file and reports the source files to KSP for incremental builds.
- The tests call KSP2's own entry point (`KotlinSymbolProcessing`). The ready option was `kctfork`; its latest release, 0.15.0, embeds the Kotlin 2.4.21 compiler (https://github.com/ZacSweers/kotlin-compile-testing/blob/0.15.0/gradle/libs.versions.toml, read on 2026-12-02), one minor version behind this build. The direct call is one small file, and the fixture project compiles the generated code with the build's own compiler.
