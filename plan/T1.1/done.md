# T1.1. Done

Pull request: https://github.com/uilens/uilens-kmp/pull/1

## What was done

- **Gradle build.** The wrapper pins Gradle 9.9.3 with its SHA-256. `gradle/libs.versions.toml` pins Kotlin 2.5.0 and the Android Gradle plugin 9.5.3, the latest stable releases in their registries when the change was made. `mise.toml` pins the JDK (Temurin 21). Compose Multiplatform and KSP are left to T1.3 and T1.5, which first use them.
- **Convention plugin.** `uilens.kmp-library` in `build-logic/` sets the jvm, wasmJs, android, iosArm64 and iosSimulatorArm64 targets, the JDK toolchain, warnings as errors, `kotlin-test` for common tests, and applies ktlint and detekt. The Android namespace is derived from the module name; `minSdk` is 23.
- **`uilens-core`.** Applies the plugin and holds one smoke test, which T1.2 replaces.
- **CI.** `.github/workflows/ci.yml`: `ubuntu-26.04` runs `./gradlew build` (jvm, wasmJs, android, linters); `macos-26` compiles iosArm64 and runs the iOS simulator tests; a third job checks the commit subjects of a pull request. Actions are pinned by commit SHA.
- **Docs.** Rows in `toolchain.md`; the build command and what it needs in `README.md` and `AGENTS.md`.

## What was reused

The workspace's `shared-settings` package, as an included build, pinned in CI to its release 0.0.5.

- It covers: plugin and dependency repositories, the optional remote build cache, ktlint (`shared.settings.ktlint`) and detekt (`shared.settings.detekt`) with their shared rules.
- It does not cover: targets for a Compose-ready multiplatform library. Its `shared.settings.native` and `shared.settings.kmp` plugins are built for Kotlin/Native command-line programs, so the targets, the JDK toolchain and warnings as errors live in `uilens.kmp-library`.

The commit-subject check follows the one in the sibling project `aulo`. Nothing was reused from `pyrlyn/ci`: its composite actions are gone from `main`, and its CUE module has no release yet.

## How it was checked

- `./gradlew build` on macOS arm64 (Xcode 27.2): the smoke test passes on jvm, android (host test), wasmJs (Node) and the iOS simulator; ktlint and detekt pass.
- CI for the pull request, on commit `8d04a73`: `commits`, `ubuntu-26.04 (jvm, wasmJs, android)` and `macos-26 (ios)` pass. Run: https://github.com/uilens/uilens-kmp/actions/runs/46894118514

## Left open

- `shared-settings` writes its detekt config into `build/` while Gradle configures the build. After `./gradlew clean`, a build that reuses the configuration cache fails on `detekt`; `--no-configuration-cache` gets past it once. A clean checkout and CI are not affected. `AGENTS.md` describes the workaround; the fix belongs in `shared-settings`.
- Linking the iOS simulator test binary with Kotlin 2.5.0 prints about 300 `dsymutil` warnings, "could not open", about the standard library's cache. The build and the tests pass. It was not compared with an older Kotlin.
