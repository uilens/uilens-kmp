---
status: todo
priority: P2
complexity: 5
readiness: 0%
agent:
---

# T5. Protocol and local agents

Simulated modes approximate a platform. To see a component on the real one, an agent renders it there and streams the image back. This task defines the protocol and delivers the agents that need no network: Android over adb, the iOS Simulator, and the local desktop.

Scope (`research.md` §3.4, §7, phase 4, and Q6, Q7, Q8):

- `uilens-protocol`: message types, framing and the version handshake.
- Streaming of the agent's own off-screen render: still images first, then H.264 with the platform encoders.
- Input events and property changes sent to the agent and injected into its scene.
- Android agent installed, updated and uninstalled through adb, connected through `adb reverse`.
- iOS Simulator agent installed and launched through `simctl`, connected over loopback.
- A local desktop agent.
- A latency dashboard in the main app.

Done when the desktop app changes args and sends input to a story running on a real Android Emulator and a real iOS Simulator, and shows the measured latency.

Needs T1 and T2.

Check: install each agent from the main app, open a story, change a property and click in the frame; then uninstall the agent from the main app.
