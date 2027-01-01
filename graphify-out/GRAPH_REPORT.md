# Graph Report - nexus  (2027-01-01)

## Corpus Check
- 90 files · ~97,883 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 45 file(s) not represented in the graph (top: .xml 35, (none) 4, .properties 2)
- WARNING: 45 of 137 files seen (33%) have no supported extractor and are missing from this graph entirely. It may look complete while representing only part of the codebase.

## Summary
- 2661 nodes · 6448 edges · 186 communities (66 shown, 120 thin omitted)
- Extraction: 97% EXTRACTED · 3% INFERRED · 0% AMBIGUOUS · INFERRED: 176 edges (avg confidence: 0.8)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `ce9925fd`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- NetworkCallback
- ChatsScreen.kt
- db/mod.rs
- NexusApp.kt
- CoreError
- CLAUDE.md
- .claude/CLAUDE.md
- nexus-core
- ShareScreen.kt
- crypto/mod.rs
- PeerId
- phase2.rs
- ffi/mail.rs
- Phase 1 audit (2026-12-31)
- PhoneInvite.kt
- LocalSharing.kt
- CoreRepository
- Gateway.kt
- Result
- SharedDb
- UniffiRustCallStatus
- Components.kt
- MeshService.kt
- Files.kt
- Server
- .handle_frame
- Call
- CargoNdkBuild
- Android.kt
- IntegrityCheckingUniffiLib
- ByteBuffer
- WorldRelay.kt
- ffi.rs
- link.rs
- AwareRadio.kt
- uniffiRustCall
- NsdServiceInfo
- .get
- nexus_core.kt
- ChatsScreen
- Core
- LanRadio.kt
- Theme.kt
- StorageKey.kt
- Client
- Calls
- src/mail.rs
- .write
- shard/mod.rs
- DirectRadio.kt
- DiscoveryListener
- Step
- CoreRepository
- DhtNode
- Request
- Id
- Gateway.kt
- VoicePlayer
- Link
- Energy-proportional design
- PeerId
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
- to_hex
- device/mod.rs
- AwareRadio.kt
- CoreTest.kt
- Outcome
- SdpObserver
- Reach
- VideoFeed
- Roadmap
- CameraSwitchHandler
- .handle_frame
- MediaTest
- BleRadio
- MainActivity
- UniffiCleaner
- VoiceRecorder

## God Nodes (most connected - your core abstractions)
1. `UniffiLib` - 108 edges
2. `PeerId` - 87 edges
3. `Result` - 83 edges
4. `PrivateDb` - 67 edges
5. `RustBuffer` - 61 edges
6. `SharedDb` - 51 edges
7. `IntegrityCheckingUniffiLib` - 47 edges
8. `Id` - 45 edges
9. `uniffiCheckApiChecksums()` - 42 edges
10. `Calls` - 39 edges

## Surprising Connections (you probably didn't know these)
- `1. The wall between the two databases` --references--> `Repo`  [INFERRED]
  docs/PHASE7_SWARM_AI.md → android/app/src/main/kotlin/org/nexus/app/core/Models.kt
- `Phase 6A calls` --references--> `LanRadio`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/mesh/LanRadio.kt
- `Phase 6A calls` --references--> `MediaBridge`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/calls/MediaBridge.kt
- `ScanScreen()` --calls--> `check()`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/ui/chats/ScanScreen.kt → android/app/src/main/kotlin/org/nexus/app/mesh/BleRadio.kt
- `message()` --references--> `Id`  [INFERRED]
  nexus-core/src/ffi/files.rs → nexus-core/src/db/mod.rs

## Import Cycles
- 1-file cycle: `nexus-core/src/crypto/mod.rs -> nexus-core/src/crypto/mod.rs`
- 2-file cycle: `nexus-core/src/db/mod.rs -> nexus-core/src/db/signed.rs -> nexus-core/src/db/mod.rs`
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/friends.rs -> nexus-core/src/ffi.rs`
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi.rs`
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/mail.rs -> nexus-core/src/ffi.rs`
- 3-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/mail.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi.rs`
- 3-file cycle: `nexus-core/src/db/files.rs -> nexus-core/src/shard/mod.rs -> nexus-core/src/db/mod.rs -> nexus-core/src/db/files.rs`

