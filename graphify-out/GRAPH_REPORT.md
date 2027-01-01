# Graph Report - nexus  (2027-01-01)

## Corpus Check
- 81 files · ~81,441 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 45 file(s) not represented in the graph (top: .xml 35, (none) 4, .properties 2)
- WARNING: 45 of 128 files seen (35%) have no supported extractor and are missing from this graph entirely. It may look complete while representing only part of the codebase.

## Summary
- 2383 nodes · 5707 edges · 185 communities (67 shown, 118 thin omitted)
- Extraction: 97% EXTRACTED · 3% INFERRED · 0% AMBIGUOUS · INFERRED: 150 edges (avg confidence: 0.8)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `252374f7`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- CallScreen.kt
- ChatsScreen.kt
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
- CoreRepository
- Gateway
- Result
- SharedDb
- NexusApplication.kt
- phase1_db.rs
- CallEffects.kt
- Files.kt
- BleRadio.kt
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
- MainActivity.kt
- nexus_core.kt
- UniffiRustCallStatus
- Core
- ShareServer
- NsdServiceInfo
- Theme.kt
- StorageKey.kt
- Calls
- Core
- PeerHandle
- shard/mod.rs
- WebRtcMedia.kt
- DirectRadio.kt
- CoreRepository
- Client
- friends.rs
- Id
- ViewModels.kt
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
- MeshScreen.kt
- CallSignal
- ForeignBytes
- Mesh.kt
- FileState
- MeshService
- device/mod.rs
- .run
- AwareRadio.kt
- CoreTest.kt
- Outcome
- SdpObserver
- CallPhase
- BleRadio
- Step
- ShareServer.kt
- Roadmap
- CameraSwitchHandler
- .handle_frame
- MediaTest
- CallService
- MediaBridge
- MainActivity
- Calls.kt
- UniffiCleaner
- FakeMedia
- AwareRadio
- Delivery
- FfiConverterUShort
- VoiceRecorder
- Route

## God Nodes (most connected - your core abstractions)
1. `UniffiLib` - 97 edges
2. `Result` - 82 edges
3. `PeerId` - 73 edges
4. `PrivateDb` - 65 edges
5. `RustBuffer` - 56 edges
6. `SharedDb` - 49 edges
7. `Id` - 45 edges
8. `IntegrityCheckingUniffiLib` - 41 edges
9. `uniffiCheckApiChecksums()` - 36 edges
10. `Calls` - 36 edges

## Surprising Connections (you probably didn't know these)
- `Phase 6A calls` --references--> `LanRadio`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/mesh/LanRadio.kt
- `Phase 6A calls` --references--> `MediaBridge`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/calls/MediaBridge.kt
- `NexusApp()` --calls--> `Notice()`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/ui/NexusApp.kt → android/app/src/main/kotlin/org/nexus/app/ui/Components.kt
- `AddContactDialog()` --calls--> `contactCodeIn()`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/ui/chats/AddContactDialog.kt → android/app/src/main/kotlin/org/nexus/app/ui/chats/PhoneInvite.kt
- `ChatsScreen()` --calls--> `AddContactDialog()`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/ui/chats/ChatsScreen.kt → android/app/src/main/kotlin/org/nexus/app/ui/chats/AddContactDialog.kt

## Import Cycles
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/friends.rs -> nexus-core/src/ffi.rs`
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi.rs`
- 2-file cycle: `nexus-core/src/db/mod.rs -> nexus-core/src/db/signed.rs -> nexus-core/src/db/mod.rs`
- 3-file cycle: `nexus-core/src/db/files.rs -> nexus-core/src/shard/mod.rs -> nexus-core/src/db/mod.rs -> nexus-core/src/db/files.rs`

## Communities (185 total, 118 thin omitted)

### Community 0 - "CallScreen.kt"
Cohesion: 0.05
Nodes (3): MicButton(), QrCode(), qrSquares()

