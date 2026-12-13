---
status: todo
priority: P3
complexity: 5
readiness: 0%
agent:
---

# T7. Agents over the internet

The brief asks for agents that connect over the internet as well as the local network. That needs a way through NAT and a relay, which the local transport does not have.

Scope (`research.md` §7, phase 6, and Q7):

- `uilens-relay`: an optional relay and signalling server.
- WebRTC on the desktop and in the browser first, then on Android and iOS. No single library covers all four, so each is its own integration.
- The web client receives a stream through the desktop app as a broker, or through the relay.

Done when an agent behind NAT streams a story to the web client, with the same pairing and encryption guarantees as on the local network.

Needs T4 and T6.

Check: put an agent and the web client on different networks, open a story, and read the latency from the dashboard.
