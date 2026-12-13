# T1.3. Done

Pull request: https://github.com/uilens/uilens-kmp/pull/4

## What was done

The new module `uilens-runtime` holds what a story is made of at run time, in common code:

- `Meta` is the base of a stories object. `val Default by story { … }` declares a story named after its property, with an optional state variant, decorators and tags. `Meta.stories` lists them in declaration order.
- Inside a story, `val label by arg("Buy")` declares an arg named after its property. The type comes from the default: text, boolean, whole number (`Int`, `Long`), decimal (`Float`, `Double`), enum, `Color`, and `Alignment` on both axes or on one. `arg(default, control)` takes an explicit control, for example `Control.Range`. An arg of any other type is listed read-only with its type name.
- `StoryInstance` is one running story. Its `ArgsState` holds the current values in Compose state: the story body reads them, `set(name, value)` changes one from outside, `reset(name)` and `resetAll()` restore defaults. A value of the wrong type, outside a range, or for a read-only arg is refused with `ArgRejectedException`, whose `reason` is a sentence a panel can show. Two instances of one story keep separate values.
- `action("name")`, `action1` and `action2` return callbacks that report an `ActionCall` (name and arguments) to the instance. Collecting the calls is T1.4.

The build gained the `uilens.compose-library` convention plugin: `uilens.kmp-library` plus the Compose Multiplatform Gradle plugin and the Compose compiler plugin.

## Deviations and things to know

- `scenario(…)` from `research.md` §3.3 is not here: it belongs to the interaction tests of T3.
- Args are declared inside the composable body of a story, so they exist only once the story has composed. `StoryInstance.args.all` is empty before that. This matters for T1.5: the KSP processor cannot read arg types from the source the way it reads titles and tags.
- A decorator is declared here as a type, because `Meta` and `story` take decorators; nothing applies them until T1.4.
- The tests of a Compose module do not run on wasmJs: Compose UI on that target loads Skiko, which Node cannot do. They are compiled for wasmJs and run on jvm, android and iOS. `uilens-core` still runs its tests on wasmJs.
- `config/detekt/detekt.yml` lets `@Composable` functions start with a capital letter. `packages/kotlin-glass` carries the same override; it could move into `shared-settings`.

## What was reused

- Compose Multiplatform's own state (`mutableStateOf`, `mutableStateListOf`) holds the arg values; there is no state container of UILens KMP's own.
- `ArgType`, `Control`, `ArgSpec` and `StoryState` from `uilens-core` (T1.2) describe every arg and story; the runtime adds no parallel model.
- The detekt override and the switch for `checkComposeUiTestConfigurationForWasmJs` follow what `packages/kotlin-glass` does. Nothing in `packages/` declares stories or args.

## How it was checked

- `./gradlew build` on macOS arm64. `StoryArgsTest` (7 Compose UI tests, jvm): a story shows its defaults and lists its arg specs; each kind of arg is changed from outside and the new output asserted; wrong-typed, out-of-range and read-only values are rejected and leave the output as it was; reset; changing an arg recomposes that story and not its neighbour; two instances are independent; actions report their calls.
- `MetaTest` (2 tests) passes on jvm, android (host test) and the iOS simulator.
- A bug found on the way has its test: an arg of an unsupported type whose default is a new object on each recomposition made the story recompose without end. The `Default` story in `StoryArgsTest` has such an arg.
- CI for the pull request passes on both runners.
