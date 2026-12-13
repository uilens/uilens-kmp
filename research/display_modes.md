# UILens KMP display/emulation modes: APIs, libraries, fidelity limits

All sources checked 2026-12-02 unless noted. "CMP source" = `JetBrains/compose-multiplatform-core`, branch `jb-main`, commit `ccf8f1dc1fda` (2026-12-02), whose `libraryversions.toml` declares `COMPOSE = "1.12.0-beta01"`, `COMPOSE_MATERIAL3_ADAPTIVE = "1.3.0-beta02"`. Repo files were read directly (sparse clone); links point at the `jb-main` path.

## Q1. Compose environment overrides (density, font scale, layout direction, locale, dark theme, insets, window info, size classes)

### Takeaway
Density/fontScale (`LocalDensity`), layout direction (`LocalLayoutDirection`) and window size/focus (`LocalWindowInfo`, which material3-adaptive reads) are public, providable CompositionLocals in commonMain. Faking these is cheap and works on every target. Dark theme, locale and WindowInsets cannot be overridden through public common API. On skiko targets (desktop/iOS/web) theme and insets go through `@InternalComposeUiApi` locals (`LocalSystemTheme`, `LocalPlatformWindowInsets`), both marked for removal. On Android they come from `LocalConfiguration` and the View's `WindowInsetsHolder`, so UILens KMP needs its own app-level locals (`LocalAppTheme`, `LocalAppLocale`, a fake insets provider) as JetBrains' own docs recommend.

