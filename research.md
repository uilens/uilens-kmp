# UILens KMP: render locally, stream only what you must

**Reading convention.** A statement followed by an inline citation is a sourced fact. Unless a different date is given, every source was checked on 2026-12-02. Statements labelled **Recommendation** or **Inference** are this report's own judgement. **unverified** marks facts backed only by secondary sources (forums, blogs, search snippets). **no data** means the research found nothing, and no number has been filled in to cover the gap.

## 1. Executive summary

Build UILens KMP as a **Compose Multiplatform application whose stories run in the same process as the manager by default, with remote agents added later**. The agents should be thin hosts compiled per platform. Each agent renders its own Compose content off-screen and streams encoded frames back. None of them should rely on OS-level screen capture. This design avoids almost every platform obstacle the research found. Compose Multiplatform 1.13.0 (released 2026-12-01, Kotlin 2.4.20) is Stable on Android, iOS and Desktop, and Web on Kotlin/Wasm is still Beta ([CMP releases](https://github.com/JetBrains/compose-multiplatform/releases), [stability table](https://kotlinlang.org/docs/multiplatform/supported-platforms.html)). Off-screen rendering on Desktop, iOS and Web goes through one shared Skiko CPU-raster path with an explicit frame clock (`ImageComposeScene.render(nanoTime)`, `Surface.makeRasterN32Premul`) ([ImageComposeScene.skiko.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui/src/skikoMain/kotlin/androidx/compose/ui/ImageComposeScene.skiko.kt)). That one path gives deterministic screenshot tests, headless CI and permission-free agent frames. Self-rendering also sidesteps the costs of system capture: macOS Screen Recording consent, the Windows capture picker and yellow border, the Wayland portal dialog, and Android MediaProjection's consent on every session ([Microsoft WGC](https://learn.microsoft.com/en-us/windows/apps/develop/media-authoring-processing/screen-capture), [xdg ScreenCast portal](https://flatpak.github.io/xdg-desktop-portal/docs/doc-org.freedesktop.portal.ScreenCast.html), [Android MediaProjection](https://developer.android.com/media/grow/media-projection)).

For the story model, borrow **Storybook's vocabulary** (story, meta, args, argTypes, decorators, globals, tags) and **Widgetbook v4's Modes and Scenarios**. Widgetbook is converging on Storybook's names, which makes this the de facto standard ([Widgetbook v4](https://docs.widgetbook.io/~v4/whats-new-in-v4)). Existing `@Preview` functions should be imported as zero-config stories. They cannot replace a story format, because `@Preview` has no live controls.

**JetBrains Storytale is the closest prior art, but it is not a foundation to build on.** It is an incubator project with an unstable API and no addons, globals, tests or remote execution ([Storytale README](https://github.com/Kotlin/Storytale)). UILens KMP should interoperate with it rather than fork it.

Several hard limits bound the design:

- **Pixels cannot match across platforms.** Android renders through its own framework, while Desktop, iOS and Web use Skiko. Goldens must therefore be kept per platform, and per host OS on Desktop ([Roborazzi](https://github.com/takahirom/roborazzi)).
- **Hot reload works reliably only on desktop JVM.** Compose Hot Reload 1.3.0 targets desktop, and Android support is experimental ([CHR README](https://github.com/JetBrains/compose-hot-reload)).
- **iOS cannot load new component code at runtime.** Every code change means a rebuild and reinstall through `simctl` or `devicectl`, and a durable physical-device agent needs the paid Apple Developer Program ([App Review 2.5.2](https://developer.apple.com/app-store/review/guidelines/), [Apple memberships](https://developer.apple.com/support/compare-memberships/)).

**Recommendation:** for streaming, use length-prefixed frames in the style of scrcpy. Send H.264, or lossless PNG tiles for static UI, over WebSocket on loopback, adb or LAN, and add WebRTC only for internet sessions. Pair devices with a SPAKE2 code bound to TLS, the scheme adb uses, then authenticate every later session with pinned mutual TLS ([AOSP adb pairing](https://android.googlesource.com/platform/packages/modules/adb/+/refs/heads/main/pairing_auth/pairing_auth.cpp)).

Ship in phases. First a desktop catalog with controls, hot reload and screenshot tests. Then simulated device, window and web modes. Then local agents for the emulator, simulator and desktop. Remote and internet agents come last.

## 2. Storybook, Widgetbook, Storytale and the rest: what each proves

The landscape splits along one architectural line. **Web explorers isolate the component in an iframe and drive it over a message channel.** Storybook's manager and preview talk over `postMessage`, with an optional WebSocket ([Storybook channels source](https://github.com/storybookjs/storybook/tree/next/code/core/src/channels)). **Native-toolkit explorers instead run everything in one app**, as Widgetbook, Storytale and Showkase all do. UILens KMP needs both shapes. The in-process shape gives the <100 ms local loop. A serializable channel is needed once the manager drives a phone, which is the model React Native Storybook uses with its optional `websockets` sync ([storybookjs/react-native](https://github.com/storybookjs/react-native)).

| Tool | Targets / status (checked 2026-12-02) | Architecture | Story model and discovery | Controls / addons | Testing | What UILens KMP borrows |
|---|---|---|---|---|---|---|
| **Storybook** | JS frameworks, web. 11.0.1 (2026-12-02), MIT, 91,848 stars ([npm](https://registry.npmjs.org/storybook), [GH](https://github.com/storybookjs/storybook)) | Manager UI plus preview iframe, joined by an EventEmitter channel over postMessage (+WebSocket) | CSF 3/4 (`definePreview` → `meta.story`). Indexers emit a static `/index.json` that feeds the sidebar; story code loads lazily ([CSF](https://storybook.js.org/docs/api/csf), [indexers](https://storybook.js.org/docs/api/main-config/main-config-indexers)) | args/argTypes with 13 control kinds, globals plus toolbar, decorators, loaders, viewport, backgrounds, addons as panels, tools and presets ([controls](https://storybook.js.org/docs/essentials/controls), [globals](https://storybook.js.org/docs/essentials/toolbars-and-globals)) | `play` functions, a Vitest addon, a11y, Chromatic visual tests ([testing](https://storybook.js.org/docs/writing-tests)). v11 adds an MCP addon ([release](https://github.com/storybookjs/storybook/releases/tag/v11.0.0)) | The vocabulary, the preview → meta → story cascade, the args-vs-globals split, the static index, URL-serialized args |
| **Storybook for React Native** | RN on device. 11.0.1 (2026-12-01) ([npm](https://registry.npmjs.org/@storybook/react-native)) | UI runs on the device. Optional WebSocket server syncs story and args across devices | CSF. A Metro wrapper generates `storybook.requires` and swaps the entry point only when `STORYBOOK_ENABLED=true` ([README](https://github.com/storybookjs/react-native)) | Actions, Backgrounds, Controls | no data | Keeping stories out of the release bundle, remote control over WebSocket |
| **Widgetbook** | Flutter on Android, iOS, Linux, macOS, web, Windows. 3.25.0 (2026-06-25); 4.0.0-beta.15 (2026-11-02), MIT ([pub.dev](https://pub.dev/packages/widgetbook)) | A single Flutter app with no iframe. Addons wrap the widget tree, outermost first ([addons](https://docs.widgetbook.io/addons/overview)) | v3: `@UseCase` plus build_runner. v4: `Meta(Widget.new)` generates typed Args from the constructor, and `Arg.fixed` covers callbacks ([v4 concepts](https://docs.widgetbook.io/~v4/core-concepts)) | Knobs, plus Viewport (DPR, platform), Theme, Localization, Text Scale, Grid, Zoom, Time Dilation and Inspector addons ([index](https://docs.widgetbook.io/llms.txt)). Custom addon = fields + URL parsing + wrapper ([custom addon](https://docs.widgetbook.io/addons/custom-addon)) | v4 Scenarios run under `flutter_test` and screenshot into `build/.widgetbook`. Paid Cloud adds visual PRs and Figma reviews ([Cloud](https://docs.widgetbook.io/cloud)) | The single-app design, typed args generated from parameters, **Modes** (pinned addon values) and **Scenarios** (frozen stories) as the bridge to tests, the addon contract |
| **JetBrains Storytale** | CMP on JVM, Android, iOS, JS, wasmJs. Incubator, API "unstable", Apache-2.0, 696 stars ([GH](https://github.com/Kotlin/Storytale)). The README says it is not on Maven Central, but [Maven Central metadata](https://repo1.maven.org/maven2/org/jetbrains/compose/storytale/gallery/maven-metadata.xml) lists `gallery` 0.1.0-alpha01 (2026-10-16), so release status is unsettled | Gradle plugin + IR compiler plugin + generated gallery app per target ([plugin](https://github.com/Kotlin/Storytale/blob/main/modules/gradle-plugin/src/main/kotlin/org/jetbrains/compose/storytale/plugin/StorytaleGradlePlugin.kt)) | `val X by story { val p by parameter(default) }` in `*.story.kt` files inside `commonStories`. The compiler plugin injects the source text and registers every story ([lowering](https://github.com/Kotlin/Storytale/blob/main/modules/compiler-plugin/src/kotlin/StorytaleLoweringExtension.kt)) | Text, Switch, Density slider, hex Color, list/enum pickers ([StoryParameters.kt](https://github.com/Kotlin/Storytale/blob/main/modules/gallery/src/commonMain/kotlin/org/jetbrains/compose/storytale/gallery/material3/StoryParameters.kt)). No addons or globals | None found | Stories in a dedicated source set, a `MutableState`-backed parameter delegate, a code view from captured source, `previewParameter` bridging ([PreviewParameter.kt](https://github.com/Kotlin/Storytale/blob/main/modules/runtime-api/src/commonMain/kotlin/org/jetbrains/compose/storytale/PreviewParameter.kt)) |
| **Showkase** (Airbnb) | Android only. 1.0.5 (2025-08-05), Apache-2.0 ([GH](https://github.com/airbnb/Showkase)) | In-app Activity browser | `@ShowkaseComposable` **or existing `@Preview`**, plus colors and typography, via KSP/kapt | Search, groups, KDoc | 5 automatic permutations (dark, RTL, font scale, display scale, basic). `getMetadata()` for screenshot hooks | Importing `@Preview`, cheap auto-permutations, design-token catalogs |
| **Composium** | Android. 11 stars, Apache-2.0 ([GH](https://github.com/oleginvoke/composium)) | In-app browser | KSP scene discovery | Controls inferred for Boolean, String, enum and sealed types | no data | Inferring controls for sealed hierarchies |
| **Android Studio Preview** | IDE, Android target | Layoutlib (a ported Android framework) inside the IDE ([previews](https://developer.android.com/develop/ui/compose/tooling/previews)) | `@Preview`, multipreview, `@PreviewParameter` | device / locale / fontScale / uiMode axes | Preview screenshot testing; the standalone plugin is no longer maintained, and Google points to AGP 9.5+ test suites instead ([screenshot testing](https://developer.android.com/studio/preview/compose-screenshot-testing)) | Configuration axes and the device-spec vocabulary |
| **Xcode Previews** | SwiftUI on Apple platforms | Preview host process (**unverified**) | `#Preview`, traits, `@Previewable`, `PreviewModifier` ([Apple](https://developer.apple.com/documentation/swiftui/preview(_:traits:_:body:))) | Traits | no data | A shared, cached preview environment (`PreviewModifier`) as a decorator analogue |
| **Ladle / Histoire / Lookbook** | Web (React; Vue/Svelte; Rails). Ladle 5.1.1, Histoire 1.0.0-beta.2, Lookbook v2.3.17 ([Ladle](https://ladle.dev/docs/), [Histoire](https://histoire.dev/guide/), [Lookbook](https://github.com/lookbook-hq/lookbook)) | Vite-based, code-split per story (Ladle) | Story files | Variants (Histoire) | Visual regression listed (Histoire) | A small runtime footprint as a design goal |

The table is backed by adjacent infrastructure that UILens KMP should **integrate with rather than rebuild**:

| Area | Tool | Status / source |
|---|---|---|
| Finding `@Preview` functions | ComposablePreviewScanner: scans the Android/JVM classpath, handles `@PreviewParameter`, multipreviews and `@PreviewWrapper`, can dump JSON | 0.11.0 (2026-12-01) ([GH](https://github.com/sergio-sastre/ComposablePreviewScanner)) |
| Screenshot tests | Roborazzi: Android via Robolectric; Desktop and iOS experimental | 1.80.0 (2026-11-30) ([GH](https://github.com/takahirom/roborazzi)) |
| Screenshot tests | Paparazzi: layoutlib, Android-KMP plugin support | 2.0.0-alpha05.1 (2026-09-28) ([CHANGELOG](https://github.com/cashapp/paparazzi/blob/master/CHANGELOG.md)) |
| Hot reload | Compose Hot Reload, with an MCP server | 1.3.0 (2026-11-20) ([releases](https://github.com/JetBrains/compose-hot-reload/releases)) |
| Device streaming | scrcpy: reference design for an agent-on-device stream | v5.0.1 (2026-10-08), Apache-2.0 ([GH](https://github.com/Genymobile/scrcpy)) |
| Device frames | device_frame: data model and Figma-drawn vector frames | MIT, 1.4.0 ([pub.dev](https://pub.dev/packages/device_frame)) |
| Window chrome | Jewel `DecoratedWindow`: requires JBR, native caption buttons on macOS and Windows | ([DecoratedWindow.kt](https://github.com/JetBrains/intellij-community/blob/master/platform/jewel/decorated-window/src/main/kotlin/org/jetbrains/jewel/window/DecoratedWindow.kt)) |
| Browser emulation | Playwright Java: DPR, color scheme, reduced motion, UA, offline | v1.65.2 ([emulation docs](https://playwright.dev/java/docs/emulation)) |
| Desktop packaging | Conveyor: self-updating packages, signing and notarization | free for open source ([docs](https://conveyor.hydraulic.dev/latest/)) |

**Inference:** no mature Compose Multiplatform explorer exists. The other Kotlin projects found have 11 stars or fewer ([CStories](https://github.com/mplessis/CStories), [Composium](https://github.com/oleginvoke/composium)). UILens KMP's real competitive question is Storytale. Storytale has JetBrains' name behind it, but its scope is a gallery only.

## 3. Proposed architecture: one runtime, three hosts, one protocol

### 3.1 Components and data flows

The core idea is that **the UILens KMP runtime is a library that runs wherever a story runs**. The same runtime can sit in three hosts. The first is the desktop manager's process (the local, in-process path). The second is a wasmJs page (the web client and web display mode). The third is an agent host app, on Android, iOS or a desktop.

The manager never renders a story it does not host itself. For remote stories it sends the agent protocol messages and draws the frames that come back.

The build produces two artifacts. One is a static story index (`uilens-index.json`), modelled on Storybook's `index.json`. The other is a generated registry that maps story ids to composables. That lets the sidebar, search, CI and any automation read the catalog before any story code runs ([Storybook indexers](https://storybook.js.org/docs/api/main-config/main-config-indexers)).

```mermaid
flowchart LR
  subgraph Build["Build time (Gradle)"]
    SRC["*.stories.kt in commonStories<br/>+ existing @Preview functions"]
    GP["uilens-gradle-plugin"]
    KSP["uilens-ksp<br/>(index + registry codegen)"]
    IDX["uilens-index.json"]
    REG["Generated StoryRegistry<br/>(per target)"]
    GP --> KSP
    SRC --> KSP
    KSP --> IDX
    KSP --> REG
  end

  subgraph Shared["Shared KMP libraries"]
    CORE["uilens-core<br/>(story model, args, globals,<br/>modes, scenarios, index schema)"]
    RT["uilens-runtime<br/>(StoryHost, decorators, env provider,<br/>deterministic clock, addon API)"]
    PROTO["uilens-protocol<br/>(messages, framing, versioning)"]
    ADD["uilens-addons-*<br/>(viewport/device frame, theme, locale,<br/>font scale, grid, actions, desktop chrome)"]
  end

  subgraph Clients["Clients (manager UI = uilens-manager, common Compose)"]
    DESK["uilens-desktop (JVM)<br/>in-process render + CHR,<br/>adb / simctl / devicectl / Playwright bridges"]
    WEB["uilens-web (wasmJs)<br/>static catalog + in-browser render<br/>+ stream viewer (WebCodecs)"]
  end

  subgraph Agents["Agents (thin hosts embedding uilens-runtime)"]
    AA["uilens-agent-android<br/>(emulator / device)"]
    AI["uilens-agent-ios<br/>(simulator / device)"]
    AD["uilens-agent-desktop<br/>(macOS / Windows / Linux)"]
  end

  TEST["uilens-test<br/>(Skiko raster runner + Roborazzi bridge)"]
  RELAY["uilens-relay (optional)<br/>TURN / WebSocket relay for internet"]

  REG --> RT
  IDX --> DESK
  IDX --> WEB
  CORE --> RT
  RT --> ADD
  RT --> DESK
  RT --> WEB
  RT --> AA
  RT --> AI
  RT --> AD
  RT --> TEST
  PROTO --> DESK
  PROTO --> WEB
  PROTO --> AA
  PROTO --> AI
  PROTO --> AD

  DESK <-->|"control: SetArgs, Pointer, RunTests"| AA
  DESK <-->|"frames: VideoPacket / StillFrame"| AI
  DESK <--> AD
  WEB <-->|"via desktop broker or relay"| DESK
  WEB <-.-> RELAY
  RELAY <-.-> AA
  RELAY <-.-> AI
  RELAY <-.-> AD
```

There are three data flows. **Local (in-process).** A control edit mutates a `MutableState` arg, or a global's `CompositionLocal`. That recomposes the story inside the manager's own window, with no serialization. This is the path the <100 ms target applies to. **Remote.** The control edit becomes a `SetArgs` message carrying a sequence number. The agent applies it to the same runtime state, recomposes, renders off-screen, encodes, and returns a frame tagged with that sequence number. The manager can then measure input-to-frame latency for every edit. **Test.** `uilens-test` loads the same registry and applies each Scenario's pinned Modes. It renders on the target's own raster path and compares against per-platform goldens.

### 3.2 Module layout

| Module | Targets | Responsibility |
|---|---|---|
| `uilens-annotations` | common | `@UILensStories`, `@UILensIgnore` |
| `uilens-core` | common | Story/Meta/Args/ArgTypes/Globals/Mode/Scenario model, index schema, serialization |
| `uilens-runtime` | common + actuals | `StoryHost`, decorator chain, environment provider (density, fontScale, layout direction, window info, UILens KMP-owned theme/locale/insets locals), deterministic clock, addon API, action logger |
| `uilens-addons-viewport`, `-theme`, `-locale`, `-text-scale`, `-backgrounds`, `-grid`, `-actions`, `-a11y`, `-device-frames`, `-desktop-chrome`, `-web-env` | common (web-env: wasmJs + JVM) | Built-in addons. Each one is fields → serializer → `@Composable` wrapper, following Widgetbook's contract |
| `uilens-ksp` | JVM (processor) | Emits `uilens-index.json` and a per-target `StoryRegistry` |
| `uilens-gradle-plugin` | Gradle | Creates the `commonStories` source set, wires KSP, adds tasks such as `uilensRun`, `uilensIndex`, `uilensRecord`, `uilensVerify`, `uilensWasmBuild` and `uilensAgentInstall<Target>` |
| `uilens-test` | common + JVM/iOS/wasm/Android | Scenario runner on `runComposeUiTest` / `ImageComposeScene`, image diff, Roborazzi bridge for Android |
| `uilens-protocol` | common | Message types, length-prefixed framing, version handshake |
| `uilens-transport` | common + actuals | WebSocket/TCP, TLS/mTLS, SPAKE2 pairing, mDNS; optional `uilens-transport-webrtc` |
| `uilens-codec` | expect/actual | Encoders (MediaCodec, VideoToolbox, MF/VA-API via a native library) and decoders (WebCodecs, FFmpeg/platform) |
| `uilens-agent-core`, `uilens-agent-android`, `uilens-agent-ios`, `uilens-agent-desktop` | per target | Agent shells: session handling, story bundle loading, off-screen render loop, input injection into the agent's own scene |
| `uilens-manager` | common Compose | Manager UI shared by the desktop and web clients: sidebar, search, controls panel, toolbar, mode switcher, test results |
| `uilens-desktop` | JVM | Desktop app: in-process host with Compose Hot Reload, device bridges, broker for the web client, Conveyor packaging |
| `uilens-web` | wasmJs | Web client: static catalog, in-browser story rendering, stream viewer |
| `uilens-relay` | JVM server | Optional internet relay and WebRTC signalling |
| `uilens-interop-previews`, `uilens-interop-storytale` | common/JVM | Import `@Preview` functions and Storytale stories as UILens KMP stories |

### 3.3 Declaring a story

**Recommendation.** Discovery should come from **KSP2 plus a delegate DSL**, with no compiler plugin. KSP2 has a stable API and version numbers decoupled from Kotlin ([KSP README](https://github.com/google/ksp)). Storytale's experience shows that the delegate DSL needs very little code generation. The compiler-plugin route that Storytale and Metro take must be re-released in lockstep with each Kotlin version ([Metro docs](https://zacsweers.github.io/metro/latest/)). The package name `dev.uilens` below is a placeholder.

```kotlin
// build.gradle.kts
plugins { id("dev.uilens") version "0.1.0" }

uilens {
    stories { sourceSet = "commonStories" }      // stories never reach the release binary
    previews { import = true }                   // existing @Preview fns become stories
    screenshots {
        fonts.bundle("Inter", "NotoSans", "NotoColorEmoji")
        desktopGoldenHost = "linux"              // goldens recorded on one pinned OS
    }
    agents { android(); iosSimulator(); desktop() }
}
```

```kotlin
// src/commonStories/kotlin/acme/ui/buttons/PrimaryButton.stories.kt
@UILensStories(title = "Design System/Buttons/PrimaryButton", tags = ["ds", "smoke"])
object PrimaryButtonStories : Meta(decorators = listOf(AcmeTheme)) {   // outer → inner

    val Default by story {
        val text by arg("Continue")                                   // text control
        val enabled by arg(true)                                      // boolean
        val size by arg(ButtonSize.Medium)                            // enum → select
        val tint by arg(AcmeColors.Primary, control = Control.Color)  // color picker
        PrimaryButton(text, enabled = enabled, size = size, tint = tint,
                      onClick = action("onClick"))                    // logged in Actions
    }

    val Loading by story(state = StoryState.Loading) { PrimaryButton("…", loading = true) }

    val PressedDarkLarge by scenario(Default,
        modes = listOf(Modes.Dark, Modes.FontScale(1.3f), Modes.Rtl)) {
        onNodeWithText("Continue").performClick()                     // interaction test
    }
}
```

For whole pages, UILens KMP should rely on **decorators** (dependency-injection and fake-data wrappers) rather than reaching into the app's ViewModels. Koin already isolates previews per container with `KoinApplicationPreview` ([Koin Compose](https://insert-koin.io/docs/reference/koin-compose/compose/)). Metro swaps fake bindings with `replaces` and `excludes` ([Metro aggregation](https://zacsweers.github.io/metro/latest/aggregation/)). Google's guidance is that screens should delegate to a stateless overload, because "A ViewModel is just an implementation detail of a state holder" ([state hoisting](https://developer.android.com/develop/ui/compose/state-hoisting)).

**Inference:** no maintained multiplatform fixture library was found. The JVM options are reflection-based or stale ([kotlinfixture](https://github.com/appmattus/kotlinfixture)). UILens KMP should therefore ship its own seeded generators.

### 3.4 Agent protocol

**Recommendation.** Use one ordered, reliable **control stream** and one **media stream** per session, as scrcpy does. scrcpy opens separate video, audio and control sockets, and gives each media packet a 12-byte header (config flag, key-frame flag, PTS, size) ([scrcpy develop.md](https://github.com/Genymobile/scrcpy/blob/master/doc/develop.md)). Messages should be kotlinx.serialization CBOR or protobuf on the control stream, plus binary frames on the media stream. Every message carries the `uilens/1` protocol version. scrcpy requires the client and server versions to match exactly ([develop.md](https://github.com/Genymobile/scrcpy/blob/master/doc/develop.md)). UILens KMP should negotiate capabilities instead.

| Group | Messages (UILens KMP protocol `uilens/1`) |
|---|---|
| Session | `Hello{protocol, agentVersion, platform, capabilities[]}`, `HelloAck`, `Ping/Pong{rtt}`, `Error{code}`, `Bye` |
| Pairing | `PairStart{spake2Msg}`, `PairFinish{spake2Msg, certFingerprint}`, `PairResult` (sent once; later sessions use mTLS) |
| Agent lifecycle | `AgentUpdateOffer{version, sha256}`, `AgentUpdateStatus`, `Uninstall` |
| Bundle | `BundleOffer{target, buildHash}`, `BundleChunk`, `BundleStatus{loaded / needsReinstall}` (on iOS the bundle *is* the app) |
| Catalog | `IndexRequest`, `IndexSnapshot{uilensIndexJson}` |
| Render | `OpenStory{storyId, args, globals, mode, viewport, device, density}`, `SetArgs{seq, delta}`, `SetGlobals{seq, delta}`, `SetEnvironment{seq, theme, locale, fontScale, insets, windowFocus}`, `RenderAck{seq, frameId, renderMs}` |
| Media | `StreamConfig{codec: h264 / png-tiles, w, h, fps}`, `VideoPacket{pts, key, config, payload}`, `StillFrame{frameId, dirtyRects, png}`, `RequestKeyFrame` |
| Input | `Pointer{id, action, x, y (normalized 0..1), buttons, pressure}`, `Key{code, modifiers, action}`, `Text{utf8}`, `Scroll`, `Clipboard` |
| Feedback | `ActionLogged{name, argsJson}`, `Log{level, msg}`, `SemanticsSnapshot` |
| Tests | `RunTests{scenarioIds, record / verify}`, `TestProgress`, `TestResult{scenarioId, pass, diffPct, artifactRef}` |

Input coordinates should be normalized against the streamed frame, and keep pointer id, action and pressure, so that touch semantics survive the trip. RFB/VNC cannot carry multitouch, because its PointerEvent has only a button mask ([RFC 6143](https://www.rfc-editor.org/rfc/rfc6143)).

### 3.5 Pairing and streaming session

```mermaid
sequenceDiagram
    autonumber
    actor Dev as Developer
    participant D as uilens-desktop (manager)
    participant A as uilens-agent (device / sim / desktop)
    Note over A: Agent advertises _uilens._tcp via mDNS<br/>TXT = cert fingerprint, no command port open yet
    D->>D: Browse _uilens._tcp (JmDNS / NsdManager / NWBrowser)
    Dev->>A: Tap "Pair" (opens a short-lived pairing window)
    A-->>Dev: Show QR (host, port, fingerprint, secret) or 6-digit code
    Dev->>D: Scan QR / type code
    D->>A: TLS 1.3 connect (ephemeral cert)
    D->>A: PairStart (SPAKE2 msg, password = code + TLS exporter)
    A->>D: PairFinish (SPAKE2 msg + long-term cert fingerprint)
    D->>A: PairResult (manager cert fingerprint)
    Note over D,A: Both pin each other's certs; pairing window closes
    D->>A: mTLS connect (pinned) + Hello{uilens/1, capabilities}
    A->>D: HelloAck{agentVersion, platform, codecs}
    D->>A: BundleOffer{buildHash}
    A->>D: BundleStatus{loaded}  (or needsReinstall → adb / simctl / devicectl)
    D->>A: OpenStory{id, args, globals, device, density}
    A->>D: StreamConfig{h264, 1080x2400, 60}
    loop Every change
        A->>D: VideoPacket / StillFrame
    end
    Dev->>D: Drag "fontScale" slider
    D->>A: SetEnvironment{seq=42, fontScale=1.3}
    A->>D: RenderAck{seq=42, renderMs} + new frame
    Dev->>D: Click on frame
    D->>A: Pointer{id=0, down, 0.42, 0.77}
    A->>D: ActionLogged{"onClick"} + frame
    D->>A: RunTests{verify}
    A->>D: TestResult[]
    D->>A: Bye
```

The pairing design copies adb wireless debugging. adb runs SPAKE2 (BoringSSL) inside TLS and appends 64 bytes of exported keying material to the password, which binds the password exchange to that TLS channel. The payload is then sealed with AES-128-GCM ([pairing_auth.cpp](https://android.googlesource.com/platform/packages/modules/adb/+/refs/heads/main/pairing_auth/pairing_auth.cpp), [pairing_connection.cpp](https://android.googlesource.com/platform/packages/modules/adb/+/refs/heads/main/pairing_connection/pairing_connection.cpp)). The user experience (a QR code or a six-digit code) also matches Android's ([Run on device](https://developer.android.com/studio/run/device)).

**Recommendation:** no port should accept commands without mTLS. The pairing listener exists only while the user holds the pairing window open, and SPAKE2 authenticates it. UILens KMP should do better than Android Studio here: Studio's docs admit that mirroring traffic crosses a non-encrypted channel ([Studio mirroring](https://developer.android.com/studio/run/device)).

## 4. Answers to the ten research questions

### Q1. Reuse `@Preview` for discovery, but a stories format is still required

`androidx.compose.ui.tooling.preview.Preview` has been usable in `commonMain` since CMP 1.10. IDE rendering still needs an Android target, and the documented parameters are limited to name, group, size, locale and background ([CMP previews](https://kotlinlang.org/docs/multiplatform/compose-previews.html)). ComposablePreviewScanner already finds previews on Android and JVM, including `@PreviewParameter` and multipreviews, and Roborazzi generates preview tests from them ([scanner](https://github.com/sergio-sastre/ComposablePreviewScanner), [Roborazzi](https://github.com/takahirom/roborazzi)).

`@Preview` has no live controls, decorators, globals, interaction scripts or state variants. Showkase and Storytale both add their own APIs on top for exactly that reason. **Recommendation:** treat `@Preview` as an *import source*. Scan the classpath on JVM and Android; use KSP on iOS and Web, where classpath scanning is impossible. Map `PreviewParameterProvider` to list controls. Keep UILens KMP stories as the primary format.

IDE tooling: the IDE renders previews through Layoutlib, not through the Skiko pipeline that Desktop, iOS and Web ship ([Android previews](https://developer.android.com/develop/ui/compose/tooling/previews)). IDE previews therefore cannot serve as UILens KMP's fidelity reference. An IntelliJ plugin for UILens KMP was not researched (**no data**).

### Q2. Pixel identity is achievable per platform, never across platforms

The research supports a narrower goal: **"identical to the real app on the same platform and host"**.

**The two rendering families.** Desktop, iOS and Web all render through Skiko, and the off-screen test paths on all three use the same CPU raster surface ([ComposeUiTest.skiko.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui-test/src/skikoMain/kotlin/androidx/compose/ui/test/ComposeUiTest.skiko.kt)). Android uses its own framework. Even within the Skiko family, Roborazzi records Desktop goldens per host OS ([Roborazzi](https://github.com/takahirom/roborazzi)). Community reports describe text differences between Skia and native iOS text, and teams pinning CI to macOS (**unverified**, [Slack](https://slack-chats.kotlinlang.org/t/16713429/has-anyone-managed-to-get-text-to-display-identically-betwee?t=v2)).

**Recommendation: the determinism levers to apply.**

- **Same theme code.** Stories reuse the app's real theme and decorators, never a copy.
- **Bundled fonts.** Turn off web font fallback with `fontFallbackUrl = null`; the default downloads from Google Fonts. Note that CMP 1.13 strips JRE fonts from desktop packages ([CMP 1.13](https://kotlinlang.org/docs/multiplatform/whats-new-compose-113.html)).
- **Pinned rasterization.** Use the same `FontRasterizationSettings` (smoothing, hinting, subpixel) on every non-Android target ([source](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui-text/src/nonAndroidMain/kotlin/androidx/compose/ui/text/FontRasterizationSettings.nonAndroid.kt)).
- **Explicit time.** Drive frames with `render(nanoTime)` or `mainClock`, under `StandardTestDispatcher`.
- **Fixed density and size.** Pin them per Mode. The test harness defaults to 1024×768 at density 1.
- **Pinned CI host OS** for Desktop goldens.
- **Per-platform golden sets**, plus a diff threshold (`changeThreshold`).

**Gaps to state openly.**

- **GPU vs raster.** No official documentation of the pixel differences between the on-screen GPU path and the off-screen raster path was found (**no data**). "Identical to the running app" is therefore tested within a threshold, not byte-for-byte.
- **Android.** Robolectric and Layoutlib are ported frameworks; no source quantifies their difference from a device (**no data**). Android goldens should come from one chosen pipeline (Roborazzi/Robolectric for CI), with on-device checks through the agent.
- **Linear font scaling.** commonMain scales sp linearly, while Android 14+ scales non-linearly ([FontScaling.android.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui-unit/src/androidMain/kotlin/androidx/compose/ui/unit/FontScaling.android.kt)). Simulated large-font previews will therefore differ from a real Android device.

### Q3. Live properties need no rebuild; code changes hot-reload only on desktop

Property changes are runtime state, not code. **Args** are `MutableState` values, the pattern Storytale uses ([Story.kt](https://github.com/Kotlin/Storytale/blob/main/modules/runtime-api/src/commonMain/kotlin/org/jetbrains/compose/storytale/Story.kt)). **Globals** are `CompositionLocal`s, wrapped in `key(...)` where a full recomposition is needed. That is JetBrains' documented pattern for density and locale ([resource environment](https://kotlinlang.org/docs/multiplatform/compose-resource-environment.html)).

**What can be overridden through public common API:** `LocalDensity` (density and fontScale), `LocalLayoutDirection`, and `LocalWindowInfo`. material3-adaptive reads `LocalWindowInfo`, so window size classes follow automatically ([WindowAdaptiveInfo.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/material3/adaptive/adaptive/src/commonMain/kotlin/androidx/compose/material3/adaptive/WindowAdaptiveInfo.kt)).

**What is not public:**

- Dark theme on Skiko goes through `LocalSystemTheme`. It is deprecated, "made public by mistake", and marked `@InternalComposeUiApi` ([SystemTheme.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui/src/skikoMain/kotlin/androidx/compose/ui/SystemTheme.kt)).
- Insets go through internal `LocalPlatformWindowInsets`, tagged "TODO: Remove as part of CMP-9379" ([CompositionLocals.skiko.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui/src/skikoMain/kotlin/androidx/compose/ui/platform/CompositionLocals.skiko.kt)).
- Locale needs JetBrains' per-platform `LocalAppLocale` workaround.

UILens KMP therefore needs its own locals for theme, locale and insets, behind an adapter.

**Code changes** go through Compose Hot Reload. CHR 1.3.0 has shipped inside the CMP Gradle plugin since 1.10 and runs on JetBrains Runtime with enhanced class redefinition. The docs list only desktop; the README lists experimental Android support (API 28+, method bodies only, `remember` state resets) ([CHR docs](https://kotlinlang.org/docs/multiplatform/compose-hot-reload.html), [CHR README](https://github.com/JetBrains/compose-hot-reload)). iOS and Web have no hot reload.

**Recommendation.** The desktop manager should run the in-process host on JBR with CHR enabled. Android agents should try CHR's experimental mode first, then fall back to reinstalling with `adb install -r`. iOS and Web rebuild: iOS reinstalls through `simctl`/`devicectl`, Web reloads the page.

**<100 ms.** No measurement of recomposition latency on a property change was found (**no data**). The local path involves only a state write and a recomposition, so the target is plausible (**inference**). `RenderAck{renderMs}` and an in-app timing overlay should verify it continuously.

### Q4. Web: render in Wasm for catalog and web mode, stream for everything else

Web mode has to run the component through the real browser renderer, because that is what ships. Compose web reads `devicePixelRatio`, `prefers-color-scheme` and `navigator.languages` directly from the browser ([ComposeWindowState.web.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui/src/webMain/kotlin/androidx/compose/ui/window/ComposeWindowState.web.kt), [SystemThemeObserver.web.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui/src/webMain/kotlin/androidx/compose/ui/window/SystemThemeObserver.web.kt), [PlatformLocale.web.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui-text/src/webMain/kotlin/androidx/compose/ui/text/intl/PlatformLocale.web.kt)).

**Size and maturity.** The only official size figure is Skiko's Wasm binary: **7.4 MB per copy** in CMP 1.13, down from 8.6 MB ([CMP 1.13](https://kotlinlang.org/docs/multiplatform/whats-new-compose-113.html)). No total bundle size or time-to-first-frame figures exist (**no data**). The minimum browsers are Chrome 119, Firefox 120 and Safari 18.2 ([Wasm FAQ](https://kotlinlang.org/docs/wasm-faq.html)). The web target is still Beta.

**What a parent page can and cannot emulate.** A parent page can only resize the iframe. True DPR, color scheme, reduced motion, user agent, locale, offline mode and storage reset need the Chrome DevTools Protocol. Its `Emulation` domain covers `setDeviceMetricsOverride`, `setEmulatedMedia`, `setUserAgentOverride` and more; `Network.emulateNetworkConditions` is deprecated in favour of rule-based conditions; `Storage.clearDataForOrigin` resets storage ([Emulation.pdl](https://github.com/ChromeDevTools/devtools-protocol/blob/master/pdl/domains/Emulation.pdl), [Network.pdl](https://github.com/ChromeDevTools/devtools-protocol/blob/master/pdl/domains/Network.pdl), [Storage.pdl](https://github.com/ChromeDevTools/devtools-protocol/blob/master/pdl/domains/Storage.pdl)). Playwright Java 1.65.2 exposes all of these from the JVM ([Playwright](https://playwright.dev/java/docs/emulation)). One caveat: CMP does not map `prefers-reduced-motion` at all, so that toggle affects only components that read `matchMedia` themselves ([webMain search](https://github.com/JetBrains/compose-multiplatform-core/tree/jb-main/compose/ui/ui/src/webMain)).

**Recommendation.** Split web mode into two tiers. **Web mode, basic** runs in any browser: iframe size, plus injected shims for `navigator.languages` and `matchMedia`, following JetBrains' locale snippet. **Web mode, full** is driven from the desktop app: it launches Chromium through Playwright and either shows that window or streams it.

**Stream-only?** Not for the catalog. The browser client can stream device and window modes through WebCodecs: Chrome 94+, Firefox 130+, Safari 16.4+, secure context only ([MDN VideoDecoder](https://developer.mozilla.org/en-US/docs/Web/API/VideoDecoder)). But a browser cannot browse mDNS or pin a self-signed WSS certificate. The web client must therefore reach agents through the desktop app acting as a broker, or through a relay with a real certificate (**inference**).

### Q5. Desktop mode: imitate the chrome by default, offer a real window on an agent

A real Compose Desktop window gives true chrome only for the host OS. Jewel's `DecoratedWindow` throws if JBR is missing. On macOS and Windows it delegates to JBR's native custom title bar, so it cannot be painted inside a canvas or switched to another OS. Only its Linux title bar is drawn in Compose ([DecoratedWindow.kt](https://github.com/JetBrains/intellij-community/blob/master/platform/jewel/decorated-window/src/main/kotlin/org/jetbrains/jewel/window/DecoratedWindow.kt), [TitleBar.Linux.kt](https://github.com/JetBrains/intellij-community/blob/master/platform/jewel/decorated-window/src/main/kotlin/org/jetbrains/jewel/window/TitleBar.Linux.kt)). `Tray` and `MenuBar` exist only as real OS objects ([Tray.desktop.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui/src/desktopMain/kotlin/androidx/compose/ui/window/Tray.desktop.kt)).

**Recommendation:** the default is **imitation**. UILens KMP draws title bars for macOS, Windows 11 and GNOME/KDE, menus and a tray icon, each with active and inactive variants, and wires focus to a fake `LocalWindowInfo.isWindowFocused`. Window size, HiDPI scale and the OS light/dark setting are `LocalWindowInfo`, `LocalDensity` and a UILens KMP theme local.

**"Real window" mode** runs on a desktop agent of the target OS and streams the agent's own window. That needs OS capture consent:

- **macOS:** ScreenCaptureKit and TCC. The `CGWindowListCreateImage` API is obsoleted in macOS 15 ([WebKit bug](https://bugs.webkit.org/show_bug.cgi?id=277564)). The monthly re-prompt reported for Sequoia is **unverified** ([9to5Mac](https://9to5mac.com/2024/08/14/macos-sequoia-screen-recording-prompt-monthly/)).
- **Windows:** WGC, with its picker and yellow border ([Microsoft](https://learn.microsoft.com/en-us/windows/apps/develop/media-authoring-processing/screen-capture)).
- **Wayland:** the portal, with restore tokens ([portal](https://flatpak.github.io/xdg-desktop-portal/docs/doc-org.freedesktop.portal.ScreenCast.html)).

The off-screen `ImageComposeScene` avoids consent but is not a real window. Popups and dialogs reportedly go missing from it (**unverified**, [Slack](https://slack-chats.kotlinlang.org/t/18842878/is-it-possible-to-take-screenshot-of-popups-dialogs-on-deskt)).

### Q6. Run inside a real Simulator or Emulator by self-rendering; Apple sets the hard limits

**Android Emulator.** Install the agent APK with `adb install -r` and launch it. Connect through `adb reverse`, the reverse tunnel scrcpy uses to avoid race conditions ([scrcpy develop.md](https://github.com/Genymobile/scrcpy/blob/master/doc/develop.md)). The agent renders the story off-screen, encodes with MediaCodec and streams. It needs no MediaProjection consent or foreground service, both of which are mandatory for system capture on Android 14+ ([MediaProjection](https://developer.android.com/media/grow/media-projection)).

For whole-device fidelity (system bars, IME), there are two options. The emulator's gRPC `streamScreenshot` sends raw images, with `sendTouch`/`sendKey` for input ([emulator_controller.proto](https://android.googlesource.com/platform/external/qemu/+/refs/heads/emu-master-dev/android/android-grpc/services/emulator-controller/proto/emulator_controller.proto)). For remote use, its WebRTC `Rtc` service is the better path ([container scripts](https://github.com/google/android-emulator-container-scripts)). Use `-no-window` for CI ([emulator CLI](https://developer.android.com/studio/run/emulator-commandline)).

**iOS Simulator** (Xcode 27.2 is current). `simctl` covers install, uninstall, launch, openurl, appearance, content size, status-bar overrides, privacy, screenshot and recordVideo. It has **no live frame stream and no touch or keyboard injection** (local `xcrun simctl help`, Xcode 27.2). idb and AXe get live streaming and input from private CoreSimulator/SimulatorKit frameworks ([idb](https://github.com/facebook/idb)). **Recommendation:** run the agent app inside the simulator. It renders its own Skiko raster (`ImageComposeScene` is shared Skiko code), streams over loopback, and receives input as UILens KMP `Pointer` messages injected into its own scene. Simulators share the host network, and the simulator does not enforce local-network privacy ([TN3179](https://developer.apple.com/documentation/technotes/tn3179-understanding-local-network-privacy.md)). Two limits remain:

- UIKit interop views probably do not appear in a Skia raster capture (**inference**, not verified).
- Live on-screen layers reportedly cannot be captured with `layer.render(in:)` (**unverified**, [Slack](https://slack-chats.kotlinlang.org/t/18859068/has-anyone-had-a-usecase-and-successfully-were-about-to-take?t=v2)).

For system-level fidelity, use `simctl io recordVideo` or screenshots as snapshots. Whether it can stream live is **no data**.

**Apple restrictions for physical devices.**

- **Free accounts are unusable for a durable agent.** Profiles last 7 days, with at most 3 devices and 3 apps per device ([memberships](https://developer.apple.com/support/compare-memberships/)).
- **No downloaded code.** Guideline 2.5.2 bans downloading code that changes functionality, and EU notarization says apps "cannot download executable code" ([guidelines](https://developer.apple.com/app-store/review/guidelines/), [DMA](https://developer.apple.com/support/dma-and-apps-in-the-eu/)).
- **Suspended apps lose their sockets.** When iOS suspends an app, its connections are defuncted ([TN2277](https://developer.apple.com/library/prerelease/mac/technotes/tn2277/_index.html)), so the agent must stay in the foreground.
- **Local-network permission.** Bonjour and outbound LAN connections need the Local Network permission, while accepting inbound TCP does not ([TN3179](https://developer.apple.com/documentation/technotes/tn3179-understanding-local-network-privacy.md)).
- **Developer Mode** is required on the device (**unverified**).
- **Device art and fonts.** Apple's Design Resources license forbids embedding device art in software and forbids mock-ups for non-Apple platforms. SF fonts have a separate license ([Apple license PDF](https://developer.apple.com/support/downloads/terms/apple-design-resources/Apple-Design-Resources-License-20230621-English.pdf)). UILens KMP must draw generic frames and use open fonts.

### Q7. Streaming: WebSocket and H.264 on LAN, WebRTC on the internet

| Path | Recommendation | Evidence |
|---|---|---|
| Loopback, adb, USB, LAN | WebSocket or TCP over mTLS with scrcpy framing. **H.264** for motion; **lossless PNG dirty-rect tiles** when the UI is static. Send frames only on change. | scrcpy measured ~67 ms at 1080×1920 and ~33 ms at 448×800, in 2019 at 30 fps granularity ([PR #646](https://github.com/Genymobile/scrcpy/pull/646)). Studio's agent defaults to 10 Mbps at up to 60 fps ([display_streamer.cc](https://github.com/JetBrains/android/blob/master/streaming/screen-sharing-agent/app/src/main/cpp/display_streamer.cc)) |
| Internet | **WebRTC**. ICE/STUN/TURN handles NAT; DTLS-SRTP encryption is mandatory ([RFC 8827](https://www.rfc-editor.org/rfc/rfc8827)); data channels carry input. Alternative: a WebSocket relay (simpler, but suffers TCP head-of-line blocking). | No KMP WebRTC library covers JVM, Android, iOS and web. webrtc-java 1.0.2 is desktop-only ([GH](https://github.com/devopvoid/webrtc-java)); webrtc-kmp has no JVM target and is stale ([GH](https://github.com/shepeliev/webrtc-kmp)) |
| Not now | MOQT is still an Internet-Draft (draft-20, search summary) ([datatracker](https://datatracker.ietf.org/doc/draft-ietf-moq-transport/)). WebTransport became Baseline in 2026, but Ktor QUIC server support is **unverified** ([MDN](https://developer.mozilla.org/en-US/docs/Web/API/WebTransport)). RFB lacks multitouch and has weak authentication. | |

**H.264 is the codec floor.** Android 16 handhelds must encode H.264, VP8 and AV1 ([CDD](https://source.android.com/docs/compatibility/16/android-16-cdd)). WebRTC mandates VP8 and H.264 ([RFC 7742](https://www.rfc-editor.org/rfc/rfc7742)). scrcpy's documentation says that "H264 should provide lower latency" ([video.md](https://github.com/Genymobile/scrcpy/blob/master/doc/video.md)).

**Latency targets.** For LAN at 60 fps, 30–70 ms glass-to-glass is an **inference** from the scrcpy numbers. For the internet, 80–200 ms is an **unsourced extrapolation**. No primary measurement exists for WebRTC on a LAN (**no data**). UILens KMP should measure with scrcpy's counter-video method.

**Complexity.** WebRTC means four native integrations, while WebSocket needs only an encoder and a socket (**inference**).

### Q8. Agent install, update and uninstall per platform

| Platform | Install / update | Uninstall | Constraints |
|---|---|---|---|
| Android emulator and device | `adb install -r` (keeps data), `install-multiple` for split APKs. Pair Wi-Fi once by QR or code (Android 11+); adb Wi-Fi 2.0 auto-reconnects (Android 17 + adb 37) ([adb](https://developer.android.com/tools/adb), [device](https://developer.android.com/studio/run/device)) | `pm uninstall [-k]` | Android 14+: dynamically loaded DEX must be read-only. Android 17 with targetSdk 37 blocks LAN in **both directions** without `ACCESS_LOCAL_NETWORK` ([LNP](https://developer.android.com/privacy/local-network-permission)). Prefer `adb reverse` (**inference**: the LNP doc does not mention adb) |
| iOS Simulator | `xcrun simctl install <dev> <.app>`, then `simctl launch` (env vars use the `SIMCTL_CHILD_` prefix) | `simctl uninstall <dev> <bundle>` | Simulator builds need no provisioning profile (**unverified**) |
| iOS device | `xcrun devicectl device install app`, `device process launch` (Xcode 27.2; versioned JSON output is "stable across releases") | `devicectl device uninstall app` | Paid program for durable signing. TestFlight allows 100 internal and 10,000 external testers, and external builds need review ([TestFlight](https://developer.apple.com/testflight/)). Every code change means a reinstall |
| Desktop (macOS / Windows / Linux) | Conveyor: signed, self-updating native packages, notarization from any OS, free for open source ([Conveyor](https://conveyor.hydraulic.dev/latest/)). Or jpackage `--launcher-as-service` (JDK 25) ([jpackage](https://man.archlinux.org/man/jpackage-openjdk25.1.en)) | OS package removal | macOS launchd *agents* need `AssociatedBundleIdentifiers` or `SMAppService` for local-network attribution; daemons are auto-allowed ([TN3179](https://developer.apple.com/documentation/technotes/tn3179-understanding-local-network-privacy.md)). Notarization requires the paid program |

**Recommendation.** The main app can push to Android and Apple devices without any prior install, because adb, simctl and devicectl are already available to it. A remote desktop is different: the first install is a user-run installer (**inference**), and later updates travel over the paired channel (`AgentUpdateOffer` with a SHA-256 check) or through Conveyor's own updater. Keep the agent *shell* and the story *bundle* separate. On JVM and Android the bundle can be swapped without reinstalling; on iOS it cannot.

### Q9. What already exists: integrate, don't rebuild

**Storytale.** Interoperate; do not depend on it or fork it. Its API is "unstable", it is an incubator project, it has no tests or addons, and its compiler plugin follows Kotlin releases. Its last bump was to CMP 1.12.2 and Kotlin 2.3.20, while CMP 1.13 already needs Kotlin 2.4.20 ([commits](https://github.com/Kotlin/Storytale/commits/main), [CMP releases](https://github.com/JetBrains/compose-multiplatform/releases)). Storytale's stories register themselves into a global `storiesStorage` list ([StoryDelegate.kt](https://github.com/Kotlin/Storytale/blob/main/modules/runtime-api/src/commonMain/kotlin/org/jetbrains/compose/storytale/StoryDelegate.kt)), so a `uilens-interop-storytale` adapter can read that list (**inference**).

**Reuse:**

- ComposablePreviewScanner for preview import.
- Roborazzi or Paparazzi for Android goldens.
- `runComposeUiTest` and `ImageComposeScene` for Skiko goldens ([CMP testing](https://kotlinlang.org/docs/multiplatform/compose-test.html)).
- Compose Hot Reload for desktop reload. Its MCP tools (`take_screenshot`, `get_semantic_tree`, `click`) are ready-made automation hooks ([CHR docs](https://kotlinlang.org/docs/multiplatform/compose-hot-reload.html)).
- The device_frame data model (MIT) for device frames.
- Paparazzi's `DeviceConfig` presets and AOSP `devices.tar.gz` for Android device metrics ([DeviceConfig.kt](https://github.com/cashapp/paparazzi/blob/master/paparazzi/src/main/java/app/cash/paparazzi/DeviceConfig.kt), [Roborazzi qualifiers](https://github.com/takahirom/roborazzi/blob/main/roborazzi/src/main/java/com/github/takahirom/roborazzi/RobolectricDeviceQualifiers.kt)).
- Playwright Java for full web mode.
- JmDNS 3.6.5 for discovery ([jmdns](https://github.com/jmdns/jmdns)).
- Conveyor for packaging.
- Koin and Metro patterns for page stories.

**Study, but do not embed:**

- scrcpy and the Android Studio agent, for streaming design.
- idb and AXe, for simulator input (private APIs).
- Expo, which proves the "native shell + reloadable payload" model and its store limits ([EAS Update](https://docs.expo.dev/eas-update/introduction/)).
- Appetize, a hosted streaming reference (its ~80–200 ms latency is **unverified**).

**Skip:** Redwood, which is "no longer under active development" ([Redwood](https://github.com/cashapp/redwood)), and compose-cupertino, whose last release was in 2024. For an iOS look, Calf 0.14.0 is the active option ([Calf](https://github.com/MohamedRejeb/Calf)).

### Q10. Main risks

The risk table is in section 6. The three that matter most:

1. **Internal CMP APIs.** Theme, insets and locale overrides have no public API. Contain them behind a UILens KMP adapter.
2. **Apple's code-loading and signing rules.** These make iOS a rebuild-and-reinstall loop. Accept it and automate it.
3. **Storytale.** If JetBrains stabilises Storytale, it absorbs the plain gallery niche. Differentiate on tests, agents and display modes, and interoperate.

## 5. Stack options

| | **A. Self-rendering KMP stack** (recommended) | **B. Host-capture and mirroring stack** | **C. Build on Storytale + WebRTC everywhere** |
|---|---|---|---|
| Core | UILens KMP-owned model, KSP2 index, delegate DSL, `@Preview` import | Same model, but stories run inside full apps on real emulators, simulators and desktops | Extend or fork Storytale's compiler plugin and gallery |
| Rendering for modes | In-process on desktop (canvas, simulated mobile, imitation chrome). Agents self-render via Skiko raster or Android's own view | System-level capture: emulator gRPC/WebRTC, scrcpy-style shell agent, idb/SimulatorKit, ScreenCaptureKit, WGC, portal | Storytale gallery per target |
| Transport | WebSocket/TCP + mTLS on loopback, adb and LAN; WebRTC later for internet | Mix: gRPC, scrcpy sockets, WebRTC | WebRTC for all links |
| Pros | No OS capture consent or private APIs. Deterministic raster shared by tests and agents. One runtime everywhere. Smallest native footprint | Highest fidelity: real system bars, IME, popups, interop views, real window chrome | JetBrains alignment. Source capture for a code view comes free |
| Cons | Simulated modes approximate the OS (no SystemUI, linear fontScale, interop views missing from capture). Popups need care | Consent prompts (TCC, WGC picker, MediaProjection per session). Private Apple frameworks break with Xcode releases. Many native dependencies | Unstable incubator API. Compiler-plugin lockstep with Kotlin. Four WebRTC integrations before the first demo |
| Fit to requirements | Meets <100 ms local, deterministic tests and secure agents early; full fidelity added later | Strongest for mode (d) "real execution"; weakest for determinism and security | Weakest on extensibility and tests |

**Recommendation: Option A, with B's techniques as opt-in "full fidelity" capabilities.** Those are the emulator gRPC/WebRTC path for a whole Android device, `simctl`/`devicectl` capture for iOS snapshots, and the agent's own real window for desktop mode. Storytale and `@Preview` are supported as import sources only.

The concrete stack, all versions as of 2026-12-02:

- **Platform:** CMP 1.13.0 on Kotlin 2.4.20, plus KSP 2.3.14 ([KSP](https://github.com/google/ksp)).
- **Desktop manager:** runs on JBR with CHR 1.3.0.
- **Networking:** Ktor 3.6.2. Its CIO engine is the only one for non-JVM targets and has no HTTP/2 ([engines](https://ktor.io/docs/server-engines.html)), so **agents should dial out to the JVM manager wherever possible**.
- **Discovery:** JmDNS on JVM, `NsdManager` on Android, Network.framework on iOS.
- **Packaging:** Conveyor.
- **Android goldens:** Roborazzi 1.80.0.
- **Full web mode:** Playwright Java 1.65.2.

## 6. Risks

| # | Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|---|
| 1 | Internal or deprecated CMP APIs change: `LocalSystemTheme`, `LocalPlatformWindowInsets` (CMP-9379), restricted `LocalProvidableLocaleList` | High | Medium | Use UILens KMP-owned locals for theme, locale and insets that apps opt into, plus a thin per-CMP-version adapter module. Pin a tested CMP version per UILens KMP release |
| 2 | Pixel mismatch: Android vs Skiko, host OS fonts, GPU vs raster (**no data** on the size) | Certain | High for the screenshot promise | Per-platform golden sets, bundled fonts, pinned `FontRasterizationSettings`, `fontFallbackUrl=null`, pinned CI OS, diff thresholds. State the promise honestly as "same platform, same host" |
| 3 | Simulated modes mislead: linear fontScale vs Android's non-linear scaling, fake insets, no SystemUI | High | Medium | Label simulated modes. Use one-click "verify on real emulator/simulator". Draw device data from Paparazzi/AOSP and device_frame |
| 4 | Apple rules: no code download (2.5.2), 7-day free profiles, suspension kills sockets, Developer Mode, local-network prompt | Certain | High for iOS physical | Dev-signed agent with `devicectl` reinstall per build; simulator-first workflow; foreground-only sessions; agent accepts inbound TCP (no LNP needed) or uses USB |
| 5 | Android 17 local-network protection (targetSdk 37) blocks LAN both ways | High | Medium | `adb reverse` by default; request `ACCESS_LOCAL_NETWORK` only for Wi-Fi mode; use the `NsdManager` picker flow |
| 6 | WebRTC complexity (4 native integrations, TURN operations) | High | Medium | Defer to the internet phase. WebSocket relay as an interim step. Evaluate a Pion or libdatachannel sidecar ([Pion](https://github.com/pion/webrtc), [libdatachannel](https://github.com/paullouisageneau/libdatachannel)) |
| 7 | Remote latency misses expectations | Medium | Medium | Static-frame PNG tiles, change-only frames, H.264 without B-frames, `RenderAck` telemetry, counter-video benchmark. The <100 ms promise applies only locally |
| 8 | Security: exposed agent ports, weak pairing | Medium | High | No command port without mTLS. SPAKE2 bound to the TLS exporter. Time-boxed pairing window. Certificate pinning and revocation list. Agent dials out where possible. No unencrypted adb-tcpip mode |
| 9 | OS capture consent for "real window" desktop mode (TCC re-prompts, WGC border, portal) | High | Low–Medium | Real-window capture is opt-in and per agent; the default is imitation chrome plus off-screen render |
| 10 | Storytale stabilises and absorbs the niche | Medium | High (product) | Differentiate on tests, Modes/Scenarios, agents and display modes. Ship a Storytale import adapter. Track upstream |
| 11 | KSP2 multiplatform rough edges (duplicate generation in intermediate source sets) | Medium | Low | Generate only from `commonStories` metadata; use `ksp.experimental.metadata.own.sources.only` ([KSP](https://github.com/google/ksp)) |
| 12 | Wasm web Beta status and size (7.4 MB Skiko plus app) | Medium | Medium | `preload*` APIs, static hosting with caching, keep the web client optional for viewing; measure (**no data** on totals) |
| 13 | Device art and font licensing (Apple Design Resources, SF fonts, OS caption glyphs **no data**) | Medium | High (legal) | Self-drawn generic vector frames and chrome; open fonts (Inter/Noto); legal review before shipping OS-specific chrome |
| 14 | Scope creep: 4 display modes × 5 targets × 2 clients | High | High (product) | Phased plan below; each phase ships a usable tool |
| 15 | Version skew between manager, agent and bundle | Medium | Medium | `Hello` capability negotiation, `uilens/1` protocol version, bundle build hash, auto-update offer |

## 7. Phased MVP plan

Complexity uses a 1–5 scale. No calendar dates are given.

| Phase | Scope | Exit criteria | Complexity |
|---|---|---|---|
| **0. Core and desktop catalog** | `uilens-core`, `uilens-runtime`, `uilens-ksp`, `uilens-gradle-plugin`, `uilens-desktop` with sidebar, search, groups, tags, state variants (loading/empty/error), and a controls panel (text, boolean, enum, number/range, color, alignment). Canvas mode with background and grid. Actions log. CHR on JBR | A sample design system browses and edits live; render-time telemetry shows <100 ms locally | 4 |
| **1. Environment and simulated modes** | Globals toolbar: theme, locale/RTL, font scale, density, viewport. UILens KMP locals plus CMP adapter. Device-frame catalog (device_frame port, Paparazzi/AOSP metrics), fake insets and cutouts, system bars, orientation. Desktop chrome imitation for 3 OSes with focus states | One story renders in phone, tablet and desktop-window frames with all toggles | 4 |
| **2. Tests and CI** | Modes and Scenarios; Skiko raster runner (JVM, iOS simulator, Wasm) via `runComposeUiTest`/`ImageComposeScene`; Roborazzi bridge for Android; determinism kit (fonts, rasterization, clock); `uilensRecord`/`uilensVerify`; `@Preview` import; headless CI | Green record/verify on Linux CI for JVM and Android, and on macOS CI for iOS simulator | 4 |
| **3. Web client and web mode** | wasmJs static catalog build (hostable anywhere), shared `uilens-manager` UI, basic web mode (iframe size plus shims); full web mode from desktop via Playwright (DPR, UA, media features, offline, storage) | A static site deploys; desktop drives a Chromium page with every listed browser setting | 3 |
| **4. Protocol and local agents** | `uilens-protocol`, WebSocket framing, PNG tiles then H.264 (MediaCodec, VideoToolbox), input injection into the agent scene. Android agent via adb (install, update, uninstall, `adb reverse`); iOS simulator agent via `simctl`; local desktop agent | Live args and input on a real emulator and simulator from the desktop; latency dashboard | 5 |
| **5. LAN, physical devices, pairing** | mDNS discovery, SPAKE2 pairing, mTLS pinning, revocation; physical Android (Wi-Fi pairing) and iOS (`devicectl`, paid team); remote desktop agent packaged with Conveyor; real-window desktop mode with OS capture opt-in; remote test runs | Pair a phone by QR, stream, run tests on device; no unauthenticated port in a port scan | 5 |
| **6. Internet** | `uilens-relay`; WebRTC on desktop (webrtc-java) and browser first, then Android and iOS; web client streaming through broker or relay | A remote agent behind NAT streams to the web client | 5 |
| **7. Extensibility and ecosystem** | Stable addon API (panels, tools, decorators, presets), docs site, Storytale interop, optional MCP endpoint (a trend set by Storybook 11, CHR and Widgetbook v4) | Third-party addon published without forking UILens KMP | 3 |

## 8. Sources

All sources were checked on 2026-12-02 unless another date is noted. Versions are as observed on that date. Facts marked **unverified** in the body rest on the secondary sources marked the same way below.

**Explorers and story formats**
- Storybook npm registry, latest 11.0.1 — https://registry.npmjs.org/storybook
- Storybook GitHub repo and v11.0.0 release notes (2026-12-01) — https://github.com/storybookjs/storybook ; https://github.com/storybookjs/storybook/releases/tag/v11.0.0
- Storybook docs v11: CSF https://storybook.js.org/docs/api/csf ; Controls https://storybook.js.org/docs/essentials/controls ; Toolbars & globals https://storybook.js.org/docs/essentials/toolbars-and-globals ; Loaders https://storybook.js.org/docs/writing-stories/loaders ; Viewport https://storybook.js.org/docs/essentials/viewport ; Addon types https://storybook.js.org/docs/addons/addon-types ; Addons API https://storybook.js.org/docs/addons/addons-api ; Story rendering https://storybook.js.org/docs/configure/story-rendering ; Indexers https://storybook.js.org/docs/api/main-config/main-config-indexers ; Builders https://storybook.js.org/docs/builders ; Publish https://storybook.js.org/docs/sharing/publish-storybook ; Testing https://storybook.js.org/docs/writing-tests
- Storybook channels source (default branch) — https://github.com/storybookjs/storybook/tree/next/code/core/src/channels
- Storybook for React Native README (v11), npm 11.0.1 — https://github.com/storybookjs/react-native ; https://registry.npmjs.org/@storybook/react-native
- Widgetbook pub.dev 3.25.0 / 4.0.0-beta.15 — https://pub.dev/packages/widgetbook ; https://pub.dev/api/packages/widgetbook ; changelog https://pub.dev/packages/widgetbook/changelog
- Widgetbook GitHub — https://github.com/widgetbook/widgetbook
- Widgetbook docs: use cases https://docs.widgetbook.io/use-cases/overview ; annotations https://docs.widgetbook.io/use-cases/annotations ; knobs https://docs.widgetbook.io/knobs/overview ; addons https://docs.widgetbook.io/addons/overview ; viewport https://docs.widgetbook.io/addons/viewport-addon ; custom addon https://docs.widgetbook.io/addons/custom-addon ; embedding https://docs.widgetbook.io/essentials/embedding ; index https://docs.widgetbook.io/llms.txt ; v4 what's new https://docs.widgetbook.io/~v4/whats-new-in-v4 ; v4 core concepts https://docs.widgetbook.io/~v4/core-concepts ; v4 index https://docs.widgetbook.io/~v4/llms.txt ; Cloud https://docs.widgetbook.io/cloud ; Figma reviews https://docs.widgetbook.io/cloud/reviews/figma
- JetBrains Storytale repo and README (incubator; README version 0.0.4-alpha01+dev19) — https://github.com/Kotlin/Storytale ; commits https://github.com/Kotlin/Storytale/commits/main ; releases https://github.com/Kotlin/Storytale/releases
- Storytale on Maven Central, gallery 0.1.0-alpha01 (last updated 2026-10-16) — https://repo1.maven.org/maven2/org/jetbrains/compose/storytale/gallery/maven-metadata.xml ; https://repo1.maven.org/maven2/org/jetbrains/compose/storytale/
- Storytale source: Story.kt, StoryDelegate.kt, StoryParameterDelegate.kt, PreviewParameter.kt, StorytaleLoweringExtension.kt, StorytaleGradlePlugin.kt, StoryParameters.kt (main branch) — https://github.com/Kotlin/Storytale/tree/main/modules
- Storytale community fork (**unverified**, secondary) — https://klibs.io/project/aryapreetam/Storytale
- Showkase README, 1.0.5 (2025-08-05) — https://github.com/airbnb/Showkase
- Composium — https://github.com/oleginvoke/composium ; CStories — https://github.com/mplessis/CStories ; remote-compose-storybook — https://github.com/ardmn/remote-compose-storybook
- Android Compose previews guide — https://developer.android.com/develop/ui/compose/tooling/previews ; Preview API reference — https://developer.android.com/reference/kotlin/androidx/compose/ui/tooling/preview/Preview
- Apple SwiftUI: Preview macro https://developer.apple.com/documentation/swiftui/preview(_:traits:_:body:) ; Previewable https://developer.apple.com/documentation/swiftui/previewable() ; PreviewModifier https://developer.apple.com/documentation/swiftui/previewmodifier ; Xcode preview process: page did not render (**unverified**) https://developer.apple.com/documentation/xcode/previewing-your-apps-interface-in-xcode
- Ladle docs, @ladle/react 5.1.1 — https://ladle.dev/docs/ ; https://registry.npmjs.org/@ladle/react ; https://github.com/tajo/ladle
- Histoire guide, 1.0.0-beta.2 — https://histoire.dev/guide/ ; https://registry.npmjs.org/histoire ; https://github.com/histoire-dev/histoire
- Lookbook v2.3.17 — https://github.com/lookbook-hq/lookbook

**Compose Multiplatform, tooling and testing**
- CMP releases (1.13.0, 2026-12-01) — https://github.com/JetBrains/compose-multiplatform/releases
- What's new in CMP 1.13 (page date 2026-12-01) — https://kotlinlang.org/docs/multiplatform/whats-new-compose-113.html
- CMP 1.12 Skia m150 note (**unverified**, search snippet) — https://kotlinlang.org/docs/multiplatform/whats-new-compose-112.html
- Supported platforms stability (page date 2025-09-10) — https://kotlinlang.org/docs/multiplatform/supported-platforms.html
- CMP 1.9.0 web Beta blog (403; search snippets only, **unverified**) — https://blog.jetbrains.com/kotlin/2025/09/compose-multiplatform-1-9-0-compose-for-web-beta/
- Skiko releases (v0.158.0-alpha04, 2026-12-01; v0.157.0, 2026-11-17) — https://github.com/JetBrains/skiko/releases ; SystemTheme.awt.kt / SystemTheme.web.kt — https://github.com/JetBrains/skiko
- CMP source (`JetBrains/compose-multiplatform-core`, branch jb-main, commit ccf8f1dc1fda): ImageComposeScene.skiko.kt, ComposeUiTest.skiko.kt (+v2), Density.kt, FontScaling.android.kt, CompositionLocals.kt, CompositionLocals.skiko.kt, SystemTheme.kt, WindowInsets.skiko.kt, PlatformWindowInsets.skiko.kt, WindowInsets.android.kt, WindowInfo.kt, WindowAdaptiveInfo.kt, ComposeViewportConfiguration.web.kt, ComposeWindowState.web.kt, SystemThemeObserver.web.kt, ComposeWindowInternal.web.kt, PlatformLocale.web.kt, FontRasterizationSettings.nonAndroid.kt, TextStyle.nonAndroid.kt, Window.desktop.kt, WindowDecoration.desktop.kt, Tray.desktop.kt — https://github.com/JetBrains/compose-multiplatform-core/tree/jb-main
- Resource environment / overrides (page date 2026-10-02) — https://kotlinlang.org/docs/multiplatform/compose-resource-environment.html
- CMP previews (page date 2026-03-04) — https://kotlinlang.org/docs/multiplatform/compose-previews.html ; Android KMP page — https://developer.android.com/kotlin/multiplatform
- Compose Hot Reload releases (1.3.0, 2026-11-20) and README — https://github.com/JetBrains/compose-hot-reload/releases ; https://github.com/JetBrains/compose-hot-reload ; docs (page date 2026-10-06) https://kotlinlang.org/docs/multiplatform/compose-hot-reload.html
- CMP testing (page date 2026-05-15) — https://kotlinlang.org/docs/multiplatform/compose-test.html ; desktop UI testing — https://kotlinlang.org/docs/multiplatform/compose-desktop-ui-testing.html
- ComposablePreviewScanner 0.11.0 (2026-12-01) — https://github.com/sergio-sastre/ComposablePreviewScanner
- Roborazzi 1.80.0 (2026-11-30) — https://github.com/takahirom/roborazzi ; RobolectricDeviceQualifiers.kt, RoborazziComposeOptions.kt (main)
- Paparazzi 2.0.0-alpha05.1 (2026-09-28) — https://github.com/cashapp/paparazzi/blob/master/CHANGELOG.md ; DeviceConfig.kt https://github.com/cashapp/paparazzi/blob/master/paparazzi/src/main/java/app/cash/paparazzi/DeviceConfig.kt
- Dropshots 0.6.0 — https://github.com/dropbox/dropshots ; Shot 6.1.0 — https://github.com/pedrovgs/Shot
- Compose Preview Screenshot Testing — https://developer.android.com/studio/preview/compose-screenshot-testing ; with AGP test suites — https://developer.android.com/studio/preview/compose-screenshot-testing-with-testsuites
- KSP README, 2.3.14 (2026-11-13) — https://github.com/google/ksp
- Metro 1.6.0 README and docs — https://github.com/ZacSweers/metro ; https://zacsweers.github.io/metro/latest/ ; https://zacsweers.github.io/metro/latest/aggregation/
- Redwood 0.19.0 — https://github.com/cashapp/redwood
- Koin 4.2.2 — https://github.com/InsertKoinIO/koin ; Compose docs https://insert-koin.io/docs/reference/koin-compose/compose/ ; testing https://insert-koin.io/docs/reference/koin-compose/compose-testing/
- kotlin-inject 0.9.0 — https://github.com/evant/kotlin-inject ; Compose state hoisting — https://developer.android.com/develop/ui/compose/state-hoisting ; kotlin-faker — https://github.com/serpro69/kotlin-faker ; kotlinfixture — https://github.com/appmattus/kotlinfixture
- Kotlin/Wasm FAQ and overview (page date 2026-11-26) — https://kotlinlang.org/docs/wasm-faq.html ; https://kotlinlang.org/docs/wasm-overview.html
- Community text-rendering reports (**unverified**) — https://slack-chats.kotlinlang.org/t/22921291/hello-i-have-a-question-about-font-rendering-on-ios-it-is-ve?t=v2 ; https://slack-chats.kotlinlang.org/t/2488957/maybe-it-s-just-platform-specific-if-i-run-the-tests-on-maco ; https://slack-chats.kotlinlang.org/t/16713429/has-anyone-managed-to-get-text-to-display-identically-betwee?t=v2 ; iOS layer capture https://slack-chats.kotlinlang.org/t/18859068/has-anyone-had-a-usecase-and-successfully-were-about-to-take?t=v2 ; LocalSystemTheme report https://slack-chats.kotlinlang.org/t/34387785/hello-after-updating-to-compose-multiplatform-1-12-i-started ; ImageComposeScene popups https://slack-chats.kotlinlang.org/t/18842878/is-it-possible-to-take-screenshot-of-popups-dialogs-on-deskt ; https://slack-chats.kotlinlang.org/t/2472911/i-use-imagecomposescene-with-this-code-to-take-screenshots-o?t=v2

**Display modes, frames, chrome, web emulation**
- device_frame 1.4.0 and flutter_device_preview repo (MIT) — https://pub.dev/packages/device_frame ; https://github.com/aloisdeniel/flutter_device_preview ; info.dart, iphone_16_pro/device.dart, frame.g.dart
- KFrame (license **unverified**) — https://github.com/estivensh/KFrame ; appframe v0.3.0 — https://github.com/youndie/appframe ; insetsx (stale) — https://github.com/mori-atsushi/insetsx
- Apple Design Resources License (PDF dated 2023-06-21) — https://developer.apple.com/support/downloads/terms/apple-design-resources/Apple-Design-Resources-License-20230621-English.pdf
- Google Device Art Generator — https://developer.android.com/distribute/marketing-tools/device-art-generator
- Jewel DecoratedWindow, TitleBar.Linux.kt, TitleBar.MacOS.kt, README — https://github.com/JetBrains/intellij-community/tree/master/platform/jewel
- JetBrains Runtime API WindowDecorations — https://github.com/JetBrains/JetBrainsRuntimeApi/blob/main/src/com/jetbrains/WindowDecorations.java ; mirror javadoc (**unverified**) https://jetbrains.github.io/JetBrainsApiTest/jetbrains.runtime.api/com/jetbrains/WindowDecorations.CustomTitleBar.html
- CDP Emulation, Network, Storage domains (devtools-protocol master, last commit 2026-12-02) — https://github.com/ChromeDevTools/devtools-protocol/tree/master/pdl/domains ; https://chromedevtools.github.io/devtools-protocol/tot/Emulation/
- Playwright Java emulation, v1.65.2 (2026-12-01) — https://playwright.dev/java/docs/emulation ; https://github.com/microsoft/playwright-java/releases
- chrome-devtools-kotlin 8.3.0 — https://github.com/joffrey-bion/chrome-devtools-kotlin
- compose-cupertino — https://github.com/alexzhirkevich/compose-cupertino ; Calf v0.14.0 — https://github.com/MohamedRejeb/Calf

**Streaming, transport, security**
- scrcpy v5.0.1 (2026-10-08): README, doc/develop.md, doc/video.md, doc/audio.md, PR #646 — https://github.com/Genymobile/scrcpy
- Android Studio device mirroring and wireless pairing — https://developer.android.com/studio/run/device
- Android Studio screen-sharing agent source — https://github.com/JetBrains/android/blob/master/streaming/screen-sharing-agent/app/src/main/cpp/display_streamer.cc ; emulator client paths https://github.com/JetBrains/android/tree/master/streaming/src/com/android/tools/idea/streaming/emulator
- Emulator gRPC proto (emu-master-dev) — https://android.googlesource.com/platform/external/qemu/+/refs/heads/emu-master-dev/android/android-grpc/services/emulator-controller/proto/emulator_controller.proto
- android-emulator-container-scripts — https://github.com/google/android-emulator-container-scripts ; 2019 blog (search summary) https://android-developers.googleblog.com/2019/10/continuous-testing-with-new-android.html
- webrtc-java v1.0.2 — https://github.com/devopvoid/webrtc-java ; webrtc-kmp — https://github.com/shepeliev/webrtc-kmp ; GetStream webrtc-android — https://github.com/GetStream/webrtc-android ; LiveKit Android v2.31.0 — https://github.com/livekit/client-sdk-android ; Pion v5.0.0-rc.5 — https://github.com/pion/webrtc ; libdatachannel v0.25.0 — https://github.com/paullouisageneau/libdatachannel ; coturn — https://github.com/coturn/coturn
- RFCs (canonical, content not re-read this session): RFC 8445, 8656, 8489, 5764, 8827, 8831, 7742, 6143, 6762, 6763, 8446, 9382 — https://www.rfc-editor.org/
- MDN BCD VideoDecoder/VideoEncoder/WebTransport — https://github.com/mdn/browser-compat-data ; MDN VideoDecoder (modified 2026-11-10) https://developer.mozilla.org/en-US/docs/Web/API/VideoDecoder ; MDN WebTransport (modified 2026-11-13) https://developer.mozilla.org/en-US/docs/Web/API/WebTransport
- MOQT draft-20 (search summary) — https://datatracker.ietf.org/doc/draft-ietf-moq-transport/ ; W3C WebCodecs (not re-read) — https://www.w3.org/TR/webcodecs/
- noVNC v1.7.0 — https://github.com/novnc/noVNC ; TigerVNC v1.16.2 — https://github.com/TigerVNC/tigervnc
- Android 16 CDD — https://source.android.com/docs/compatibility/16/android-16-cdd
- Apple VideoToolbox / Microsoft MF H.264 / FFmpeg VAAPI (not re-read) — https://developer.apple.com/documentation/videotoolbox ; https://learn.microsoft.com/en-us/windows/win32/medfound/h-264-video-encoder ; https://trac.ffmpeg.org/wiki/Hardware/VAAPI
- Apple High Performance screen sharing (search summary) — https://support.apple.com/guide/remote-desktop/apdf8e09f5a9/mac ; https://support.apple.com/guide/mac-help/mchl1883115d/mac
- Parsec latency blogs (**unverified**) — https://parsec.app/blog/parsec-game-streaming-total-latency-at-240-frames-per-second-c0818cc0daa5 ; https://parsec.app/blog/latency-and-bandwidth-availability-across-the-world-make-cloud-gaming-a-real-possibility-a5fc422e5908 ; third-party comparison (**unverified**) https://tech-insider.org/parsec-vs-moonlight-vs-steam-link-2026/
- Sunshine — https://github.com/LizardByte/Sunshine ; Moonlight-qt v6.2.0 — https://github.com/moonlight-stream/moonlight-qt
- JmDNS v3.6.5 — https://github.com/jmdns/jmdns
- AOSP adb pairing: pairing_auth.cpp, pairing_connection.cpp (main) — https://android.googlesource.com/platform/packages/modules/adb/+/refs/heads/main/
- Ktor 3.6.2: server platforms https://ktor.io/docs/server-platforms.html ; engines https://ktor.io/docs/server-engines.html ; releases https://github.com/ktorio/ktor/releases
- Discovery and relay references (not re-read): NsdManager https://developer.android.com/reference/android/net/nsd/NsdManager ; NWBrowser https://developer.apple.com/documentation/network/nwbrowser ; Noise https://noiseprotocol.org/noise.html ; Tailscale DERP https://tailscale.com/kb/1232/derp-servers ; Cloudflare TURN https://developers.cloudflare.com/realtime/turn/

**Agent platform constraints**
- Local tool help on this Mac (Xcode 27.2 build 27B52, macOS 27.0.1, iOS 27.1 simulator runtime): `xcrun simctl help` / `launch` / `io` / `ui` / `status_bar` / `privacy`; `xcrun devicectl` / `device capture`
- idb (moved to the meta org, requires Xcode 26+) — https://github.com/facebook/idb ; AXe README (search snippet; Device Hub detail **unverified**) — https://raw.githubusercontent.com/cameroncooke/AXe/main/README.md ; self-hosted Appetize alternative (**unverified**) — https://dev.to/joduchan/we-built-a-self-hosted-appetize-alternative-no-cloud-uploads-no-monthly-fees-wda-free-ios-touch-4e2e
- Apple TN3179 Local network privacy (revision 2026-10-06) — https://developer.apple.com/documentation/technotes/tn3179-understanding-local-network-privacy.md
- Apple memberships — https://developer.apple.com/support/compare-memberships/ ; TestFlight — https://developer.apple.com/testflight/ ; App Review Guidelines — https://developer.apple.com/app-store/review/guidelines/ ; DMA in the EU — https://developer.apple.com/support/dma-and-apps-in-the-eu/
- Apple TN2277 (partly dated) — https://developer.apple.com/library/prerelease/mac/technotes/tn2277/_index.html ; forum threads (**unverified**) https://developer.apple.com/forums/thread/802375 ; https://developer.apple.com/forums/thread/651367 ; https://developer.apple.com/forums/thread/689128 ; https://developer.apple.com/forums/thread/847998 ; Developer Mode page did not load (**unverified**) https://developer.apple.com/documentation/xcode/enabling-developer-mode-on-a-device
- Android adb — https://developer.android.com/tools/adb ; MediaProjection — https://developer.android.com/media/grow/media-projection ; Android 14 / 15 behavior changes — https://developer.android.com/about/versions/14/behavior-changes-14 ; https://developer.android.com/about/versions/15/behavior-changes-15 ; Android 17 all-apps changes (search snippet) — https://developer.android.com/about/versions/17/behavior-changes-all ; Local network permission — https://developer.android.com/privacy/local-network-permission ; Emulator command line — https://developer.android.com/studio/run/emulator-commandline
- macOS capture: WebKit bug 277564 — https://bugs.webkit.org/show_bug.cgi?id=277564 ; SCScreenshotManager (search snippet) — https://developer.apple.com/documentation/screencapturekit/scscreenshotmanager.md ; Sequoia re-prompt reports (**unverified**) — https://9to5mac.com/2024/08/14/macos-sequoia-screen-recording-prompt-monthly/ ; https://macrumors.com/2024/10/07/apple-screen-recording-popup-update
- Windows.Graphics.Capture (ms.date 2026-08-23) — https://learn.microsoft.com/en-us/windows/apps/develop/media-authoring-processing/screen-capture ; DXGI Desktop Duplication — https://learn.microsoft.com/en-us/windows/win32/direct3ddxgi/desktop-dup-api
- xdg-desktop-portal ScreenCast — https://flatpak.github.io/xdg-desktop-portal/docs/doc-org.freedesktop.portal.ScreenCast.html
- Conveyor docs (version not stated) — https://conveyor.hydraulic.dev/latest/ ; jpackage JDK 25 — https://man.archlinux.org/man/jpackage-openjdk25.1.en ; https://docs.oracle.com/en/java/javase/25/jpackage/packaging-overview.html
- Expo EAS Update and development builds — https://docs.expo.dev/eas-update/introduction/ ; https://docs.expo.dev/develop/development-builds/introduction/ ; Appetize — https://appetize.io/ ; latency figure (**unverified**) https://expo.dev/articles/cloud-simulators/cloud-vs-local-simulators

**Explicit "no data" items carried over from the notes.** Total size and time-to-first-frame for a CMP Wasm bundle. Pixel parity between GPU and raster output, and between iOS and Desktop raster output. Whether UIKit interop views appear in `captureToImage()`. A glass-to-glass latency figure for WebRTC on a LAN. Android Studio's codec selection order. Whether `devicectl` screen-record or `simctl recordVideo` can stream live. Licensing of OS caption-button glyphs. The full Android Studio `spec:` device grammar. Which API will replace `LocalPlatformWindowInsets` (CMP-9379). Pricing for Widgetbook Cloud and Chromatic. Storytale's roadmap.
