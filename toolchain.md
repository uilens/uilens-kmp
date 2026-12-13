# UILens KMP — toolchain

Versions are pinned in `gradle/libs.versions.toml`, `gradle/wrapper/gradle-wrapper.properties` and `mise.toml`, not here. A row is added in the same change that introduces the program or package.

The chosen stack is option A in `research.md` §5. A part of it is listed here once code uses it.

## Programs

| Program | How to install | Why here | Source |
| --- | --- | --- | --- |
| JDK (Temurin) | mise (`mise.toml`), the first of the two JDKs there | Runs Gradle; the JVM target's toolchain | https://github.com/adoptium/temurin21-binaries |
| Gradle | The wrapper (`./gradlew`) downloads it and checks its SHA-256 | Build | https://github.com/gradle/gradle |
| Android SDK (platform, build tools) | Android Studio or `sdkmanager`, which are not in mise; found through `ANDROID_HOME` | Builds the android target | https://developer.android.com/studio |
| Xcode | Mac App Store, which is the only source; not in mise | Builds and tests the iOS targets, on macOS only | https://developer.apple.com/xcode/ |
| Kotlin/Native toolchain | The Kotlin Gradle plugin downloads it into `~/.konan` | Compiles the iOS targets | https://github.com/JetBrains/kotlin |
| Node.js | The Kotlin Gradle plugin downloads it into the Gradle user home | Runs the wasmJs tests | https://github.com/nodejs/node |
| JetBrains Runtime | mise (`mise.toml`); `mise where java@jetbrains-25` gives its home. An IDE of JetBrains brings one too, and Compose Hot Reload downloads one when `compose.reload.jbr.autoProvisioningEnabled=true` | The JVM that can reload changed classes: `uilensRun` needs it for hot reload and runs without hot reload when there is none. The hot reload test runs on it (`UILENS_JBR`) | https://github.com/JetBrains/JetBrainsRuntime |
| Xvfb (`xvfb-run`) | Part of the GitHub runner image; CI only | A display for the Linux build, whose end-to-end tests open the catalog's window | https://gitlab.freedesktop.org/xorg/xserver |

## Gradle

| Package | Where | Source | Why here |
| --- | --- | --- | --- |
| Kotlin Gradle plugin (`org.jetbrains.kotlin.multiplatform`) | local | https://github.com/JetBrains/kotlin | Kotlin Multiplatform targets and compilation |
| Kotlin JVM Gradle plugin (`org.jetbrains.kotlin.jvm`) | local | https://github.com/JetBrains/kotlin | Modules that run on the build's JVM: the KSP processor |
| Android Gradle plugin (`com.android.kotlin.multiplatform.library`) | local | https://developer.android.com/build | The android target of a multiplatform library |
| Kotlin serialization compiler plugin (`org.jetbrains.kotlin.plugin.serialization`) | local | https://github.com/JetBrains/kotlin | Generates the serializers of the story model |
| Compose Multiplatform Gradle plugin (`org.jetbrains.compose`) | local | https://github.com/JetBrains/compose-multiplatform | Sets up Compose for every target of a module |
| Compose compiler plugin (`org.jetbrains.kotlin.plugin.compose`) | local | https://github.com/JetBrains/kotlin | Compiles `@Composable` functions |
| Compose Hot Reload Gradle plugin (`org.jetbrains.compose.hot-reload`) | local, compile only: a project gets it with the Compose Multiplatform plugin | https://github.com/JetBrains/compose-hot-reload | The task type `uilensRun` starts the stories with, so a change in their code shows in the open window |
| Compose Multiplatform `runtime`, `ui`, `foundation` | local | https://github.com/JetBrains/compose-multiplatform | Stories are composables; colour and alignment args are Compose UI types |
| Compose Multiplatform `desktop` | local | https://github.com/JetBrains/compose-multiplatform | The window of `uilens-desktop` and its event loop |
| Compose Multiplatform `ui-test` | local | https://github.com/JetBrains/compose-multiplatform | Compose UI tests, run on the desktop toolkit |
| KSP Gradle plugin (`com.google.devtools.ksp`) | local | https://github.com/google/ksp | Runs the processor in the fixture project |
| KSP `symbol-processing-api` | local | https://github.com/google/ksp | The API the processor is written against |
| KSP `symbol-processing-aa-embeddable`, `symbol-processing-common-deps` | local, tests only | https://github.com/google/ksp | KSP2 itself, to run the processor on sample sources in its tests |
| KotlinPoet (`kotlinpoet-ksp`) | local | https://github.com/square/kotlinpoet | Writes the generated registry |
| `colorpicker-compose` | local | https://github.com/skydoves/colorpicker-compose | The colour wheel and its brightness and alpha sliders in the controls panel |
| `kotlinx-serialization-json` | local | https://github.com/Kotlin/kotlinx.serialization | The JSON form of the story index |
| `java-gradle-plugin`, `maven-publish`, Gradle TestKit | local, part of Gradle | https://github.com/gradle/gradle | Build the Gradle plugin, publish the modules to the repository its tests resolve them from, and run those tests |
| JUnit Platform Launcher (`junit-platform-launcher`) | local, in `uilens-junit` | https://github.com/junit-team/junit-framework | Discovers and runs the project's JVM tests for the Tests panel and reports the engines' own events |
| JUnit Jupiter engine, JUnit Vintage engine | local, in `uilens-junit` (runtime) | https://github.com/junit-team/junit-framework | The engines the probe brings: Jupiter for JUnit 5 and 6 tests, Vintage for JUnit 4 tests, which Compose UI tests of a multiplatform project are (through `kotlin-test-junit`). Vintage is deprecated in JUnit 6 and still the only engine for JUnit 4 tests |
| JUnit Jupiter params, JUnit 4 (`junit:junit`) | local, the fixture tests of `uilens-desktop` | https://github.com/junit-team/junit-framework, https://github.com/junit-team/junit4 | Parameterized and same-named tests in both styles, for the adapter's tests |
| `kotlin-test` | local | https://github.com/JetBrains/kotlin | Tests in common code |
| `shared.settings` (workspace package `shared-settings`) | local, an included build | https://github.com/pyrlyn/packages | Plugin and dependency repositories, the optional remote build cache |
| `shared.settings.ktlint` (ktlint-gradle and the ktlint engine, versions pinned by `shared-settings`) | local, an included build | https://github.com/JLLeitschuh/ktlint-gradle | Kotlin formatting check |
| `shared.settings.detekt` (detekt, version pinned by `shared-settings`) | local, an included build | https://github.com/detekt/detekt | Kotlin static analysis |