### Cited Findings
**Density / fontScale**
- `fun Density(density: Float, fontScale: Float = 1f): Density` is common API. — [CMP source Density.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui-unit/src/commonMain/kotlin/androidx/compose/ui/unit/Density.kt)
- JetBrains docs say `LocalDensity` "is common API and works on all platforms", and show overriding it with `CompositionLocalProvider(LocalDensity provides …)` plus `key(customAppDensity)`. — [kotlinlang.org compose-resource-environment, page dated 2026-10-02](https://kotlinlang.org/docs/multiplatform/compose-resource-environment.html)
- On Android, font scaling is non-linear (`FontScaleConverterFactory.isNonLinearFontScalingActive(fontScale)` / `forScale(fontScale)` in `FontScaling.android.kt`). There is no equivalent in commonMain, so a commonMain `Density(d, fontScale)` scales sp linearly. — [CMP source FontScaling.android.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui-unit/src/androidMain/kotlin/androidx/compose/ui/unit/FontScaling.android.kt)

**Layout direction / locale**
- `LocalLayoutDirection` is a public `ProvidableCompositionLocal<LayoutDirection>` in commonMain `CompositionLocals.kt`. — [CMP source CompositionLocals.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui/src/commonMain/kotlin/androidx/compose/ui/platform/CompositionLocals.kt)
- The same file declares the public read-only `LocalLocaleList` / `LocalLocale` (`compositionLocalWithComputedDefaultOf { LocalLocaleList.currentValue.first() }`). The providable `LocalProvidableLocaleList` is annotated `@VisibleForTesting` and `@RestrictTo(LIBRARY_GROUP)`, so apps cannot officially provide it. — [same file](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui/src/commonMain/kotlin/androidx/compose/ui/platform/CompositionLocals.kt)
- JetBrains' recommended locale override is a "temporary workaround until a common public API exists": an `expect object LocalAppLocale` with per-platform actuals.
  - Android: `Locale.setDefault`, `configuration.setLocale`, `resources.updateConfiguration`, then `LocalConfiguration provides`.
  - iOS: write `NSUserDefaults` `"AppleLanguages"`.
  - Desktop: `Locale.setDefault`.
  - Web: an `index.html` script that patches the `Navigator.prototype.languages` getter to return `window.__customLocale` and dispatches `languagechange`.
  - Content is wrapped in `key(customAppLocale)` so it recomposes.
  — [kotlinlang.org compose-resource-environment](https://kotlinlang.org/docs/multiplatform/compose-resource-environment.html)
- Compose web reads the platform locale from `window.navigator.languages`. — [CMP source PlatformLocale.web.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui-text/src/webMain/kotlin/androidx/compose/ui/text/intl/PlatformLocale.web.kt)

**Dark theme**
- The docs say `isSystemInDarkTheme()` reads `Configuration.uiMode and UI_MODE_NIGHT_MASK` on Android and `LocalSystemTheme.current` on iOS/desktop/web. Their override snippet provides `LocalSystemTheme` with `@OptIn(InternalComposeUiApi::class)` on skiko targets, and a copied `Configuration` with modified `uiMode` via `LocalConfiguration` on Android. — [kotlinlang.org compose-resource-environment](https://kotlinlang.org/docs/multiplatform/compose-resource-environment.html)
- In CMP source, `LocalSystemTheme` and `enum SystemTheme {Dark, Light, Unknown}` carry `@Deprecated("This property was made public by mistake and will be removed in a future release")` and `@InternalComposeUiApi`. The default value comes from skiko's `currentSystemTheme`. — [CMP source SystemTheme.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui/src/skikoMain/kotlin/androidx/compose/ui/SystemTheme.kt)
- A Kotlinlang Slack user reported that `LocalSystemTheme` "became internal" after upgrading to CMP 1.12 — **unverified** (forum). It conflicts with the source above, where the property is public but deprecated and internal-API-annotated. — [slack-chats](https://slack-chats.kotlinlang.org/t/34387785/hello-after-updating-to-compose-multiplatform-1-12-i-started)
- On desktop (AWT), skiko's `currentSystemTheme` comes from a native `SystemThemeHelper.getCurrentSystemTheme()`. — [skiko SystemTheme.awt.kt](https://github.com/JetBrains/skiko/blob/master/skiko/skiko-platform/src/awtMain/kotlin/org/jetbrains/skiko/SystemTheme.awt.kt) (skiko latest release v0.157.0, 2026-11-17)

**WindowInsets**
- On skiko targets, every `WindowInsets.Companion.*` getter (`statusBars`, `navigationBars`, `displayCutout`, `ime`, `safeDrawing`, `safeContent`, `waterfall`, `captionBar`, …) reads `LocalPlatformWindowInsets.current.<x>.toWindowInsets()`. — [CMP source WindowInsets.skiko.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/foundation/foundation-layout/src/skikoMain/kotlin/androidx/compose/foundation/layout/WindowInsets.skiko.kt)
- `LocalPlatformWindowInsets` is a `staticCompositionLocalOf<PlatformWindowInsets>` annotated `@InternalComposeUiApi`, with a source comment "TODO: Remove as part of CMP-9379". It is provided in `ProvidePlatformCompositionLocals` from `platformContext.windowInsets`. — [CMP source CompositionLocals.skiko.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui/src/skikoMain/kotlin/androidx/compose/ui/platform/CompositionLocals.skiko.kt)
- `interface PlatformWindowInsets` (`@InternalComposeUiApi`) has default-zero members: `displayCutouts: List<Rect>`, `cutoutPath: Path?`, `captionBar`, `displayCutout`, `ime`, `mandatorySystemGestures`, `navigationBars`, `statusBars`, `systemBars`, `systemGestures`, `tappableElement`, `waterfall`. Faking a notch shape is therefore possible, but only through internal API. — [CMP source PlatformWindowInsets.skiko.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui/src/skikoMain/kotlin/androidx/compose/ui/platform/PlatformWindowInsets.skiko.kt)
- On Android, `WindowInsets.Companion.statusBars` = `WindowInsetsHolder.current().statusBars`. The holder is keyed on `LocalView.current`, not on an overridable CompositionLocal. — [CMP source WindowInsets.android.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/foundation/foundation-layout/src/androidMain/kotlin/androidx/compose/foundation/layout/WindowInsets.android.kt)
- CMP 1.13.0 web: `ComposeViewport(configure = { enableBrowserWindowInsets = true })` exposes browser safe-area/keyboard insets via `WindowInsets.safeDrawing`/`ime`. It needs `viewport-fit=cover`; without it, the browser pads and reports zero insets. — [What's new in CMP 1.13.0 (beta01 tag; page footer 2026-12-01)](https://kotlinlang.org/docs/multiplatform/whats-new-compose-113.html); default `false` in [ComposeViewportConfiguration.web.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui/src/webMain/kotlin/androidx/compose/ui/window/ComposeViewportConfiguration.web.kt)
- `mori-atsushi/insetsx` (Apache-2.0, "WindowInsets utility for compose multiplatform") last released v0.1.0-alpha10 on 2023-06-25. It is stale. — [GitHub API repos/mori-atsushi/insetsx](https://github.com/mori-atsushi/insetsx)

**LocalWindowInfo / size classes**
- `LocalWindowInfo: ProvidableCompositionLocal<WindowInfo>` is public in commonMain. `interface WindowInfo` exposes `isWindowFocused`, `keyboardModifiers`, `containerSize: IntSize` and `containerDpSize: DpSize`. — [CMP source WindowInfo.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui/src/commonMain/kotlin/androidx/compose/ui/platform/WindowInfo.kt), [CompositionLocals.kt L250](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui/src/commonMain/kotlin/androidx/compose/ui/platform/CompositionLocals.kt)
- material3-adaptive `currentWindowAdaptiveInfo(...)` computes the window size from `LocalWindowInfo.current.containerSize` with `LocalDensity`. `currentWindowDpSize()` / `currentWindowSize()` are deprecated in favour of `LocalWindowInfo.current.containerDpSize` / `containerSize`. — [CMP source WindowAdaptiveInfo.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/material3/adaptive/adaptive/src/commonMain/kotlin/androidx/compose/material3/adaptive/WindowAdaptiveInfo.kt)

### Inferences
- A UILens KMP "environment provider" can override density, fontScale, layout direction, window size class and focus in pure commonMain by providing a fake `WindowInfo`. Window size class follows automatically because material3-adaptive reads `LocalWindowInfo`.
- Theme, locale and insets need UILens KMP-owned locals that user components must read, or opt-in internal API on skiko only. Neither faithfully fakes Android's `WindowInsetsHolder` or `LocalConfiguration`-derived `stringResource`.
- Recommended design: render on the JVM desktop host and supply a custom `PlatformWindowInsets` via `@OptIn(InternalComposeUiApi::class)`, behind an adapter so CMP-9379 changes are contained.
- fontScale fidelity vs Android 14+ is limited: commonMain scaling is linear, Android's is non-linear above a threshold.

### Gaps
- What CMP-9379 will replace `LocalPlatformWindowInsets` with: the issue was not fetched.
- Whether CMP desktop `@Preview` honours `@Preview(locale/fontScale/uiMode)` parameters: no data found.

## Q2. How Android Studio Preview, Paparazzi and Roborazzi model device configs

### Takeaway
All three drive the real Android framework through Layoutlib or Robolectric with an Android `Configuration` built from resource qualifiers. Android Studio's `@Preview` uses `device = "id:…"` or `"spec:width=…,height=…,dpi=…"` plus `uiMode`, `locale`, `fontScale` and `showSystemUi`. Paparazzi's `DeviceConfig` and Roborazzi's qualifier strings are good, citable data models for UILens KMP's Android device catalog.

### Cited Findings
- `@Preview` constructor (ui-tooling-preview, Cmn since 1.9.0): `name, group, apiLevel, widthDp, heightDp, locale, fontScale (≥0.01), showSystemUi, showBackground, backgroundColor (ARGB Long), uiMode (Configuration.uiMode bitmask), device (Devices.DEFAULT), wallpaper`. — [Preview API reference](https://developer.android.com/reference/kotlin/androidx/compose/ui/tooling/preview/Preview)
- `device` values include `id:pixel_5` … `id:pixel_10_pro_fold`, `id:pixel_11_pro_fold`, `id:pixel_tablet`, `id:wearos_*`, and specs such as `spec:width=411dp,height=891dp` and `spec:width=1280dp,height=800dp,dpi=240`. — [Preview API reference](https://developer.android.com/reference/kotlin/androidx/compose/ui/tooling/preview/Preview)
- `showSystemUi=true` displays the status bar and action bar and renders "in the context of a full activity". — [Preview API reference](https://developer.android.com/reference/kotlin/androidx/compose/ui/tooling/preview/Preview)
- `locale` follows the resource qualifier format. For RTL, use `ar` or the `ar-rXB` pseudo-locale. — [Preview API reference](https://developer.android.com/reference/kotlin/androidx/compose/ui/tooling/preview/Preview)
- Custom specs use the `spec:width=px,height=px,dpi=int...` form (Studio Flamingo+). — [Compose previews guide](https://developer.android.com/develop/ui/compose/tooling/previews)
- Multipreview templates `@PreviewScreenSizes`, `@PreviewFontScales`, `@PreviewLightDark` and `@PreviewDynamicColors` exist since ui-tooling-preview 1.6.0-alpha01. — [Compose previews guide](https://developer.android.com/develop/ui/compose/tooling/previews)
- Previews render via Layoutlib, "a custom version of the Android framework designed to run outside of Android devices", with no network access, no file access, and some `Context` APIs missing. `LocalInspectionMode.current == true` inside previews. — [Compose previews guide](https://developer.android.com/develop/ui/compose/tooling/previews)
- Paparazzi `DeviceConfig(...)` fields: `screenHeight, screenWidth, xdpi, ydpi, orientation, uiMode, nightMode, density, fontScale, layoutDirection, locale, ratio, size, keyboard, touchScreen, keyboardState, softButtons, navigation, screenRound, released`. These map to Layoutlib `FolderConfiguration` qualifiers. — [Paparazzi DeviceConfig.kt (master)](https://github.com/cashapp/paparazzi/blob/master/paparazzi/src/main/java/app/cash/paparazzi/DeviceConfig.kt); latest release 2.0.0-alpha05.1, 2026-09-28
- Paparazzi example: `PIXEL_9 = DeviceConfig(screenHeight=2424, screenWidth=1080, xdpi=428, ydpi=424, density=Density.create(420), ratio=LONG, …, released="August 13, 2024")`. The file has about 37 presets. — [Paparazzi DeviceConfig.kt](https://github.com/cashapp/paparazzi/blob/master/paparazzi/src/main/java/app/cash/paparazzi/DeviceConfig.kt)
- Roborazzi `RobolectricDeviceQualifiers` is generated from the AOSP `sdklib` `devices.tar.gz`, e.g. `MediumPhone = "w411dp-h914dp-normal-long-notround-any-420dpi-keyshidden-nonav"`. — [Roborazzi RobolectricDeviceQualifiers.kt](https://github.com/takahirom/roborazzi/blob/main/roborazzi/src/main/java/com/github/takahirom/roborazzi/RobolectricDeviceQualifiers.kt); latest release 1.80.0, 2026-11-30
- `RoborazziComposeOptions.Builder` has `size(widthDp,heightDp)`, `background`, `uiMode(Int)` (night via `UI_MODE_NIGHT_MASK`), `locale(String)` (added as a Robolectric qualifier, blank becomes `en`), `fontScale(Float)` (Robolectric `RuntimeEnvironment.setFontScale`), `inspectionMode` (provides `LocalInspectionMode`), and `activityTheme`. Qualifiers are batched into one `setQualifiers()` call. — [RoborazziComposeOptions.kt](https://github.com/takahirom/roborazzi/blob/main/roborazzi-compose/src/main/java/com/github/takahirom/roborazzi/RoborazziComposeOptions.kt)

### Inferences
- For the "Android look", the most faithful local path on a JVM host is Layoutlib (Paparazzi) or Robolectric native graphics (Roborazzi). A plain CMP-desktop render only approximates it (no `Configuration`, no Android `Resources`, linear fontScale).
- UILens KMP can import Paparazzi's preset table and the AOSP `devices.tar.gz` (via Roborazzi's generator) as its Android device metrics source, rather than hand-curating.

### Gaps
- The full grammar of `spec:` (keys like `isRound`, `chinSize`, `orientation`, `navigation`, `cutout`, `parent`) was not shown on the fetched pages. Studio docs on the device-spec DSL were not retrieved. **no data**.
- How Studio draws `showSystemUi` (real SystemUI vs. Layoutlib-drawn bars): no data.

## Q3. Device-frame libraries and device-art licensing

### Takeaway
Flutter's `device_frame` is the reference design. Each device is a `DeviceInfo` with a screen size in points, a pixel ratio, portrait and landscape safe areas, a vector `screenPath`, and a vector `framePainter` code-generated from Figma, all under MIT. No mature Compose equivalent exists. Apple's Design Resources license forbids embedding Apple device art in software and forbids mock-ups for non-Apple platforms. UILens KMP must ship self-drawn, generic frames.

### Cited Findings
- `device_frame` 1.4.0, MIT, verified publisher aloisdeniel.com; platforms Android/iOS/Linux/macOS/web/Windows; "all frames are designed in a Figma file". — [pub.dev device_frame](https://pub.dev/packages/device_frame)
- The repo `aloisdeniel/flutter_device_preview` is MIT, 2.4k stars, last push 2026-08-25. The `device_frame` dir was last committed 2025-06-30. — [GitHub API](https://github.com/aloisdeniel/flutter_device_preview)
- `DeviceInfo` fields: `identifier` (platform, `DeviceType`, id), `name`, `safeAreas` (EdgeInsets, portrait), `rotatedSafeAreas` (landscape), `screenPath: Path`, `pixelRatio: double`, `framePainter: CustomPainter`, `frameSize: Size`, `screenSize: Size`. Factories: `genericPhone`, `genericTablet`, `genericDesktopMonitor` (with `windowPosition: Rect`), `genericLaptop`. — [device_frame info.dart](https://github.com/aloisdeniel/flutter_device_preview/blob/main/device_frame/lib/src/info/info.dart)
- Example iPhone 16 Pro entry: `pixelRatio: 3`, `frameSize: Size(873, 1806)`, `screenSize: Size(402, 874)`, `safeAreas: top 62, bottom 34`, `rotatedSafeAreas: left 62, right 62, bottom 21`. The frame painter is "Generated with https://fluttershapemaker.com and manually adjusted" (Path `cubicTo` code). — [iphone_16_pro/device.dart](https://github.com/aloisdeniel/flutter_device_preview/blob/main/device_frame/lib/src/devices/ios/iphone_16_pro/device.dart), [frame.g.dart](https://github.com/aloisdeniel/flutter_device_preview/blob/main/device_frame/lib/src/devices/ios/iphone_16_pro/frame.g.dart)
- Device folders: iOS (iPhone SE, 12/13 families, 15 Pro/Pro Max, 16/16 Plus/16 Pro/16 Pro Max, iPad, iPad Air 4, iPad Pro 11/12.9/13 M4) plus `android`, `macos`, `windows`, `linux` and `generic`. — [devices dir](https://github.com/aloisdeniel/flutter_device_preview/tree/main/device_frame/lib/src/devices)
- Kotlin candidates:
  - `estivensh/KFrame`: 0 stars, no license in the GitHub metadata, last release v0.1.4 on 2025-04-16. Its klibs listing describes "simulated device frames" for Android/iOS/Desktop/Web — [GitHub API](https://github.com/estivensh/KFrame), [klibs.io](https://klibs.io/project/estivensh/KFrame). Klibs lists MIT while GitHub has no license field, so the license is **unverified**.
  - `youndie/appframe` (MIT, v0.3.0 on 2026-11-04): "Compose-drawn title bar carrying the host platform's own window controls". It is a desktop window frame, not a phone frame. — [GitHub API](https://github.com/youndie/appframe)
- Apple Design Resources License (PDF dated 20230621): the license is limited to "creating mock-ups of user interfaces designed for use in software products that run only on Apple's macOS, iOS, watchOS, tvOS, and/or visionOS". You may not use it for mock-ups "running on any non-Apple operating system software". "You may not embed the Apple Design Resources in any software programs or other products". Template Content "may not otherwise be used, extracted, copied, modified, distributed, or repackaged". The SF font has a separate license. — [Apple Design Resources License PDF](https://developer.apple.com/support/downloads/terms/apple-design-resources/Apple-Design-Resources-License-20230621-English.pdf)
- Google's Device Art Generator is a web tool that wraps screenshots in device artwork for "your website or in other promotional materials". It tells developers not to use its output in Google Play feature graphics or screenshots. The page states no redistribution license. — [Device art generator](https://developer.android.com/distribute/marketing-tools/device-art-generator)

### Inferences
- UILens KMP should port the `device_frame` data model (MIT allows it, with attribution) to Kotlin: `DeviceSpec(id, platform, type, screenSizeDp, pixelRatio, safeAreasPortrait/Landscape, screenPath, cutoutPath, frameDrawer)`. Frames should be drawn as Compose `Path`s, not shipped bitmaps.
- Apple bezel/product images from Design Resources cannot be bundled in UILens KMP, a software product that is also cross-platform. Generic or self-designed outlines are the safe path. device_frame's own Figma-designed vector frames are MIT, but whether they resemble Apple trade dress closely enough to matter is a legal question not resolved here.

### Gaps
- License terms for Google Pixel frame PNGs (Android Studio emulator skins, Device Art Generator assets): no explicit terms found.
- Authoritative per-device safe-area values: Apple HIG / iOS device-metrics pages were not fetched. device_frame values are community-sourced.

## Q4. Desktop window chrome (real windows and faithful imitation in a canvas)

### Takeaway
Compose Desktop supports real undecorated/transparent windows (`WindowDecoration`, experimental), `Tray`, and `MenuBar`. Jewel's `DecoratedWindow` gives native-looking title bars, but on macOS and Windows it relies on JBR's native custom-title-bar (real OS caption buttons), and it throws without JBR. That cannot be painted inside a canvas or retargeted to another OS. Only Jewel's Linux title bar is pure Compose (icons plus Compose buttons). Simulating "a Windows window on a Mac" in a canvas needs UILens KMP-drawn chrome.

### Cited Findings
- `Window(…, decoration: WindowDecoration, transparent: Boolean = false, …)` and the older `Window(…, undecorated: Boolean = false, transparent: Boolean = false, …)`. Transparency "may be set only if the window is undecorated, otherwise an exception will be thrown". `WindowDecoration` (`@ExperimentalComposeUiApi`) has `SystemDefault` and `Undecorated(resizerThickness)`. — [CMP source Window.desktop.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui/src/desktopMain/kotlin/androidx/compose/ui/window/Window.desktop.kt), [WindowDecoration.desktop.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui/src/desktopMain/kotlin/androidx/compose/ui/window/WindowDecoration.desktop.kt)
- `ApplicationScope.Tray(...)` is guarded by `val isTraySupported get() = SystemTray.isSupported()`. Desktop window sources include `Menu.desktop.kt` / `MenuComposable.desktop.kt` (MenuBar) and `Notification.desktop.kt`. — [CMP source Tray.desktop.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui/src/desktopMain/kotlin/androidx/compose/ui/window/Tray.desktop.kt)
- Jewel `DecoratedWindow`: "Requires the application to run on JetBrains Runtime; an error is thrown at runtime if JBR is not available". "On Linux, the window is rendered undecorated with a 1dp border drawn by Compose to simulate a native frame". `DecoratedWindowState` exposes `isActive` (focused), `isFullscreen`, `isMinimized` and `isMaximized`, built from `window.isActive` and extended state. — [intellij-community platform/jewel DecoratedWindow.kt](https://github.com/JetBrains/intellij-community/blob/master/platform/jewel/decorated-window/src/main/kotlin/org/jetbrains/jewel/window/DecoratedWindow.kt) (dir last commit 2026-11-26)
- Jewel `TitleBar.MacOS.kt` / `TitleBar.Windows.kt` call `JBR.getWindowDecorations().createCustomTitleBar()` / `setCustomTitleBar(window, titleBar)`, which uses native controls. macOS has an option for "new fullscreen controls". `TitleBar.Linux.kt` draws Compose `ControlButton`s (Close/Minimize/Maximize/Restore) with `IconKey`s from `TitleBarStyle.icons` and uses `JBR.getWindowMove()` for dragging. — [TitleBar.Linux.kt](https://github.com/JetBrains/intellij-community/blob/master/platform/jewel/decorated-window/src/main/kotlin/org/jetbrains/jewel/window/TitleBar.Linux.kt), [TitleBar.MacOS.kt](https://github.com/JetBrains/intellij-community/blob/master/platform/jewel/decorated-window/src/main/kotlin/org/jetbrains/jewel/window/TitleBar.MacOS.kt)
- Jewel standalone artifacts are `org.jetbrains.jewel:jewel-int-ui-standalone` and `jewel-decorated-window`, versioned `[jewel-version]-[ijp-build]`. Jewel "focus[es] on supporting only the Compose version we use internally". — [platform/jewel/README.md](https://github.com/JetBrains/intellij-community/blob/master/platform/jewel/README.md)
- JBR API `WindowDecorations.setCustomTitleBar(Frame|Dialog, CustomTitleBar)`: `CustomTitleBar` has `height` and properties. Windows and macOS share `controls.visible`. Windows-only: `controls.width`, `controls.dark`, `controls.rtl`, and `controls.<layer>.<state>` colors. — [JetBrainsRuntimeApi WindowDecorations.java](https://github.com/JetBrains/JetBrainsRuntimeApi/blob/main/src/com/jetbrains/WindowDecorations.java)
- A JBR API doc page says the custom title bar is "only macOS and Windows are supported" — [JetBrainsApiTest javadoc](https://jetbrains.github.io/JetBrainsApiTest/jetbrains.runtime.api/com/jetbrains/WindowDecorations.CustomTitleBar.html) (secondary mirror, **unverified**).
- A common misconfiguration is passing `ComponentStyling.default()` instead of `.decoratedWindow()` — **unverified** (Slack). — [slack-chats](https://slack-chats.kotlinlang.org/t/27555766/i-am-using-jbr-but-still-can-t-able-to-see-the-new-decorated)
- Focus simulation: `LocalWindowInfo.isWindowFocused` is part of the public, providable `WindowInfo` (see Q1). — [CMP source WindowInfo.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui/src/commonMain/kotlin/androidx/compose/ui/platform/WindowInfo.kt)

### Inferences
- For the in-canvas "desktop mode", UILens KMP should draw its own title bar per OS:
  - macOS: traffic lights, centered title.
  - Windows 11: caption buttons on the right, Mica-like background.
  - Linux GNOME/KDE: Adwaita/Breeze styles.
  - Each needs active and inactive variants, wired to a fake `LocalWindowInfo(isWindowFocused)`.
  - Jewel's Linux `TitleBar` code and its int-ui `TitleBarStyle` icon set are the only reusable Compose-drawn reference. Jewel macOS/Windows chrome is native and not reusable in a canvas.
- Real OS windows (spawned through Compose `Window` with `undecorated`/`transparent`) give pixel-true chrome only for the host OS.
- `Tray` and `MenuBar` can only be shown for real, not inside the canvas. On macOS, `MenuBar` goes to the global menu bar. In-canvas menus and tray must be imitations.

### Gaps
- Licensing of OS caption-button glyphs (Segoe Fluent Icons, SF Symbols) for imitation: not researched. SF Symbols is under Apple terms. **no data** fetched.
- Maintained Compose "fluent" / "macos-ui" component libraries: not researched in this pass.

## Q5. Web mode: what can be emulated from a parent page vs. via CDP

### Takeaway
Compose for Web (Wasm) reacts to real browser signals:
- `window.devicePixelRatio` for density, with a `(resolution: Ndppx)` media listener.
- `matchMedia("(prefers-color-scheme: dark)")` for `LocalSystemTheme`.
- `navigator.languages` for locale.

It does not read `prefers-reduced-motion`. A parent page can only set the iframe size. Faithful DPR, color-scheme, reduced-motion, UA, locale, offline/throttling and storage reset need Chrome DevTools Protocol emulation, which Playwright-Java (v1.65.2) or `chrome-devtools-kotlin` can drive from the JVM.

### Cited Findings
- Compose web density: `internal val actualDensity get() = window.devicePixelRatio`. A `MediaQueryListener("(resolution: ${contentScale}dppx)")` re-reads it on DPR change. — [CMP source ComposeWindowState.web.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui/src/webMain/kotlin/androidx/compose/ui/window/ComposeWindowState.web.kt)
- Compose web theme: `SystemThemeObserver` uses `MediaQueryListener("(prefers-color-scheme: dark)")`. `ComposeWindowInternal.web.kt` provides `LocalSystemTheme provides systemThemeObserver.currentSystemTheme.value…`. — [SystemThemeObserver.web.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui/src/webMain/kotlin/androidx/compose/ui/window/SystemThemeObserver.web.kt), [ComposeWindowInternal.web.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui/src/webMain/kotlin/androidx/compose/ui/window/ComposeWindowInternal.web.kt)
- skiko's own web `currentSystemTheme` returns `SystemTheme.UNKNOWN` ("TODO: getting actual OS/browser system theme"). The Compose layer above it does the matchMedia work. — [skiko SystemTheme.web.kt](https://github.com/JetBrains/skiko/blob/master/skiko/skiko-platform/src/webMain/kotlin/org/jetbrains/skiko/SystemTheme.web.kt)
- A grep of CMP `ui` web/skiko sources found no `prefers-reduced-motion` handling. — [CMP source webMain](https://github.com/JetBrains/compose-multiplatform-core/tree/jb-main/compose/ui/ui/src/webMain) (negative search result, commit ccf8f1d)
- CMP 1.13 web: `fontFallbackUrl` (Google Fonts by default) and `null` disables auto fallback. `enableBrowserWindowInsets` maps `env(safe-area-inset-*)` to `WindowInsets`. — [What's new in CMP 1.13.0](https://kotlinlang.org/docs/multiplatform/whats-new-compose-113.html)

**CDP Emulation domain** (tip of tree; devtools-protocol master last commit 2026-12-02). Source: [Emulation.pdl](https://github.com/ChromeDevTools/devtools-protocol/blob/master/pdl/domains/Emulation.pdl); human-readable page: [chromedevtools.github.io Emulation](https://chromedevtools.github.io/devtools-protocol/tot/Emulation/)

| Command | Status | Key parameters and behaviour |
| --- | --- | --- |
| `setDeviceMetricsOverride` | stable | `width`, `height`, `deviceScaleFactor`, `mobile` (meta viewport, overlay scrollbars, text autosizing), optional `screenOrientation`. Experimental: `scale`, `screenWidth/Height`, `scrollbarType` (overlay/classic/default), `viewportMeta`, `textLayoutMode`. `displayFeature`/`devicePosture` are deprecated in favour of `setDisplayFeaturesOverride`/`setDevicePostureOverride`. |
| `setEmulatedMedia(media, features[])` | stable | Media features, e.g. `prefers-color-scheme`, `prefers-reduced-motion` |
| `setUserAgentOverride(userAgent, acceptLanguage?, platform?, userAgentMetadata?)` | stable; `userAgentMetadata` experimental | `userAgentMetadata` feeds Sec-CH-UA and `navigator.userAgentData` |
| `setTouchEmulationEnabled` | stable | |
| `setTimezoneOverride` | stable | |
| `setCPUThrottlingRate(rate)` | stable | |
| `setEmulatedVisionDeficiency` | stable | |
| `setEmulatedOSTextScale(scale?)` | stable | Relevant to font scale |
| `setLocaleOverride` | experimental | |
| `setSafeAreaInsetsOverride(SafeAreaInsets{top,topMax,left,…})` | experimental | Overrides `env(safe-area-inset-*)` and `safe-area-max-inset-*` |
| `setAutoDarkModeOverride` | experimental | |
| `setFocusEmulationEnabled` | experimental | Keeps the page "focused" |
| `setDevicePostureOverride` / `setDisplayFeaturesOverride` | experimental | Foldables |
| `setDocumentCookieDisabled` | experimental | |
| `setScrollbarsHidden` | experimental | |
| `setDataSaverOverride` | experimental | |
| `setVisibleSize` | deprecated | |

**CDP Network and Storage**
- `Network.emulateNetworkConditions(offline, latency, downloadThroughput, uploadThroughput, connectionType?)` is **deprecated** in favour of experimental `emulateNetworkConditionsByRule` (URL-pattern rules) plus `overrideNetworkState` (controls `navigator.onLine` / `navigator.connection`). Cookie commands: `setCookies`, `deleteCookies`, `clearBrowserCookies`. — [Network.pdl](https://github.com/ChromeDevTools/devtools-protocol/blob/master/pdl/domains/Network.pdl)
- `Storage.clearDataForOrigin(origin, storageTypes)` and `clearDataForStorageKey(storageKey, storageTypes)` take comma-separated storage types. — [Storage.pdl](https://github.com/ChromeDevTools/devtools-protocol/blob/master/pdl/domains/Storage.pdl)

**JVM clients**
- Playwright Java `Browser.NewContextOptions` supports `setViewportSize`, `setDeviceScaleFactor`, `setIsMobile`, `setHasTouch`, `setColorScheme`, `setReducedMotion`, `setForcedColors`, `setContrast`, `setLocale`, `setTimezoneId`, `setUserAgent`, `setOffline`, `setGeolocation` and `setPermissions`. `Page.emulateMedia()` changes media type and features per page. Offline "does not affect WebRTC traffic already in progress". — [playwright.dev/java emulation](https://playwright.dev/java/docs/emulation); latest release v1.65.2, 2026-12-01 ([GitHub releases](https://github.com/microsoft/playwright-java/releases))
- `joffrey-bion/chrome-devtools-kotlin` is "An asynchronous coroutine-based Kotlin client for the Chrome DevTools Protocol"; latest release 8.3.0-1589152 on 2026-02-28. — [GitHub](https://github.com/joffrey-bion/chrome-devtools-kotlin)

### Inferences
- **Iframe-only mode (no CDP):**
  - Viewport size works.
  - DPR cannot be faked. CSS `zoom`/`transform` scales pixels but does not change `devicePixelRatio`. That is an inference: no source fetched.
  - Theme, reduced-motion and UA cannot be faked without patching `matchMedia`/`navigator` inside the iframe (same-origin script injection, as JetBrains' locale snippet does for `navigator.languages`).
  - Storage can be isolated per origin.
- **CDP mode** (headless or headed Chromium, driven from UILens KMP's JVM side): true DPR, color-scheme, reduced-motion, UA, locale, timezone, safe-area insets (pairs with CMP 1.13 `enableBrowserWindowInsets`), offline/throttling, and storage clearing. The window can be screen-captured, or the page embedded via a headed browser window.
- Reduced-motion has no effect on Compose web content unless the component itself reads `matchMedia`, because CMP does not map it.

### Gaps
- Whether Compose Wasm reacts to `Emulation.setEmulatedOSTextScale`: no data.
- Firefox/WebKit support of each Playwright option: the page gives no per-browser matrix.

## Q6. Font and text rendering determinism

### Takeaway
On non-Android targets, Compose exposes `FontRasterizationSettings` (experimental) to pin smoothing, hinting, subpixel positioning and autohinting. Combined with bundled fonts and disabled web fallback, this makes output deterministic across macOS, Windows and Linux. Android rendering (Layoutlib or device) remains a separate pipeline.

### Cited Findings
- `@ExperimentalTextApi class FontRasterizationSettings(smoothing: FontSmoothing {None, AntiAlias, SubpixelAntiAlias}, hinting: FontHinting {None, Slight, Normal, Full}, subpixelPositioning: Boolean, autoHintingForced: Boolean)`. `PlatformDefault` is produced by the registered text backend. It is passed via `PlatformTextStyle(fontRasterizationSettings = …)` in nonAndroid sources. — [CMP source FontRasterizationSettings.nonAndroid.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui-text/src/nonAndroidMain/kotlin/androidx/compose/ui/text/FontRasterizationSettings.nonAndroid.kt), [TextStyle.nonAndroid.kt](https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui-text/src/nonAndroidMain/kotlin/androidx/compose/ui/text/TextStyle.nonAndroid.kt)
- CMP 1.13: web `fontFallbackUrl = null` disables automatic Google-Fonts fallback. Desktop packaging strips bundled JRE fonts by default (`stripJreFonts = false` to opt out). — [What's new in CMP 1.13.0](https://kotlinlang.org/docs/multiplatform/whats-new-compose-113.html)
- Apple's San Francisco font "is subject to a separate license agreement". — [Apple Design Resources License](https://developer.apple.com/support/downloads/terms/apple-design-resources/Apple-Design-Resources-License-20230621-English.pdf)

### Inferences
- For reproducible snapshots, UILens KMP should:
  - Bundle all fonts (e.g. Roboto/Inter/Noto, plus emoji) as Compose resources.
  - Set `FontRasterizationSettings(AntiAlias, None or Slight, subpixelPositioning=true, autoHintingForced=false)` uniformly.
  - Disable web font fallback.
- An "iOS look" cannot legally bundle SF Pro unless that separate license permits it. Use a metric-compatible open font, or the system font only when running on Apple hosts.

### Gaps
- Exact default rasterization per OS (macOS vs. Windows vs. Linux), and whether system font fallback can be disabled on desktop JVM: not found in the fetched sources. **no data**.

## Q7. Mobile look locally (Material vs. Cupertino, system bars, safe-area data)

### Takeaway
Cross-platform iOS-styled Compose components exist: `compose-cupertino` (stale since 2024) and Calf (active, v0.14.0). Status bar, home indicator and notch must be drawn by UILens KMP. Safe-area and size data can come from device_frame (iOS), Paparazzi/AOSP `devices.tar.gz` (Android), and the Studio `Devices` ids.

### Cited Findings
- `alexzhirkevich/compose-cupertino` (Apache-2.0, 1.7k stars) was last released 0.1.0-alpha04 on 2024-04-07, with the last push 2025-10-05. Modules include `cupertino-adaptive` ("adaptive theme and wrappers for Cupertino and Material3 widgets") and `cupertino-native` (UIKit wrappers on iOS, with Compose equivalents elsewhere). — [GitHub API + README](https://github.com/alexzhirkevich/compose-cupertino)
- `MohamedRejeb/Calf` ("Compose Adaptive Look & Feel", Apache-2.0, 1.8k stars) released v0.14.0 on 2026-09-13. `calf-ui` targets Android, iOS, Desktop and Web(Js, Wasm). The README says "The main focus for now is Android and iOS" and credits compose-cupertino. — [GitHub API + README](https://github.com/MohamedRejeb/Calf)
- Android data source: AOSP `sdklib/.../devices.tar.gz`, used by Roborazzi's generated qualifiers. — [RobolectricDeviceQualifiers.kt](https://github.com/takahirom/roborazzi/blob/main/roborazzi/src/main/java/com/github/takahirom/roborazzi/RobolectricDeviceQualifiers.kt)
- iOS data source example (device_frame): iPhone 16 Pro `screenSize 402×874 pt`, `pixelRatio 3`, safe areas top 62 / bottom 34 (portrait), left/right 62 and bottom 21 (landscape). — [device_frame iphone_16_pro](https://github.com/aloisdeniel/flutter_device_preview/blob/main/device_frame/lib/src/devices/ios/iphone_16_pro/device.dart)

### Inferences
- In-canvas mobile mode can render the component inside a fake screen. It needs:
  - A fake `LocalWindowInfo` (size and focus), `LocalDensity` (pixelRatio and fontScale) and `LocalLayoutDirection`.
  - UILens KMP's own locals for theme and locale.
  - On skiko hosts, an internal `PlatformWindowInsets` fake that delivers `statusBars`, `navigationBars`, `displayCutout` and `cutoutPath` from the device spec, so `safeDrawingPadding()` behaves as on a phone.
  - Status bar, home indicator and Android nav bar drawn on top.
- Calf and compose-cupertino adaptivity is likely keyed on the compile target (expect/actual), not a runtime flag. An "iOS look on desktop" would need components that accept an explicit platform-style parameter — **unverified** inference; source not inspected.
- True Android fidelity (Configuration-based resources, non-linear font scaling, real SystemUI) needs Layoutlib/Robolectric. True iOS fidelity (UIKit interop, native text input) needs a simulator. Both fall outside "local canvas" scope.

### Gaps
- Apple HIG/device-metrics official tables for safe areas: not fetched.
- Whether Calf's adaptive switch can be forced at runtime: not verified.
