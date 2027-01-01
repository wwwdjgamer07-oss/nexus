# Roadmap

Ways to reach people who have not installed Nexus. The webhook bridge and Phase 6D are not built yet.

## Phase 6B, built: browser chat over a local hotspot
One phone opens a Wi-Fi hotspot and the app serves a small HTTP page on it. Anyone who
joins can chat from a browser and download the Nexus APK, without internet.

Rule: a browser guest has no Noise identity, so their messages must be shown as unverified,
and the page must never expose the host's own chats.

## Phase 6B, built: SMS fallback
When a message is undelivered, offer to open the phone's SMS app with the text filled in
(`ACTION_SENDTO`, `smsto:`). It needs no SMS permission. It must say clearly that SMS is not encrypted
and that the mobile operator can read it.

## Built: internet gateway
A phone with internet can pass HTTPS connections on for friends next to it. They travel inside the
encrypted link, so no port is open, and the gateway cannot read them. Off by default, paused in
Conservation mode, 50 MB a day and 256 kB/s for each friend, public addresses and port 443 only.
It does not deliver Nexus messages to somebody far away: without a server, that needs Phase 6D.

## Optional later: webhook bridge
A gateway passes messages to a webhook or
relay that its user has set up. Off by default. The user must see what leaves the mesh and where it goes.

## Phase 6D, optional: mailbox over the BitTorrent DHT (BEP 44)
When both phones have internet but never at the same time, a sealed message could wait in the public
BitTorrent Mainline DHT. No server of ours is needed. Off by default, as a switch in Settings.

To settle first:
- An item holds at most 1000 bytes, so only short messages fit. Longer ones would need several items.
- Nodes drop items after about two hours, so the sender must keep putting them back.
- Anyone can read an item. It must be a sealed envelope, stored under a key that changes and that only
  the two contacts can derive, or observers could see who writes to whom.
- DHT nodes see the phone's IP address. The switch must say so.
