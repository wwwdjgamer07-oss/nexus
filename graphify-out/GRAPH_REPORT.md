# Graph Report - nexus  (2027-01-01)

## Corpus Check
- 71 files · ~66,313 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 40 file(s) not represented in the graph (top: .xml 32, (none) 2, .properties 2)
- WARNING: 40 of 112 files seen (36%) have no supported extractor and are missing from this graph entirely. It may look complete while representing only part of the codebase.

## Summary
- 2071 nodes · 4785 edges · 156 communities (58 shown, 98 thin omitted)
- Extraction: 97% EXTRACTED · 3% INFERRED · 0% AMBIGUOUS · INFERRED: 121 edges (avg confidence: 0.77)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `8b749b9e`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- ChatsScreen.kt
- phase1_db.rs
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
- CommunityDoc
- Phase 1 audit (2026-12-31)
- Components.kt
- CallScreen.kt
- ChatsScreen.kt
- CoreRepository
- Theme.kt
- Result
- SharedDb
- DeviceReader.kt
- Radio
- Files.kt
- Server
- device/mod.rs
- Android.kt
- CargoNdkBuild
- IntegrityCheckingUniffiLib
- ByteBuffer
- ffi.rs
- link.rs
- CallService
- uniffiRustCall
- .get
- Mesh.kt
- nexus_core.kt
- UniffiRustCallStatus
- ShareServer.kt
- NsdServiceInfo
- MainActivity
- DiscoveryListener
- Received
- Calls
- .session
- ViewModels.kt
- AwareRadio.kt
- WebRtcMedia.kt
- BleRadio
- Client
- Id
- AwareRadio
- Link
- ffi/files.rs
- MainActivity.kt
- ConversationScreen.kt
- kotlin
- only_message
- UniffiLib
- DeviceProfile
- WebRtcMedia
- Observer
- StorageKey.kt
- CallSignal
- ForeignBytes
- Delivery
- FfiConverterUInt
- Step
- PowerMode
- DirectRadio
- FakeMedia
- Outcome
- SdpObserver
- MeshService
- .attach
- .advertise
- NetworkCallback
- Roadmap
- CameraSwitchHandler
- LocalSharing.kt
- MeshService.kt

## God Nodes (most connected - your core abstractions)
1. `UniffiLib` - 86 edges
2. `Result` - 73 edges
3. `PeerId` - 61 edges
4. `PrivateDb` - 51 edges
5. `RustBuffer` - 48 edges
6. `SharedDb` - 48 edges
7. `Id` - 41 edges
8. `Calls` - 36 edges
9. `WebRtcMedia` - 32 edges
10. `IntegrityCheckingUniffiLib` - 30 edges

## Surprising Connections (you probably didn't know these)
- `Phase 6A calls` --references--> `LanRadio`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/mesh/LanRadio.kt
- `Phase 6A calls` --references--> `MediaBridge`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/calls/MediaBridge.kt
- `ChatRow()` --calls--> `DeliveryTick()`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/ui/chats/ChatsScreen.kt → android/app/src/main/kotlin/org/nexus/app/ui/chats/ConversationScreen.kt
- `send()` --calls--> `check()`  [INFERRED]
  android/app/src/test/kotlin/org/nexus/app/CoreTest.kt → android/app/src/main/kotlin/org/nexus/app/mesh/BleRadio.kt
- `message()` --references--> `Id`  [INFERRED]
  nexus-core/src/ffi/files.rs → nexus-core/src/db/mod.rs

