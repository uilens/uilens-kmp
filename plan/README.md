# UILens KMP

https://github.com/uilens/uilens-kmp

A UI component explorer and testbed for Kotlin Multiplatform: a catalog of components and pages in isolation, live property controls, pure UI tests, and remote agents that render on a device and stream the image back.

## Where the plan comes from

The tasks are the phases of the MVP plan in `research.md` §7, one task per phase. Each is too large for one change: split it into subtasks (`T1.1`, `T1.2`, …) with the creator when it is claimed.

## Order

| Task | Phase in `research.md` §7 | Needs |
| --- | --- | --- |
| T1 | 0. Core and desktop catalog | — |
| T2 | 1. Environment and simulated modes | T1 |
| T3 | 2. Tests and CI | T1, T2 |
| T4 | 3. Web client and web mode | T1, T2 |
| T5 | 4. Protocol and local agents | T1, T2 |
| T6 | 5. LAN, physical devices, pairing | T5 |
| T7 | 6. Internet | T4, T6 |
| T8 | 7. Extensibility and ecosystem | T1–T3 |

T1 blocks everything else. T3, T4 and T5 do not depend on each other and can run in parallel once T2 is done.

## Decisions

- **Stack: option A from `research.md` §5, the self-rendering stack.** UILens KMP renders stories itself: in-process on the desktop, and off-screen on agents, which stream their own render. The transport on loopback, adb and a local network is WebSocket or TCP with mutual TLS; WebRTC is added later for the internet (T7). Capturing the host screen (option B) stays an opt-in for the cases that need it, such as a real OS window on a desktop agent (T6). Building on Storytale (option C) was rejected.
- **Story discovery: KSP2 with a delegate DSL** (`research.md` §3.3). Stories are declared with property delegates, and a KSP2 processor generates the index and the per-target registry. UILens KMP ships no Kotlin compiler plugin, because one has to be re-released for every Kotlin version.
- **Versions: the latest stable Kotlin, Compose Multiplatform and Gradle.** Check them again when T1 starts and pin them in the version catalog. `research/kmp_compose_tooling.md` found Compose Multiplatform 1.13.0 with Kotlin 2.4.20; it did not check Gradle. Later bumps need the creator's permission.
- **Licence: Apache-2.0.** The runtime and the Gradle plugin are added to other people's projects, and an agent is built together with the user's code, so the licence has to suit closed-source teams.
- **Repository: `uilens/uilens-kmp` on GitHub, public.**
- **Tests: thin adapters over the test engines a project already has, no runner of UILens KMP's own.** The catalog's Tests panel discovers and runs the project's tests through their own engine and shows that engine's events; on the JVM that is the JUnit Platform Launcher in a child JVM (`uilens-junit`, T3.1). A screenshot check is an assertion inside such a test (`checkStoryScreenshot`), so the same test runs from the IDE, from Gradle in CI and from the catalog. This replaces the `uilens-test` runner T3 first described.

## Open decisions

The creator has not decided these yet.

- **Apple Developer Program.** A durable agent on a physical iPhone needs a paid team (`research.md` Q8). This affects T6 only.

## Findings that shape the plan

Sources are in `research.md` §8.

- Pixel-identical output is possible per platform and per host OS, never across platforms. Goldens are kept per platform (`research.md` Q2).
- Code hot reload works on desktop JVM only. A property change needs no rebuild on any platform (`research.md` Q3).
- iOS forbids downloading code that changes what the app does, so a new component means reinstalling the agent there (`research.md` Q6).
- Compose Multiplatform has no public API to override theme, locale or window insets in common code. UILens KMP needs its own locals behind an adapter (`research.md` Q3).
- No WebRTC library covers JVM desktop, Android, iOS and web at once. That is why WebRTC comes last, in T7 (`research.md` Q7).
- JetBrains Storytale is the closest existing tool and is still incubator-stage. UILens KMP imports its stories rather than building on it (`research.md` Q9).
