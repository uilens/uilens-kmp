# T1.8. Done

PR: https://github.com/uilens/uilens-kmp/pull/10

## What was done

- `uilens-manager`, a new module for every target (jvm, wasmJs, android, iOS), on Compose Foundation only:
  - the sidebar: the stories as a tree under the segments of their titles, each group with the number of stories under it; a story of a state other than the default one is marked with the state's name, in a colour of its own for loading, empty, error and custom states;
  - a tag filter: every tag of the index as a chip; one of the picked tags is enough for a story to stay;
  - search over titles, names and tags: every word typed has to be found;
  - keyboard: up and down walk the rows, Enter shows a story or folds a group, left and right fold and unfold, Escape clears the search, Ctrl+K or Cmd+K goes to the search field. The same keys work from the search field, and Enter there takes the first match;
  - the frame around the picked story: a header with its path, name, state and tags, and the canvas the story is centred on;
  - a light and a dark theme that follow the system.
- `ManagerState` holds the selection, the folded groups and the tags and writes them to a `ManagerStore`; the next run reads them back. A story or a tag the project no longer has is dropped; a text that cannot be read is reported and ignored.
- `uilens-desktop`: the window shows `Manager`, the picked story runs in it through `StoryHost`. `FileStore` keeps the state in a file, written beside it and moved over it.
- `uilensRun` starts this app and gives it `build/uilens/manager.json` to keep the state in.

## Where this differs from the task

- Nothing of `kotlin-glass`, `kotlin-fluent` or `kotlin-adwaita` is used (see below), so every component of the manager is written here.
- The state file is under `build/`: nothing new has to be kept out of version control, and `clean` forgets the selection. The search text is not kept between runs.
- The canvas is light in both themes. Its background becomes a setting in T1.10.
- The sidebar has a fixed width and no scrollbar; the list scrolls with the wheel and follows the keyboard highlight.

## How it was checked

- `./gradlew build`: every module and target, ktlint, detekt.
- `CatalogTest` (6 tests) and `ManagerStateTest` (10 tests), on every target that runs tests: the tree, the filter, the restart, saved state that is stale, broken or from a newer build, and the keys.
- `ManagerTest` (11 UI tests, JVM) on the index of the sample: the tree and the first story, the state marks, a click on a story and on a group, the search by title, name and tag, the keys from the search field and in the tree, the shortcut, the tag filter, and scrolling to a highlighted row that is out of view.
- The index those tests use is a copy, `uilens-manager/src/jvmTest/resources/sample-index.json`. `StoriesTest` in the sample fails when the copy differs from what the sample gives.
- `DesktopTest` (5 tests): the app shows the picked story; a second run with the same state file opens on the story the first one showed; a state file that can be neither read nor written is reported twice and nothing else happens.
- By hand: the manager rendered to an image in both themes and looked at; `./gradlew -p samples/design-system uilensRun` opens the app and it stays up.

## What was reused

- Looked in the project and in `packages/` first. `kotlin-glass`, `kotlin-fluent` and `kotlin-adwaita` (read on 2026-12-02) are Compose kits for the desktop apps of the workspace, and none can be a dependency of the manager:
  - they build for jvm and wasmJs only, and the manager is common code for android and iOS as well;
  - each exposes Material 3 (`api(compose.material3)`), and UILens KMP keeps to Foundation so that a catalog does not bring a design system of its own next to the one it shows;
  - they pin Kotlin 2.4.21 and Compose 1.12.2;
  - none has a tree, a tag filter with several picks or keyboard navigation over a list. Their sidebar rows, search fields and badges are flat-list pieces.
- The shape of some pieces follows them: a sidebar row with a trailing count (`SidebarItem` and `CountBadge` in `kotlin-glass`), a search field that takes the focus from a shortcut (`SearchField` in `kotlin-glass`), colours as a light and a dark set behind one interface (`FluentColors` in `kotlin-fluent`). No code was copied: those packages have no licence file.
- `StoryHost`, `StoryHostState` and `StoryIndex` do the work around the UI; `kotlinx-serialization`, already a dependency of `uilens-core`, writes the state.
- No new dependency.
