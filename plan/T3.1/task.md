---
status: in progress
priority: P1
complexity: 4
readiness: 100%
agent: Claude Code / claude-opus-5-5
---

# T3.1. The Tests panel and a JUnit Platform adapter

The catalog shows a story; the tests of that story run somewhere else. This task puts them next to the story: a Tests panel that lists the project's UI tests as a tree, runs one test, a group or every test of the selected story, and shows the result with its duration, its failure and, for a screenshot check, the expected, actual and diff images.

UILens KMP does not get a test runner of its own (the decision in `plan/README.md`). It talks to existing test engines through thin adapters: on the desktop JVM, the JUnit Platform launcher on the project's own test classes, which runs JUnit 4 (through the Vintage engine) and JUnit Jupiter tests, Compose UI tests among them.

Done when:

- The manager has a neutral model: a stable test id, a tree of groups, the stories a test covers, events and results; and an adapter contract: discovery, running one test or a group, a stream of events, cancellation and results.
- One real adapter (JUnit Platform, in a child JVM, with the engine's own listener events as the source of truth) and one test adapter for the manager's own UI tests.
- Rerunning one test runs exactly that test (its JUnit unique id), also for parameterised tests and tests with the same name in different classes.
- A failure to start is shown as such; cancelling leaves no process behind.
- The panel shows not run, queued, running, passed, failed, skipped and cancelled with a glyph and a word, not by colour alone; a row opens its details; Run/Rerun is a button, Enter and a double click run the selected row; it works from the keyboard and in both themes.
- A failed screenshot check never updates its golden.
- The tests still run from Gradle, the IDE and CI without UILens KMP.

Check: in the running catalog on `samples/design-system`, run a group with a passing, a failing and a skipped test, open it, rerun exactly the failed test and see its result and its images change.

## Execution plan

1. `uilens-manager`: the model (`TestId`, `TestNode`, `TestStatus`, `TestResult`, `TestEvent`) and `TestAdapter`; `TestsState` keeps the tree and the statuses; `TestsPanel` as a tab next to Controls.
2. `uilens-junit` (new, JVM): a probe that runs in a child JVM on the project's test classpath and writes the launcher's discovery and execution events as JSON lines, and `JUnitPlatformAdapter`, which starts the probe, reads the events, and cancels by token and then by killing the process.
3. `uilens-desktop`: `assertStoryScreenshot`, which compares a story at its viewport with a golden kept per host OS, writes the actual image and a diff on a mismatch and never records unless asked.
4. The Gradle plugin: `uilensRun` passes the JVM test classpath and the command that compiles the tests to the catalog.
5. The sample: a story test group with a passing, a skipped and a (switchable) failing screenshot test.
6. Tests: the adapter on real fixture classes (parameterised, same names, start failure, cancel); the panel on the test adapter.