## Communities (186 total, 120 thin omitted)

### Community 1 - "ChatsScreen.kt"
Cohesion: 0.12
Nodes (12): Chat, Route, Direct, Internet, Queued, Relayed, ChatRow(), preview() (+4 more)

### Community 2 - "db/mod.rs"
Cohesion: 0.10
Nodes (21): apply_limits(), WalUnavailable, every_connection_gets_the_required_pragmas(), text_enum!, MAX_BEACON_LIFETIME_MS, migrate(), newer_schema_is_refused(), open() (+13 more)

### Community 3 - "NexusApp.kt"
Cohesion: 0.04
Nodes (15): DeviceViewModel, MeshWifi, AddContactDialog(), ContactDraft, contactCodeIn(), NexusApp(), Tab, Ai (+7 more)

### Community 4 - "CoreError"
Cohesion: 0.05
Nodes (45): CryptoError, BadRecipientKey, Decrypt, Encrypt, HandshakeIncomplete, InvalidSignature, MalformedEnvelope, MalformedHandshake (+37 more)

### Community 5 - "CLAUDE.md"
Cohesion: 0.40
Nodes (4): Current Build Order (STRICT), graphify, Non-Negotiable Architecture Constraints, Rules (Ponytail Lite)

### Community 9 - "ShareScreen.kt"
Cohesion: 0.05
Nodes (8): wifiQr(), GuestMessage, decodeQr(), readQr(), ScanScreen(), Access(), GuestBubble(), ShareScreen()

### Community 10 - "crypto/mod.rs"
Cohesion: 0.06
Nodes (38): claiming_someone_elses_identity_fails(), connect(), each_session_has_its_own_keys(), Envelope, envelope_is_unreadable_to_anyone_but_the_recipient(), envelope_key(), ENVELOPE_OVERHEAD, envelope_round_trips_and_names_its_sender() (+30 more)

### Community 11 - "PeerId"
Cohesion: 0.11
Nodes (23): AGING_UNIT_MS, B, BETA, C, close(), encounters_follow_equation_1(), forwarding_weighs_battery_signal_and_buffer(), GAMMA (+15 more)

### Community 12 - "phase2.rs"
Cohesion: 0.07
Nodes (48): PowerMode, Balanced, Conservation, HighPerf, device_profile(), power_mode(), review_quarantine(), ReviewReport (+40 more)

### Community 13 - "ffi/mail.rs"
Cohesion: 0.17
Nodes (16): dir(), carriers_learn_nothing_and_their_failures_lose_nothing(), friends(), GRACE, link(), MailReport, messages_fail_over_to_the_internet_and_back_without_duplicates(), MINUTE (+8 more)

### Community 14 - "Phase 1 audit (2026-12-31)"
Cohesion: 0.09
Nodes (19): MediaBridge, Outside, Considered and rejected, Crates and platform, Encryption at rest for `private.db`, Helpers, LKQ split by plane, Open (+11 more)

### Community 16 - "PhoneInvite.kt"
Cohesion: 0.10
Nodes (12): MyCodeSheet(), Choice(), composeSms(), invitation(), inviteLink(), inviteWithQr(), openWhatsApp(), PhoneContact (+4 more)

### Community 17 - "LocalSharing.kt"
Cohesion: 0.07
Nodes (17): wifi(), credentials(), escaped(), Hotspot, Failed, Off, On, Starting (+9 more)

### Community 19 - "CoreRepository"
Cohesion: 0.09
Nodes (19): Contact, Gateway, MeshState, Neighbour, Radio, Ble, Lan, WifiAware (+11 more)

### Community 21 - "Gateway.kt"
Cohesion: 0.10
Nodes (8): Gateway, Budget, Dht, Key, Stream, GuestRoom, ShareServer, Request

### Community 22 - "Result"
Cohesion: 0.06
Nodes (16): Conversation, FriendRequest, Declined, Received, Sent, Message, Peer, PrivateDb (+8 more)

