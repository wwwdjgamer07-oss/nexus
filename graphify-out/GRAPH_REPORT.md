# Graph Report - nexus  (2027-01-01)

## Corpus Check
- 81 files · ~80,219 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 43 file(s) not represented in the graph (top: .xml 35, (none) 2, .properties 2)
- WARNING: 43 of 125 files seen (34%) have no supported extractor and are missing from this graph entirely. It may look complete while representing only part of the codebase.

## Summary
- 2375 nodes · 5679 edges · 171 communities (68 shown, 103 thin omitted)
- Extraction: 97% EXTRACTED · 3% INFERRED · 0% AMBIGUOUS · INFERRED: 148 edges (avg confidence: 0.8)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `aa197d86`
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
- phase1_db.rs
- MeshService.kt
- Files.kt
- Server
- .handle_frame
- Call
- CargoNdkBuild
- Android.kt
- IntegrityCheckingUniffiLib
- ByteBuffer
- ffi.rs
- link.rs
- LanRadio.kt
- uniffiRustCall
- .get
- nexus_core.kt
- UniffiRustCallStatus
- Core
- ShareServer
- .session
- MainActivity
- StorageKey.kt
- Calls
- Core
- AwareRadio.kt
- shard/mod.rs
- WebRtcMedia.kt
- DiscoveryListener
- BleRadio.kt
- Client
- friends.rs
- Id
- Gateway.kt
- VoicePlayer
- Link
- ffi/files.rs
- CommunityDoc
- ConversationScreen.kt
- kotlin
- only_message
- UniffiLib
- WebRtcMedia
- Observer
- MediaTest.kt
- ShareScreen.kt
- CallSignal
- ForeignBytes
- Mesh.kt
- FileState
- MeshService
- device/mod.rs
- uniffiRustCall
- AwareRadio.kt
- CoreTest.kt
- Outcome
- SdpObserver
- NsdServiceInfo
- CallPhase
- BleRadio
- Step
- Received
- Roadmap
- CameraSwitchHandler
- .handle_frame
- MediaTest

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
- `Phase 6A calls` --references--> `MediaBridge`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/calls/MediaBridge.kt
- `Phase 6A calls` --references--> `LanRadio`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/mesh/LanRadio.kt
- `WebRtcMedia` --calls--> `MediaBridge`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/calls/WebRtcMedia.kt → android/app/src/main/kotlin/org/nexus/app/calls/MediaBridge.kt
- `DirectRadio` --calls--> `newToken()`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/mesh/DirectRadio.kt → android/app/src/main/kotlin/org/nexus/app/mesh/Android.kt
- `host()` --calls--> `SocketPipe`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/mesh/AwareRadio.kt → android/app/src/main/kotlin/org/nexus/app/mesh/SocketPipe.kt

## Import Cycles
- 2-file cycle: `nexus-core/src/db/mod.rs -> nexus-core/src/db/signed.rs -> nexus-core/src/db/mod.rs`
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi.rs`
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/friends.rs -> nexus-core/src/ffi.rs`
- 3-file cycle: `nexus-core/src/db/files.rs -> nexus-core/src/shard/mod.rs -> nexus-core/src/db/mod.rs -> nexus-core/src/db/files.rs`

## Communities (171 total, 103 thin omitted)

### Community 0 - "CallScreen.kt"
Cohesion: 0.06
Nodes (3): MicButton(), QrCode(), qrSquares()

### Community 1 - "MeshScreen.kt"
Cohesion: 0.16
Nodes (25): Device, CommunityAiScreen(), ChatsScreen(), Composer(), ConservationBanner(), DeviceBadge(), Fact(), MeshOffNotice() (+17 more)

### Community 2 - "db/mod.rs"
Cohesion: 0.08
Nodes (23): apply_limits(), every_connection_gets_the_required_pragmas(), lkq_item(), LkqItem, text_enum!, MAX_BEACON_LIFETIME_MS, migrate(), newer_schema_is_refused() (+15 more)

