# Remote window streaming, transport and security for UILens KMP

All facts were checked on 2026-12-02 unless noted. Each fact is tagged by how it was checked:
- **[fetched]**: page or file read directly (WebFetch, `gh api`, or `curl` of the raw source) on 2026-12-02.
- **[search-summary]**: seen only in a search-result summary, with the primary page not opened.
- **[not fetched]**: the URL is the canonical primary source, but its content comes from background knowledge and was NOT re-read this session. Verify before relying on it.
Facts backed only by blogs, forums or third parties are marked **unverified**.

## scrcpy architecture, latency and audio

### Takeaway
scrcpy (v5.0.1, released 2026-10-08, Apache-2.0) is the reference design for "agent on device, encoded stream to host":
- A Java server runs as `shell` through `app_process` and is pushed over adb.
- It opens up to three sockets (video, audio, control) over an adb tunnel. Each video frame carries a 12-byte header.
- Encoding uses MediaCodec, with codecs h264 (default), h265, av1, vp8 and vp9. The client decodes with FFmpeg and renders with SDL, with no video buffering by default.
- The "35–70 ms" README claim links to a 2019 PR. That PR measured about 67 ms (2 frames at 30 fps) for 1080x1920 and about 33 ms for 448x800, with a 30 fps counter video.

### Cited Findings
- Latest release is v5.0.1, published 2026-10-08. The repo has about 156k stars, Apache-2.0, last push 2026-12-01. — [GitHub API repos/Genymobile/scrcpy](https://github.com/Genymobile/scrcpy/releases) [fetched]
- The README lists "low latency: 35~70ms" and links the figure to PR #646. — [scrcpy README](https://github.com/Genymobile/scrcpy/blob/master/README.md) [fetched]
- PR #646 ("Reduce latency by 1 frame") measured with a video that increments a counter at 30 fps:
  - 1080x1920: before, about 3 frames (~100 ms); on the `lowlatency` branch, about 2 frames (~67 ms). Once a packet reaches the client, the frame renders about 12 ms later on average.
  - 448x800: about 1 frame (~33 ms), with about 8 ms from packet received to render.
  - Mechanism: the device always sends the frame meta (PTS) so the client can packetize the stream without a parser.
  - Source: [scrcpy PR #646](https://github.com/Genymobile/scrcpy/pull/646) [fetched]. The measurement is old (2019) and 30 fps-granular, so treat it as an order of magnitude.
- Requirements and features from the README:
  - Android API ≥ 21 (Android 5.0) is required.
  - Audio forwarding needs API ≥ 30 (Android 11).
  - Camera mirroring needs Android 12 or later.
  - The README lists a virtual display option (`--new-display=1920x1080`), UHID keyboard, mouse and gamepad simulation (`--keyboard=uhid`), and connection over USB or TCP/IP.
  - Source: [scrcpy README](https://github.com/Genymobile/scrcpy/blob/master/README.md) [fetched]
- Video codecs and encoders, from `doc/video.md`:
  - `--video-codec` accepts `h264` (default), `h265`, `av1`, `vp8` and `vp9`. The doc says "H265 may provide better quality, but H264 should provide lower latency. AV1 encoders are not common on current Android devices."
  - `--list-encoders` lists the device's encoders, and `--video-encoder=OMX.qcom.video.encoder.avc` picks a specific one because "the default encoder may have issues or even crash".
  - Source: [scrcpy doc/video.md](https://github.com/Genymobile/scrcpy/blob/master/doc/video.md) [fetched]
- Buffering, from `doc/video.md`: "By default, there is no video buffering, to get the lowest possible latency". Optional `--video-buffer=50` and `--audio-buffer=200` (ms) smooth jitter. — [scrcpy doc/video.md](https://github.com/Genymobile/scrcpy/blob/master/doc/video.md) [fetched]
- Audio codecs, from `doc/audio.md`: `opus` (default), `aac`, `flac`, or `raw` (PCM s16le). Sources include `mic-unprocessed`. — [scrcpy doc/audio.md](https://github.com/Genymobile/scrcpy/blob/master/doc/audio.md) [fetched]
- Architecture, from `doc/develop.md`:
  - **Deployment.** The server is built as an unsigned APK named `scrcpy-server.jar` and pushed to `/data/local/tmp`. It runs through `app_process` as `shell`, which grants screen-capture privileges. The client and server must have exactly the same version.
  - **Tunnel.** The default is `adb reverse localabstract:scrcpy_<SCID> tcp:27183`: the host listens and the device connects, which "guarantees that the connection will not fail due to race conditions without polling". `adb forward` is the fallback.
  - **Sockets.** Up to three, opened in order: video, audio, control. Only control is bidirectional: it carries input to the device and clipboard back to the client.
  - **Encoding.** MediaCodec reads from a Surface tied to the display. The encoder restarts on rotation and by default emits frames only when the screen changes. `KEY_REPEAT_PREVIOUS_FRAME_AFTER` makes sure a static screen still produces a first frame.
  - **Framing.** A 12-byte session packet (MSB set) carries width and height. Each media packet has a 12-byte header: config flag, key-frame flag, 61-bit PTS and 32-bit size, followed by the raw payload.
  - **Control.** Messages cover keycode, text, mouse motion/click, scroll, and commands such as screen on and clipboard. They are injected through the hidden `InputManager.injectInputEvent()`.
  - **Client.** SDL handles UI and input; FFmpeg decodes.
  - Source: [scrcpy doc/develop.md](https://github.com/Genymobile/scrcpy/blob/master/doc/develop.md) [fetched]

### Inferences
- For an Android UILens KMP agent, the scrcpy layout maps directly onto the design:
  - capture a Surface into MediaCodec;
  - send length-prefixed frames with PTS and key/config flags over one socket;
  - use a separate control socket for input and property changes.
- The difference from scrcpy: UILens KMP renders its own component, so it can encode its own `Surface`/`VirtualDisplay` (or an offscreen Compose surface) instead of using shell privileges. That removes the need for `app_process` or hidden APIs. The agent would inject input into its own view tree rather than system-wide.
- scrcpy's open-sourced numbers suggest a LAN/USB glass-to-glass budget of about 35–100 ms for phone-resolution H.264.

### Gaps
- No newer official latency measurement than the 2019 PR. The README still cites it.
- The control-message byte layout is documented only through the unit tests (`ControlMessage` serialization), not in prose.

## Android Studio Device Mirroring and Android Emulator streaming

### Takeaway
Android Studio has two separate streaming paths:
1. **Physical devices.** A native "screen-sharing-agent" is pushed over adb. It encodes with NDK `AMediaCodec` and streams to Studio's "Running Devices" window.
2. **Embedded emulator.** Studio talks to the emulator's gRPC `EmulatorController` service: `streamScreenshot` for frames and `sendTouch`/`sendKey`/`streamInputEvent` for input.

The emulator also exposes a WebRTC service (`android.emulation.control.v2.Rtc`), which Google's container scripts use to stream the emulator into a browser.

### Cited Findings
- **Device mirroring (official docs).** "By streaming your device's display directly to Android Studio, you can use the Studio IDE itself to execute common actions." Further details from the same page:
  - Mirroring is available whenever a device with USB or wireless debugging is connected.
  - Audio redirection is supported.
  - The known-issues log names the component `ScreenSharingAgent` and an encoder `c2.android.vp8.encoder` (max bitrate 20000000). VP8 is therefore one codec the agent may pick.
  - Source: [developer.android.com/studio/run/device](https://developer.android.com/studio/run/device) [fetched]
- **Security warning (official docs).** Mirroring data and commands "are passed over a non-encrypted channel" for `adb tcpip` connections. "Android Studio uses a non-encrypted channel to communicate with the adb server, so mirroring information can be intercepted by other users on your host machine." — [developer.android.com/studio/run/device](https://developer.android.com/studio/run/device) [fetched]
- **adb Wi-Fi pairing (official docs).**
  - Wireless debugging needs Android 11 or later. Pairing works by QR code or by a six-digit pairing code.
  - "Android 17, alongside adb 37.0.0, introduces adb Wi-Fi 2.0", with automatic reconnection on trusted networks.
  - Source: [developer.android.com/studio/run/device](https://developer.android.com/studio/run/device) [fetched]
- **Studio agent source (JetBrains/android, `streaming/screen-sharing-agent/app/src/main/cpp/display_streamer.cc`).** Constants: `MAX_FRAME_RATE = 60`, `REDUCED_FRAME_RATE = 30` (watches), `DEFAULT_BIT_RATE = 10000000`, `MIN_BIT_RATE = 100000`, `I_FRAME_INTERVAL_SECONDS = 10`. It special-cases `video/x-vnd.on2.vp8`. After repeated encoder errors it reduces the bitrate and flags this in a `VideoPacketHeader` (`FLAG_BIT_RATE_REDUCED`). — [JetBrains/android display_streamer.cc](https://github.com/JetBrains/android/blob/master/streaming/screen-sharing-agent/app/src/main/cpp/display_streamer.cc) [fetched]
- **Embedded emulator client.** Studio's `streaming/src/com/android/tools/idea/streaming/emulator/EmulatorController.kt` and `EmulatorView.kt` reference `streamScreenshot`. — [GitHub code search, JetBrains/android](https://github.com/JetBrains/android/tree/master/streaming/src/com/android/tools/idea/streaming/emulator) [fetched, file paths only]
- **Emulator gRPC proto (`emulator_controller.proto`, emu-master-dev).** RPCs include:
  - input: `sendKey`, `sendTouch`, `sendMouse`, `injectWheel(stream)`, `streamInputEvent(stream InputEvent)`;
  - frames: `getScreenshot`, `streamScreenshot(ImageFormat) returns (stream Image)`;
  - audio: `streamAudio`, `injectAudio`;
  - other: `streamClipboard`, `setDisplayConfigurations`, `streamLogcat`, `streamNotification`.
  - Source: [AOSP external/qemu emulator_controller.proto](https://android.googlesource.com/platform/external/qemu/+/refs/heads/emu-master-dev/android/android-grpc/services/emulator-controller/proto/emulator_controller.proto) [fetched]
- **Emulator WebRTC in the browser** (google/android-emulator-container-scripts, last push 2026-10-06). A Python gateway "connects directly to the emulator's native gRPC interface (`android.emulation.control.v2.Rtc`) and translates HTTP REST and WebSocket JSEP signaling into gRPC calls". A React app renders "WebRTC Data & Media Streams" without Envoy. — [google/android-emulator-container-scripts README](https://github.com/google/android-emulator-container-scripts) [fetched]
- **Older container design (2019 Android Developers blog).** WebRTC carried video, gRPC carried mouse and keyboard, and an Envoy proxy sat in front. TURN was optional, and WebRTC needs UDP ports open or a TURN server. The post warns that anyone who can reach port 80 or 443 can control the emulator. — [Android Developers Blog, 2019-10](https://android-developers.googleblog.com/2019/10/continuous-testing-with-new-android.html) [search-summary]

### Inferences
- The emulator path (`streamScreenshot`) sends raw images, not a codec stream. That is fine over local gRPC but poor over WAN. For remote emulators, the Rtc/WebRTC service is the bandwidth-efficient path.
- Studio's own choice for physical devices (adb-pushed native agent, MediaCodec, 10 Mbps default, up to 60 fps, VP8 among the selectable codecs) independently validates the scrcpy-style design.
- Studio explicitly accepts an unencrypted channel. UILens KMP should do better (see the security section).

### Gaps
- Studio's default codec-selection order (VP8 vs H.264 vs AV1) was not confirmed. Only VP8 handling was seen. `CodecInfo.java` exists but was not read.
- The `Rtc` proto (`rtc_service.proto`) path could not be fetched (base64 decode error), so its RPC names are unverified.
- No published glass-to-glass latency for Studio mirroring or for emulator WebRTC.

## WebRTC: LAN latency, NAT traversal, encryption, data channels, Kotlin/JVM libraries

### Takeaway
WebRTC gives UILens KMP, out of the box:
- NAT traversal (ICE/STUN/TURN);
- mandatory encryption (DTLS-SRTP for media, DTLS/SCTP for data channels);
- congestion control;
- free browser playback.

The cost is a heavy native dependency on JVM and iOS. Kotlin options, as of 2026-12-02:

| Option | Platforms | Latest version / activity |
| --- | --- | --- |
| webrtc-java | Desktop JVM: Windows, macOS, Linux on x64/arm64, plus Linux arm32 | v1.0.2, 2026-11-27 |
| GetStream webrtc-android | Android | 1.3.10, 2025-09 (repo active 2026-12) |
| LiveKit Android SDK | Android (needs a LiveKit SFU) | v2.31.0, 2026-11-24 |
| shepeliev/webrtc-kmp | Android, iOS, JS/WasmJS; no JVM desktop | last commit 2025-09-03 (stale) |
| Pion | Go sidecar | v5.0.0-rc.5, 2026-11-27 |
| libdatachannel | C/C++, via JNI/FFI | v0.25.0, 2026-11-29 |

### Cited Findings
- **webrtc-java (`dev.onvoid.webrtc:webrtc-java`).**
  - A "Java wrapper for the WebRTC Native API" with "Prebuilt native libraries behind a thin JNI layer". It also works in a GraalVM native image.
  - Platform matrix: Windows x64/arm64, macOS x64/arm64, Linux x64/arm64/arm32.
  - Features include screen sharing ("full desktop or single application windows"), data channels, and frame processing before send.
  - Latest release v1.0.2 on 2026-11-27, Apache-2.0, about 400 stars.
  - Source: [devopvoid/webrtc-java README and releases](https://github.com/devopvoid/webrtc-java) [fetched]
- **shepeliev/webrtc-kmp.**
  - "It supports Android, iOS, JS. Other platforms - PRs are welcome." The API table has Android, iOS and JS/WasmJS columns, with no JVM desktop.
  - On iOS, "the WebRTC SDK is not linked as a transitive dependency", so you add it manually (the example pod version is 125.6422.05).
  - Last commit 2025-09-03, latest tag v0.125.11, about 315 stars.
  - Source: [shepeliev/webrtc-kmp](https://github.com/shepeliev/webrtc-kmp) [fetched]
- **GetStream/webrtc-android.** "Google's WebRTC pre-compiled library for Android", with Kotlin extensions and Compose. Latest release 1.3.10 (2025-09-11); repo pushed 2026-12-01. — [GetStream/webrtc-android](https://github.com/GetStream/webrtc-android) [fetched]
- **LiveKit Android Kotlin SDK.** Release v2.31.0 on 2026-11-24. It supports screen share through the MediaProjection intent (`setScreenShareEnabled(true, data)`) and needs a LiveKit server or Cloud. `livekit/client-sdk-kotlin` (KMP) does not exist (GitHub 404). — [livekit/client-sdk-android](https://github.com/livekit/client-sdk-android) [fetched]
- **Pion WebRTC (Go).** Latest release v5.0.0-rc.5 on 2026-11-27, MIT, about 17k stars. — [pion/webrtc](https://github.com/pion/webrtc) [fetched]
- **libdatachannel (C/C++).** v0.25.0 on 2026-11-29, MPL-2.0. — [paullouisageneau/libdatachannel](https://github.com/paullouisageneau/libdatachannel) [fetched]
- **coturn (TURN server).** Active; last push 2026-11-30, latest tag docker/4.19.2-r0 (2026-11-19). — [coturn/coturn](https://github.com/coturn/coturn) [fetched]
- **Protocol RFCs** [not fetched]:
  - ICE: [RFC 8445](https://www.rfc-editor.org/rfc/rfc8445)
  - TURN: [RFC 8656](https://www.rfc-editor.org/rfc/rfc8656)
  - STUN: [RFC 8489](https://www.rfc-editor.org/rfc/rfc8489)
  - DTLS-SRTP: [RFC 5764](https://www.rfc-editor.org/rfc/rfc5764)
  - WebRTC security architecture (encryption mandatory): [RFC 8827](https://www.rfc-editor.org/rfc/rfc8827)
  - Data channels over SCTP/DTLS: [RFC 8831](https://www.rfc-editor.org/rfc/rfc8831)
  - Video codec requirements (VP8 and H.264 Constrained Baseline mandatory to implement): [RFC 7742](https://www.rfc-editor.org/rfc/rfc7742)

### Inferences
- **No single KMP WebRTC library covers JVM desktop, Android, iOS and web.**
  - webrtc-kmp lacks JVM and looks stale.
  - webrtc-java covers only desktop JVM.
  - The realistic stack is webrtc-java (desktop agent and desktop client), Google/Stream libwebrtc (Android agent), the Google WebRTC framework through cinterop (iOS agent), and the browser's native RTCPeerConnection (web client). That means four integrations.
  - Alternative: a Pion or libdatachannel sidecar per desktop agent.
- **The browser client is the cheapest part.** RTCPeerConnection plus a `<video>` element, with data channels for input. It decodes whatever the browser's WebRTC stack negotiates (VP8 and H.264 at minimum per RFC 7742).
- **WebRTC fits remote (internet) agents best**, because ICE/TURN solves NAT and encryption is mandatory. On a LAN or over adb, a plain TCP/WebSocket stream is far simpler.

### Gaps
- **No primary-source glass-to-glass latency figure for WebRTC on a LAN.** The often-quoted "<100 ms" or "~150 ms internet" figures come from vendor blogs, not specs or measurements found this session.
- Browser WebRTC H.265/AV1 support per browser was not verified this session.

## WebSocket with encoded frames (WebCodecs), Media over QUIC and WebTransport

### Takeaway
WebCodecs `VideoDecoder` is available in:
- Chrome/Edge 94+
- Firefox 130+
- Safari 16.4+

It requires a secure context (HTTPS). MDN still marks it "not Baseline" overall. WebTransport became "Baseline 2026" (newly available since March 2026; Safari 26.4). Media over QUIC (MOQT) is still an Internet-Draft (draft-20, 2026-08-31), with publication requested and a WG milestone of Dec 2026.

H.264 over a WebSocket into WebCodecs is a viable low-complexity path for LAN and relayed setups. JPEG/PNG frames are simplest but bandwidth-heavy.

### Cited Findings
- **VideoDecoder support** (MDN browser-compat-data, main branch): chrome 94, firefox 130, safari 16.4, with edge, safari_ios and chrome_android mirroring. — [mdn/browser-compat-data api/VideoDecoder.json](https://github.com/mdn/browser-compat-data/blob/main/api/VideoDecoder.json) [fetched]
- **VideoEncoder support:** same versions (chrome 94, firefox 130, safari 16.4). — [mdn/browser-compat-data api/VideoEncoder.json](https://github.com/mdn/browser-compat-data/blob/main/api/VideoEncoder.json) [fetched]
- **VideoDecoder MDN page** (last modified 2026-11-10): "This feature is not Baseline because it does not work in some of the most widely-used browsers." Also: "available only in secure contexts (HTTPS)", and available in Dedicated Workers. — [MDN VideoDecoder](https://developer.mozilla.org/en-US/docs/Web/API/VideoDecoder) [fetched]
- **WebTransport support** (BCD): chrome 97, firefox 114, safari 26.4. The MDN page (last modified 2026-11-13) says "Baseline 2026 … Since March 2026, this feature works across the latest devices and browser versions." — [MDN WebTransport](https://developer.mozilla.org/en-US/docs/Web/API/WebTransport) [fetched]; [BCD api/WebTransport.json](https://github.com/mdn/browser-compat-data/blob/main/api/WebTransport.json) [fetched]
- **MOQT (draft-ietf-moq-transport).**
  - Draft-20 is dated 2026-08-31. The datatracker shows publication requested to the IESG and a WG milestone of Dec 2026.
  - It is a publish/subscribe protocol over QUIC and WebTransport, working both point-to-point and through relays, and is media-agnostic.
  - Source: [IETF datatracker draft-ietf-moq-transport](https://datatracker.ietf.org/doc/draft-ietf-moq-transport/) [search-summary]
- **WebCodecs specification:** [W3C WebCodecs](https://www.w3.org/TR/webcodecs/) [not fetched]

### Inferences
- **WebSocket + H.264 + WebCodecs:**
  - The agent sends Annex-B or AVCC access units with timestamp and key-frame flag (exactly scrcpy's 12-byte header idea).
  - The browser feeds them into `VideoDecoder` and draws `VideoFrame`s onto a canvas.
  - Over TCP there is no jitter buffer and no NAT traversal, and head-of-line blocking hurts on lossy WAN. On a LAN it can match scrcpy-level latency.
  - It is far less code than WebRTC on the agent side: only an encoder and a socket.
  - The desktop KMP client needs its own decoder (FFmpeg/JavaCV or the platform decoder), because WebCodecs is browser-only.
- **WebTransport** (datagrams or unreliable streams) removes TCP head-of-line blocking and is now Baseline. Server-side QUIC on JVM/Ktor is the hard part (see the Ktor section).
- **MOQT** is not standardized yet. It is not worth betting on for a 2026–2027 MVP.
- **JPEG/PNG frames over WebSocket** are the simplest fallback: no codec negotiation, lossless option, and static UI frames compress well. They fit UILens KMP's mostly-static component previews, possibly sending only on change, like scrcpy's "frames only when the screen changes".

### Gaps
- Per-codec WebCodecs support (H.265/AV1 decode per browser) was not verified this session. `VideoDecoder.isConfigSupported()` is the runtime check.
- No sourced latency comparison of WebSocket+WebCodecs vs WebRTC.

## VNC/RFB (RFC 6143) and noVNC

### Takeaway
RFB is a mature, simple framebuffer protocol with a ready browser client (noVNC v1.7.0, 2026-04-28). Its standard encodings (Raw, CopyRect, RRE, Hextile, TRLE, ZRLE) are lossless and tile-based. That suits mostly-static UI previews but not smooth animation. TigerVNC (v1.16.2) adds Tight/JPEG encodings beyond the RFC.

### Cited Findings
- noVNC latest release v1.7.0 (2026-04-28), last push 2026-11-27. — [novnc/noVNC](https://github.com/novnc/noVNC) [fetched]
- TigerVNC latest release v1.16.2 (2026-03-26), GPL-2.0. — [TigerVNC/tigervnc](https://github.com/TigerVNC/tigervnc) [fetched]
- RFC 6143 (The Remote Framebuffer Protocol, 2011) defines the encodings Raw, CopyRect, RRE, Hextile, TRLE and ZRLE. Input is carried by KeyEvent (X11 keysyms) and PointerEvent (x, y, button mask). Security types include None and VNC Authentication (DES challenge, considered weak). — [RFC 6143](https://www.rfc-editor.org/rfc/rfc6143) [not fetched]

### Inferences
- For UILens KMP, RFB's PointerEvent has only a button mask. There is no multitouch, pressure or pointer IDs, so it cannot carry Android/iOS touch semantics.
- RFB has no property-change channel and its built-in auth is weak. Use it only as inspiration (incremental dirty-rect updates), not as the protocol.

### Gaps
- Extended encodings (Tight, H.264 in some servers) and their browser support in noVNC were not verified.

## Codecs: hardware encode availability and browser decode

### Takeaway
- **H.264** is the universal floor:
  - hardware encode on effectively all Android devices (required by the CDD), iOS/macOS (VideoToolbox), Windows (MF/NVENC/QSV/AMF) and Linux (VA-API);
  - decoded by every browser through WebRTC (mandatory per RFC 7742) and WebCodecs.
- **Android 16 CDD requirements for handhelds:**
  - MUST support H.264 AVC, VP8 and AV1 encoding;
  - HEVC and VP9 encoding are not required.
  - Performance-class devices MUST have an AV1 encoder (≥480p30 at 1 Mbps) and a hardware 4K60 encoder.
- scrcpy still notes that AV1 encoders are uncommon in practice. The CDD AV1 requirement may be met by software encoders.

### Cited Findings
- **Android 16 CDD, handheld encoders.** [5.2]/H-0-1..3: handhelds "MUST support the following video encoding formats and make them available to third-party applications": H.264 AVC, VP8, AV1. HEVC encoding appears only as a recommendation; VP9 appears only in the decoder list. — [Android 16 CDD](https://source.android.com/docs/compatibility/16/android-16-cdd) [fetched, first 100k chars only]
- **Android 16 CDD, Media Performance Class:**
  - [5.1]/H-1-18: "MUST support AV1 encoder which can encode up to 480p resolution at 30fps and 1Mbps".
  - [5.1]/H-1-16: at least one hardware video encoder supporting 4K60.
  - Session limits apply to AVC, HEVC, VP9 and AV1.
  - Source: [Android 16 CDD](https://source.android.com/docs/compatibility/16/android-16-cdd) [fetched]
- scrcpy: "AV1 encoders are not common on current Android devices"; "H264 should provide lower latency" than H265. — [scrcpy doc/video.md](https://github.com/Genymobile/scrcpy/blob/master/doc/video.md) [fetched]
- Android Studio's agent falls back to VP8 (`c2.android.vp8.encoder`, max 640x640 on a low-end Samsung API 33 device). This shows that low-end devices may only have software VP8 at low resolution. — [developer.android.com/studio/run/device](https://developer.android.com/studio/run/device) [fetched]
- **Platform encoder APIs** [not fetched]:
  - Apple: VideoToolbox `VTCompressionSession` for H.264 and HEVC hardware encode on Apple silicon and iOS. Hardware AV1 encode availability on Apple platforms is **unverified**. — [Apple VideoToolbox](https://developer.apple.com/documentation/videotoolbox)
  - Windows: Media Foundation H.264/HEVC encoder MFTs, plus vendor SDKs NVENC, Intel QSV/oneVPL and AMD AMF. — [Microsoft H.264 Video Encoder](https://learn.microsoft.com/en-us/windows/win32/medfound/h-264-video-encoder)
  - Linux: VA-API through libva/FFmpeg. — [FFmpeg VAAPI wiki](https://trac.ffmpeg.org/wiki/Hardware/VAAPI)

### Inferences
- **Default to H.264 (Constrained Baseline or High without B-frames) for UILens KMP.** It is the only codec that is both hardware-encodable everywhere and decodable everywhere (WebRTC and WebCodecs).
- Offer VP8 as the Android fallback and AV1/HEVC as opt-ins after `isConfigSupported` / `MediaCodecList` checks.
- For UI content (text, sharp edges), lossless or 4:4:4 matter more than compression efficiency. Hence Apple's High Performance mode advertises 4:4:4 chroma (see the latency section).

### Gaps
- Per-browser H.265 and AV1 support in WebRTC and WebCodecs was not verified this session.
- No authoritative table of how common hardware AV1 encoders are on Android, or whether Apple has hardware AV1 encode.

## Achievable glass-to-glass latency (LAN and internet)

### Takeaway
Primary-source latency numbers are scarce:
- scrcpy: about 33–67 ms measured at 30 fps granularity (2019).
- Parsec's own blog: about 4–8 ms pipeline at 240 fps on a LAN ("not meant for real-world use") and about 10 ms encode+decode. These are vendor blog figures, search-summary only.
- Apple High Performance Screen Sharing: requirements only, no latency number (≈75 Mbps per 4K display, UDP 5900–5902, Apple silicon, macOS 14+).
- Moonlight/Sunshine and Steam Remote Play: no primary latency figures found.

### Cited Findings
- scrcpy: ~67 ms (1080x1920) and ~33 ms (448x800) end-to-end at a 30 fps test rate; 8–12 ms from packet receipt to render on the client. — [scrcpy PR #646](https://github.com/Genymobile/scrcpy/pull/646) [fetched]
- **Apple High Performance screen sharing:**
  - Requires Apple silicon Macs on macOS Sonoma 14 or later.
  - "High Performance requires high network bandwidth (75 megabits per second for a single 4K display) and consistent low network latency. A wired network connection is recommended."
  - Uses UDP ports 5900, 5901 and 5902; only one session per Mac; virtual display up to 3840x2160.
  - Supports "stereo audio, HDR video reference mode, 4:4:4 chroma subsampling, and high frame rates (30 or 60 fps)".
  - Sources: [Apple Remote Desktop guide: Use High Performance screen sharing](https://support.apple.com/guide/remote-desktop/apdf8e09f5a9/mac) and [Mac User Guide: Screen sharing type options](https://support.apple.com/guide/mac-help/mchl1883115d/mac) [search-summary]
- **Parsec (vendor blog, so treat as unverified):**
  - About 4–8 ms total pipeline latency at 240 fps on a LAN, "not meant for real-world use". — [Parsec blog: total latency at 240 FPS](https://parsec.app/blog/parsec-game-streaming-total-latency-at-240-frames-per-second-c0818cc0daa5) [search-summary, **unverified**]
  - About 10 ms encode+decode, and 27.66 ms median customer latency to AWS in the US. — [Parsec blog: latency and bandwidth availability](https://parsec.app/blog/latency-and-bandwidth-availability-across-the-world-make-cloud-gaming-a-real-possibility-a5fc422e5908) [search-summary, **unverified**]
- A third-party 2026 comparison claims ~11–13 ms end-to-end for Parsec on wired LAN. — [tech-insider.org](https://tech-insider.org/parsec-vs-moonlight-vs-steam-link-2026/) [search-summary, **unverified**, secondary]
- **Sunshine and Moonlight are active projects:**
  - Sunshine v2026.914.233613 (2026-09-15), GPL-3.0.
  - Moonlight-qt v6.2.0 (2026-10-04), GPL-3.0.
  - No latency numbers in what was checked.
  - Sources: [LizardByte/Sunshine](https://github.com/LizardByte/Sunshine) and [moonlight-stream/moonlight-qt](https://github.com/moonlight-stream/moonlight-qt) [fetched, metadata only]

### Inferences
- **Realistic UILens KMP targets:**
  - LAN/USB H.264 at 60 fps: roughly 30–70 ms glass-to-glass, extrapolated from scrcpy at a higher frame rate.
  - Internet: add the RTT plus jitter buffer, likely 80–200 ms. This is an extrapolation, not sourced.
- UILens KMP's workload (a UI preview, often static) is far less demanding than gaming. Input-to-updated-frame matters more than steady-state fps.

### Gaps
- No primary latency numbers were found for Moonlight/Sunshine, Steam Remote Play, Apple Screen Sharing, or browser WebRTC on a LAN. Measuring these yourself (a counter-video method like scrcpy PR #646) is recommended.

## Discovery, pairing, relays, Ktor capabilities and input forwarding

### Takeaway
- **Discovery.** Use mDNS/DNS-SD on native clients:
  - JmDNS v3.6.5 (2026-10-31) on JVM;
  - `NsdManager` on Android;
  - Bonjour/Network.framework on Apple.
  - Browsers cannot browse mDNS, so the web client needs a broker/relay or a manually entered address.
- **Pairing.** Android's own wireless debugging is a strong template: SPAKE2 (BoringSSL) over a TLS connection, with the password bound to TLS exported keying material, then AES-128-GCM for the payload, plus QR or six-digit code UX.
- **Ktor 3.6.2.** The server runs on JVM, Native (including iOS and androidNative), JS and WasmJs, but only the CIO engine supports non-JVM targets, and CIO has no HTTP/2. TLS on non-JVM CIO server was not confirmed.

### Cited Findings
- JmDNS latest release v3.6.5 (2026-10-31), Apache-2.0, last push 2026-11-03. — [jmdns/jmdns](https://github.com/jmdns/jmdns) [fetched]
- **adb pairing implementation** (AOSP `packages/modules/adb`, main):
  - `pairing_auth.cpp` wraps "the SPAKE2 protocol" using BoringSSL `SPAKE2_CTX` (client = `spake2_role_alice`, server = `spake2_role_bob`) and an `Aes128Gcm` cipher.
  - `pairing_connection.cpp` sets up a `tls::TlsConnection` and appends `tls_->ExportKeyingMaterial(kExportedKeySize = 64)` to the password. This binds the PAKE to the TLS channel.
  - Sources: [AOSP pairing_auth.cpp](https://android.googlesource.com/platform/packages/modules/adb/+/refs/heads/main/pairing_auth/pairing_auth.cpp) and [AOSP pairing_connection.cpp](https://android.googlesource.com/platform/packages/modules/adb/+/refs/heads/main/pairing_connection/pairing_connection.cpp) [fetched]
- Android wireless debugging UX: QR code or six-digit pairing code; trusted networks; adb Wi-Fi 2.0 in Android 17 / adb 37.0.0. — [developer.android.com/studio/run/device](https://developer.android.com/studio/run/device) [fetched]
- **Ktor server platforms** (docs for Ktor 3.6.2):
  - The server runs on JVM, JS, WasmJs and Native.
  - Native targets include `androidNativeArm64/X64/...`, `iosArm64`, `iosX64`, `iosSimulatorArm64`, watchOS, tvOS, macOS, Linux and `mingwX64`.
  - Source: [ktor.io/docs/server-platforms](https://ktor.io/docs/server-platforms.html) [fetched]
- **Ktor engines** (Ktor 3.6.2 docs):
  - Netty, Jetty, Tomcat and Servlet are JVM-only and support HTTP/2.
  - CIO supports "JVM, Native, GraalVM, JavaScript, WasmJs" and has no HTTP/2.
  - The page does not state TLS support for Native or CIO.
  - Source: [ktor.io/docs/server-engines](https://ktor.io/docs/server-engines.html) [fetched]
- Ktor latest release 3.6.2 (2026-11-25 per GitHub API), Apache-2.0. — [ktorio/ktor](https://github.com/ktorio/ktor/releases) [fetched]
- **Platform discovery APIs** [not fetched]:
  - [Android NsdManager](https://developer.android.com/reference/android/net/nsd/NsdManager)
  - [Apple Network.framework NWBrowser](https://developer.apple.com/documentation/network/nwbrowser) (Bonjour browse). iOS 14+ also requires `NSLocalNetworkUsageDescription` and `NSBonjourServices` in Info.plist; this is **unverified** this session.
  - [RFC 6762 mDNS](https://www.rfc-editor.org/rfc/rfc6762)
  - [RFC 6763 DNS-SD](https://www.rfc-editor.org/rfc/rfc6763)
- **Pairing and security alternatives** [not fetched]:
  - [Noise Protocol Framework](https://noiseprotocol.org/noise.html): XX or IK patterns, with a PSK variant for QR pairing.
  - [TLS 1.3 with external PSK (RFC 8446 §2.2)](https://www.rfc-editor.org/rfc/rfc8446)
  - mTLS with pinned self-signed certificates.
  - [SPAKE2 (RFC 9382)](https://www.rfc-editor.org/rfc/rfc9382)
- **Relays** [not fetched]:
  - TURN via coturn (repo active, see the WebRTC section).
  - [Tailscale DERP](https://tailscale.com/kb/1232/derp-servers): HTTPS relay fallback when direct WireGuard fails.
  - [Cloudflare Realtime TURN](https://developers.cloudflare.com/realtime/turn/)

### Inferences
- **Recommended pairing flow:**
  1. The agent advertises `_uilens._tcp` over DNS-SD with a TXT record carrying a key fingerprint.
  2. The client shows or scans a QR code containing host, port, cert fingerprint and a one-time secret (or the user enters a six-digit code verified via SPAKE2, like adb).
  3. Afterwards, use mTLS with pinned certificates (TOFU).
  This reuses well-understood primitives. BoringSSL/Conscrypt on Android exposes TLS exporters. On JVM, SPAKE2 needs a library (for example BouncyCastle; availability **unverified**).
- **Web client constraints:**
  - It cannot do mDNS.
  - It cannot pin self-signed certificates for WebSocket (the browser trusts only the CA store).
  - WebCodecs requires a secure context.
  So the web client should connect through the desktop main app acting as a broker, or through WebRTC, where DTLS fingerprints are pinned via signaling.
- **Agent hosting the server.** Running a Ktor CIO server inside an iOS or Android agent is possible per the docs. Given no HTTP/2 and unconfirmed native TLS, a simpler approach is for the agent to act as a client that dials out to the main app (or relay), mirroring scrcpy's reverse-tunnel role inversion.
- **Over adb**, `adb reverse` gives a free authenticated transport for Android emulators and devices. For iOS simulators, localhost is shared with the Mac host.
- **Input forwarding:**
  - Send pointer events in normalized coordinates (0..1 of the streamed frame) or in agent frame pixels together with the frame size. This is what scrcpy does: its session packet carries width and height, and resizing restarts the encoder.
  - The agent maps them to its own density and rotation.
  - Keep pointer ID, action (down/move/up/cancel), buttons and pressure for touch.
  - Send keys as platform-neutral key codes plus text.
  - Clipboard and property changes go on the same reliable control channel (scrcpy control socket, Studio `streamInputEvent`, emulator `sendTouch`/`sendKey`).

### Gaps
- Ktor WebSocket and TLS support on the Kotlin/Native server (CIO) was not confirmed from the docs.
- Ktor WebTransport/QUIC server support was not checked. It is probably absent (**unverified**).
- A maintained JVM SPAKE2 or Noise library was not researched.
- Browser behavior with self-signed WSS certificates was not re-verified this session.
