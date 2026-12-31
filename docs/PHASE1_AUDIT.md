# Phase 1 audit (2026-12-31)

The audit ran on the working tree that already contains the uncommitted Phase 2 code.
All timings are from a Windows laptop. Expect phones to be slower.

## Upgraded

### LKQ split by plane
`lkq_outbox.kind` is now `user_message`, `intel_doc` or `embedding_sync`. In Conservation mode
only `user_message` is accepted and offered for sending, within the halved cap. When the queue is
full, a user message evicts Intelligence Plane items, lowest priority first. It never evicts
another user message, and nothing is evicted if the message still would not fit.

### Running totals instead of summing rows
Every capped insert used to sum all row sizes. `storage_usage` now holds one total per store, kept
exact by triggers inside the same transaction.

| Rows | Sum per insert | Trigger counter |
|---|---|---|
| 1,000 | 1.2 ms | 1.2 ms |
| 100,000 | 16 ms | 0.7 ms |
| 1,000,000 | 172 ms | 0.75 ms |

Triggers were chosen over updating the counter from Rust because they also cover expiry, eviction
and any later code that touches these tables. A test compares the counters with the real sums after
inserts, updates, deletes and a rollback.

Eviction from a full queue (147,000 small rows) had the same problem: about 280 ms per user message.
It now walks a small index and takes 1-2 ms. The first message after entering Conservation mode with
a full queue still takes about 400 ms once, because it clears half the queue.

### Encryption at rest for `private.db`
Message bodies, conversation titles, peer names and private embeddings are encrypted with
XChaCha20-Poly1305 before they reach SQLite. Each value is bound to its table, column and row, so
copying it elsewhere is detected. Opening with the wrong key fails at once. Sealing 500 bytes takes
about 2 microseconds.

Key handling (Kotlin side, Phase 3): generate a random 32-byte key once, encrypt it with an AES-GCM
key in Android Keystore (StrongBox when available, with a fallback, since StrongBox may be missing),
store only the encrypted copy, and pass the decrypted key to `PrivateDb::open`. Losing the Keystore
key loses the data.

| Option | Result |
|---|---|
| **App-layer AEAD (chosen)** | Pure Rust, no new crate, builds on Windows and Android. |
| SQLCipher with vendored OpenSSL | Rejected. Encrypts everything, including metadata, but OpenSSL's build failed on this machine (Git's Perl lacks a module) and adds a C crypto library to build for every ABI. |
| No encryption | Rejected. Android's storage encryption does not protect a copied file or a rooted device. |

Still readable in `private.db`: peer IDs, who messaged whom, timestamps, trust flags, routes and
device settings. SQL search over message text is no longer possible. If hiding metadata becomes a
requirement, revisit SQLCipher.

A Phase 1 `private.db` that already holds peers or conversations is refused and left untouched,
because SQL migrations cannot encrypt existing text. Delete development databases by hand.

### Helpers
`device_config`, `identity`, `peers`, `community_docs`, `gateway_beacons`, LKQ acknowledge/retry and
quarantine approve/reject/delete already existed from Phase 2. Added: `prune_lkq`, `embedding` and
`conversation_title`.

## Crates and platform

- Every direct dependency is on its latest release line.
- Bundled SQLite is 3.55.0. This matters: SQLite 3.7.0 to 3.51.2 has a WAL race that can corrupt a
  database with several open connections. Keep `bundled`, so the phone's own SQLite is never used.
- Android: the library and tests compile and link for `arm64-v8a`, `armeabi-v7a` and `x86_64` with
  NDK r30, API 26. They have not been run on a device or emulator.
- `lru 0.7.8` (through `reed-solomon-erasure`) has advisory RUSTSEC-2026-0253. It is not reachable
  here: it needs a cache key whose destructor panics, and the keys are plain `Vec<usize>`.
- `instant` (same source) is unmaintained but has no known vulnerability.

## Considered and rejected

- **Replacing `reed-solomon-erasure`** with `reed-solomon-simd`: different shard format, and the
  advisory does not apply. Revisit if a reachable issue appears.
- **`synchronous=NORMAL`**: faster, but can lose the last commits on power loss. `CLAUDE.md`
  requires `FULL`.
- **Reusing the platform SQLite** to save size: brings back the WAL bug on older phones.

## Phase 2 hardening

### Sealed envelope for offline messages
A fresh X25519 key per message, HKDF-SHA256, then XChaCha20-Poly1305. The sender's identity and an
Ed25519 signature travel inside the ciphertext, so relays see only the recipient ID and the size.
The signature covers the recipient's key, so a recipient cannot pass a message on as if it had been
sent to somebody else. `lkq_outbox` accepts user messages only as an `Envelope`; raw bytes are
refused. Messages are limited to 64 KiB, and larger content goes through shards.

- The Noise X pattern in `snow` does nearly the same, but `snow` does not wipe its keys. Two small
  crates were added instead: `x25519-dalek` (wipes on drop) and `hkdf`.
- No forward secrecy if the recipient's long-term key is stolen. An offline recipient cannot
  contribute a fresh key. Prekeys would fix this; Noise XX sessions already have it.
- A replayed envelope opens again. Put the message ID inside the message and drop known IDs.

### Spam caps
| | Low | Mid | High |
|---|---|---|---|
| `community_docs` total | 50 MB | 250 MB | 1 GB |
| One trusted author (1/4) | 12.5 MB | 62.5 MB | 256 MB |
| One unknown author (1/64) | 800 kB | 3.9 MB | 16 MB |
| All unknown authors together (1/2) | 25 MB | 125 MB | 512 MB |
| Gateway slots (half for unknown) | 64 | 256 | 1,024 |