### Community 3 - "NexusApp.kt"
Cohesion: 0.05
Nodes (11): DeviceViewModel, askForBluetooth(), granted(), ContactDraft, NexusApp(), Tab, Ai, Chats (+3 more)

### Community 4 - "DbError"
Cohesion: 0.05
Nodes (45): CryptoError, BadRecipientKey, Decrypt, Encrypt, HandshakeIncomplete, InvalidSignature, MalformedEnvelope, MalformedHandshake (+37 more)

### Community 5 - "CLAUDE.md"
Cohesion: 0.40
Nodes (4): Current Build Order (STRICT), graphify, Non-Negotiable Architecture Constraints, Rules (Ponytail Lite)

### Community 9 - "ShareScreen.kt"
Cohesion: 0.07
Nodes (3): decodeQr(), readQr(), ScanScreen()

### Community 10 - "crypto/mod.rs"
Cohesion: 0.06
Nodes (37): claiming_someone_elses_identity_fails(), connect(), each_session_has_its_own_keys(), Envelope, envelope_is_unreadable_to_anyone_but_the_recipient(), envelope_key(), ENVELOPE_OVERHEAD, envelope_round_trips_and_names_its_sender() (+29 more)

### Community 11 - "PeerId"
Cohesion: 0.11
Nodes (24): AGING_UNIT_MS, B, BETA, C, close(), encounters_follow_equation_1(), forwarding_weighs_battery_signal_and_buffer(), GAMMA (+16 more)

### Community 12 - "phase2.rs"
Cohesion: 0.14
Nodes (22): review_quarantine(), beacons_are_verified_and_expire(), conservation_leaves_docs_pending(), coordinator_gives_trusted_peers_the_larger_allowance(), coordinator_promotes_only_validly_signed_docs(), db_path(), doc(), doc_of() (+14 more)

### Community 13 - "to_hex"
Cohesion: 0.40
Nodes (4): one_scan_is_enough_and_messages_wait_as_a_request(), strangers(), strangers_become_friends_only_if_both_want_it(), to_hex()

### Community 14 - "Phase 1 audit (2026-12-31)"
Cohesion: 0.12
Nodes (16): Considered and rejected, Crates and platform, Encryption at rest for `private.db`, Helpers, LKQ split by plane, Open, Phase 1 audit (2026-12-31), Phase 2 hardening (+8 more)

### Community 16 - "PhoneInvite.kt"
Cohesion: 0.05
Nodes (13): askForWifi(), AddContactDialog(), MyCodeSheet(), Choice(), composeSms(), invitation(), inviteWithQr(), openWhatsApp() (+5 more)

### Community 17 - "LocalSharing.kt"
Cohesion: 0.10
Nodes (17): credentials(), escaped(), Hotspot, Failed, Off, On, Starting, LocalAddress (+9 more)

### Community 18 - "ChatsScreen.kt"
Cohesion: 0.18
Nodes (4): ChatRow(), preview(), RequestRow(), Avatar()

### Community 19 - "CoreRepository"
Cohesion: 0.06
Nodes (18): CoreRepository, Answer, Contact, Gateway, MeshState, Neighbour, RadioState, NoNetwork (+10 more)

### Community 21 - "Gateway"
Cohesion: 0.18
Nodes (5): Gateway, Budget, Key, Stream, readHead()

### Community 22 - "Result"
Cohesion: 0.10
Nodes (9): PeerId, SealedIdentity, Candidate, Conversation, Message, Peer, PrivateDb, Result (+1 more)

### Community 23 - "SharedDb"
Cohesion: 0.10
Nodes (12): counters_always_equal_the_real_sums(), NotPending, LkqKind, EmbeddingSync, IntelDoc, UserMessage, QuarantineItem, require_intelligence() (+4 more)