### Community 1 - "ChatsScreen.kt"
Cohesion: 0.12
Nodes (22): Chat, CommunityAiScreen(), ChatRow(), ChatsScreen(), preview(), RequestRow(), Avatar(), Composer() (+14 more)

### Community 2 - "db/mod.rs"
Cohesion: 0.11
Nodes (21): apply_limits(), every_connection_gets_the_required_pragmas(), text_enum!, MAX_BEACON_LIFETIME_MS, migrate(), newer_schema_is_refused(), open(), phase_1_databases_upgrade_without_losing_rows() (+13 more)

### Community 3 - "NexusApp.kt"
Cohesion: 0.07
Nodes (12): DeviceViewModel, contactCodeIn(), NexusApp(), Tab, Ai, Chats, Mesh, Settings (+4 more)

### Community 4 - "DbError"
Cohesion: 0.05
Nodes (45): CryptoError, BadRecipientKey, Decrypt, Encrypt, HandshakeIncomplete, InvalidSignature, MalformedEnvelope, MalformedHandshake (+37 more)

### Community 5 - "CLAUDE.md"
Cohesion: 0.40
Nodes (4): Current Build Order (STRICT), graphify, Non-Negotiable Architecture Constraints, Rules (Ponytail Lite)

### Community 9 - "ShareScreen.kt"
Cohesion: 0.05
Nodes (3): decodeQr(), readQr(), ScanScreen()

### Community 10 - "crypto/mod.rs"
Cohesion: 0.06
Nodes (36): claiming_someone_elses_identity_fails(), connect(), each_session_has_its_own_keys(), envelope_is_unreadable_to_anyone_but_the_recipient(), envelope_key(), ENVELOPE_OVERHEAD, envelope_round_trips_and_names_its_sender(), envelope_statement() (+28 more)

### Community 11 - "PeerId"
Cohesion: 0.11
Nodes (24): AGING_UNIT_MS, B, BETA, C, close(), encounters_follow_equation_1(), forwarding_weighs_battery_signal_and_buffer(), GAMMA (+16 more)

### Community 12 - "phase2.rs"
Cohesion: 0.12
Nodes (22): review_quarantine(), beacons_are_verified_and_expire(), conservation_leaves_docs_pending(), coordinator_gives_trusted_peers_the_larger_allowance(), coordinator_promotes_only_validly_signed_docs(), db_path(), doc(), doc_of() (+14 more)

### Community 13 - "to_hex"
Cohesion: 0.40
Nodes (4): one_scan_is_enough_and_messages_wait_as_a_request(), strangers(), strangers_become_friends_only_if_both_want_it(), to_hex()

### Community 14 - "Phase 1 audit (2026-12-31)"
Cohesion: 0.11
Nodes (17): Considered and rejected, Crates and platform, Encryption at rest for `private.db`, Helpers, LKQ split by plane, Open, Phase 1 audit (2026-12-31), Phase 2 hardening (+9 more)

### Community 16 - "PhoneInvite.kt"
Cohesion: 0.09
Nodes (12): MyCodeSheet(), Choice(), composeSms(), invitation(), inviteLink(), inviteWithQr(), openWhatsApp(), PhoneContact (+4 more)

### Community 17 - "LocalSharing.kt"
Cohesion: 0.09
Nodes (19): sameNetwork(), credentials(), escaped(), Hotspot, Failed, Off, On, Starting (+11 more)

### Community 19 - "CoreRepository"
Cohesion: 0.09
Nodes (22): Answer, Contact, Gateway, MeshState, Neighbour, Radio, Ble, Lan (+14 more)

### Community 21 - "Gateway"
Cohesion: 0.11
Nodes (8): connectTarget(), Gateway, Budget, Key, Stream, parseTarget(), readHead(), SharingState

### Community 22 - "Result"
Cohesion: 0.09
Nodes (9): PeerId, SealedIdentity, Candidate, Conversation, Message, Peer, PrivateDb, Route (+1 more)

