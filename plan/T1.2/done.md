# T1.2. Done

Pull request: https://github.com/uilens/uilens-kmp/pull/3

## What was done

`uilens-core` now holds the model every other module shares, in common code and without Compose:

- `TitlePath`: the groups and the component a stories file is filed under, parsed from `Group/Subgroup/Component`.
- `StoryId`: derived from the title path and the story's name and nothing else, for example `design-system/buttons/primary-button--default`. Segments keep their `/`, so two titles that differ only in where they split get different ids.
- `StoryState`: default, loading, empty, error, or a project's own.
- `ArgType` (text, boolean, integer, decimal, enum, colour, alignment on one axis or on both, other) and `Control` (text, boolean, enum, number, range, colour, alignment, read-only). `ArgSpec` joins a name, a type and a control, and rejects a control that cannot edit the type.
- `StoriesMeta`, `StoryEntry` and `StoryIndex` with schema version 1. `StoryIndex.encode()` writes pretty-printed JSON; `StoryIndex.decode()` reads the version before anything else and throws `UnsupportedSchemaVersionException` for any other version or a missing one.

The index is an input file, so the model checks it on the way in: an id that does not follow from its title and name, a repeated id, a repeated arg name, a blank tag, an empty title segment.

Added beyond the task's list, because T1.3 and T1.9 need them: the `other` arg type with the read-only control (an arg whose type has no control is listed, not edited), and the axis of an alignment arg.

The convention plugin now turns on Kotlin's explicit API mode for every library module.

## What was reused

kotlinx.serialization for the JSON form, as the task names. Nothing in the workspace's `packages/` models stories or an index.

## How it was checked

- `./gradlew build` on macOS arm64: 20 tests in `StoryIdTest` and `StoryIndexTest` pass on jvm, android (host test), wasmJs (Node) and the iOS simulator; ktlint and detekt pass.
- CI for the pull request passes on both runners.