### Community 25 - "phase1_db.rs"
Cohesion: 0.18
Nodes (19): byte_caps_are_enforced(), CONVERSATION, crash_child(), databases_are_isolated(), envelope(), foreign_keys_are_enforced(), fresh_dir(), late_acknowledgement_cannot_delete_a_newer_item() (+11 more)

### Community 27 - "Files.kt"
Cohesion: 0.20
Nodes (6): compressPhoto(), decodeOnAndroid8(), openFile(), photoSize(), readAttachment(), readFile()

### Community 28 - "Server"
Cohesion: 0.17
Nodes (3): Server, ServerPipe, usable()

### Community 30 - "Call"
Cohesion: 0.18
Nodes (11): Call, CallActions, CallScreen(), Controls(), IncomingControls(), Labelled(), Preview(), Round() (+3 more)

### Community 44 - "Android.kt"
Cohesion: 0.14
Nodes (7): bluetoothOn(), broadcasts(), BroadcastReceiver, wifiOn(), attempt(), DirectRadio, Group

### Community 45 - "IntegrityCheckingUniffiLib"
Cohesion: 0.10
Nodes (3): IntegrityCheckingUniffiLib, uniffiCheckApiChecksums(), uniffiCheckContractApiVersion()

### Community 46 - "ByteBuffer"
Cohesion: 0.06
Nodes (9): FfiConverter, FfiConverterBoolean, FfiConverterDouble, FfiConverterLong, FfiConverterShort, FfiConverterString, FfiConverterUInt, FfiConverterULong (+1 more)

### Community 48 - "ffi.rs"
Cohesion: 0.11
Nodes (22): bad_input_is_refused(), ChatRecord, CONTACT_PREFIX, data_survives_reopening_and_needs_the_right_key(), DAY, dir(), expired_message_is_shown_as_failed(), FileRecord (+14 more)

### Community 49 - "link.rs"
Cohesion: 0.05
Nodes (35): ACK, ACK_TIMEOUT_MS, announced_limit_really_fits(), BEACON, CALL_ANSWER, CALL_CAMERA, CALL_CANDIDATE, CALL_HANGUP (+27 more)

### Community 50 - "LanRadio.kt"
Cohesion: 0.09
Nodes (7): deviceReadings(), BroadcastReceiver, read(), Internet, isPublic(), covers(), sameNetwork()

### Community 51 - "uniffiRustCall"
Cohesion: 0.21
Nodes (3): FfiConverterByteArray, FfiConverterRustBuffer, UniffiRustCallStatusBuffer

### Community 52 - ".get"
Cohesion: 0.18
Nodes (5): FfiConverterUByte, InternalException, UniffiHandleMap, UniffiNullRustCallStatusErrorHandler, UniffiRustCallStatusErrorHandler

### Community 54 - "nexus_core.kt"
Cohesion: 0.05
Nodes (28): close(), Core, create(), destroy(), Disposable, findLibraryName(), NoHandle, UniffiCallbackInterfaceClone (+20 more)

### Community 55 - "UniffiRustCallStatus"
Cohesion: 0.08
Nodes (30): ByValue, UniffiForeignFutureDroppedCallbackStruct, UniffiByValue, UniffiForeignFutureResultF32, UniffiByValue, UniffiForeignFutureResultF64, UniffiByValue, UniffiForeignFutureResultI16 (+22 more)

### Community 56 - "Core"
Cohesion: 0.17
Nodes (4): clean_name(), Core, open_chat(), from_hex()

### Community 57 - "ShareServer"
Cohesion: 0.29
Nodes (3): GuestRoom, ShareServer, Request

### Community 58 - ".session"
Cohesion: 0.19
Nodes (5): quietly(), LanRadio, wifi(), NetworkCallback, Phase 6A calls

### Community 59 - "MainActivity"
Cohesion: 0.08
Nodes (6): MainActivity, animated(), NexusTheme, Dark, Light, Palette