## Import Cycles
- 2-file cycle: `nexus-core/src/db/mod.rs -> nexus-core/src/db/signed.rs -> nexus-core/src/db/mod.rs`
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi.rs`
- 3-file cycle: `nexus-core/src/db/files.rs -> nexus-core/src/shard/mod.rs -> nexus-core/src/db/mod.rs -> nexus-core/src/db/files.rs`

## Communities (156 total, 98 thin omitted)

### Community 0 - "ChatsScreen.kt"
Cohesion: 0.09
Nodes (4): Fact(), Peer(), signalLabel(), SettingsScreen()

### Community 1 - "phase1_db.rs"
Cohesion: 0.20
Nodes (19): byte_caps_are_enforced(), CONVERSATION, crash_child(), databases_are_isolated(), envelope(), foreign_keys_are_enforced(), fresh_dir(), late_acknowledgement_cannot_delete_a_newer_item() (+11 more)

### Community 2 - "db/mod.rs"
Cohesion: 0.08
Nodes (23): every_connection_gets_the_required_pragmas(), FILE_PRIORITY, lkq_item(), LkqItem, LkqKind, EmbeddingSync, IntelDoc, UserMessage (+15 more)

### Community 3 - "NexusApp.kt"
Cohesion: 0.07
Nodes (13): DeviceViewModel, MeshViewModel, MeshSwitch, Denied, Off, On, NexusApp(), Tab (+5 more)

### Community 4 - "DbError"
Cohesion: 0.05
Nodes (42): CryptoError, BadRecipientKey, Decrypt, Encrypt, HandshakeIncomplete, InvalidSignature, MalformedEnvelope, MalformedHandshake (+34 more)

### Community 5 - "CLAUDE.md"
Cohesion: 0.40
Nodes (4): Current Build Order (STRICT), graphify, Non-Negotiable Architecture Constraints, Rules (Ponytail Lite)

### Community 9 - "ShareScreen.kt"
Cohesion: 0.11
Nodes (5): Section(), Access(), GuestBubble(), QrCode(), ShareScreen()

### Community 10 - "crypto/mod.rs"
Cohesion: 0.05
Nodes (38): claiming_someone_elses_identity_fails(), connect(), each_session_has_its_own_keys(), Envelope, envelope_is_unreadable_to_anyone_but_the_recipient(), envelope_key(), ENVELOPE_OVERHEAD, envelope_round_trips_and_names_its_sender() (+30 more)

### Community 11 - "PeerId"
Cohesion: 0.11
Nodes (23): AGING_UNIT_MS, B, BETA, C, close(), encounters_follow_equation_1(), forwarding_weighs_battery_signal_and_buffer(), GAMMA (+15 more)

### Community 12 - "phase2.rs"
Cohesion: 0.12
Nodes (23): review_quarantine(), ReviewReport, beacons_are_verified_and_expire(), conservation_leaves_docs_pending(), coordinator_gives_trusted_peers_the_larger_allowance(), coordinator_promotes_only_validly_signed_docs(), db_path(), doc() (+15 more)

### Community 14 - "Phase 1 audit (2026-12-31)"
Cohesion: 0.09
Nodes (19): MediaBridge, Outside, Considered and rejected, Crates and platform, Encryption at rest for `private.db`, Helpers, LKQ split by plane, Open (+11 more)

### Community 16 - "Components.kt"
Cohesion: 0.14
Nodes (19): Device, Route, Direct, Queued, Relayed, CommunityAiScreen(), ChatsScreen(), Avatar() (+11 more)

### Community 17 - "CallScreen.kt"
Cohesion: 0.09
Nodes (11): Call, CallActions, CallScreen(), Controls(), IncomingControls(), Labelled(), Preview(), Round() (+3 more)

### Community 18 - "ChatsScreen.kt"
Cohesion: 0.09
Nodes (3): ChatRow(), preview(), timeLabel()

### Community 19 - "CoreRepository"
Cohesion: 0.10
Nodes (9): CoreRepository, Answer, Repo, Private, Shared, AiState, attempt(), ChatsViewModel (+1 more)

### Community 21 - "Theme.kt"
Cohesion: 0.14
Nodes (5): animated(), NexusTheme, Dark, Light, Palette

### Community 22 - "Result"
Cohesion: 0.16
Nodes (5): Message, Peer, private_text_is_unreadable_on_disk_and_bound_to_its_row(), PrivateDb, Route

### Community 23 - "SharedDb"
Cohesion: 0.13
Nodes (12): PeerId, Candidate, Conversation, counters_always_equal_the_real_sums(), NotPending, QuarantineItem, require_intelligence(), Result (+4 more)

### Community 24 - "DeviceReader.kt"
Cohesion: 0.18
Nodes (3): deviceReadings(), BroadcastReceiver, read()

### Community 25 - "Radio"
Cohesion: 0.11
Nodes (20): Chat, Contact, Gateway, MeshState, Message, Neighbour, Radio, Ble (+12 more)

### Community 28 - "Server"
Cohesion: 0.15
Nodes (4): Server, ServerPipe, quietly(), usable()

### Community 29 - "device/mod.rs"
Cohesion: 0.13
Nodes (9): caps_follow_tier_and_shrink_with_free_storage(), DeviceLimits, DeviceTier, High, Low, Mid, LOW_BATTERY_PCT, MB (+1 more)

### Community 30 - "Android.kt"
Cohesion: 0.23
Nodes (3): broadcasts(), BroadcastReceiver, granted()

### Community 45 - "IntegrityCheckingUniffiLib"
Cohesion: 0.13
Nodes (3): IntegrityCheckingUniffiLib, uniffiCheckApiChecksums(), uniffiCheckContractApiVersion()

### Community 46 - "ByteBuffer"
Cohesion: 0.05
Nodes (9): FfiConverter, FfiConverterBoolean, FfiConverterDouble, FfiConverterLong, FfiConverterShort, FfiConverterString, FfiConverterUByte, FfiConverterULong (+1 more)

### Community 48 - "ffi.rs"
Cohesion: 0.07
Nodes (33): PROOF, SharedCounts, bad_input_is_refused(), ChatRecord, CONTACT_PREFIX, Core, data_survives_reopening_and_needs_the_right_key(), DAY (+25 more)

### Community 49 - "link.rs"
Cohesion: 0.06
Nodes (30): ACK, ACK_TIMEOUT_MS, BEACON, CALL_ANSWER, CALL_CAMERA, CALL_CANDIDATE, CALL_HANGUP, CALL_OFFER (+22 more)

### Community 51 - "uniffiRustCall"
Cohesion: 0.16
Nodes (4): FfiConverterByteArray, FfiConverterRustBuffer, UniffiCleanAction, uniffiRustCall()

### Community 52 - ".get"
Cohesion: 0.17
Nodes (6): InternalException, uniffiHandleCallError(), UniffiHandleMap, UniffiNullRustCallStatusErrorHandler, UniffiRustCallStatusBuffer, UniffiRustCallStatusErrorHandler

### Community 53 - "Mesh.kt"
Cohesion: 0.09
Nodes (5): CallPath, Mesh, Entry, Pipe, SocketPipe

### Community 54 - "nexus_core.kt"
Cohesion: 0.05
Nodes (24): close(), create(), destroy(), Disposable, findLibraryName(), NoHandle, UniffiCallbackInterfaceClone, UniffiCallbackInterfaceFree (+16 more)

### Community 55 - "UniffiRustCallStatus"
Cohesion: 0.08
Nodes (30): ByValue, UniffiForeignFutureCompleteF64, UniffiForeignFutureDroppedCallbackStruct, UniffiByValue, UniffiForeignFutureResultF32, UniffiByValue, UniffiForeignFutureResultF64, UniffiByValue (+22 more)

### Community 57 - "ShareServer.kt"
Cohesion: 0.14
Nodes (6): GuestMessage, GuestRoom, json(), quoted(), ShareServer, Request

### Community 61 - "Received"
Cohesion: 0.50
Nodes (4): Received, File, NoRoom, Saved

### Community 62 - "Calls"
Cohesion: 0.15
Nodes (3): CallMedia, Calls, CallMessage

### Community 65 - "ViewModels.kt"
Cohesion: 0.12
Nodes (3): MediaState, Connected, Interrupted

### Community 66 - "AwareRadio.kt"
Cohesion: 0.07
Nodes (5): acceptCancellable(), host(), covers(), sameNetwork(), wifi()

### Community 70 - "BleRadio"
Cohesion: 0.19
Nodes (3): BleRadio, ScanCallback, Seen

### Community 80 - "Id"
Cohesion: 0.12
Nodes (4): FileInfo, part_row(), PrivateDb, Id

### Community 99 - "AwareRadio"
Cohesion: 0.13
Nodes (4): use(), AwareRadio, DiscoverySessionCallback, DiscoverySessionCallback

### Community 103 - "Link"
Cohesion: 0.15
Nodes (8): InFlight, Link, Phase, Broken, Handshake, Open, Reader, State

### Community 104 - "ffi/files.rs"
Cohesion: 0.07
Nodes (40): Hash, sha256(), FILE_PART, FILE_WAIT_MS, FileState, Expired, NoRoom, Ready (+32 more)

### Community 105 - "MainActivity.kt"
Cohesion: 0.08
Nodes (7): CallPhase, Calling, Connected, Connecting, Ended, Reconnecting, Ringing

### Community 106 - "ConversationScreen.kt"
Cohesion: 0.08
Nodes (8): AddContactDialog(), Bubble(), CallButton(), ConversationScreen(), DeliveryTick(), FileContent(), isStuck(), SmsDialog()

### Community 107 - "kotlin"
Cohesion: 0.09
Nodes (15): `addContact`(), callWithHandle(), `chats`(), CoreInterface, `fileContent`(), `markRead`(), `openLink`(), `sendMessage`() (+7 more)

### Community 108 - "only_message"
Cohesion: 0.25
Nodes (22): beacons_spread_and_count_hops(), befriend(), broken_or_hostile_links_die(), call_signals_cross_between_contacts_on_wifi_only(), connect(), conservation_pauses_files_but_not_messages(), conservation_still_sends_and_relays(), file() (+14 more)

### Community 109 - "UniffiLib"
Cohesion: 0.04
Nodes (7): `contactCode`(), RustBuffer, ByReference, ByValue, uniffiEnsureInitialized(), UniffiLib, UniffiRustFutureContinuationCallback

### Community 110 - "DeviceProfile"
Cohesion: 0.25
Nodes (5): apply_limits(), WalUnavailable, migrate(), open(), DeviceProfile

### Community 114 - "StorageKey.kt"
Cohesion: 0.05
Nodes (11): StorageKeyTest, Core, createWrappingKey(), openCore(), storageKey(), wrappingKey(), escaped(), wifiQr() (+3 more)

### Community 116 - "CallSignal"
Cohesion: 0.14
Nodes (13): CallSignal, Answer, Camera, Hangup, IceCandidate, Offer, HangupReason, Busy (+5 more)

### Community 122 - "Delivery"
Cohesion: 0.29
Nodes (5): Delivery, Delivered, Failed, Queued, Sent

### Community 126 - "Step"
Cohesion: 0.29
Nodes (7): Step, Connected, Mtu, Services, Signal, Subscribed, Written

### Community 129 - "PowerMode"
Cohesion: 0.29
Nodes (6): PowerMode, Balanced, Conservation, HighPerf, device_profile(), power_mode()

### Community 130 - "DirectRadio"
Cohesion: 0.36
Nodes (3): attempt(), DirectRadio, Group

### Community 131 - "FakeMedia"
Cohesion: 0.15
Nodes (3): DeviceReadings, FakeMedia, Phone

### Community 132 - "Outcome"
Cohesion: 0.22
Nodes (8): flood_of_relayed_messages_never_blocks_ours(), Outcome, Delivered, FileDone, FilesPaused, Refused, Relayed, relayed_files_never_push_out_messages()

### Community 140 - "Roadmap"
Cohesion: 0.33
Nodes (5): Optional later: gateway bridge, Phase 6B, built: browser chat over a local hotspot, Phase 6B, built: SMS fallback, Phase 6C, optional: mailbox over the BitTorrent DHT (BEP 44), Roadmap

### Community 152 - "LocalSharing.kt"
Cohesion: 0.12
Nodes (15): credentials(), Hotspot, Failed, Off, On, Starting, LocalAddress, localAddresses() (+7 more)

## Knowledge Gaps
- **128 isolated node(s):** `Sending`, `NoRoom`, `Receiving`, `Ready`, `Removed` (+123 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 692 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **98 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `ConversationScreen()` connect `ConversationScreen.kt` to `NexusApp.kt`, `Components.kt`, `.get`, `DeviceReader.kt`, `Radio`?**
  _High betweenness centrality (0.124) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `PeerId` (e.g. with `.receive_part()` and `message()`) actually correct?**
  _`PeerId` has 2 INFERRED edges - model-reasoned connections that need verification._
- **What connects `Sending`, `NoRoom`, `Receiving` to the rest of the system?**
  _128 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ChatsScreen.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.09247311827956989 - nodes in this community are weakly interconnected._
- **Why does `Core` connect `StorageKey.kt` to `ViewModels.kt`, `kotlin`, `nexus_core.kt`?**
  _High betweenness centrality (0.094) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `PrivateDb` (e.g. with `.file_record()` and `.receive_part()`) actually correct?**
  _`PrivateDb` has 2 INFERRED edges - model-reasoned connections that need verification._
- **Should `db/mod.rs` be split into smaller, more focused modules?**
  _Cohesion score 0.07807807807807808 - nodes in this community are weakly interconnected._