### Community 23 - "SharedDb"
Cohesion: 0.11
Nodes (15): Envelope, counters_always_equal_the_real_sums(), NotPending, lkq_item(), LkqItem, LkqKind, EmbeddingSync, IntelDoc (+7 more)

### Community 25 - "phase1_db.rs"
Cohesion: 0.22
Nodes (19): byte_caps_are_enforced(), CONVERSATION, crash_child(), databases_are_isolated(), envelope(), foreign_keys_are_enforced(), fresh_dir(), late_acknowledgement_cannot_delete_a_newer_item() (+11 more)

### Community 27 - "Files.kt"
Cohesion: 0.20
Nodes (6): compressPhoto(), decodeOnAndroid8(), openFile(), photoSize(), readAttachment(), readFile()

### Community 28 - "BleRadio.kt"
Cohesion: 0.11
Nodes (3): Server, ServerPipe, usable()

### Community 30 - "Call"
Cohesion: 0.18
Nodes (11): Call, CallActions, CallScreen(), Controls(), IncomingControls(), Labelled(), Preview(), Round() (+3 more)

### Community 44 - "Android.kt"
Cohesion: 0.12
Nodes (7): deviceReadings(), BroadcastReceiver, read(), bluetoothOn(), broadcasts(), BroadcastReceiver, wifiOn()

### Community 45 - "IntegrityCheckingUniffiLib"
Cohesion: 0.10
Nodes (3): IntegrityCheckingUniffiLib, uniffiCheckApiChecksums(), uniffiCheckContractApiVersion()

### Community 46 - "ByteBuffer"
Cohesion: 0.06
Nodes (9): FfiConverter, FfiConverterBoolean, FfiConverterDouble, FfiConverterLong, FfiConverterShort, FfiConverterString, FfiConverterUByte, FfiConverterUInt (+1 more)

### Community 48 - "ffi.rs"
Cohesion: 0.09
Nodes (25): DeviceLimits, bad_input_is_refused(), ChatRecord, CONTACT_PREFIX, data_survives_reopening_and_needs_the_right_key(), DAY, device_limits(), dir() (+17 more)

### Community 49 - "link.rs"
Cohesion: 0.05
Nodes (35): ACK, ACK_TIMEOUT_MS, announced_limit_really_fits(), BEACON, CALL_ANSWER, CALL_CAMERA, CALL_CANDIDATE, CALL_HANGUP (+27 more)

### Community 50 - "LanRadio.kt"
Cohesion: 0.14
Nodes (3): Internet, isPublic(), covers()

### Community 51 - "uniffiRustCall"
Cohesion: 0.18
Nodes (5): FfiConverterByteArray, FfiConverterRustBuffer, InternalException, UniffiHandleMap, UniffiRustCallStatusBuffer

### Community 54 - "nexus_core.kt"
Cohesion: 0.05
Nodes (24): close(), destroy(), Disposable, findLibraryName(), NoHandle, UniffiCallbackInterfaceClone, UniffiCallbackInterfaceFree, UniffiForeignFutureCompleteF32 (+16 more)

### Community 55 - "UniffiRustCallStatus"
Cohesion: 0.08
Nodes (32): ByValue, UniffiForeignFutureDroppedCallbackStruct, UniffiByValue, UniffiForeignFutureResultF32, UniffiByValue, UniffiForeignFutureResultF64, UniffiByValue, UniffiForeignFutureResultI16 (+24 more)

### Community 56 - "Core"
Cohesion: 0.17
Nodes (3): clean_name(), Core, from_hex()

### Community 58 - "NsdServiceInfo"
Cohesion: 0.11
Nodes (6): LanRadio, ResolveListener, DiscoveryListener, RegistrationListener, wifi(), NetworkCallback

### Community 60 - "StorageKey.kt"
Cohesion: 0.13
Nodes (5): Core, createWrappingKey(), openCore(), storageKey(), wrappingKey()