### Community 60 - "StorageKey.kt"
Cohesion: 0.15
Nodes (4): createWrappingKey(), openCore(), storageKey(), wrappingKey()

### Community 62 - "Calls"
Cohesion: 0.08
Nodes (7): CallMedia, Calls, MediaBridge, Outside, CallMessage, CallPath, FakeMedia

### Community 64 - "Core"
Cohesion: 0.16
Nodes (7): Core, flush(), fits_request(), lock(), parse_content(), recipient(), Result

### Community 66 - "AwareRadio.kt"
Cohesion: 0.11
Nodes (4): AwareRadio, AttachCallback, DiscoverySessionCallback, DiscoverySessionCallback

### Community 68 - "shard/mod.rs"
Cohesion: 0.20
Nodes (17): Hash, sha256(), any_two_shards_can_be_lost(), corrupt_shards_count_as_missing(), empty_payload_and_mixed_manifests_are_refused(), PARITY_SHARDS, reconstruct(), Result (+9 more)

### Community 76 - "friends.rs"
Cohesion: 0.15
Nodes (11): FriendRequest, Declined, Received, Sent, MAX_MET, MAX_REQUEST_MESSAGES, MAX_REQUEST_TEXT, MAX_REQUESTS (+3 more)

### Community 80 - "Id"
Cohesion: 0.13
Nodes (9): FileInfo, part_row(), PrivateDb, Delivery, Delivered, Failed, Queued, Sent (+1 more)

### Community 99 - "Gateway.kt"
Cohesion: 0.07
Nodes (10): attempt(), markRead(), openFile(), removeFile(), send(), sendFile(), sendVoice(), connectTarget() (+2 more)

### Community 102 - "VoicePlayer"
Cohesion: 0.17
Nodes (4): VoiceNote, VoicePlayer, Bytes, VoiceRecorder

### Community 103 - "Link"
Cohesion: 0.17
Nodes (8): beacon_frame(), InFlight, Link, Phase, Broken, Handshake, Open, State

### Community 104 - "ffi/files.rs"
Cohesion: 0.10
Nodes (15): FILE_PRIORITY, clean_name(), Core, malformed_parts_are_refused(), MAX_FILE, MAX_FILE_NAME, MAX_VOICE, message() (+7 more)

### Community 105 - "CommunityDoc"
Cohesion: 0.23
Nodes (3): Signature, CommunityDoc, GatewayBeacon

### Community 106 - "ConversationScreen.kt"
Cohesion: 0.10
Nodes (19): Chat, Message, Route, Direct, Queued, Relayed, Bubble(), CallButton() (+11 more)

### Community 107 - "kotlin"
Cohesion: 0.08
Nodes (13): `addContact`(), callWithHandle(), `chats`(), CoreInterface, `fileContent`(), `markRead`(), `openLink`(), `sendMessage`() (+5 more)

### Community 108 - "only_message"
Cohesion: 0.25
Nodes (24): beacons_spread_and_count_hops(), befriend(), broken_or_hostile_links_die(), call_signals_cross_between_contacts_on_wifi_only(), connect(), conservation_pauses_files_but_not_messages(), conservation_still_sends_and_relays(), file() (+16 more)

### Community 109 - "UniffiLib"
Cohesion: 0.04
Nodes (6): RustBuffer, ByReference, ByValue, uniffiEnsureInitialized(), UniffiLib, UniffiRustFutureContinuationCallback

### Community 115 - "ShareScreen.kt"
Cohesion: 0.08
Nodes (4): GuestMessage, Access(), GuestBubble(), ShareScreen()

### Community 116 - "CallSignal"
Cohesion: 0.15
Nodes (12): CallSignal, Answer, Camera, Hangup, IceCandidate, Offer, HangupReason, Busy (+4 more)

### Community 121 - "Mesh.kt"
Cohesion: 0.10
Nodes (9): Radio, Ble, Lan, WifiAware, WifiDirect, Mesh, Entry, Pipe (+1 more)

