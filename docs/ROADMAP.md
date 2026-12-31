# Roadmap

Ways to reach people who have not installed Nexus. None of these is built yet.

## Phase 6: browser chat over a local hotspot
One phone opens a Wi-Fi hotspot and `nexus-core` serves a small HTTP/WebSocket page on it. Anyone who
joins can chat from a browser and download the Nexus APK, without internet.

To settle first: a browser guest has no Noise identity, so their messages must be shown as unverified,
and the page must never expose the host's own chats.

## Quick UI extra: SMS fallback
When a message is undelivered, offer to open the phone's SMS app with the text filled in
(`ACTION_SENDTO`, `smsto:`). It needs no SMS permission. It must say clearly that SMS is not encrypted
and that the mobile operator can read it.

## Optional later: gateway bridge
A node that has internet and announces itself with a `GatewayBeacon` passes messages to a webhook or
relay that its user has set up. Off by default. The user must see what leaves the mesh and where it goes.