### Community 64 - "Core"
Cohesion: 0.16
Nodes (7): Core, flush(), fits_request(), lock(), parse_content(), recipient(), Result

### Community 68 - "shard/mod.rs"
Cohesion: 0.20
Nodes (17): Hash, sha256(), any_two_shards_can_be_lost(), corrupt_shards_count_as_missing(), empty_payload_and_mixed_manifests_are_refused(), PARITY_SHARDS, reconstruct(), Result (+9 more)

### Community 70 - "DirectRadio.kt"
Cohesion: 0.16
Nodes (3): attempt(), DirectRadio, Group

### Community 75 - "Client"
Cohesion: 0.22
Nodes (3): Client, check(), quietly()

### Community 76 - "friends.rs"
Cohesion: 0.15
Nodes (11): FriendRequest, Declined, Received, Sent, MAX_MET, MAX_REQUEST_MESSAGES, MAX_REQUEST_TEXT, MAX_REQUESTS (+3 more)

### Community 80 - "Id"
Cohesion: 0.12
Nodes (4): FileInfo, part_row(), PrivateDb, Id

### Community 99 - "ViewModels.kt"
Cohesion: 0.19
Nodes (7): attempt(), markRead(), openFile(), removeFile(), send(), sendFile(), sendVoice()

### Community 102 - "VoicePlayer"
Cohesion: 0.24
Nodes (3): VoiceNote, VoicePlayer, Bytes

### Community 103 - "Link"
Cohesion: 0.17
Nodes (8): beacon_frame(), InFlight, Link, Phase, Broken, Handshake, Open, State

### Community 104 - "ffi/files.rs"
Cohesion: 0.13
Nodes (10): Core, malformed_parts_are_refused(), message(), Part, Part<'a>, voice_ms(), Received, File (+2 more)

### Community 105 - "CommunityDoc"
Cohesion: 0.21
Nodes (4): Signature, QuarantineItem, CommunityDoc, GatewayBeacon

### Community 106 - "ConversationScreen.kt"
Cohesion: 0.10
Nodes (16): Message, askForBluetooth(), askForWifi(), granted(), Bubble(), CallButton(), ConversationScreen(), DeliveryTick() (+8 more)

### Community 107 - "kotlin"
Cohesion: 0.10
Nodes (14): `addContact`(), callWithHandle(), `chats`(), `contactCode`(), CoreInterface, `fileContent`(), `markRead`(), `openLink`() (+6 more)

### Community 108 - "only_message"
Cohesion: 0.25
Nodes (24): beacons_spread_and_count_hops(), befriend(), broken_or_hostile_links_die(), call_signals_cross_between_contacts_on_wifi_only(), connect(), conservation_pauses_files_but_not_messages(), conservation_still_sends_and_relays(), file() (+16 more)

### Community 109 - "UniffiLib"
Cohesion: 0.04
Nodes (6): RustBuffer, ByReference, ByValue, uniffiEnsureInitialized(), UniffiLib, UniffiRustFutureContinuationCallback

### Community 115 - "MeshScreen.kt"
Cohesion: 0.11
Nodes (12): Device, DeviceBadge(), Fact(), Pill(), ScreenTitle(), Discoverable(), GatewaySection(), MeshScreen() (+4 more)

### Community 116 - "CallSignal"
Cohesion: 0.15
Nodes (12): CallSignal, Answer, Camera, Hangup, IceCandidate, Offer, HangupReason, Busy (+4 more)

### Community 121 - "Mesh.kt"
Cohesion: 0.15
Nodes (6): CallMessage, CallPath, Mesh, Entry, Pipe, TunnelMessage

### Community 122 - "FileState"
Cohesion: 0.09
Nodes (20): FILE_PART, FILE_WAIT_MS, FileState, Expired, NoRoom, Ready, Receiving, Removed (+12 more)

