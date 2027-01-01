# Graph Report - nexus  (2027-01-01)

## Corpus Check
- 80 files · ~79,828 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 43 file(s) not represented in the graph (top: .xml 35, (none) 2, .properties 2)
- WARNING: 43 of 124 files seen (35%) have no supported extractor and are missing from this graph entirely. It may look complete while representing only part of the codebase.

## Summary
- 2368 nodes · 5672 edges · 162 communities (57 shown, 105 thin omitted)
- Extraction: 97% EXTRACTED · 3% INFERRED · 0% AMBIGUOUS · INFERRED: 148 edges (avg confidence: 0.8)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `14cbcdad`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- CallScreen.kt
- MeshScreen.kt
- db/mod.rs
- NexusApp.kt
- DbError
- CLAUDE.md
- .claude/CLAUDE.md
- nexus-core
- ShareScreen.kt
- crypto/mod.rs
- PeerId
- phase2.rs
- to_hex
- Phase 1 audit (2026-12-31)
- PhoneInvite.kt
- LocalSharing.kt
- ChatsScreen.kt
- CoreRepository
- Gateway
- Result
- SharedDb
- NexusApplication.kt
- CallMedia
- CallService.kt
- Files.kt
- Server
- .handle_frame
- VideoFeed
- CargoNdkBuild
- Android.kt
- IntegrityCheckingUniffiLib
- ByteBuffer
- ffi.rs
- link.rs
- MeshService.kt
- uniffiRustCall
- .get
- nexus_core.kt
- UniffiRustCallStatus
- Core
- BleRadio.kt
- NsdServiceInfo
- MainActivity
- StorageKey.kt
- Calls
- AwareRadio.kt
- DiscoveryListener
- Client
- FakeMedia
- Id
- Gateway.kt
- VoicePlayer
- Link
- ffi/files.rs
- ConversationScreen.kt
- kotlin
- only_message
- UniffiLib
- WebRtcMedia
- Observer
- MediaTest.kt
- CallSignal
- ForeignBytes
- Mesh.kt
- device/mod.rs
- DirectRadio
- CoreTest.kt
- Outcome
- SdpObserver
- BleRadio
- ioexception
- Roadmap
- CameraSwitchHandler
- .handle_frame
- MediaTest
- VoiceRecorder

## God Nodes (most connected - your core abstractions)
1. `UniffiLib` - 97 edges
2. `Result` - 82 edges
3. `PeerId` - 73 edges
4. `PrivateDb` - 65 edges
5. `RustBuffer` - 56 edges
6. `SharedDb` - 49 edges
7. `Id` - 45 edges
8. `IntegrityCheckingUniffiLib` - 41 edges
9. `Calls` - 36 edges
10. `uniffiCheckApiChecksums()` - 36 edges

## Surprising Connections (you probably didn't know these)
- `Phase 6A calls` --references--> `LanRadio`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/mesh/LanRadio.kt
- `Phase 6A calls` --references--> `MediaBridge`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/calls/MediaBridge.kt
- `WebRtcMedia` --calls--> `MediaBridge`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/calls/WebRtcMedia.kt → android/app/src/main/kotlin/org/nexus/app/calls/MediaBridge.kt
- `SocketPipe` --calls--> `CallPath`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/mesh/SocketPipe.kt → android/app/src/main/kotlin/org/nexus/app/mesh/Mesh.kt
- `DirectRadio` --calls--> `newToken()`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/mesh/DirectRadio.kt → android/app/src/main/kotlin/org/nexus/app/mesh/Android.kt

## Import Cycles
- 2-file cycle: `nexus-core/src/db/mod.rs -> nexus-core/src/db/signed.rs -> nexus-core/src/db/mod.rs`
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi.rs`
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/friends.rs -> nexus-core/src/ffi.rs`
- 3-file cycle: `nexus-core/src/db/files.rs -> nexus-core/src/shard/mod.rs -> nexus-core/src/db/mod.rs -> nexus-core/src/db/files.rs`

## Communities (162 total, 105 thin omitted)

### Community 1 - "MeshScreen.kt"
Cohesion: 0.12
Nodes (24): Device, askForWifi(), CommunityAiScreen(), Composer(), ConservationBanner(), DeviceBadge(), Fact(), MeshOffNotice() (+16 more)

### Community 2 - "db/mod.rs"
Cohesion: 0.09
Nodes (22): apply_limits(), every_connection_gets_the_required_pragmas(), lkq_item(), LkqItem, text_enum!, MAX_BEACON_LIFETIME_MS, migrate(), newer_schema_is_refused() (+14 more)

