# Agent platform constraints (install/update/uninstall, capture, input, background) for UILens KMP

Research date: 2026-12-02. Version reality check (local primary evidence, this Mac, 2026-12-02): `xcodebuild -version` = **Xcode 27.2 (27B52)**; `sw_vers` = **macOS 27.0.1**; `xcrun simctl list runtimes` = **iOS 27.1** simulator runtime. So the "iOS 26 / Xcode 26" framing in the brief is one generation old; current is iOS 27 / Xcode 27 / macOS 27. Android docs reference **Android 17 (API 37)** as the current platform with adb 37.0.0. Facts labelled "local CLI help" come from running the tool's own `--help`/usage text on Xcode 27.2 on 2026-12-02 (primary source: the tool itself).

## Q1. iOS Simulator: simctl, idb, streaming, input injection, signing

### Takeaway
`simctl` (Xcode 27.2) covers install/uninstall/launch/openurl/appearance/content size/status bar/privacy/screenshot/recordVideo, but has **no live frame stream and no touch/keyboard injection**; live streaming and input need private CoreSimulator/SimulatorKit frameworks (as used by Meta's idb and the AXe CLI built on it) or capturing the Simulator window. idb is still alive (moved to the `meta` GitHub org, requires Xcode 26+), not archived.

### Cited Findings
- `simctl` subcommands (Xcode 27.2): addmedia, appinfo, boot, clone, create, delete, diagnose, erase, get_app_container, getenv, icloud_sync, install, install_app_data, io, keychain, launch, list, listapps, location, logverbose, openurl, pair, pbcopy/pbpaste/pbsync, personalization, privacy, push, reboot, rename, runtime, shutdown, spawn, status_bar, terminate, ui, uninstall, unpair, upgrade. No tap/swipe/type subcommand exists. — local CLI help `xcrun simctl help` (Xcode 27.2, checked 2026-12-02)
- `simctl install <device> <path>`; `simctl uninstall <device> <bundle id>`; `simctl launch [-w] [--console|--console-pty] [--stdout=] [--stderr=] [--terminate-running-process] <device> <bundle id> [argv…]`; env vars passed with `SIMCTL_CHILD_` prefix; `--arch` needs runtime 26+. — local CLI help `xcrun simctl launch` (Xcode 27.2, 2026-12-02)
- `simctl io <device> recordVideo [--codec=h264|hevc] [--display=] [--mask=ignored|alpha|black] [--force] <file or url>` (default codec hevc; prints "Recording started" to stderr after first frame; SIGINT stops); `io screenshot [--type=png|tiff|bmp|gif|jpeg] <file or url>` ("-" for stdout); `io enumerate [--poll]`, `io poll`; `--display` selects a screen (multi-display). — local CLI help `xcrun simctl io` (Xcode 27.2, 2026-12-02)
- `simctl ui <device> appearance [light|dark]`, `increase_contrast [enabled|disabled]`, `content_size [increment|decrement|<category>]` (standard + accessibility sizes). — local CLI help `xcrun simctl ui` (2026-12-02)
- `simctl status_bar <device> override --time --dataNetwork --wifiMode --wifiBars --cellularMode --cellularBars --operatorName --batteryState --batteryLevel`; `list`, `clear`. — local CLI help `xcrun simctl status_bar` (2026-12-02)
- `simctl privacy <device> grant|revoke|reset <service> [bundle id]`; services: all, calendar, contacts-limited, contacts, location, location-always, photos-add, photos, media-library, microphone, motion, reminders, siri; "Some permission changes will terminate the application if running." — local CLI help `xcrun simctl privacy` (2026-12-02)
- `simctl openurl <device> <URL>` exists (deep links into agent). — local CLI help (2026-12-02)
- The iOS Simulator does not support local network privacy ("Test your local network privacy behavior on a real device"). — [Apple TN3179](https://developer.apple.com/documentation/technotes/tn3179-understanding-local-network-privacy.md) (revision 2026-10-06)
- idb = "iOS Development Bridge": macOS `idb_companion` + Python client (`fb-idb`, Python 3.10+) that can run remotely; built on FBSimulatorControl/FBDeviceControl; uses private Apple frameworks Xcode uses; modules include video (`sim-video` recorder), FBSimulatorAX (accessibility), FBDeviceHID; build requires macOS 15+ and Xcode 26.0+; repo moved from `facebook` to `meta` org; not archived (179 open issues, 25 PRs at fetch time); no release/last-commit date visible on page. — [github.com/facebook/idb](https://github.com/facebook/idb) (fetched 2026-12-02)
- AXe: standalone CLI driving iOS Simulators via Apple's HID functionality (tap, swipe, type, hardware keys, screenshots); builds idb frameworks from a pinned fork; README says it supports Xcode 26 and Xcode 27 and that "Xcode 27 simulator automation uses Device Hub; Simulator.app is not required". — [AXe README](https://raw.githubusercontent.com/cameroncooke/AXe/main/README.md) (via search snippet, 2026-12-02; not fetched in full → treat Device Hub detail as **unverified**)
- A self-hosted Appetize-like project reports `simctl` screenshot APIs were too slow for real-time and used SimulatorKit IOSurface for iOS frames and scrcpy for Android. — [dev.to post](https://dev.to/joduchan/we-built-a-self-hosted-appetize-alternative-no-cloud-uploads-no-monthly-fees-wda-free-ios-touch-4e2e) (**unverified**, secondary)
- Local machine has neither `idb`, `idb_companion` nor `axe` installed. — local `which` (2026-12-02)

### Inferences
- For a UILens KMP simulator agent, the cheapest consent-free path is: the agent app inside the simulator renders its own Compose view to pixels and streams them over loopback (simulator shares host network; no local-network prompt in simulator). Input can be delivered as UILens KMP protocol messages to the agent (synthetic Compose pointer events) instead of HID injection, avoiding private frameworks entirely. HID injection (idb/AXe) is only needed for "real" system-level touches.
- Capturing the Simulator window via ScreenCaptureKit on the host would trigger macOS Screen Recording TCC for the main app (see Q5); SimulatorKit IOSurface avoids TCC but is private API and can break each Xcode release.
- Simulator builds: `simctl install` takes a plain `.app` path; simulator binaries are normally ad-hoc signed ("Sign to Run Locally") and need no provisioning profile — **unverified** (no Apple page fetched stating it).

### Gaps
- No Apple doc fetched confirming that unsigned/ad-hoc simulator apps need no provisioning (widely known; not sourced here).
- Details of Xcode 27 "Device Hub" and whether it exposes a public streaming/input API: no primary data.
- No primary data on Claude/Xcode built-in simulator streaming internals.

## Q2. iOS physical devices: signing, devicectl, distribution, capture, background, local network, dynamic code

### Takeaway
Free Apple Account: 7-day profiles, max 3 devices, 3 apps/device, 10 App IDs per 7 days — unusable for a durable agent; paid program needed (TestFlight: 100 internal / 10,000 external testers, external builds need Beta App Review). `devicectl` (Xcode 27.2) now scripts install/uninstall/launch **and screen capture (screenshot + screen-record)** for connected devices. Downloading code that changes app functionality is banned by App Store Guideline 2.5.2 and EU notarization rules, so new UILens KMP component code requires rebuild/reinstall (or an interpreter-style approach restricted by 4.7).

### Cited Findings
- Free Apple Account (Xcode "Personal Team"): "You can register up to 10 App IDs, which expire after 7 days"; "up to 3 devices, which expire after 7 days"; "up to 3 apps per device"; provisioning profiles "expire 7 days from issuance. You'll need to rebuild and reinstall"; advanced capabilities require the paid Program. — [Apple: Compare memberships](https://developer.apple.com/support/compare-memberships/) (fetched 2026-12-02)
- TestFlight: up to 100 internal testers, up to 10,000 external; first build must be approved by App Review for TestFlight before inviting external testers; up to 30 devices per tester; up to 100 builds shared. Build expiry not stated on page. — [Apple TestFlight](https://developer.apple.com/testflight/) (fetched 2026-12-02)
- `devicectl` is the Core Device CLI; JSON output via `--json-output` "is versioned and will remain stable across releases" (stdout text is not). — local CLI help `xcrun devicectl` (Xcode 27.2, 2026-12-02)
- `devicectl device` subcommands: appResize, capture, copy, info, install, notification, orientation, pairings, pasteboard, process, profile, reboot, rename, settings, simulate, sysdiagnose, uninstall. `device install app --device <id> <path.app>`; `device uninstall app --device <id> <bundle-id>`; `device process launch --device <id> <bundle-id-or-path> [args]`. — local CLI help (Xcode 27.2, 2026-12-02)
- `devicectl device capture screenshot --device <id> --destination <file.png> [--display-unique-id]` and `device capture screen-record` exist ("Record the device's screen"). — local CLI help `xcrun devicectl device capture` (Xcode 27.2, 2026-12-02)
- App Store Guideline 2.5.2: apps may not "download, install, or execute code which introduces or changes features or functionality of the app, including other apps" (education exception). — [App Store Review Guidelines](https://developer.apple.com/app-store/review/guidelines/) (fetched 2026-12-02)
- Guideline 4.7: apps may offer software not embedded in the binary — "HTML5 and JavaScript mini apps and mini games, streaming games, chatbots, and plug-ins"; 4.7.2: may not "extend or expose native platform APIs or technologies to the software without prior permission from Apple"; 4.7.4 requires an index of offered software. — [App Store Review Guidelines](https://developer.apple.com/app-store/review/guidelines/) (fetched 2026-12-02)
- EU alternative distribution: requires Program membership and notarization ("a baseline review that applies to all apps, regardless of their distribution channel"); Notarization guidelines: apps "cannot download executable code"; Web Distribution eligibility criteria include D&B score, public company, VC funding, audit, USD 1M letter of credit, or 1M first annual installs; Core Technology Fee replaced by 5% Core Technology Commission; DPLA updated 2026-08-18, unified EU terms effective 2026-10-01. — [Apple: DMA and apps in the EU](https://developer.apple.com/support/dma-and-apps-in-the-eu/) (fetched 2026-12-02)
- Local network privacy (iOS 14+, macOS 15+, visionOS): outgoing TCP to a LAN address, UDP send/connect, receiving multicast/broadcast, `.local` DNS and all Bonjour operations require the Local Network privilege; *listening/accepting incoming TCP does not*; add `NSLocalNetworkUsageDescription` and `NSBonjourServices`; iOS multicast/broadcast needs `com.apple.developer.networking.multicast` entitlement; a backgrounded iOS app in undetermined state is silently denied; no API to query/trigger the alert (trigger by connecting a UDP socket). — [Apple TN3179](https://developer.apple.com/documentation/technotes/tn3179-understanding-local-network-privacy.md) (rev. 2026-10-06)
- Background networking: when iOS suspends an app "no code within the app's process executes"; Apple DTS says connections are "defuncted" on suspension and there is "no general purpose way" to keep naked TCP connections alive when suspended; UIApplication background tasks only delay suspension. — [Apple TN2277](https://developer.apple.com/library/prerelease/mac/technotes/tn2277/_index.html); [Apple Developer Forums thread 802375](https://developer.apple.com/forums/thread/802375) (forum = **unverified** secondary; TN2277 noted by Apple staff as partly dated)
- Developer Mode: required on device for running development-signed apps; introduced iOS 16; enabled in Settings > Privacy & Security, requires restart — **unverified** (Apple page body did not load: [Enabling Developer Mode](https://developer.apple.com/documentation/xcode/enabling-developer-mode-on-a-device)).
- ReplayKit Broadcast Upload Extension: widely reported hard ~50 MB memory limit, jetsam-killed when exceeded; devs downscale to ≤720p and hardware H.264. — [Apple Developer Forums thread 651367](https://developer.apple.com/forums/thread/651367); [thread 689128](https://developer.apple.com/forums/thread/689128) (**unverified**: no official Apple doc found stating the number)

### Inferences
- Agent on a physical iPhone should capture **its own Compose view** (render to image in-process) rather than system-wide ReplayKit: no consent sheet, no 50 MB extension limit, but only works while the agent is foreground (suspension kills sockets).
- Host-side alternative: `devicectl device capture screenshot/screen-record` gives whole-device capture from the Mac without any in-app consent — good for snapshots; whether it supports a low-latency live stream is unknown.
- The agent should be the **TCP listener** and the desktop the dialer where possible: accepting inbound TCP does not need the Local Network privilege on iOS (TN3179), though Bonjour advertising does. USB-tunnelled connections (CoreDevice) likely avoid Wi-Fi LAN rules — **unverified**.
- New component code = rebuild + reinstall via devicectl (dev-signed) on every change; App Store distribution of an agent that downloads component code is not viable under 2.5.2 (4.7 only covers HTML5/JS mini apps).

### Gaps
- No primary Apple text on JIT (`dynamic-codesigning`) availability for third-party iOS apps; no data on Kotlin/Native interpreters on iOS.
- TestFlight build expiry (commonly 90 days) not on fetched page.
- Enterprise Program terms not fetched.
- Whether `devicectl capture screen-record` can stream to stdout/pipe: no data.

## Q3. Android: adb install/update, wireless debugging, MediaProjection, FGS, dynamic code, emulator, local network

### Takeaway
adb fully scripts install/update/uninstall (`install -r`, `pm uninstall -k`), and since Android 11 works over Wi-Fi via 6-digit pairing code/QR (Android 17 + adb 37 adds auto-reconnect "adb Wi-Fi 2.0"). MediaProjection needs **per-session user consent** (Android 14+), a `mediaProjection` FGS, offers single-app capture, and shows a status-bar chip with auto-stop on lock (15 QPR1+). Dynamic code must be read-only files (targetSdk 34+). Android 17 targetSdk 37 **blocks LAN traffic by default** unless `ACCESS_LOCAL_NETWORK` granted.

### Cited Findings
- Wireless debugging: Android 11 (API 30)+; pair once via QR code or six-digit pairing code (`adb pair ipaddr:port`); devices stay paired until forgotten/revoked; Android 10 and lower need USB first then `adb tcpip 5555`. — [Android: adb](https://developer.android.com/tools/adb) (fetched 2026-12-02)
- "Android 17, alongside adb 37.0.0, introduces adb Wi-Fi 2.0 … the device will automatically connect to the workstation when the device connects to a wireless debugging trusted network" ("always allow on this network"). — [Android: Run apps on a hardware device](https://developer.android.com/studio/run/device) (fetched 2026-12-02)
- `pm install -r` reinstalls keeping data, `-t` allows test APKs; `pm uninstall -k` keeps data/cache, `--user`; `adb install-multiple` for split APKs. — [Android: adb](https://developer.android.com/tools/adb)
- `adb shell screenrecord` `--time-limit` default and max 180 s (3 min); default bit rate 20 Mbps. — [Android: adb](https://developer.android.com/tools/adb)
- Android Studio Device Mirroring streams a physical device's display into Studio (USB or wireless debugging), forwards input, can redirect audio; uses an on-device "ScreenSharingAgent" (log lines); privacy notice: mirroring over `adb tcpip` and Studio↔adb server traffic is non-encrypted. — [Android: Run apps on a hardware device](https://developer.android.com/studio/run/device#mirroring)
- MediaProjection: consent before **each** session; a session = one `createVirtualDisplay()`; Android 14+ throws `SecurityException` if the consent Intent is reused or `createVirtualDisplay()` is called twice on one `MediaProjection`; must register `MediaProjection.Callback.onStop()` or `IllegalStateException`. — [Android: Media projection](https://developer.android.com/media/grow/media-projection); [Android 14 behavior changes](https://developer.android.com/about/versions/14/behavior-changes-14)
- Android 14 app screen sharing: user may share a single app window (excludes status/nav bars, notifications); default on; opt out via `createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay())` (OEMs may override). — [Android: Media projection](https://developer.android.com/media/grow/media-projection)
- Target 14+: manifest needs `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_MEDIA_PROJECTION` and a service with `foregroundServiceType="mediaProjection"`; otherwise `MissingForegroundServiceTypeException`. — [Android: Media projection](https://developer.android.com/media/grow/media-projection)
- Android 15 QPR1+: prominent status-bar chip during projection; tap stops it; projection auto-stops when screen locks. — [Android: Media projection](https://developer.android.com/media/grow/media-projection)
- Android 14 (target 34+): every FGS must declare a type; dynamically loaded files (DEX/JAR/APK) must be marked read-only (`setReadOnly()` before writing) or the system throws. — [Android 14 behavior changes](https://developer.android.com/about/versions/14/behavior-changes-14)
- Android 15 (target 35+): `dataSync` and new `mediaProcessing` FGS limited to 6 h total per 24 h (shared across services; reset when user foregrounds app), `Service.onTimeout()` then `ForegroundServiceStartNotAllowedException`; restrictions on BOOT_COMPLETED receivers starting FGS and on SYSTEM_ALERT_WINDOW holders. — [Android 15 behavior changes](https://developer.android.com/about/versions/15/behavior-changes-15)
- Android 17 local network protection: for targetSdk 37+, LAN access blocked by default; requires runtime `ACCESS_LOCAL_NETWORK` (NEARBY_DEVICES group) or a system picker (`NsdManager` `DiscoveryRequest.FLAG_SHOW_PICKER`, IPs obtained that way need no permission); applies to outgoing **and incoming** TCP and all UDP; targetSdk ≤36 gets implicit grant via INTERNET; denied TCP typically times out, UDP gives EPERM; DNS server on LAN exempt. — [Android: Local network permission](https://developer.android.com/privacy/local-network-permission) (fetched 2026-12-02)
- Android 17 all-apps changes include RAM-based app memory limits; target-37 changes include lock-free MessageQueue, ECH. — [Android 17 behavior changes: all apps](https://developer.android.com/about/versions/17/behavior-changes-all) (search snippet, 2026-12-02)
- Emulator: `-no-window` for servers/CI ("access the emulator through adb or the console"); console/adb ports 5554/5555 pairs up to 64 instances; `-gpu swiftshader_indirect`; Studio launches with `-qt-hide-window -grpc-use-token -idle-grpc-timeout 300` (gRPC control endpoint); snapshot flags; the standalone `emulator` tool is marked deprecated in favour of the new Android CLI `android emulator create|start|stop|list`. — [Android: Start the emulator from the command line](https://developer.android.com/studio/run/emulator-commandline) (fetched 2026-12-02)

### Inferences
- Capturing the agent's **own** Compose UI in-process (draw the View/`GraphicsLayer` to a bitmap) needs no MediaProjection, no consent, no FGS — strongly preferable over MediaProjection (which re-prompts every session and stops on lock).
- Host-driven alternatives with no on-device consent: `adb exec-out screencap`, `screenrecord` (3-minute cap), or a scrcpy-style shell-uid agent pushed over adb (how Studio's mirroring works).
- For the socket: use `adb reverse`/`adb forward` (loopback through adbd) to sidestep both Android 17 LAN permission and Wi-Fi discovery — **inference**; LNP doc does not mention adb forwarding explicitly.
- Hot-loading new component code: possible via DexClassLoader/PathClassLoader with read-only files on debug builds; Play policy implications not researched.

### Gaps
- Android 16 FGS/background changes not fetched.
- Emulator gRPC streaming API details (proto, frame stream) not fetched.
- Google Play policy on dynamic code loading not fetched.

## Q4. Desktop capture: macOS, Windows, Linux, and self-capture of a Compose Desktop window

### Takeaway
All OS capture APIs involve consent: macOS Screen Recording TCC with periodic re-prompts (Sequoia monthly), Windows.Graphics.Capture picker + yellow border (DXGI Desktop Duplication has no picker but captures whole monitors), Wayland portal dialog (with restore tokens). A Compose Desktop agent can render its content offscreen with `ImageComposeScene` and avoid every permission — but that is a separate scene, not a read-back of the live `ComposeWindow`.

### Cited Findings
- `CGWindowListCreateImage` / `CGDisplayCreateImage` are "unavailable: obsoleted in macOS 15.0" when building against the macOS 15 SDK; ScreenCaptureKit (`SCScreenshotManager`, `SCStream`) is the replacement. — [WebKit Bugzilla 277564](https://bugs.webkit.org/show_bug.cgi?id=277564); [Apple SCScreenshotManager](https://developer.apple.com/documentation/screencapturekit/scscreenshotmanager.md) (search snippets, 2026-12-02)
- macOS Sequoia: screen-recording apps (including ScreenCaptureKit users) get a re-confirmation prompt about monthly (betas were weekly); 15.1 reduced frequency; no developer opt-out found. — [9to5Mac](https://9to5mac.com/2024/08/14/macos-sequoia-screen-recording-prompt-monthly/); [MacRumors 15.1](https://macrumors.com/2024/10/07/apple-screen-recording-popup-update) (**unverified**, secondary; no Apple doc found; behaviour on macOS 26/27 unknown)
- Forum report that ScreenCaptureKit returns a gray desktop background on a macOS 27 beta while macOS 26 did not. — [Apple Developer Forums 847998](https://developer.apple.com/forums/thread/847998) (**unverified**)
- Windows.Graphics.Capture: system picker UI (`GraphicsCapturePicker`) for display/window; system draws a yellow border around captured items; after consent a `GraphicsCaptureItem` can back multiple sessions; desktop and Mixed Reality only; frames via `Direct3D11CaptureFramePool`. — [Microsoft Learn: Screen capture](https://learn.microsoft.com/en-us/windows/apps/develop/media-authoring-processing/screen-capture) (ms.date 2026-08-23)
- DXGI Desktop Duplication (Windows 8+): frame-by-frame desktop image per output via `IDXGIOutputDuplication::AcquireNextFrame`, BGRA, dirty/move rects, pointer shape separately; no consent UI described. — [Microsoft Learn: Desktop Duplication API](https://learn.microsoft.com/en-us/windows/win32/direct3ddxgi/desktop-dup-api) (updated 2025-04-15)
- Wayland/xdg-desktop-portal ScreenCast (interface v6): CreateSession → SelectSources (MONITOR=1, WINDOW=2, VIRTUAL=4) → Start (user dialog) → OpenPipeWireRemote (PipeWire fd); `persist_mode` 0/1/2 and single-use `restore_token` (v4+) to skip re-selection; persistent remote-desktop casts go through RemoteDesktop portal. — [xdg-desktop-portal ScreenCast docs](https://flatpak.github.io/xdg-desktop-portal/docs/doc-org.freedesktop.portal.ScreenCast.html) (fetched 2026-12-02)
- Compose Desktop: `ImageComposeScene` renders composables offscreen to an image (`render()` → encode); it is not the on-screen `ComposeWindow`; first `render()` may need a second call for animations/`produceState`; popups/dialogs reported missing. — [Kotlin Slack 2472911](https://slack-chats.kotlinlang.org/t/2472911/i-use-imagecomposescene-with-this-code-to-take-screenshots-o?t=v2); [Kotlin Slack 18842878](https://slack-chats.kotlinlang.org/t/18842878/is-it-possible-to-take-screenshot-of-popups-dialogs-on-deskt) (**unverified**, community)

### Inferences
- Recommended desktop agent design: host the component in `ImageComposeScene` (or an offscreen Skia surface) and send frames + inject input via scene `sendPointerEvent`/key events → zero OS capture permission on all three OSes. Trade-off: popups/dialogs/window-level behaviour differ from a real window.
- If real window fidelity is needed, capture only the agent's own window: macOS SCK window filter (TCC prompt), Windows WGC `CreateForWindow` interop (picker/border rules apply), Wayland portal WINDOW source with persist token, X11 XComposite (no consent).

### Gaps
- No Apple primary doc on current (macOS 27) Screen Recording re-prompt cadence or any entitlement to suppress it.
- Not fetched: Windows `GraphicsCaptureAccess.RequestAccessAsync` / borderless capture capability rules; X11 XShm/XComposite docs.
- No JetBrains primary doc on `ImageComposeScene` or reading back a live window's Skia surface.

## Q5. Desktop agent install/update/uninstall

### Takeaway
Conveyor packages JVM/Compose Desktop apps with built-in auto-update and can sign/notarize for all OSes from Linux (free for open source). macOS launchd agents need `AssociatedBundleIdentifiers` or `SMAppService` to attribute local-network access; daemons are auto-allowed. jpackage (JDK 25) builds native installers and supports `--launcher-as-service`.

### Cited Findings
- Conveyor: generates and signs self-upgrading packages for Windows/macOS/Linux using native formats; silent background updates, update-on-launch, delta updates; sign and notarize for every OS from any OS; JVM integration bundles jlink'd JVM + native launchers and scaffolds Compose Desktop; release to Microsoft Store, web, S3, GitHub releases; free for open source, per-project commercial pricing. — [Conveyor docs](https://conveyor.hydraulic.dev/latest/) (fetched 2026-12-02; version not stated)
- macOS local network privacy: launchd **daemons**, root processes, and CLI tools run from Terminal/SSH are auto-allowed; launchd **agents** are not — set `AssociatedBundleIdentifiers` in the plist if not installed via `SMAppService`; sign with an Apple-issued identity so TCC tracks identity; short-lived processes may never show the alert (FB16131937); CIDR allow-list defaults `AllowedEthernetLocalNetworkAddresses`/`AllowedWiFiLocalNetworkAddresses` (macOS 15.5+); reset buttons in System Settings from macOS 27.2. — [Apple TN3179](https://developer.apple.com/documentation/technotes/tn3179-understanding-local-network-privacy.md) (rev. 2026-10-06)
- jpackage (JDK 25): `--launcher-as-service` registers the main launcher as a background service; JDK 25 no longer binds services in the runtime image by default (`--jlink-options --bind-services` to restore). — [jpackage man page (JDK 25)](https://man.archlinux.org/man/jpackage-openjdk25.1.en); [Oracle JDK 25 Packaging Overview](https://docs.oracle.com/en/java/javase/25/jpackage/packaging-overview.html)
- Mac software notarization requires the paid Apple Developer Program. — [Apple: Compare memberships](https://developer.apple.com/support/compare-memberships/)

### Inferences
- Desktop agent can be the same JVM app as the main app run in "agent mode" when local; for remote desktops, ship via Conveyor with its updater, started per-user (launchd agent / Windows Run key / systemd user unit).

### Gaps
- Not fetched: Apple notarization/Gatekeeper docs, `SMAppService` doc, Windows MSIX/winget/services docs, systemd user unit docs, Conveyor per-OS formats (MSIX/Sparkle/deb) — page didn't list them.

## Q6. Reference products: Appetize, BrowserStack, Expo, Android Studio mirroring

### Takeaway
Expo's model (native shell + JS bundle from a dev server, OTA via EAS Update limited to non-native code) is the closest precedent for "load new UI without reinstall" and is bounded by store rules; Appetize streams cloud simulators/emulators with ~80–200 ms reported latency.

### Cited Findings
- EAS Update ships JS/styling/images OTA to apps with `expo-updates`; cannot update native code, native deps, permissions or SDK version; runtime-version policy gates compatibility; updates "must follow the App Store and Play Store guidelines". — [Expo: EAS Update intro](https://docs.expo.dev/eas-update/introduction/) (fetched 2026-12-02)
- Development build = app compiled with `expo-dev-client` ("your own version of Expo Go"), loads JS from `npx expo start` dev server on the developer's/teammate's machine; rebuild only for native changes; installing on iPhone needs a paid Apple account except local builds. — [Expo: Development builds](https://docs.expo.dev/develop/development-builds/introduction/)
- Appetize provides on-demand devices via CLI/REST, streamed to an iframe; reported input latency ~80–200 ms. — [appetize.io](https://appetize.io/); latency from [Expo article](https://expo.dev/articles/cloud-simulators/cloud-vs-local-simulators) (**unverified** latency)
- Android Studio Device Mirroring — see Q3.

### Inferences
- UILens KMP can mirror Expo: agent = native shell compiled once; per-component code changes need rebuild on iOS (Kotlin/Native has no interpreter), while Android/desktop could hot-load JVM/DEX code.

### Gaps
- BrowserStack App Live architecture: not researched. Appetize primary architecture docs: not found.
