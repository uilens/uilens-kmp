# T9. Functional regression checks

All nine regression tests failed on the original implementation. Each fix passed the affected module tests before its commit.

| ID | Severity | Reproduction | Fix | Commit |
| --- | --- | --- | --- | --- |
| BUG-001 | Critical | Throw `AssertionError` while composing one story | Show its failure and keep the neighbouring story interactive. | [22a9741](https://github.com/uilens/uilens-kmp/commit/22a9741b0c05cf72f841810146020b88bc0b030a) |
| BUG-002 | Critical | Ignore a story named `---` and load the registry | Filter ignored properties before creating their IDs. Keep the original `Meta.registered` overload. | [82b6b7a](https://github.com/uilens/uilens-kmp/commit/82b6b7ae26b9d3b491c1c5bf8b8fd7bb4b070559) |
| BUG-003 | High | Set a Float at either endpoint of `-0.1..0.1` | Compare in the precision of the stored argument. | [5a440ed](https://github.com/uilens/uilens-kmp/commit/5a440ed1d28cf6df14ad6c124c0f6105bec77ec5) |
| BUG-004 | Medium | Enter `abc` in a number field and reset a different field | Recreate only the reset field and preserve the other edit and its error. | [51cd2b2](https://github.com/uilens/uilens-kmp/commit/51cd2b27acbbb5ecf863eda783a8f6dd0e57d3af) |
| BUG-005 | Medium | Assign floating-point 2⁶³ to a Long argument | Reject the overflow and retain the previous value. | [574d5a4](https://github.com/uilens/uilens-kmp/commit/574d5a4838068d6ebb4c33c9f133dbb21d7e1d89) |
| BUG-006 | Medium | Construct a slider with infinite bounds or step | Reject non-finite parameters before they reach the JSON index. | [5165b69](https://github.com/uilens/uilens-kmp/commit/5165b69e97fafcf9f318e11840a6bef1082ed36e) |
| BUG-007 | Medium | Call `reset` with an unknown name | Keep the version unchanged and avoid retrying story composition. | [a60a66a](https://github.com/uilens/uilens-kmp/commit/a60a66a33b5fd817dcbd59c47e734aa547427a7a) |
| BUG-008 | Medium | Declare a listed story named `---` | Report the owner and invalid name through KSP instead of throwing out of the processor. | [ca5852c](https://github.com/uilens/uilens-kmp/commit/ca5852cdfc7ea82bce230ebbd39ce0142b34ea07) |
| BUG-009 | Medium | Pass a blank shared tag to `@UILensStories` | Reuse `StoriesMeta` validation before emitting a registry that fails when indexed. | [0db8d23](https://github.com/uilens/uilens-kmp/commit/0db8d2364aaa90524da9ec5262724199da4373b8) |

## Verification

On macOS arm64 with Temurin 21, the same checks passed on the baseline (`c37628d`) and on the fixed sources. The root build includes compiler checks, ktlint and detekt. The separate plugin run used JetBrains Runtime 25 for the hot reload test.

```sh
./gradlew build --continue --console=plain
./gradlew -p samples/design-system build uilensIndex compileStoriesKotlinWasmJs compileStoriesKotlinIosSimulatorArm64 compileStoriesKotlinIosArm64 --continue --console=plain
UILENS_JBR="$JBR_HOME" ./gradlew :uilens-gradle-plugin:test --console=plain --max-workers=3
```

The per-target test reports, including the sample and the plugin run with hot reload, went from 328 to 346 passing cases with no failures or skips. The sample index lists 14 stories in both runs. Final median render times ranged from 0.97 to 2.29 ms across the seven control kinds, within the 100 ms budget.