### Community 23 - "SharedDb"
Cohesion: 0.10
Nodes (13): counters_always_equal_the_real_sums(), NotPending, lkq_item(), LkqItem, LkqKind, EmbeddingSync, IntelDoc, UserMessage (+5 more)

### Community 24 - "UniffiRustCallStatus"
Cohesion: 0.08
Nodes (30): ByValue, UniffiForeignFutureDroppedCallbackStruct, UniffiByValue, UniffiForeignFutureResultF32, UniffiByValue, UniffiForeignFutureResultF64, UniffiByValue, UniffiForeignFutureResultI16 (+22 more)

### Community 25 - "Components.kt"
Cohesion: 0.08
Nodes (4): MicButton(), VoiceNote, QrCode(), qrSquares()

### Community 27 - "Files.kt"
Cohesion: 0.18
Nodes (6): compressPhoto(), decodeOnAndroid8(), openFile(), photoSize(), readAttachment(), readFile()

### Community 28 - "Server"
Cohesion: 0.18
Nodes (4): Server, ServerPipe, quietly(), usable()

### Community 30 - "Call"
Cohesion: 0.10
Nodes (10): CallActions, CallScreen(), Controls(), IncomingControls(), Labelled(), Preview(), Round(), Status() (+2 more)

### Community 44 - "Android.kt"
Cohesion: 0.10
Nodes (7): deviceReadings(), BroadcastReceiver, read(), bluetoothOn(), broadcasts(), BroadcastReceiver, wifiOn()

### Community 45 - "IntegrityCheckingUniffiLib"
Cohesion: 0.09
Nodes (3): IntegrityCheckingUniffiLib, uniffiCheckApiChecksums(), uniffiCheckContractApiVersion()

### Community 46 - "ByteBuffer"
Cohesion: 0.06
Nodes (9): FfiConverter, FfiConverterBoolean, FfiConverterDouble, FfiConverterLong, FfiConverterShort, FfiConverterString, FfiConverterUInt, FfiConverterULong (+1 more)

### Community 47 - "WorldRelay.kt"
Cohesion: 0.07
Nodes (11): untilNext(), Dht, OwnDht, RelayState, Friend, NoInternet, Off, Own (+3 more)

### Community 48 - "ffi.rs"
Cohesion: 0.06
Nodes (37): SharedCounts, bad_input_is_refused(), ChatRecord, CONTACT_PREFIX, Core, data_survives_reopening_and_needs_the_right_key(), DAY, expired_message_is_shown_as_failed() (+29 more)

### Community 49 - "link.rs"
Cohesion: 0.04
Nodes (41): max_file_bytes(), ACK, ACK_TIMEOUT_MS, all_links_say_hello_at_the_same_moment(), announced_limit_really_fits(), BEACON, CALL_ANSWER, CALL_CAMERA (+33 more)

### Community 50 - "AwareRadio.kt"
Cohesion: 0.07
Nodes (8): acceptCancellable(), host(), Internet, isPublic(), covers(), sameNetwork(), json(), quoted()

### Community 51 - "uniffiRustCall"
Cohesion: 0.18
Nodes (3): FfiConverterByteArray, FfiConverterRustBuffer, UniffiRustCallStatusBuffer

### Community 54 - ".get"
Cohesion: 0.12
Nodes (6): FfiConverterCallbackInterface, FfiConverterUByte, InternalException, uniffiCloneHandle(), UniffiHandleMap, UniffiNullRustCallStatusErrorHandler

### Community 55 - "nexus_core.kt"
Cohesion: 0.05
Nodes (26): close(), destroy(), Disposable, findLibraryName(), NoHandle, UniffiCallbackInterfaceClone, UniffiCallbackInterfaceFree, UniffiCallbackInterfaceMailCarrierMethod0 (+18 more)

### Community 56 - "ChatsScreen"
Cohesion: 0.17
Nodes (25): Device, CommunityAiScreen(), ChatsScreen(), Composer(), ConservationBanner(), DeviceBadge(), Fact(), MeshOffNotice() (+17 more)