A per-author cap alone does not help, because keys are free to create. The shared pool for unknown
authors is what stops a flood. When that pool is full the oldest unknown documents make room, so new
content keeps spreading and a flood cannot lock the store. Trusted documents are never evicted.
During a flood, genuine documents by unknown authors can be evicted early; trusting the author
prevents that. Trusted gateways are listed first, because hop counts can be faked.

### Row IDs are never reused
SQLite can give a new row the ID of a deleted one. A late acknowledgement could then have deleted a
different, newer message. `lkq_outbox` and `quarantine_inbox` now use `AUTOINCREMENT`.

## Phase 4 bridge

`nexus-core/src/ffi.rs` is the whole Kotlin boundary. UniFFI generates the Kotlin side into
`android/app/src/main/kotlin/org/nexus/app/core/ffi/` (`./gradlew generateBindings`).

- **Secrets.** The only secret that crosses is the 32-byte storage key, inwards. Kotlin and Rust
  wipe their own copies, but the buffer UniFFI uses in between is freed without being wiped.
- **Storage key.** Random, wrapped with AES-256-GCM by a non-exportable Android Keystore key
  (StrongBox if present). A missing or damaged key is an error and never replaced: a new one would
  make the existing messages unreadable.
- **Contact code.** Ed25519 key, X25519 key and a signature tying them together. It proves the
  keys belong together, not who sent the code.
- **Sending across two databases.** SQLite cannot commit both at once in WAL mode. The message is
  saved in `private.db` first, then queued in `shared.db`, then linked. Unlinked messages are queued
  at the next start, send or profile change. A crash can queue one twice; the recipient drops the
  repeat by its ID, which travels inside the sealed envelope.
- **Unknown senders.** Their envelopes are refused, so strangers cannot create chats.

## Phase 5 transport

`nexus-core/src/ffi/link.rs` is the whole protocol; `android/.../mesh/` only moves packets. Each
connection is one `Link`: Noise XX handshake, then encrypted frames (hello with battery and routes,
gateway beacon, message, acknowledgement).

- **Radios.** BLE always. Wi-Fi Aware if the phone has it and it is free, otherwise Wi-Fi Direct.
  Both Wi-Fi radios need Android 10. With several links to one device, the fastest carries messages.
- **Who connects.** Of two phones, the one with the lower random token. Bluetooth changes its token
  every 15 minutes, so it cannot be used to follow a phone; the Wi-Fi tokens last as long as the
  radio runs.
- **Public Wi-Fi passphrase.** Android requires one, and a known one avoids dialogs. It protects
  nothing. Encryption and identity come from Noise.
- **Conservation.** Wi-Fi stops and Bluetooth scans 10 s per minute. Existing links stay, and
  messages are still sent and relayed.
- **Relaying.** The author keeps a copy and retries until the recipient confirms or 7 days pass;
  a relay hands its copy over. Only the recipient itself can confirm delivery.
- **Relay space.** Half the outbox. A flood pushes out the oldest relayed messages, never our own.
- **Not sent yet.** Community documents: nothing creates them. Beacons are passed on, but no phone
  announces itself as a gateway until tunnelling exists.

## Phase 6A calls

Voice and video for two contacts on one Wi-Fi link: Wi-Fi Aware, Wi-Fi Direct or the same network.

- **Library.** `webrtc-sdk/android`, because it follows current Chromium releases. Its BSD licence
  must be shown to users once the app is distributed.
- **Signals.** `CallSignal` in `link.rs`: offer, answer, port, hang up, camera on/off. Rust sends and
  accepts them only on Wi-Fi links and only between contacts. They are never stored or relayed.
- **Media.** Encrypted by WebRTC (DTLS-SRTP). The key fingerprints are in the offer and answer, so
  Noise vouches for them.
- **Bridge.** WebRTC refuses the link-local addresses of Wi-Fi Aware and may miss Wi-Fi Direct. It
  therefore only talks to `127.0.0.1`, and `MediaBridge` passes packets to the one authenticated link.
  The other side can name a port but never an address.
- **Link changes.** The caller moves to the new link and sends a new offer for the same call. A call
  waits 60 seconds for a link.
- **Same Wi-Fi network.** New `LanRadio`, found by DNS-SD. It searches 10 of every 30 seconds and stays
  on in Conservation mode, so voice calls remain possible there. Video is refused.
- **New Wi-Fi link wins.** A phone that comes back replaces its old link. Before, the dead link
  blocked it for up to 11 minutes.

## Open

- `snow` does not wipe its handshake keys from memory. The exposure is limited to process memory.
- Trust changes must be passed on with `SharedDb::set_author_trusted`, because the two databases
  never read each other.

## Sources

- [SQLite news](https://sqlite.org/news.html) and [How to corrupt a database](https://sqlite.org/howtocorrupt.html)
- [Tailscale and the WAL-reset bug](https://mjtsai.com/blog/2026/08/14/sqlite-wal-reset-bug/)
- [Android Keystore system](https://developer.android.com/privacy-and-security/keystore)
- [AOSP hardware-wrapped keys](https://source.android.com/docs/security/features/encryption/hw-wrapped-keys)
- [RUSTSEC-2026-0253](https://rustsec.org/advisories/RUSTSEC-2026-0253.html)
