# T1.9. Done

PR: https://github.com/uilens/uilens-kmp/pull/11

## What was done

- `uilens-manager` has a controls panel on the right of the canvas. It lists the args of the story on show in the order the story declares them, each with the control its declaration asks for:
  - text: a text field;
  - boolean: a switch;
  - enum: a select, a box that opens the list of the entries under itself;
  - number: a number field;
  - range: a slider that moves along the steps of the range, with a number field next to it for a value typed exactly;
  - colour: the colour over tiles, its hex code in a field, and a wheel with brightness and alpha that opens from the colour;
  - alignment: three segments for an arg of one axis, the nine-point grid for an arg of both;
  - read-only: the value and the name of its type, for an arg without a control and for one declared `Control.ReadOnly`.
- A change goes to the running story through `ArgsState.set` on every keystroke and every step of a drag. There is no rebuild and no apply button.
- Input the arg turns down is shown under the control in the words the arg gives (`"abc" is not a whole number`, `20 is outside 0.0..16.0`, `"#12" is not a colour`) and the story keeps its value.
- "Reset" at an arg puts that arg back, "Reset all" every arg. Both show only when there is something to undo, and both also drop text an arg turned down.
- The panel belongs to the manager, so the desktop app has it without a change of its own. `ManagerShell` takes the args of a story from its caller; a client that gives none has no panel.

## Where this differs from the task

- The range control is a slider and a number field together. A slider alone cannot be given a number out of range, and the task asks for that case to be shown at the control.
- A hex code is `#RRGGBB`, or `#AARRGGBB` when the colour is not opaque: alpha first, as in `Color(0xAARRGGBB)`. CSS puts the alpha last; the panel does not read that form.
- What the wheel gives is held to eight bits a channel, so that the arg has exactly the colour its hex code names.
- The slider, the select and the alignment controls work with a pointer only. The fields take the keyboard, so every number and colour can still be typed.
- The panel has a fixed width and cannot be folded.
- "Every arg of the sample's stories can be changed from the panel" is checked in two steps and not on the sample itself: a test of the sample says its stories use every control kind, and the UI tests here change every control kind.

## How it was checked

- `./gradlew build` on macOS: every target compiles with warnings as errors, ktlint and detekt pass, the tests pass on the JVM, in the browser (wasmJs) and on the iOS simulator.
- `ControlsTest`, 18 UI tests on stories that write each arg as a line of text: every control kind is changed and the rendered story read back; text that is not a number, a number outside the range and a malformed colour are reported and leave the story as it was; the wheel sets the colour that is touched and follows the hex code; reset of one arg, of all, and of text that was turned down; the panel follows the story on show and a story keeps its values while another is shown.
- `ControlValuesTest`, 9 tests in common code: hex codes written and read, the text of a number field, the steps of a range.
- `DesktopTest`: an arg changed in the panel changes the story in the catalog.
- The manager rendered to images in the light and the dark theme, with the wheel open and with an error under a field, and looked at.
- `./gradlew -p samples/design-system build uilensIndex` passes; `uilensRun` on the sample opens the window and stays up.

## What was reused

- Looked in the project and in `packages/` first. The three Compose UI kits there (`kotlin-glass`, `kotlin-fluent`, `kotlin-adwaita`) were ruled out in `plan/T1.8/done.md`: two targets only, Material 3, no licence file. None of them has a number field or a colour picker.
- The colour wheel and its two sliders are `com.github.skydoves:colorpicker-compose` 1.3.0, a new dependency. Facts from Maven Central, read on 2026-12-02:
  - 1.3.0 is the latest release, published in September 2026 (https://repo1.maven.org/maven2/com/github/skydoves/colorpicker-compose/maven-metadata.xml);
  - it has every target UILens KMP has, android, jvm, iosArm64, iosSimulatorArm64 and wasmJs, and depends only on Compose `runtime`, `ui` and `foundation` (https://repo1.maven.org/maven2/com/github/skydoves/colorpicker-compose/1.3.0/colorpicker-compose-1.3.0.module);
  - the licence is Apache-2.0 (https://repo1.maven.org/maven2/com/github/skydoves/colorpicker-compose/1.3.0/colorpicker-compose-1.3.0.pom).
  - It is built with Kotlin 2.4.20 and Compose 1.12.0. UILens KMP is on 2.5.0 and 1.13.0; the build and the tests above are the evidence that the two work together.
- The other controls are written here on Compose Foundation. No maintained library was found that has them without Material; this was not searched widely: Material was already ruled out for the manager in T1.8, and each control is a few dozen lines.
- The reasons shown under a control are the ones `ArgRejectedException` carries; the panel writes none of its own. Text that is not a number or a colour goes to the arg as it is, for the arg to turn down.
- The box around a field is now one composable, `FieldBox`, shared with the search field of the sidebar; the arrow of the select is the chevron of the tree.
