# UILens KMP — ideas

Not approved. Nothing here moves to `roadmap.md` or `plan/` without the creator's approval.

- **Hosted review.** Publish a build of the catalog per commit and review UI changes in a pull request, as Widgetbook Cloud and Chromatic do (`research.md` §2).
- **Design comparison.** Overlay a story on its Figma frame and show the difference, as Widgetbook Cloud does.
- **Accessibility addon.** Check contrast, touch target size and semantics for the open story, like Storybook's a11y addon.
- **Code view.** Show a story's source next to it. Storytale gets this from a compiler plugin; UILens KMP would need its own way (`research.md` Q9).
- **Media over QUIC transport.** Replace WebSocket framing or WebRTC once the IETF draft is final and browsers ship it (`research.md` Q7).
- **Story fixtures.** A small library of fake data generators for stories, if no maintained multiplatform one turns up (`research/kmp_compose_tooling.md`, gaps).
- **Story isolation.** Run each story in a scene of its own with its own recomposer, so that an exception during recomposition, layout or drawing is contained too. `StoryHost` only checks that a story composes before showing it (`plan/T1.4/done.md`). On desktop a `ComposePanel` with an `exceptionHandler` would do it; other targets need their own way.
- **A task that checks the stories.** The plugin gives each target a `stories` compilation, and no lifecycle task builds them: only the JVM one is compiled, by `uilensIndex`. A task `uilensCheck`, part of `check`, would compile the stories of every target, so a story that breaks on iOS or wasm fails the build (`plan/T1.7/done.md`).
- **Hot reload of the story list.** A story renamed while `uilensRun` is open breaks the composition: the generated registry is reloaded, the catalog keeps the index and the stories it read at the start, and the next frame fails with a `NoSuchMethodError` (`plan/T1.12/done.md`). The catalog could read the registry again after a reload, so that a story added, removed or renamed shows without a restart.
