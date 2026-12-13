---
status: todo
priority: P3
complexity: 3
readiness: 0%
agent:
---

# T8. Extensibility and ecosystem

UILens KMP has to be extensible through addons, as Storybook is. The built-in addons from earlier tasks use an internal API; this task makes it stable and public, and connects UILens KMP to the tools around it.

Scope (`research.md` §7, phase 7, and Q9):

- A stable addon API: panels, toolbar tools, decorators and presets.
- A documentation site.
- Import of JetBrains Storytale stories as UILens KMP stories.
- An optional MCP endpoint, so coding agents can list stories and take screenshots.

Done when a third-party addon is published and used in a project without forking UILens KMP.

Needs T1, T2 and T3.

Check: write an addon in a separate repository against the published API, add it to the sample project, and see its panel and decorator work.