### Community 126 - "device/mod.rs"
Cohesion: 0.09
Nodes (14): caps_follow_tier_and_shrink_with_free_storage(), DeviceProfile, DeviceTier, High, Low, Mid, LOW_BATTERY_PCT, MB (+6 more)

### Community 130 - "AwareRadio.kt"
Cohesion: 0.12
Nodes (3): acceptCancellable(), NetworkCallback, host()

### Community 131 - "CoreTest.kt"
Cohesion: 0.07
Nodes (5): DeviceReadings, SocketPipe, CoreTest, Phone, stop()

### Community 132 - "Outcome"
Cohesion: 0.22
Nodes (8): flood_of_relayed_messages_never_blocks_ours(), Outcome, Delivered, FileDone, FilesPaused, Refused, Relayed, relayed_files_never_push_out_messages()

### Community 135 - "CallPhase"
Cohesion: 0.29
Nodes (7): CallPhase, Calling, Connected, Connecting, Ended, Reconnecting, Ringing

### Community 136 - "BleRadio"
Cohesion: 0.14
Nodes (5): newToken(), BleRadio, AdvertiseCallback, ScanCallback, Seen

### Community 137 - "Step"
Cohesion: 0.29
Nodes (7): Step, Connected, Mtu, Services, Signal, Subscribed, Written

### Community 138 - "ShareServer.kt"
Cohesion: 0.18
Nodes (4): GuestMessage, GuestRoom, json(), quoted()

### Community 140 - "Roadmap"
Cohesion: 0.15
Nodes (11): Built: internet gateway, Optional later: webhook bridge, Phase 6B, built: browser chat over a local hotspot, Phase 6B, built: SMS fallback, Phase 6D, optional: mailbox over the BitTorrent DHT (BEP 44), Roadmap, Build, Features (+3 more)

### Community 142 - ".handle_frame"
Cohesion: 0.20
Nodes (10): a_gateway_serves_friends_and_only_while_it_is_on(), LinkUpdate, tunnel(), TunnelFrame, TunnelKind, Ack, Close, Data (+2 more)

### Community 157 - "Calls.kt"
Cohesion: 0.20
Nodes (3): MediaState, Connected, Interrupted

### Community 171 - "UniffiCleaner"
Cohesion: 0.27
Nodes (5): create(), UniffiCleaner, Cleanable, UniffiJnaCleanable, UniffiJnaCleaner

### Community 175 - "Delivery"
Cohesion: 0.29
Nodes (5): Delivery, Delivered, Failed, Queued, Sent

### Community 179 - "Route"
Cohesion: 0.50
Nodes (4): Route, Direct, Queued, Relayed

## Knowledge Gaps
- **137 isolated node(s):** `Chats`, `Mesh`, `Ai`, `Settings`, `BadKeyLength` (+132 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 766 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **118 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Core` connect `StorageKey.kt` to `MediaTest.kt`, `kotlin`, `CoreTest.kt`, `nexus_core.kt`?**
  _High betweenness centrality (0.086) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `PeerId` (e.g. with `.receive_part()` and `message()`) actually correct?**
  _`PeerId` has 2 INFERRED edges - model-reasoned connections that need verification._
- **What connects `Chats`, `Mesh`, `Ai` to the rest of the system?**
  _137 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `CallScreen.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.052597402597402594 - nodes in this community are weakly interconnected._
- **Why does `ConversationScreen()` connect `ConversationScreen.kt` to `CallScreen.kt`, `ChatsScreen.kt`, `NexusApp.kt`, `VoicePlayer`, `Android.kt`, `AwareRadio`, `PhoneInvite.kt`, `VoiceRecorder`, `uniffiRustCall`?**
  _High betweenness centrality (0.055) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `PrivateDb` (e.g. with `.file_record()` and `.receive_part()`) actually correct?**
  _`PrivateDb` has 2 INFERRED edges - model-reasoned connections that need verification._
- **Should `ChatsScreen.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.11861861861861862 - nodes in this community are weakly interconnected._