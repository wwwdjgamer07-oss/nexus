# Roadmap

Ways to reach people who have not installed Nexus. The webhook bridge is not built yet.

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
It does not deliver Nexus messages to somebody far away: that is what Phase 6D is for.

## Optional later: webhook bridge
A gateway passes messages to a webhook or
relay that its user has set up. Off by default. The user must see what leaves the mesh and where it goes.

## Phase 6D, built: worldwide relay over the BitTorrent DHT (BEP 44)
Texts to a friend who is out of range wait in the public BitTorrent Mainline DHT. No server of ours
is needed. Off by default ("Worldwide relay (DHT)" in Settings), stopped in Conservation mode.

- **Failover.** A lost link counts as gone after about 4 seconds, and a silent Wi-Fi link is noticed after about 6. Then texts go over the internet: directly, or
  through a friend nearby who shares internet. When the friend is back in range, the mesh takes over at once.
- **Mailboxes.** Each direction between two friends has one signed item, the index, at most 990 bytes.
  Its key comes from both friends' X25519 keys, the direction and the day, so only those two can find
  or open it. It names the chunks of the sealed messages and confirms what has arrived.
- **No duplicates.** Each message has a cursor (its number at the sender) and an ID. Only new chunks are fetched,
  and a message that came over both routes is shown once.
- **Limits.** 8 kB a message, 32 to 256 requests a round depending on the phone. Files, photos and voice notes wait for the mesh.
- **Renewal.** DHT nodes forget items after about two hours, so a waiting message is stored again every 45
  minutes. If the sender goes offline for longer, it waits on their phone until they are back.
- **What others see.** DHT nodes see an internet address (the gateway's, if one is used) and random-looking
  bytes. Somebody who watches the whole DHT can see that an address uses such items, not whose they are.
