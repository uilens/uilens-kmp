# KMP / Compose Multiplatform tooling landscape for UILens KMP

All sources checked 2026-12-02 unless another date is given. GitHub release data comes from the GitHub REST API (`gh api repos/<owner>/<repo>/releases`), queried 2026-12-02. "Page date" means the footer date on a kotlinlang.org page, which is probably the last-modified date but is not labelled as such.

## 1. Compose Multiplatform version, platform status, rendering, text and pixel differences

### Takeaway
Compose Multiplatform (CMP) 1.13.0 is the current stable release (published 2026-12-01, Kotlin 2.4.20). Android, iOS and Desktop are Stable. Web on Kotlin/Wasm is still Beta; the official docs list no CMP stability level for Kotlin/JS. On Desktop, iOS and Web, Skia is bundled through Skiko. On Android, Compose uses the platform renderer. Text and pixels are not guaranteed identical across platforms, so screenshot goldens must be kept per platform, and per host OS on Desktop.

### Cited Findings
- **CMP 1.13.0** is the latest stable release (01 Dec; the API confirms the year is 2026). Earlier stable releases: 1.12.2 (15 Oct), 1.12.1 (22 Sep), 1.12.0 (25 Aug). The 1.13 line went through alpha01 (10 Sep) → beta01/02 → rc01 (18 Nov). — [CMP releases](https://github.com/JetBrains/compose-multiplatform/releases)
- **1.13.0 uses Kotlin 2.4.20.** Minimum Kotlin is 2.4.0 for Kotlin/Native and 2.4.20 for Kotlin/JS and Kotlin/Wasm. Android minSdk is raised to 24, and compileSdk 37.1 is required. — [CMP releases](https://github.com/JetBrains/compose-multiplatform/releases)
- **1.13.0 dependency versions:** Runtime, UI, Foundation, Material and Material3 are 1.13.0 (Material3 is based on Jetpack Material3 1.5.0). Lifecycle 2.11.0, Navigation 2.10.0, Navigation3 1.2.0, Savedstate 1.4.0. — [What's new in CMP 1.13](https://kotlinlang.org/docs/multiplatform/whats-new-compose-113.html) (page date 01 Dec 2026)
- **APIs promoted to Stable in 1.13:** `ComposeUIView()` and `ComposeUIViewConfiguration` on iOS; `ComposeViewportConfiguration` and the `preload*` resource APIs on Web. WebGL interop (`WebGLRenderTarget`) is new and Experimental. — [What's new in CMP 1.13](https://kotlinlang.org/docs/multiplatform/whats-new-compose-113.html)
- **Desktop in 1.13:** a new `aot {}` block (AppCDS/AOT). Cold start on macOS (M1 Ultra) dropped from 2017 ms to 424 ms, with JBR 25 recommended. JRE fonts are now stripped by default (`stripJreFonts`). New `skiko.rendering.macos.metalSynchronousLiveResize` and `...direct3DSynchronousLiveResize` flags. — [What's new in CMP 1.13](https://kotlinlang.org/docs/multiplatform/whats-new-compose-113.html)
- **CMP UI stability table:** Android Stable, iOS Stable, Desktop (JVM) Stable, Web on Kotlin/Wasm **Beta**. Kotlin/JS is absent from the CMP table. In the core KMP table, Kotlin/JS is Stable and Kotlin/Wasm is Beta. — [Stability of supported platforms](https://kotlinlang.org/docs/multiplatform/supported-platforms.html) (page date 10 Sep 2025, so possibly stale)
- **Web moved to Beta in CMP 1.9.0 (Sep 2025).** I found no announcement that Web reached Stable in 2026. — [JetBrains blog, CMP 1.9.0 web Beta](https://blog.jetbrains.com/kotlin/2025/09/compose-multiplatform-1-9-0-compose-for-web-beta/) (WebFetch returned 403; the fact comes from search snippets and the docs table above)
- **Skiko is the bundled Skia wrapper.** v0.158.0-alpha04 was published 2026-12-01. CMP 1.12.2 moved Skia to Milestone 150. — [Skiko releases via GitHub API](https://github.com/JetBrains/skiko/releases); the Skia m150 note comes from a search snippet of [What's new in CMP 1.12](https://kotlinlang.org/docs/multiplatform/whats-new-compose-112.html) (**unverified**, page not fetched)
- **Offscreen rendering uses CPU raster on every Skiko platform.** `ImageComposeScene` lives in `compose/ui/ui/src/skikoMain` (shared by Desktop, iOS and Web) and creates `Surface.makeRasterN32Premul(width, height)`. Its `render(nanoTime: Long = 0)` takes an explicit time to drive frames. — [ImageComposeScene.skiko.kt, jb-main](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui/src/skikoMain/kotlin/androidx/compose/ui/ImageComposeScene.skiko.kt)
- **Roborazzi records Desktop goldens per host OS.** Its docs say Desktop rendering uses the host's Skia, so golden images are per-platform. — [Roborazzi README](https://github.com/takahirom/roborazzi)
- **Community reports of text differences (all unverified).** Users report that letter spacing and default font weight differ between Compose (Skia) on iOS and native iOS. `LineHeightStyle.Alignment` was reported unsupported on multiplatform. One team pins screenshot tests to macOS CI runners because font rendering differs a lot across OSes. — [Kotlin Slack thread 1](https://slack-chats.kotlinlang.org/t/22921291/hello-i-have-a-question-about-font-rendering-on-ios-it-is-ve?t=v2), [Kotlin Slack thread 2](https://slack-chats.kotlinlang.org/t/2488957/maybe-it-s-just-platform-specific-if-i-run-the-tests-on-maco), [Kotlin Slack thread 3](https://slack-chats.kotlinlang.org/t/16713429/has-anyone-managed-to-get-text-to-display-identically-betwee?t=v2) (all **unverified**)
- **Web downloads a fallback font by default.** CMP 1.13 adds a configurable `fontFallbackUrl`; the default source is Google Fonts, and `null` disables the download. This matters for deterministic web rendering. — [What's new in CMP 1.13](https://kotlinlang.org/docs/multiplatform/whats-new-compose-113.html)

### Inferences
- UILens KMP can treat Desktop, iOS and Web as one rendering family (Skiko raster), with Android as a separate family. A story will not be pixel-identical between the two families, and Desktop goldens also depend on the host OS fonts. To get stable screenshots, UILens KMP should bundle its own fonts and pin one CI OS.
- On Web, the default Google Fonts fallback download is a source of nondeterminism and a network dependency. UILens KMP should set `fontFallbackUrl = null` or self-host the fonts.

### Gaps
- I found no official JetBrains document comparing text shaping (HarfBuzz/Skia paragraph versus Android Minikin) or listing known pixel differences between Android and Skiko.
- I found no official Stable date for Web, and no official CMP stability statement for Kotlin/JS.

## 2. Compose @Preview in common code, IDE support, and preview scanners

### Takeaway
Since CMP 1.10, `androidx.compose.ui.tooling.preview.Preview` is a multiplatform annotation that works in `commonMain`. IDE rendering still goes through the Android target. ComposablePreviewScanner (0.11.0, released 2026-12-01) can find `@Preview` functions on the Android and JVM classpaths, including CMP common previews, and invoke them. Showkase is Android-only. Google's preview screenshot testing is Android-only and is moving to AGP test suites. Reusing `@Preview` functions as stories is practical: Roborazzi and ComposablePreviewScanner already do it for screenshots.

### Cited Findings
- **Common `@Preview`.** `androidx.compose.ui.tooling.preview.Preview` became multiplatform in CMP 1.10 (artifact `org.jetbrains.compose.ui:ui-tooling-preview`). The old `org.jetbrains.compose.ui.tooling.preview.Preview` was deprecated in 1.10.
- **Previews need an Android target.** Previews rely on Android libraries, so a project needs an Android target to use them in common code. The docs list these supported parameters: `name`, `group`, `widthDp`, `heightDp`, `locale`, `showBackground`, `backgroundColor`.
- **IDE support.** Previews render through the Kotlin Multiplatform IDE plugin (Marketplace ID 14936) in IntelliJ IDEA or Android Studio. AGP 9 `androidLibrary {}` support "expected in IntelliJ IDEA in Q1 2026".
- **Gaps in that page.** It does not cover `PreviewParameter`, multipreview, or a desktop-only preview.
- Source for the four facts above: [CMP previews docs](https://kotlinlang.org/docs/multiplatform/compose-previews.html) (page date 04 Mar 2026)
- **Google's view.** "Previews for Jetpack Compose are also available for JetBrains' Compose Multiplatform from the `commonMain` source set." — [Android KMP page](https://developer.android.com/kotlin/multiplatform)
- **ComposablePreviewScanner (sergio-sastre)**
  - Latest release 0.11.0, 2026-12-01; previous 0.10.1, 2026-11-20. — [GitHub API](https://github.com/sergio-sastre/ComposablePreviewScanner)
  - Built on ClassGraph (bytecode classpath scanning).
  - Scans `androidx.compose.ui.tooling.preview.Preview` on the Android and Desktop/JVM targets.
  - CMP common previews can be found, but tests must run from an Android or Desktop target.
  - Also scans Glance previews (0.7.0+) and Wear Tile previews (0.10.0+).
  - Supports `@PreviewParameter`, multipreviews (`@PreviewScreenSizes`, `@PreviewFontScales`, `@PreviewLightDark`, custom ones), and `@PreviewWrapper` (0.9.0+).
  - Builder API: `scanPackageTrees`, `includePrivatePreviews`, `filterPreviews`, `getPreviews()`. A scan can be dumped to JSON (`scanFile`, plus a Gradle dump task in 0.11.0). Previews are invoked as `preview()` inside a snapshot lambda.
  - Integrates with Paparazzi, Roborazzi (Android since 1.22.0, Desktop since 1.70.0), Shot, Dropshots and Android-Testify.
  - Source: [ComposablePreviewScanner README](https://github.com/sergio-sastre/ComposablePreviewScanner)
- **Showkase (Airbnb)**
  - Latest release 1.0.5, 2025-08-05; repo last pushed 2026-10-26. — [GitHub API](https://github.com/airbnb/Showkase)
  - Android annotation processor (kapt or KSP, `com.airbnb.android:showkase-processor`). Stacked `@Preview` plus `@ShowkaseComposable` is KSP-only. The README does not mention KMP or iOS. — [Showkase README](https://github.com/airbnb/Showkase)
- **Android Compose Preview Screenshot Testing**
  - The standalone `com.android.compose.screenshot` plugin (latest 0.0.1-alpha16) "is no longer maintained". Google recommends AGP test suites on AGP 9.5+ instead.
  - Usage: `@PreviewTest` plus `@Preview` in a `screenshotTest` source set. Tasks are `updateDebugScreenshotTest` and `validateDebugScreenshotTest`. Rendering is host-side.
  - Known issue (quoted): "Kotlin Multiplatform (KMP): Both the IDE and the underlying plugin are engineered exclusively for Android projects."
  - The Android CLI has `android preview render --fqn=...`.
  - Source: [Compose Preview Screenshot Testing](https://developer.android.com/studio/preview/compose-screenshot-testing)
- **AGP test-suite variant (Experimental)**
  - Requires AGP 9.5.0-alpha03+ and engine 0.0.1-alpha16.
  - DSL: `android { testOptions { screenshotTests.create("screenshotTest") { engineVersion = ...; targetVariants.add(...) } } }`
  - Tasks: `update{Suite}{Target}{Variant}TestSuite` and `test{Suite}{Target}{Variant}TestSuite`. Uses Layoutlib runtime extraction.
  - Source: [Screenshot testing with AGP test suites](https://developer.android.com/studio/preview/compose-screenshot-testing-with-testsuites)
- **Storytale bridges previews and stories.** Its runtime ships `previewParameter(...)`, which lets a preview function read story parameters through a `LocalStory` CompositionLocal. — [Storytale PreviewParameter.kt](https://github.com/Kotlin/Storytale/blob/main/modules/runtime-api/src/commonMain/kotlin/org/jetbrains/compose/storytale/PreviewParameter.kt)

### Inferences
- UILens KMP can import existing `@Preview` functions as zero-config "stories". On JVM and Android, use a ComposablePreviewScanner-style classpath scan. For iOS and Web, a scan is not possible; use a compiler plugin or KSP-generated registry instead.
- `@PreviewParameter` providers map naturally to list or enum controls.
- Live, editable controls need a richer API than `@Preview`, as Storytale's `parameter()` shows.

### Gaps
- I found no official doc on whether `PreviewParameterProvider` and `@PreviewParameter` are available in `commonMain` in CMP 1.13 (the CMP preview page is silent).
- I found no official desktop-only (no Android target) IDE preview support.

## 3. Compose Hot Reload (JetBrains)

### Takeaway
Compose Hot Reload (CHR) v1.3.0 was released 2026-11-20. It has been bundled with the CMP Gradle plugin since CMP 1.10.0 and is enabled by default for desktop targets. It runs the app on JetBrains Runtime with enhanced class redefinition. Desktop JVM is the primary platform. The GitHub README also lists experimental Android support, but the kotlinlang docs say desktop only.

### Cited Findings
- **Releases:** v1.3.0 (2026-11-20, Latest); v1.3.0-rc01 (2026-10-30); v1.2.0 (23 Jul, which introduced an MCP server and made JBR 25 the default runtime). — [CHR releases](https://github.com/JetBrains/compose-hot-reload/releases); GitHub API
- **1.3.0 features:** error recovery after a bad reload, subcomposition error reporting, and a "hard reset". Alpha02 added screenshots via `ComposeDesktopEntryPoint.captureContentToImage()`. There are experimental headless MCP tools (`run_headless`, `close_headless`) behind a property flag. — [CHR releases](https://github.com/JetBrains/compose-hot-reload/releases)
- **Gradle plugin id:** `org.jetbrains.compose.hot-reload`. Requirements: Kotlin 2.1.20+, CMP 1.10.0+ (for CHR 1.2.0-alpha02+), and a JVM target on JBR at Java 21 or earlier. — [CHR README](https://github.com/JetBrains/compose-hot-reload)
- **Android support (Experimental, per README):** needs API 28+ (JVMTI). Only method-body changes reload; no new classes. `remember` state resets on each reload, Compose resources do not reload, and core library desugaring is unsupported. Auto mode, DevTools and MCP are desktop only. — [CHR README](https://github.com/JetBrains/compose-hot-reload)
- **kotlinlang docs version:** bundled and enabled by default since CMP 1.10.0 for projects with a desktop target. Desktop (JVM) is the only listed platform; "support for other targets is being explored".
- **Mechanism (docs):** the app runs on JBR, "an OpenJDK fork that supports enhanced class redefinition". DCEVM is not named. JBR can be auto-provisioned through the foojay resolver.
- **MCP server (CMP 1.12.0+):** the Gradle task is `hotMcpServer`. Tools include `reload`, `take_screenshot`, `get_semantic_tree`, `click`, `type_text` and `scroll`.
- Source for the three docs facts above: [CHR docs](https://kotlinlang.org/docs/multiplatform/compose-hot-reload.html) (page date 06 Oct 2026). The docs ("desktop only") conflict with the README ("Android experimental").

### Inferences
- UILens KMP's hot-reload story is easiest on a Desktop JVM host app (the UILens KMP gallery running on JBR with CHR). iOS and Web hot reload are not available from JetBrains.
- CHR's MCP `take_screenshot` and `get_semantic_tree` tools are a ready-made automation hook for the gallery.

### Gaps
- I found no official doc on iOS or Web hot reload, or on any plan for them.

## 4. Screenshot testing

### Takeaway
Android-only options: Paparazzi (layoutlib, JVM), Android Preview Screenshot Testing (layoutlib), and Dropshots and Shot (on device). Roborazzi is the only maintained library covering Android (Robolectric), Compose Desktop and iOS, though Desktop and iOS are experimental. CMP's own `runComposeUiTest` runs on JVM, Android, iOS simulator and Wasm/JS. On every Skiko target it renders to a CPU raster surface and supports `captureToImage()`, so a multiplatform headless capture primitive already exists.

### Cited Findings
- **Roborazzi**
  - Latest 1.80.0 (2026-11-30); 1.79.0 (2026-11-12). — GitHub API, [Roborazzi](https://github.com/takahirom/roborazzi)
  - Android requires Robolectric `@GraphicsMode(NATIVE)`.
  - Compose Desktop support is labelled "Experimental feature". It runs `runDesktopComposeUiTest { onRoot().captureRoboImage(...) }`, roughly "4–6x faster" than Robolectric.
  - iOS support is labelled "Experimental feature: iOS support". It runs `runComposeUiTest` plus `captureRoboImage(this, filePath=...)`, with PNG output only. Translucent pixels lose precision because of premultiplied alpha.
  - Tasks: `record/compare/verifyRoborazzi{Debug|Desktop|IosSimulatorArm64}`.
  - Preview test generation: `generateComposePreviewRobolectricTests` and `generateComposePreviewDesktopTests`.
  - Comparison options: `changeThreshold`, and `SimpleImageComparator` with shift tolerance. An experimental `AccessibilityLegend` capture is available.
  - Source: [Roborazzi README](https://github.com/takahirom/roborazzi)
- **Paparazzi (Cash App)**
  - Latest 2.0.0-alpha05.1 (2026-09-28). It switches to the framework window and render model, uses LayoutLib 16.2.3, and supports AGP 9.0.
  - 2.0.0-alpha05 (2026-05-20) added support for the Android-KMP library plugin.
  - 2.0.0-alpha04 (2026-01-20) requires Java 21+.
  - Last stable is 1.3.5 (2024-11-06).
  - Source: [Paparazzi CHANGELOG](https://github.com/cashapp/paparazzi/blob/master/CHANGELOG.md)
- **Dropshots (Dropbox, on-device):** 0.6.0 (2026-03-25). — GitHub API, [dropshots](https://github.com/dropbox/dropshots)
- **Shot (pedrovgs, on-device):** last release 6.1.0 (2024-02-12). — GitHub API, [Shot](https://github.com/pedrovgs/Shot)
- **CMP common UI tests**
  - API: `runComposeUiTest` (and `androidx.compose.ui.test.v2.runComposeUiTest`), marked Experimental (`@OptIn(ExperimentalTestApi::class)`).
  - Targets and tasks: iOS simulator (`iosSimulatorArm64Test`), Android instrumented (`connectedAndroidTest`), JVM (`jvmTest`), Wasm/JS (`wasmJsTest`).
  - Dependency: `org.jetbrains.compose.ui:ui-test:1.13.0`.
  - JUnit `createComposeRule` is desktop only.
  - Source: [CMP testing docs](https://kotlinlang.org/docs/multiplatform/compose-test.html) (page date 15 May 2026); [Desktop JUnit testing](https://kotlinlang.org/docs/multiplatform/compose-desktop-ui-testing.html)
- **Skiko test-harness internals**
  - `SkikoComposeUiTest` defaults to a virtual display of 1024x768 at density 1f.
  - It uses `kotlinx.coroutines.test.StandardTestDispatcher` for composition and drives `MainTestClock` from it.
  - Its surface is `Surface.makeRasterN32Premul(width, height)`.
  - `captureToImage()` and `SemanticsNodeInteraction.captureToImage()` return an `ImageBitmap` from that raster surface. This code is in `skikoMain`, so it applies to Desktop, iOS and Web.
  - Sources: [ComposeUiTest.skiko.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui-test/src/skikoMain/kotlin/androidx/compose/ui/test/ComposeUiTest.skiko.kt), [v2/ComposeUiTest.skiko.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui-test/src/skikoMain/kotlin/androidx/compose/ui/test/v2/ComposeUiTest.skiko.kt) (jb-main, checked 2026-12-02)
- **`ImageComposeScene` (Skiko, Experimental constructor)** renders to an image through `render(nanoTime)`. Explicit time makes animations deterministic. — [ImageComposeScene.skiko.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui/src/skikoMain/kotlin/androidx/compose/ui/ImageComposeScene.skiko.kt)

### Inferences
- **A UILens KMP screenshot runner needs two backends:**
  - (a) A Skiko backend using `runComposeUiTest` or `ImageComposeScene`. It works headless with CPU raster on JVM, iOS simulator and Wasm, so no GPU is needed.
  - (b) An Android backend, either delegating to Roborazzi or Paparazzi, or using layoutlib through Google's engine.
  - Roborazzi already covers Android, Desktop and iOS. UILens KMP could integrate with it instead of replacing it.
- **Determinism levers:**
  - Explicit `nanoTime` or `mainClock` with autoAdvance off.
  - CPU raster rather than GPU.
  - Bundled fonts, and no web font fallback download.
  - A pinned host OS for Desktop goldens.

### Gaps
- `mainClock.autoAdvance` semantics on Skiko were not read in detail.
- I found no official documentation of GPU-vs-raster pixel differences.
- No data on Wasm-target screenshot tooling in Roborazzi.

## 5. JetBrains Storytale (closest competitor)

### Takeaway
Storytale exists, lives at `github.com/Kotlin/Storytale`, and carries the JetBrains Incubator label. It is pre-release: version `0.0.4-alpha01+dev19` per the README, the only tagged prerelease is `v0.0.1+dev5` (2024-12-17), dev builds are published to a JetBrains Space Maven repo, and nothing is on Maven Central. It is still maintained: last commit 2026-11-16, and it was bumped to CMP 1.12.2 and Kotlin 2.3.20 in Oct 2026. It is built from a Gradle plugin, a Kotlin IR compiler plugin, a runtime API and a gallery app. Stories are declared with `val X by story { val p by parameter(default) ... }` in `*Stories` source sets, and it generates gallery apps for JVM, Android, iOS (an Xcode project template) and Web (JS/Wasm). It has no screenshot testing and no hot-reload integration.

### Cited Findings
- **Repo facts:**
  - Incubator badge. Version `0.0.4-alpha01+dev19`. API "marked as unstable".
  - Not on Maven Central; dev builds come from the JetBrains Space repo.
  - Gradle plugin id `org.jetbrains.compose.storytale`.
  - Modules: `compiler-plugin`, `gallery`, `gradle-plugin`, `runtime`.
  - Apache-2.0, 696 stars, 18 open issues and 18 open PRs.
  - Run with `desktopStoriesRun` or `XXXXStoriesRun` tasks. The tasks may need the IDE "Experimental" option enabled.
  - A web gallery is deployed to GitHub Pages. Feedback goes to #storytale on Kotlin Slack.
  - Source: [Storytale README](https://github.com/Kotlin/Storytale)
- **Activity:** the last commit was 2026-11-16 ("Configure Node.js version override for all projects (#122)"). Earlier commits: 2026-10-16 "Bump compose-plugin to 1.12.2 and kotlin to 2.3.20 (#114)" and 2026-10-15 "fix(gradle-plugin): dynamically resolve script filename for JS and Wasm targets (#117)". The only tag is `v0.0.1+dev5` (2024-12-17). — GitHub API on [Kotlin/Storytale](https://github.com/Kotlin/Storytale)
- **Story API (runtime-api, commonMain)**
  - `inline fun story(code: String = "", group: String = "", crossinline content: @Composable Story.() -> Unit) = StoryDelegate(...)`
  - `StoryDelegate.provideDelegate` registers each story in a global `storiesStorage` list. The story takes the property name as its name and is provided through `LocalStory`.
  - Source: [StoryDelegate.kt](https://github.com/Kotlin/Storytale/blob/main/modules/runtime-api/src/commonMain/kotlin/org/jetbrains/compose/storytale/StoryDelegate.kt)
- **Parameters**
  - The `Story` class declares three overloads: `parameter(defaultValue: T)`, `parameter(values: List<T>, defaultValueIndex, label)` and `parameter(defaultValue: T : Enum<T>, label)`.
  - Each parameter is backed by a `MutableState` in a `linkedMapOf` keyed by property name.
  - Source: [Story.kt](https://github.com/Kotlin/Storytale/blob/main/modules/runtime-api/src/commonMain/kotlin/org/jetbrains/compose/storytale/Story.kt), [StoryParameterDelegate.kt](https://github.com/Kotlin/Storytale/blob/main/modules/runtime-api/src/commonMain/kotlin/org/jetbrains/compose/storytale/StoryParameterDelegate.kt)
- **Example story:**
  ```kotlin
  val `PrimaryButton default state` by story {
     val enabled by parameter(true)
     PrimaryButton(onClick = {}, enabled = enabled)
  }
  ```
  — [Storytale README](https://github.com/Kotlin/Storytale)
- **Built-in control types in the gallery** (a `when` on the KClass):
  - Text field: `String`, `Byte`, `Short`, `Int`, `Long`, `ULong`, `Float`, `Double`
  - Switch: `Boolean`
  - Slider: `Density`
  - Hex text field: `Color`
  - List and enum parameters get a list picker.
  - Source: [StoryParameters.kt](https://github.com/Kotlin/Storytale/blob/main/modules/gallery/src/commonMain/kotlin/org/jetbrains/compose/storytale/gallery/material3/StoryParameters.kt), [ListParameter.kt path in tree](https://github.com/Kotlin/Storytale/tree/main/modules/gallery/src/commonMain/kotlin/org/jetbrains/compose/storytale/gallery/story/parameters)
- **Compiler plugin (IR lowering)**
  - (1) It replaces each `story { }` call's `code` and `group` arguments with the lambda's source text, taken from FIR metadata, and the file name minus `.story.kt`. This gives the gallery a "code view" for free.
  - (2) It adds `@HiddenFromObjC` to story properties and references every story getter inside the generated main view controller or entry point, so all stories get initialized.
  - Source: [StorytaleLoweringExtension.kt](https://github.com/Kotlin/Storytale/blob/main/modules/compiler-plugin/src/kotlin/StorytaleLoweringExtension.kt)
- **Gradle plugin targets:**
  - It branches on `KotlinJsIrTarget` (Wasm/JS), `KotlinAndroidTarget`, `KotlinJvmTarget` and `KotlinNativeTarget`, with per-target source-generator tasks (`Jvm`, `Js`, `Wasm`, `Android`, `Native`).
  - It ships `StorytaleXCode.zip` as an iOS host-project template.
  - Source: [StorytaleGradlePlugin.kt](https://github.com/Kotlin/Storytale/blob/main/modules/gradle-plugin/src/main/kotlin/org/jetbrains/compose/storytale/plugin/StorytaleGradlePlugin.kt), [gradle-plugin tree](https://github.com/Kotlin/Storytale/tree/main/modules/gradle-plugin/src/main)
  - Gallery platform sources exist for android, ios, js, jvm, wasmJs and a shared mobile source set. — [gallery tree](https://github.com/Kotlin/Storytale/tree/main/modules/gallery/src)
- **Source sets:** stories go in `commonStories` (and per-target story sets) as `*.story.kt` files. — [Storytale README](https://github.com/Kotlin/Storytale)
- **Community fork:** `aryapreetam/Storytale` targets Kotlin 2.3+ and CMP 1.10+. It will be archived once upstream releases. — [klibs.io listing](https://klibs.io/project/aryapreetam/Storytale) (secondary, **unverified**)
- **Not mentioned anywhere in the Storytale README:** screenshot testing, hot reload, addons, actions/event logging, or a DI or fixture story. — [Storytale README](https://github.com/Kotlin/Storytale)

### Inferences
- **Where UILens KMP can stand out against Storytale:**
  - A stable published release on Maven Central.
  - Richer controls, for example sliders with ranges, nullable values, data classes and lambdas logged as actions.
  - Screenshot tests generated from stories.
  - Hot-reload integration.
  - Preview import.
  - Viewport, theme and locale toolbars.
  - Decorators for DI and fakes.
- Storytale's compiler-plugin plus property-delegate design is proven across JVM, Android, iOS and Web. UILens KMP could follow the same compile-time registration approach.

### Gaps
- No public roadmap or release date for Storytale was found.
- Not checked: whether the deployed web gallery is still live.

## 6. Redwood / Treehouse (Cash App)

### Takeaway
Redwood is a Compose-compiler-based library from Cash App. It renders a schema-defined design system to native widgets on Android, iOS and Web; Treehouse is its host/guest layer. The README now says it "is no longer under active development". It is not a component explorer and is not relevant to UILens KMP beyond showing what a Compose compiler plugin can target.

### Cited Findings
- The README says (quoted): "This project is no longer under active development."
- It describes Redwood as "a library, not a framework". It uses the Jetpack Compose compiler plus a design system schema (`@Widget` and `@Property` with numbered IDs) and per-platform display implementations (Android, iOS, web).
- The repo has `redwood-treehouse-host` and `redwood-treehouse-guest` modules.
- Source for the three facts above: [Redwood README](https://github.com/cashapp/redwood)
- Latest release 0.19.0 (2025-11-06); last push 2026-01-09. — GitHub API, [cashapp/redwood](https://github.com/cashapp/redwood)

### Inferences
- Nothing for UILens KMP to reuse or integrate with.

### Gaps
- The README does not describe the Treehouse/Zipline wire protocol; it was not researched further because it is out of scope.

## 7. KSP2 and Kotlin compiler plugins

### Takeaway
KSP1 has been removed. KSP2 (latest 2.3.14, 2026-11-13) has its own version line, decoupled from the Kotlin version. It supports KMP through per-target configurations, but its multiplatform support still has known rough edges (duplicate generation in intermediate source sets). Storytale and Metro both use plain FIR/IR compiler plugins instead. Those see all targets in one model but use unstable compiler APIs that need lockstep releases with Kotlin.

### Cited Findings
- **KSP status:**
  - "KSP 1.x has been removed and is no longer supported." KSP2 is built on the K2 frontend and uses "standalone `2.x.y` version numbers that are decoupled from your project's exact Kotlin compiler version".
  - Minimums: KGP 2.2.10 and Gradle 8.13.
  - KMP configurations: `kspCommonMainMetadata`, `kspJvm`, `kspIosArm64`, `kspJs` and others. The global `ksp` configuration is deprecated in KMP.
  - Known issue: intermediate source sets regenerate code already generated for `commonMain`, mitigated by the `ksp.experimental.metadata.own.sources.only` flag (issue #2814).
  - The roadmap still lists "Improve support to multiplatform".
  - Source: [KSP README](https://github.com/google/ksp)
- KSP 2.3.14 was released 2026-11-13 (2.3.13 on 2026-10-30). — GitHub API, [google/ksp](https://github.com/google/ksp)
- **Metro is a compiler plugin.** Its README says (quoted): "FIR/IR code generation – No KAPT or KSP required, just a Kotlin compiler plugin". It supports JVM, Android, JS, Wasm and Native. Its docs say compiler plugin APIs are not stable and that Metro tests against Kotlin prereleases early. — [Metro README](https://github.com/ZacSweers/metro), [Metro docs](https://zacsweers.github.io/metro/latest/)
- **Storytale is also a compiler plugin.** It uses an `IrGenerationExtension` with IR lowerings and reads source text through `FirMetadataSource`. — [StorytaleLoweringExtension.kt](https://github.com/Kotlin/Storytale/blob/main/modules/compiler-plugin/src/kotlin/StorytaleLoweringExtension.kt)

### Inferences
- **Choosing KSP2 vs a compiler plugin for UILens KMP:**
  - KSP2 has a stable API and is easier to maintain, but it runs once per target in KMP and cannot rewrite code.
  - A compiler plugin can inject source snippets, register stories and add `@HiddenFromObjC`, but it must track Kotlin releases (CMP 1.13 is on Kotlin 2.4.20).
  - A hybrid is possible: a runtime DSL with property delegates, as Storytale does, needs very little codegen.

### Gaps
- I did not fetch official Kotlin docs on compiler-plugin API stability or a K2 plugin API policy.

## 8. DI and isolation, fake ViewModels, fixtures

### Takeaway
Koin has first-class preview isolation (`KoinApplicationPreview`) and multiplatform test patterns. Metro (1.6.0) supports swapping test or fake bindings at compile time with `replaces` and `excludes`. kotlin-inject (0.9.0) uses KSP. The official Compose guidance favours hoisted state and passing screen-level ViewModels by default parameter, which is what makes components story-friendly. AndroidX lifecycle ViewModel is multiplatform. No mature multiplatform fixture or fake-data generator was confirmed.

### Cited Findings
- **Koin:**
  - Latest stable 4.2.2 (2026-06-15); 4.3.0-Beta1 (2026-11-04). — GitHub API, [Koin](https://github.com/InsertKoinIO/koin)
  - `koin-compose` and `koin-compose-viewmodel` are multiplatform.
  - The recommended root is `KoinApplication(configuration = koinConfiguration { ... })`. `KoinMultiplatformApplication`, `KoinContext` and `KoinAndroidContext` are deprecated or no longer needed.
  - The docs recommend declaring `koinInject()` as a default parameter so tests and previews can pass their own instances.
  - Source: [Koin Compose docs (4.2)](https://insert-koin.io/docs/reference/koin-compose/compose/)
  - **Previews:** `KoinApplicationPreview(application = { modules(previewModule) }) { UserScreen() }`. It creates a local `koinApplication` container per preview, so previews can render in parallel; production modules can be overridden with fakes.
  - **Common tests:** in `commonTest`, use `runComposeUiTest` with `startKoin` and `stopKoin` in `@BeforeTest`/`@AfterTest`. `KoinTestRule` is JVM-only. `KoinIsolatedContext` can be fed a test `koinApplication`.
  - Source for the two Koin facts above: [Koin Compose testing docs](https://insert-koin.io/docs/reference/koin-compose/compose-testing/)
- **Metro:**
  - 1.6.0 (2026-11-16). — GitHub API, [Metro](https://github.com/ZacSweers/metro)
  - Contribution side: `@ContributesTo(AppScope::class, replaces = [RealNetworkProviders::class])`. Graph side: `@DependencyGraph(scope = AppScope::class, excludes = [RealNetworkProviders::class])`.
  - "Explicit `excludes` and `replaces` are applied first". Set and map contributions are additive; to remove one, use `replaces` or `excludes`.
  - Source: [Metro aggregation docs](https://zacsweers.github.io/metro/latest/aggregation/)
- **kotlin-inject:** v0.9.0 (2026-01-07). It uses KSP (`me.tatarka.inject:kotlin-inject-compiler-ksp:0.9.0`), and its docs have a multiplatform page. — GitHub API and [kotlin-inject README](https://github.com/evant/kotlin-inject)
- **AndroidX ViewModel and Lifecycle are KMP:**
  - lifecycle, viewModel and viewModel-compose are at 2.11.1 (2026-11-18); 2.12.0-alpha06 is also out.
  - Android-built artifacts cover Android, iOS, JVM and Web. viewModel-compose is JetBrains-built for iOS, JVM and Web.
  - Jetpack tiers: Tier 1 is Android, JVM and iOS; Tier 3 (untested) is JS and Wasm.
  - Source: [Android KMP libraries page](https://developer.android.com/kotlin/multiplatform)
- **State hoisting guidance:**
  - Hoist state to the "lowest common ancestor".
  - "You shouldn't pass `ViewModel` instances down to other composables."
  - Use a screen-level overload `ConversationScreen(vm = viewModel())` that delegates to a stateless `ConversationScreen(messages, onSendMessage)`.
  - A default-valued state parameter (for example `lazyListState = rememberLazyListState()`) "is usually the case while testing or previewing a composable".
  - "A ViewModel is just an implementation detail of a state holder … you can rely on interfaces to make the implementation swappable."
  - Source: [Compose state hoisting](https://developer.android.com/develop/ui/compose/state-hoisting)
- **Fixtures:**
  - kotlin-faker latest stable v1.16.2 (2026-07-10); v2.0.0-rc.13 (2026-04-20). The README says it requires Kotlin 2.x; multiplatform support was not confirmed. — GitHub API, [kotlin-faker](https://github.com/serpro69/kotlin-faker)
  - appmattus kotlinfixture: last release 1.2.0 (2021-10-02), although the repo was pushed 2026-11-19. — GitHub API, [kotlinfixture](https://github.com/appmattus/kotlinfixture)

### Inferences
- **What UILens KMP should support for DI and fakes:**
  - A "decorator" or "wrapper" hook per story or globally, similar to `@PreviewWrapper`, so `KoinApplicationPreview`, Metro test graphs or plain CompositionLocals can be injected.
  - Following the stateless-composable guidance means most components need no DI in stories.
  - For screen-level stories, UILens KMP needs a fake-ViewModel pattern: an interface-based state holder or a ViewModel built with fake repositories.
- Fixture generation for multiplatform probably has to be written in-house, for example seeded generators over `kotlin.random.Random` for determinism, because the JVM fixture libraries are reflection-based or stale.

### Gaps
- kotlin-faker KMP support is unknown.
- I found no multiplatform-native fixture library with a recent release.
- Not researched: whether a Metro graph can be created inside a composable for previews.

## 9. Compose for Web (Wasm): bundle size, startup and browser support

### Takeaway
Kotlin/Wasm requires WasmGC and legacy exception handling: Chrome/Chromium 119+, Firefox 120+, Safari 18.2+. The only official size figure found is Skiko's Wasm binary: 8.6 MB → 7.4 MB per copy in CMP 1.13. I found no official end-to-end bundle-size or startup figures.

### Cited Findings
- **Minimum browsers:** Chrome 119, Chromium-based 119, Firefox 120, Safari 18.2. `wasmJs` is "the more mature target". — [Kotlin/Wasm FAQ](https://kotlinlang.org/docs/wasm-faq.html) (page date 26 Nov 2026)
- **Required browser features:** GC and legacy exception-handling proposals. The overview page states no maturity level and cites only a benchmark chart where Wasm beats JS and approaches the JVM in Chrome. — [Kotlin/Wasm overview](https://kotlinlang.org/docs/wasm-overview.html) (page date 26 Nov 2026)
- **CMP 1.13:** "Each `skiko.wasm` copy shrinks from 8.6 MB to 7.4 MB". New `preload*` APIs and `fontFallbackUrl`. — [What's new in CMP 1.13](https://kotlinlang.org/docs/multiplatform/whats-new-compose-113.html)
- **Kotlin/JS compatibility fallback:** a compatibility mode was planned to broaden browser support. — search snippets of the [CMP 1.9.0 blog post](https://blog.jetbrains.com/kotlin/2025/09/compose-multiplatform-1-9-0-compose-for-web-beta/) (**unverified**, the page returned 403). Storytale's Gradle plugin handles both JS and Wasm targets. — [Storytale commit #117](https://github.com/Kotlin/Storytale)

### Inferences
- A hosted UILens KMP web gallery will download at least about 7.4 MB of Skiko Wasm, plus app code, plus fonts. It suits internal or design-system documentation sites, but is heavy compared with a JS Storybook.

### Gaps
- No official total bundle-size or time-to-first-frame numbers for a CMP Wasm app.
- The current state of the Kotlin/JS compatibility mode was not verified.

## 10. Compose on iOS: UIKit interop, rendering, offscreen capture

### Takeaway
On iOS, Compose renders with Skia (Skiko) and is hosted through `ComposeUIView` / `ComposeUIViewController`. `ComposeUIView` and its configuration became Stable in CMP 1.13, and views can report a preferred size to UIKit and SwiftUI. Offscreen capture to an image on iOS works through the Skiko raster path that `runComposeUiTest.captureToImage()` and `ImageComposeScene` use (both in `skikoMain`). Roborazzi relies on this for its iOS support. Snapshotting the live on-screen view with `layer.render(in:)` reportedly does not work.

### Cited Findings
- **iOS hosting in 1.13:** `ComposeUIView()` and `ComposeUIViewConfiguration` are Stable. Content-based sizing uses `PreferredSizeReportingStrategy.SizeThatFits`, with `IntrinsicContentSize` for SwiftUI before iOS 16. Dynamic Type and trackpad gestures are supported. Password autofill is only partial in 1.13.0. — [What's new in CMP 1.13](https://kotlinlang.org/docs/multiplatform/whats-new-compose-113.html), [CMP releases](https://github.com/JetBrains/compose-multiplatform/releases)
- **Offscreen capture on iOS:** `captureToImage()` in the Skiko UI test uses `Surface.makeRasterN32Premul`. That code is in `skikoMain`, so it is shared with iOS; the iOS-specific ui-test sources are only `Actions.ios.kt`. — [ComposeUiTest.skiko.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui-test/src/skikoMain/kotlin/androidx/compose/ui/test/ComposeUiTest.skiko.kt), [iOS ui-test source](https://github.com/JetBrains/compose-multiplatform-core/tree/jb-main/compose/ui/ui-test/src/iosMain)
- **Roborazzi iOS:** captures `onRoot().captureRoboImage(...)` inside `runComposeUiTest` on the iOS simulator (`recordRoborazziIosSimulatorArm64`). Experimental. — [Roborazzi README](https://github.com/takahirom/roborazzi)
- **Live views:** on-screen CMP content on iOS is displayed through Metal/IOSurface and reportedly "won't be captured via layers API, like layer.render(in:)". — [Kotlin Slack thread](https://slack-chats.kotlinlang.org/t/18859068/has-anyone-had-a-usecase-and-successfully-were-about-to-take?t=v2) (**unverified**)
- **CHR on iOS:** not supported. — [CHR docs](https://kotlinlang.org/docs/multiplatform/compose-hot-reload.html)

### Inferences
- UILens KMP can produce iOS screenshots headlessly in `iosSimulatorArm64Test` with `runComposeUiTest` plus `captureToImage()`, with no Xcode UI test needed.
- iOS raster output may match Desktop output for the same fonts, since both use the Skiko CPU raster, but this has not been verified.
- Native UIKit interop views (`UIKitView`) would not appear in a Skia raster capture. This is my inference, not verified.

### Gaps
- Not verified: whether `UIKitView` or `UIKitViewController` interop content appears in `captureToImage()`.
- I did not fetch an official doc stating that Metal is the iOS GPU backend; this is commonly stated but **unverified** here.
- No data on iOS-vs-Desktop raster pixel parity.