### Community 3 - "NexusApp.kt"
Cohesion: 0.05
Nodes (9): DeviceViewModel, ContactDraft, NexusApp(), Tab, Ai, Chats, Mesh, Settings (+1 more)

### Community 4 - "DbError"
Cohesion: 0.05
Nodes (45): CryptoError, BadRecipientKey, Decrypt, Encrypt, HandshakeIncomplete, InvalidSignature, MalformedEnvelope, MalformedHandshake (+37 more)

### Community 5 - "CLAUDE.md"
Cohesion: 0.40
Nodes (4): Current Build Order (STRICT), graphify, Non-Negotiable Architecture Constraints, Rules (Ponytail Lite)

### Community 9 - "ShareScreen.kt"
Cohesion: 0.05
Nodes (6): GuestMessage, decodeQr(), readQr(), ScanScreen(), GuestBubble(), ShareScreen()

### Community 10 - "crypto/mod.rs"
Cohesion: 0.06
Nodes (37): claiming_someone_elses_identity_fails(), connect(), each_session_has_its_own_keys(), Envelope, envelope_is_unreadable_to_anyone_but_the_recipient(), envelope_key(), ENVELOPE_OVERHEAD, envelope_round_trips_and_names_its_sender() (+29 more)

### Community 11 - "PeerId"
Cohesion: 0.11
Nodes (23): AGING_UNIT_MS, B, BETA, C, close(), encounters_follow_equation_1(), forwarding_weighs_battery_signal_and_buffer(), GAMMA (+15 more)

### Community 12 - "phase2.rs"
Cohesion: 0.07
Nodes (47): PowerMode, Balanced, Conservation, HighPerf, device_profile(), power_mode(), review_quarantine(), ReviewReport (+39 more)

### Community 13 - "to_hex"
Cohesion: 0.40
Nodes (4): one_scan_is_enough_and_messages_wait_as_a_request(), strangers(), strangers_become_friends_only_if_both_want_it(), to_hex()

### Community 14 - "Phase 1 audit (2026-12-31)"
Cohesion: 0.12
Nodes (16): Considered and rejected, Crates and platform, Encryption at rest for `private.db`, Helpers, LKQ split by plane, Open, Phase 1 audit (2026-12-31), Phase 2 hardening (+8 more)

### Community 16 - "PhoneInvite.kt"
Cohesion: 0.07
Nodes (14): AddContactDialog(), MyCodeSheet(), Choice(), composeSms(), invitation(), inviteWithQr(), openWhatsApp(), PhoneContact (+6 more)

### Community 17 - "LocalSharing.kt"
Cohesion: 0.07
Nodes (20): isPublic(), covers(), sameNetwork(), wifi(), NetworkCallback, credentials(), Hotspot, Failed (+12 more)

### Community 18 - "ChatsScreen.kt"
Cohesion: 0.17
Nodes (13): Chat, Route, Direct, Queued, Relayed, ChatRow(), ChatsScreen(), preview() (+5 more)

### Community 19 - "CoreRepository"
Cohesion: 0.08
Nodes (10): CoreRepository, Answer, Contact, Gateway, MeshState, Neighbour, Repo, Private (+2 more)

### Community 21 - "Gateway"
Cohesion: 0.16
Nodes (6): Gateway, Budget, Key, Stream, readHead(), SharingState

### Community 22 - "Result"
Cohesion: 0.09
Nodes (6): Message, Peer, private_text_is_unreadable_on_disk_and_bound_to_its_row(), PrivateDb, Result, Route

### Community 23 - "SharedDb"
Cohesion: 0.08
Nodes (17): PeerId, SealedIdentity, Signature, Candidate, counters_always_equal_the_real_sums(), NotPending, LkqKind, EmbeddingSync (+9 more)

### Community 26 - "CallService.kt"
Cohesion: 0.06
Nodes (20): CallEffects, Call, CallPhase, Calling, Connected, Connecting, Ended, Reconnecting (+12 more)

### Community 27 - "Files.kt"
Cohesion: 0.20
Nodes (6): compressPhoto(), decodeOnAndroid8(), openFile(), photoSize(), readAttachment(), readFile()

### Community 28 - "Server"
Cohesion: 0.18
Nodes (3): Server, ServerPipe, usable()

### Community 44 - "Android.kt"
Cohesion: 0.17
Nodes (4): bluetoothOn(), broadcasts(), BroadcastReceiver, wifiOn()