### Community 57 - "Core"
Cohesion: 0.27
Nodes (5): Core, Round, Stop, Failed, Unreachable

### Community 58 - "LanRadio.kt"
Cohesion: 0.21
Nodes (4): LanRadio, LocalNetwork, localNetwork(), NetworkCallback

### Community 60 - "StorageKey.kt"
Cohesion: 0.15
Nodes (5): Core, createWrappingKey(), openCore(), storageKey(), wrappingKey()

### Community 61 - "Client"
Cohesion: 0.24
Nodes (3): Client, check(), send()

### Community 62 - "Calls"
Cohesion: 0.06
Nodes (13): CallEffects, Call, CallMedia, CallPhase, Calling, Connected, Connecting, Ended (+5 more)

### Community 64 - "src/mail.rs"
Cohesion: 0.18
Nodes (9): MailKeys, DAY_MS, hostile_requests_and_indexes_are_refused(), MAX_ACKS, MAX_CHUNKS, MAX_ITEM, SEALED, Target (+1 more)

### Community 66 - ".write"
Cohesion: 0.32
Nodes (4): Entry, Index, MailKeys, only_the_two_friends_share_an_address_that_changes_daily()

### Community 68 - "shard/mod.rs"
Cohesion: 0.06
Nodes (39): Hash, sha256(), FILE_PART, FILE_WAIT_MS, FILE_PRIORITY, ShardManifest, clean_name(), Core (+31 more)

### Community 72 - "Step"
Cohesion: 0.29
Nodes (7): Step, Connected, Mtu, Services, Signal, Subscribed, Written

### Community 73 - "CoreRepository"
Cohesion: 0.07
Nodes (15): CoreRepository, Answer, Repo, Private, Shared, 1. The wall between the two databases, 2. Models, 3. When it may work (+7 more)

### Community 75 - "DhtNode"
Cohesion: 0.20
Nodes (3): DhtNode, FakeDht, MailCarrier

### Community 76 - "Request"
Cohesion: 0.29
Nodes (7): Request, GetChunk, GetIndex, PutChunk, PutIndex, signable(), SignedItem

### Community 80 - "Id"
Cohesion: 0.08
Nodes (16): FileInfo, FileState, Expired, NoRoom, Ready, Receiving, Removed, Sending (+8 more)

### Community 99 - "Gateway.kt"
Cohesion: 0.07
Nodes (11): attempt(), markRead(), openFile(), removeFile(), send(), sendFile(), sendVoice(), connectTarget() (+3 more)

### Community 103 - "Link"
Cohesion: 0.17
Nodes (8): beacon_frame(), InFlight, Link, Phase, Broken, Handshake, Open, State

### Community 104 - "Energy-proportional design"
Cohesion: 0.29
Nodes (6): Energy-proportional design, How to measure, Not done, Targets, When Wi-Fi does not sleep, Where the energy went, and what changed

### Community 105 - "PeerId"
Cohesion: 0.09
Nodes (10): PeerId, Signature, PrivateDb, Candidate, QuarantineItem, CommunityDoc, GatewayBeacon, clean_name() (+2 more)

### Community 106 - "ConversationScreen.kt"
Cohesion: 0.11
Nodes (16): Message, askForBluetooth(), askForWifi(), granted(), Bubble(), CallButton(), ConversationScreen(), DeliveryTick() (+8 more)

### Community 107 - "kotlin"
Cohesion: 0.06
Nodes (24): `addContact`(), `addGatewayUse`(), callWithHandle(), `chats`(), `contactCode`(), CoreInterface, `declineFriend`(), `fileContent`() (+16 more)

### Community 108 - "only_message"
Cohesion: 0.22
Nodes (26): a_gateway_serves_friends_and_only_while_it_is_on(), beacons_spread_and_count_hops(), befriend(), broken_or_hostile_links_die(), call_signals_cross_between_contacts_only(), connect(), conservation_pauses_files_but_not_messages(), conservation_still_sends_and_relays() (+18 more)

### Community 109 - "UniffiLib"
Cohesion: 0.04
Nodes (6): RustBuffer, ByReference, ByValue, uniffiEnsureInitialized(), UniffiLib, UniffiRustFutureContinuationCallback