### Community 122 - "FileState"
Cohesion: 0.15
Nodes (11): FILE_PART, FILE_WAIT_MS, FileState, Expired, NoRoom, Ready, Receiving, Removed (+3 more)

### Community 126 - "device/mod.rs"
Cohesion: 0.09
Nodes (17): caps_follow_tier_and_shrink_with_free_storage(), DeviceLimits, DeviceProfile, DeviceTier, High, Low, Mid, LOW_BATTERY_PCT (+9 more)

### Community 129 - "uniffiRustCall"
Cohesion: 0.22
Nodes (4): `contactCode`(), UniffiCleanAction, uniffiCloneHandle(), uniffiRustCall()

### Community 130 - "AwareRadio.kt"
Cohesion: 0.08
Nodes (5): acceptCancellable(), NetworkCallback, host(), json(), quoted()

### Community 131 - "CoreTest.kt"
Cohesion: 0.07
Nodes (9): MediaState, Connected, Interrupted, DeviceReadings, SocketPipe, CoreTest, Phone, send() (+1 more)

### Community 132 - "Outcome"
Cohesion: 0.22
Nodes (8): flood_of_relayed_messages_never_blocks_ours(), Outcome, Delivered, FileDone, FilesPaused, Refused, Relayed, relayed_files_never_push_out_messages()

### Community 135 - "CallPhase"
Cohesion: 0.29
Nodes (7): CallPhase, Calling, Connected, Connecting, Ended, Reconnecting, Ringing

### Community 136 - "BleRadio"
Cohesion: 0.27
Nodes (3): newToken(), BleRadio, Seen

### Community 137 - "Step"
Cohesion: 0.29
Nodes (7): Step, Connected, Mtu, Services, Signal, Subscribed, Written

### Community 138 - "Received"
Cohesion: 0.50
Nodes (4): Received, File, NoRoom, Saved

### Community 140 - "Roadmap"
Cohesion: 0.15
Nodes (11): Built: internet gateway, Optional later: webhook bridge, Phase 6B, built: browser chat over a local hotspot, Phase 6B, built: SMS fallback, Phase 6D, optional: mailbox over the BitTorrent DHT (BEP 44), Roadmap, Build, Features (+3 more)

### Community 142 - ".handle_frame"
Cohesion: 0.20
Nodes (10): a_gateway_serves_friends_and_only_while_it_is_on(), LinkUpdate, tunnel(), TunnelFrame, TunnelKind, Ack, Close, Data (+2 more)

## Knowledge Gaps
- **137 isolated node(s):** `Off`, `Starting`, `Denied`, `Off`, `On` (+132 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 761 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **103 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `ConversationScreen()` connect `ConversationScreen.kt` to `CallScreen.kt`, `MeshScreen.kt`, `AwareRadio.kt`, `NexusApp.kt`, `VoicePlayer`, `PhoneInvite.kt`, `LanRadio.kt`, `.get`?**
  _High betweenness centrality (0.147) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `PeerId` (e.g. with `.receive_part()` and `message()`) actually correct?**
  _`PeerId` has 2 INFERRED edges - model-reasoned connections that need verification._
- **What connects `Off`, `Starting`, `Denied` to the rest of the system?**
  _137 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `CallScreen.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.05725490196078432 - nodes in this community are weakly interconnected._
- **Why does `Core` connect `nexus_core.kt` to `Gateway.kt`, `CoreTest.kt`, `kotlin`, `MediaTest.kt`, `StorageKey.kt`?**
  _High betweenness centrality (0.087) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `PrivateDb` (e.g. with `.file_record()` and `.receive_part()`) actually correct?**
  _`PrivateDb` has 2 INFERRED edges - model-reasoned connections that need verification._
- **Should `db/mod.rs` be split into smaller, more focused modules?**
  _Cohesion score 0.08205128205128205 - nodes in this community are weakly interconnected._