### Community 45 - "IntegrityCheckingUniffiLib"
Cohesion: 0.10
Nodes (3): IntegrityCheckingUniffiLib, uniffiCheckApiChecksums(), uniffiCheckContractApiVersion()

### Community 46 - "ByteBuffer"
Cohesion: 0.05
Nodes (9): FfiConverter, FfiConverterBoolean, FfiConverterDouble, FfiConverterLong, FfiConverterShort, FfiConverterString, FfiConverterUInt, FfiConverterULong (+1 more)

### Community 48 - "ffi.rs"
Cohesion: 0.05
Nodes (46): FriendRequest, Declined, Received, Sent, SharedCounts, bad_input_is_refused(), ChatRecord, CONTACT_PREFIX (+38 more)

### Community 49 - "link.rs"
Cohesion: 0.05
Nodes (35): ACK, ACK_TIMEOUT_MS, announced_limit_really_fits(), BEACON, CALL_ANSWER, CALL_CAMERA, CALL_CANDIDATE, CALL_HANGUP (+27 more)

### Community 50 - "MeshService.kt"
Cohesion: 0.07
Nodes (5): deviceReadings(), BroadcastReceiver, read(), DeviceReadings, MeshService

### Community 51 - "uniffiRustCall"
Cohesion: 0.21
Nodes (3): FfiConverterByteArray, FfiConverterRustBuffer, UniffiRustCallStatusBuffer

### Community 52 - ".get"
Cohesion: 0.21
Nodes (4): FfiConverterUByte, InternalException, UniffiHandleMap, UniffiNullRustCallStatusErrorHandler

### Community 54 - "nexus_core.kt"
Cohesion: 0.05
Nodes (26): close(), create(), destroy(), findLibraryName(), NoHandle, UniffiCallbackInterfaceClone, UniffiCallbackInterfaceFree, UniffiCleaner (+18 more)

### Community 55 - "UniffiRustCallStatus"
Cohesion: 0.09
Nodes (29): ByValue, UniffiForeignFutureDroppedCallbackStruct, UniffiByValue, UniffiForeignFutureResultF32, UniffiByValue, UniffiForeignFutureResultF64, UniffiByValue, UniffiForeignFutureResultI16 (+21 more)

### Community 56 - "Core"
Cohesion: 0.22
Nodes (3): clean_name(), Core, open_chat()

### Community 57 - "BleRadio.kt"
Cohesion: 0.08
Nodes (5): GuestRoom, json(), quoted(), ShareServer, Request

### Community 58 - "NsdServiceInfo"
Cohesion: 0.20
Nodes (3): LanRadio, ResolveListener, RegistrationListener

### Community 59 - "MainActivity"
Cohesion: 0.08
Nodes (6): MainActivity, animated(), NexusTheme, Dark, Light, Palette

### Community 60 - "StorageKey.kt"
Cohesion: 0.14
Nodes (6): Core, Disposable, createWrappingKey(), openCore(), storageKey(), wrappingKey()

### Community 66 - "AwareRadio.kt"
Cohesion: 0.08
Nodes (7): acceptCancellable(), AwareRadio, AttachCallback, DiscoverySessionCallback, DiscoverySessionCallback, NetworkCallback, host()

### Community 75 - "Client"
Cohesion: 0.24
Nodes (3): Client, check(), quietly()

### Community 76 - "FakeMedia"
Cohesion: 0.15
Nodes (3): CallMessage, CallPath, FakeMedia

### Community 80 - "Id"
Cohesion: 0.10
Nodes (17): FileInfo, FileState, Expired, NoRoom, Ready, Receiving, Removed, Sending (+9 more)

### Community 99 - "Gateway.kt"
Cohesion: 0.08
Nodes (10): NexusCoreRepository, attempt(), markRead(), openFile(), removeFile(), send(), sendFile(), sendVoice() (+2 more)

### Community 103 - "Link"
Cohesion: 0.17
Nodes (8): beacon_frame(), InFlight, Link, Phase, Broken, Handshake, Open, State

### Community 104 - "ffi/files.rs"
Cohesion: 0.06
Nodes (37): Hash, sha256(), FILE_PART, FILE_WAIT_MS, FILE_PRIORITY, ShardManifest, clean_name(), Core (+29 more)

### Community 106 - "ConversationScreen.kt"
Cohesion: 0.11
Nodes (15): Message, askForBluetooth(), granted(), Bubble(), CallButton(), ConversationScreen(), DeliveryTick(), FileContent() (+7 more)