### Community 116 - "CallSignal"
Cohesion: 0.13
Nodes (14): CallSignal, Answer, Camera, Direct, Hangup, IceCandidate, Offer, Ringing (+6 more)

### Community 121 - "Mesh.kt"
Cohesion: 0.09
Nodes (7): CallMessage, CallPath, Mesh, Entry, Pipe, TunnelMessage, SocketPipe

### Community 122 - "to_hex"
Cohesion: 0.40
Nodes (4): one_scan_is_enough_and_messages_wait_as_a_request(), strangers(), strangers_become_friends_only_if_both_want_it(), to_hex()

### Community 126 - "device/mod.rs"
Cohesion: 0.12
Nodes (10): caps_follow_tier_and_shrink_with_free_storage(), DeviceLimits, DeviceProfile, DeviceTier, High, Low, Mid, LOW_BATTERY_PCT (+2 more)

### Community 130 - "AwareRadio.kt"
Cohesion: 0.09
Nodes (6): attempt(), AwareRadio, AttachCallback, DiscoverySessionCallback, DiscoverySessionCallback, NetworkCallback

### Community 131 - "CoreTest.kt"
Cohesion: 0.06
Nodes (8): MediaState, Connected, Interrupted, DeviceReadings, CoreTest, FakeMedia, Phone, stop()

### Community 132 - "Outcome"
Cohesion: 0.22
Nodes (8): flood_of_relayed_messages_never_blocks_ours(), Outcome, Delivered, FileDone, FilesPaused, Refused, Relayed, relayed_files_never_push_out_messages()

### Community 136 - "Reach"
Cohesion: 0.33
Nodes (5): Reach, InternetSync, LocalMesh, MeshOutOfReach, Queued

### Community 140 - "Roadmap"
Cohesion: 0.15
Nodes (11): Built: internet gateway, Optional later: webhook bridge, Phase 6B, built: browser chat over a local hotspot, Phase 6B, built: SMS fallback, Phase 6D, built: worldwide relay over the BitTorrent DHT (BEP 44), Roadmap, Build, Features (+3 more)

### Community 142 - ".handle_frame"
Cohesion: 0.17
Nodes (9): LinkUpdate, tunnel(), TunnelFrame, TunnelKind, Ack, Close, Data, Open (+1 more)

### Community 147 - "BleRadio"
Cohesion: 0.21
Nodes (4): newToken(), BleRadio, AdvertiseCallback, Seen

### Community 171 - "UniffiCleaner"
Cohesion: 0.27
Nodes (5): create(), UniffiCleaner, Cleanable, UniffiJnaCleanable, UniffiJnaCleaner

## Knowledge Gaps
- **152 isolated node(s):** `Connected`, `Mtu`, `Services`, `Subscribed`, `Written` (+147 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 835 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **120 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Core` connect `StorageKey.kt` to `Gateway.kt`, `CoreTest.kt`, `kotlin`, `MediaTest.kt`, `nexus_core.kt`?**
  _High betweenness centrality (0.126) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `PeerId` (e.g. with `.receive_part()` and `message()`) actually correct?**
  _`PeerId` has 2 INFERRED edges - model-reasoned connections that need verification._
- **What connects `Connected`, `Mtu`, `Services` to the rest of the system?**
  _152 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ChatsScreen.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.12 - nodes in this community are weakly interconnected._
- **Why does `ConversationScreen()` connect `ConversationScreen.kt` to `ChatsScreen.kt`, `AwareRadio.kt`, `NexusApp.kt`, `Android.kt`, `ffi/mail.rs`, `PhoneInvite.kt`, `VoiceRecorder`, `.get`, `ChatsScreen`, `Components.kt`?**
  _High betweenness centrality (0.082) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `PrivateDb` (e.g. with `.file_record()` and `.receive_part()`) actually correct?**
  _`PrivateDb` has 2 INFERRED edges - model-reasoned connections that need verification._
- **Should `db/mod.rs` be split into smaller, more focused modules?**
  _Cohesion score 0.09803921568627451 - nodes in this community are weakly interconnected._