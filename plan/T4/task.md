---
status: todo
priority: P2
complexity: 3
readiness: 0%
agent:
---

# T4. Web client and web mode

The brief asks for a web client next to the desktop one, and for a web mode with browser settings. This task builds the web client and both levels of web mode.

Scope (`research.md` §7, phase 3, and Q4):

- `uilens-manager`, the manager UI written in common code in T1.8, runs on wasmJs as well as on the desktop.
- `uilens-web`: a static Wasm build of the catalog that renders stories in the browser and can be hosted anywhere.
- Basic web mode in the browser: container size and what can be shimmed in the page.
- Full web mode driven from the desktop app through the Chrome DevTools Protocol: viewport, DPR, user agent, colour scheme, reduced motion, offline and network conditions, cookies and storage.

Done when the static site deploys and opens a story, and the desktop app drives a Chromium page with every browser setting listed above.

Needs T1 and T2.

Check: serve the static build from a plain file server and open a story; from the desktop app, switch each browser setting and read it back in the page.