### Community 107 - "kotlin"
Cohesion: 0.06
Nodes (19): `addContact`(), callWithHandle(), `chats`(), `contactCode`(), CoreInterface, `fileContent`(), `markRead`(), `openLink`() (+11 more)

### Community 108 - "only_message"
Cohesion: 0.26
Nodes (23): beacons_spread_and_count_hops(), befriend(), broken_or_hostile_links_die(), call_signals_cross_between_contacts_on_wifi_only(), connect(), conservation_pauses_files_but_not_messages(), conservation_still_sends_and_relays(), file() (+15 more)

### Community 109 - "UniffiLib"
Cohesion: 0.04
Nodes (6): RustBuffer, ByReference, ByValue, uniffiEnsureInitialized(), UniffiLib, UniffiRustFutureContinuationCallback

### Community 116 - "CallSignal"
Cohesion: 0.14
Nodes (12): CallSignal, Answer, Camera, Hangup, IceCandidate, Offer, HangupReason, Busy (+4 more)

### Community 121 - "Mesh.kt"
Cohesion: 0.08
Nodes (17): Radio, Ble, Lan, WifiAware, WifiDirect, RadioState, NoNetwork, NoPermission (+9 more)

### Community 126 - "device/mod.rs"
Cohesion: 0.12
Nodes (11): caps_follow_tier_and_shrink_with_free_storage(), DeviceLimits, DeviceProfile, DeviceTier, High, Low, Mid, LOW_BATTERY_PCT (+3 more)

### Community 130 - "DirectRadio"
Cohesion: 0.18
Nodes (3): attempt(), DirectRadio, Group

### Community 131 - "CoreTest.kt"
Cohesion: 0.07
Nodes (10): MediaState, Connected, Interrupted, SocketPipe, escaped(), wifiQr(), CoreTest, Phone (+2 more)

### Community 132 - "Outcome"
Cohesion: 0.22
Nodes (8): flood_of_relayed_messages_never_blocks_ours(), Outcome, Delivered, FileDone, FilesPaused, Refused, Relayed, relayed_files_never_push_out_messages()

### Community 136 - "BleRadio"
Cohesion: 0.12
Nodes (11): newToken(), BleRadio, AdvertiseCallback, Seen, Step, Connected, Mtu, Services (+3 more)

### Community 137 - "ioexception"
Cohesion: 0.29
Nodes (3): MediaBridge, Outside, Phase 6A calls

### Community 140 - "Roadmap"
Cohesion: 0.29
Nodes (6): Built: internet gateway, Optional later: webhook bridge, Phase 6B, built: browser chat over a local hotspot, Phase 6B, built: SMS fallback, Phase 6D, optional: mailbox over the BitTorrent DHT (BEP 44), Roadmap

### Community 142 - ".handle_frame"
Cohesion: 0.22
Nodes (10): a_gateway_serves_friends_and_only_while_it_is_on(), LinkUpdate, tunnel(), TunnelFrame, TunnelKind, Ack, Close, Data (+2 more)

## Knowledge Gaps
- **137 isolated node(s):** `Off`, `Starting`, `Beacon`, `Document`, `Envelope` (+132 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 757 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **105 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `ConversationScreen()` connect `ConversationScreen.kt` to `CallScreen.kt`, `MeshScreen.kt`, `AwareRadio.kt`, `NexusApp.kt`, `PhoneInvite.kt`, `link.rs`, `MeshService.kt`, `ChatsScreen.kt`, `.get`, `VoiceRecorder`?**
  _High betweenness centrality (0.168) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `PeerId` (e.g. with `.receive_part()` and `message()`) actually correct?**
  _`PeerId` has 2 INFERRED edges - model-reasoned connections that need verification._
- **What connects `Off`, `Starting`, `Beacon` to the rest of the system?**
  _137 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `CallScreen.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.05152394775036284 - nodes in this community are weakly interconnected._
- **Why does `Core` connect `StorageKey.kt` to `Gateway.kt`, `CoreTest.kt`, `kotlin`, `MediaTest.kt`, `nexus_core.kt`?**
  _High betweenness centrality (0.085) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `PrivateDb` (e.g. with `.file_record()` and `.receive_part()`) actually correct?**
  _`PrivateDb` has 2 INFERRED edges - model-reasoned connections that need verification._
- **Should `MeshScreen.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.12051282051282051 - nodes in this community are weakly interconnected._