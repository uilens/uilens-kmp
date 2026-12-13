---
status: in progress
priority: P0
complexity: 2
readiness: 80%
agent: Claude Code / claude-fable-5-2
---

# T1.1. Gradle build, version catalog and CI

Nothing can be built yet. This task sets up the Gradle build that every later subtask adds a module to.

- Gradle wrapper, `settings.gradle.kts` and a version catalog with the latest stable versions of what this task uses (Gradle, Kotlin, the Android Gradle plugin), checked against their registries on the day of the change. Compose Multiplatform and KSP are pinned by the subtasks that first use them (T1.3, T1.5).
- Reuse the workspace's shared Gradle settings package (`shared-settings`) instead of writing new settings logic; say in the report what it covers and what it does not.
- A convention plugin in `build-logic/` for UILens KMP's multiplatform libraries: targets jvm, wasmJs, android, iosArm64 and iosSimulatorArm64 from the start, so JVM-only APIs cannot creep into common code; warnings as errors; a Kotlin linter.
- Group `io.github.uilens.kmp`. Empty `uilens-core` module to prove the plugin works.
- `.gitignore`, and a CI workflow that builds and tests on Linux for jvm, wasmJs and android, and on macOS arm64 for iOS.
- Rows in `toolchain.md` for every program and package added.

Done when a clean checkout builds with one command, locally and in CI.

Check: `./gradlew build` passes locally; the CI run for the pull request is green on both runners.

## Execution plan

1. `settings.gradle.kts`: include `build-logic` and the workspace's `shared-settings` (repositories, ktlint, detekt); one module, `:uilens-core`.
2. `gradle/libs.versions.toml` and the Gradle wrapper, with versions read from services.gradle.org, Maven Central and Google's Maven repository.
3. `build-logic/`: the `uilens.kmp-library` convention plugin (targets, warnings as errors, lint).
4. `uilens-core`: applies the plugin; one smoke test in `commonTest` that every target compiles and runs.
5. `.gitignore`, `.editorconfig`, `mise.toml` (the JDK), `.github/workflows/ci.yml`.
6. `toolchain.md` rows; the build command in `AGENTS.md` and `README.md`.
7. Verify: `./gradlew build` on this Mac (all targets, iOS simulator tests included), then the pull request's CI.
