# Graph Report - nexus  (2027-01-01)

## Corpus Check
- 75 files · ~71,499 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 43 file(s) not represented in the graph (top: .xml 35, (none) 2, .properties 2)
- WARNING: 43 of 119 files seen (36%) have no supported extractor and are missing from this graph entirely. It may look complete while representing only part of the codebase.

## Summary
- 2199 nodes · 5198 edges · 158 communities (57 shown, 101 thin omitted)
- Extraction: 97% EXTRACTED · 3% INFERRED · 0% AMBIGUOUS · INFERRED: 139 edges (avg confidence: 0.79)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `19fa9e2e`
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
- ffi.rs
- Phase 1 audit (2026-12-31)
- PhoneInvite.kt
- ScanScreen.kt
- Components.kt
- CoreRepository
- Theme.kt
- Result
- SharedDb
- DeviceReader.kt
- DeviceProfile
- Files.kt
- Server
- device/mod.rs
- .receive_part
- CargoNdkBuild
- DiscoveryListener
- IntegrityCheckingUniffiLib
- ByteBuffer
- Core
- link.rs
- MeshService.kt
- uniffiRustCall
- .get
- Mesh.kt
- nexus_core.kt
- UniffiRustCallStatus
- .run
- ShareServer.kt
- NsdServiceInfo
- MainActivity
- StorageKey.kt
- .receive_part
- Calls
- shard/mod.rs
- .session
- AwareRadio.kt
- PeerId
- WebRtcMedia.kt
- DiscoveryListener
- Client
- Id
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
- Delivery
- UniffiCleaner
- DirectRadio.kt
- CoreTest.kt
- Outcome
- SdpObserver
- BleRadio
- SocketPipe
- Roadmap
- CameraSwitchHandler
- .handle_frame
- MediaTest
- VoiceRecorder
- LocalSharing.kt
- ShardError

## God Nodes (most connected - your core abstractions)
1. `UniffiLib` - 89 edges
2. `Result` - 73 edges
3. `PeerId` - 61 edges
4. `PrivateDb` - 51 edges
5. `RustBuffer` - 50 edges
6. `SharedDb` - 48 edges
7. `Id` - 41 edges
8. `Calls` - 36 edges
9. `IntegrityCheckingUniffiLib` - 33 edges
10. `WebRtcMedia` - 32 edges

## Surprising Connections (you probably didn't know these)
- `Phase 6A calls` --references--> `LanRadio`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/mesh/LanRadio.kt
- `Phase 6A calls` --references--> `MediaBridge`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/calls/MediaBridge.kt
- `NexusApp()` --calls--> `Notice()`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/ui/NexusApp.kt → android/app/src/main/kotlin/org/nexus/app/ui/Components.kt
- `ChatsScreen()` --calls--> `AddContactDialog()`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/ui/chats/ChatsScreen.kt → android/app/src/main/kotlin/org/nexus/app/ui/chats/AddContactDialog.kt
- `ChatsScreen()` --calls--> `MyCodeSheet()`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/ui/chats/ChatsScreen.kt → android/app/src/main/kotlin/org/nexus/app/ui/chats/AddContactDialog.kt

## Import Cycles
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi.rs`
- 2-file cycle: `nexus-core/src/db/mod.rs -> nexus-core/src/db/signed.rs -> nexus-core/src/db/mod.rs`
- 3-file cycle: `nexus-core/src/db/files.rs -> nexus-core/src/shard/mod.rs -> nexus-core/src/db/mod.rs -> nexus-core/src/db/files.rs`

## Communities (158 total, 101 thin omitted)

### Community 0 - "ChatsScreen.kt"
Cohesion: 0.05
Nodes (4): MicButton(), VoiceNote, Peer(), signalLabel()

### Community 1 - "phase1_db.rs"
Cohesion: 0.22
Nodes (19): byte_caps_are_enforced(), CONVERSATION, crash_child(), databases_are_isolated(), envelope(), foreign_keys_are_enforced(), fresh_dir(), late_acknowledgement_cannot_delete_a_newer_item() (+11 more)

### Community 2 - "db/mod.rs"
Cohesion: 0.09
Nodes (24): every_connection_gets_the_required_pragmas(), lkq_item(), LkqItem, LkqKind, EmbeddingSync, IntelDoc, UserMessage, text_enum! (+16 more)

### Community 3 - "NexusApp.kt"
Cohesion: 0.05
Nodes (14): DeviceViewModel, MeshViewModel, granted(), ContactDraft, NexusApp(), Tab, Ai, Chats (+6 more)

### Community 4 - "DbError"
Cohesion: 0.05
Nodes (43): CryptoError, BadRecipientKey, Decrypt, Encrypt, HandshakeIncomplete, InvalidSignature, MalformedEnvelope, MalformedHandshake (+35 more)

### Community 5 - "CLAUDE.md"
Cohesion: 0.40
Nodes (4): Current Build Order (STRICT), graphify, Non-Negotiable Architecture Constraints, Rules (Ponytail Lite)

### Community 9 - "ShareScreen.kt"
Cohesion: 0.08
Nodes (6): GuestMessage, QrCode(), qrSquares(), Access(), GuestBubble(), ShareScreen()

### Community 10 - "crypto/mod.rs"
Cohesion: 0.05
Nodes (40): claiming_someone_elses_identity_fails(), connect(), each_session_has_its_own_keys(), Envelope, envelope_is_unreadable_to_anyone_but_the_recipient(), envelope_key(), ENVELOPE_OVERHEAD, envelope_round_trips_and_names_its_sender() (+32 more)

### Community 11 - "PeerId"
Cohesion: 0.11
Nodes (23): AGING_UNIT_MS, B, BETA, C, close(), encounters_follow_equation_1(), forwarding_weighs_battery_signal_and_buffer(), GAMMA (+15 more)

### Community 12 - "phase2.rs"
Cohesion: 0.12
Nodes (23): review_quarantine(), ReviewReport, beacons_are_verified_and_expire(), conservation_leaves_docs_pending(), coordinator_gives_trusted_peers_the_larger_allowance(), coordinator_promotes_only_validly_signed_docs(), db_path(), doc() (+15 more)

### Community 13 - "ffi.rs"
Cohesion: 0.10
Nodes (18): ChatRecord, CONTACT_PREFIX, data_survives_reopening_and_needs_the_right_key(), DAY, dir(), FileRecord, GatewayRecord, HEADER (+10 more)

### Community 14 - "Phase 1 audit (2026-12-31)"
Cohesion: 0.12
Nodes (16): Considered and rejected, Crates and platform, Encryption at rest for `private.db`, Helpers, LKQ split by plane, Open, Phase 1 audit (2026-12-31), Phase 2 hardening (+8 more)

### Community 16 - "PhoneInvite.kt"
Cohesion: 0.07
Nodes (10): AddContactDialog(), MyCodeSheet(), Choice(), composeSms(), composeWhatsApp(), PhoneContact, PhoneSheet(), PickPhoneNumber (+2 more)

### Community 17 - "ScanScreen.kt"
Cohesion: 0.07
Nodes (3): decodeQr(), readQr(), ScanScreen()

### Community 18 - "Components.kt"
Cohesion: 0.09
Nodes (25): Chat, Device, CommunityAiScreen(), ChatRow(), ChatsScreen(), preview(), Avatar(), Composer() (+17 more)

### Community 19 - "CoreRepository"
Cohesion: 0.08
Nodes (9): CoreRepository, Answer, Repo, Private, Shared, AiState, attempt(), ChatsViewModel (+1 more)

### Community 22 - "Result"
Cohesion: 0.12
Nodes (5): Conversation, Message, Peer, PrivateDb, Route

### Community 23 - "SharedDb"
Cohesion: 0.13
Nodes (7): counters_always_equal_the_real_sums(), require_intelligence(), Result, ShardManifest, SharedDb, upsert_doc(), usage()

### Community 24 - "DeviceReader.kt"
Cohesion: 0.13
Nodes (6): deviceReadings(), BroadcastReceiver, read(), DeviceReadings, broadcasts(), BroadcastReceiver

### Community 26 - "DeviceProfile"
Cohesion: 0.27
Nodes (5): apply_limits(), WalUnavailable, migrate(), open(), DeviceProfile

### Community 27 - "Files.kt"
Cohesion: 0.17
Nodes (6): compressPhoto(), decodeOnAndroid8(), openFile(), photoSize(), readAttachment(), readFile()

### Community 28 - "Server"
Cohesion: 0.17
Nodes (4): Server, ServerPipe, quietly(), usable()

### Community 29 - "device/mod.rs"
Cohesion: 0.09
Nodes (16): caps_follow_tier_and_shrink_with_free_storage(), DeviceLimits, DeviceTier, High, Low, Mid, LOW_BATTERY_PCT, MB (+8 more)

### Community 30 - ".receive_part"
Cohesion: 0.25
Nodes (7): message(), Part, parse_content(), Received, File, NoRoom, Saved

### Community 45 - "IntegrityCheckingUniffiLib"
Cohesion: 0.12
Nodes (3): IntegrityCheckingUniffiLib, uniffiCheckApiChecksums(), uniffiCheckContractApiVersion()

### Community 46 - "ByteBuffer"
Cohesion: 0.05
Nodes (10): FfiConverter, FfiConverterBoolean, FfiConverterDouble, FfiConverterLong, FfiConverterShort, FfiConverterString, FfiConverterUByte, FfiConverterUInt (+2 more)

### Community 48 - "Core"
Cohesion: 0.17
Nodes (11): bad_input_is_refused(), Core, expired_message_is_shown_as_failed(), flush(), is_contact_code(), lock(), message_saved_before_a_crash_is_queued_on_the_next_start(), parse_contact() (+3 more)

### Community 49 - "link.rs"
Cohesion: 0.05
Nodes (30): ACK, ACK_TIMEOUT_MS, announced_limit_really_fits(), BEACON, CALL_ANSWER, CALL_CAMERA, CALL_CANDIDATE, CALL_HANGUP (+22 more)

### Community 52 - ".get"
Cohesion: 0.28
Nodes (4): InternalException, UniffiHandleMap, UniffiNullRustCallStatusErrorHandler, UniffiRustCallStatusErrorHandler

### Community 53 - "Mesh.kt"
Cohesion: 0.07
Nodes (22): Contact, Gateway, MeshState, Message, Neighbour, Radio, Ble, Lan (+14 more)

### Community 54 - "nexus_core.kt"
Cohesion: 0.06
Nodes (22): close(), destroy(), Disposable, findLibraryName(), NoHandle, UniffiCallbackInterfaceClone, UniffiCallbackInterfaceFree, UniffiForeignFutureCompleteF32 (+14 more)

### Community 55 - "UniffiRustCallStatus"
Cohesion: 0.08
Nodes (32): ByValue, UniffiForeignFutureDroppedCallbackStruct, UniffiByValue, UniffiForeignFutureResultF32, UniffiByValue, UniffiForeignFutureResultF64, UniffiByValue, UniffiForeignFutureResultI16 (+24 more)

### Community 57 - "ShareServer.kt"
Cohesion: 0.14
Nodes (5): GuestRoom, json(), quoted(), ShareServer, Request

### Community 60 - "StorageKey.kt"
Cohesion: 0.14
Nodes (5): Core, createWrappingKey(), openCore(), storageKey(), wrappingKey()

### Community 61 - ".receive_part"
Cohesion: 0.15
Nodes (5): Core, malformed_parts_are_refused(), Part<'a>, voice_ms(), from_hex()

### Community 62 - "Calls"
Cohesion: 0.06
Nodes (24): Call, CallMedia, CallPhase, Calling, Connected, Connecting, Ended, Reconnecting (+16 more)

### Community 63 - "shard/mod.rs"
Cohesion: 0.36
Nodes (11): Hash, sha256(), any_two_shards_can_be_lost(), corrupt_shards_count_as_missing(), empty_payload_and_mixed_manifests_are_refused(), PARITY_SHARDS, reconstruct(), Result (+3 more)

### Community 64 - ".session"
Cohesion: 0.12
Nodes (5): covers(), LanRadio, sameNetwork(), wifi(), NetworkCallback

### Community 66 - "AwareRadio.kt"
Cohesion: 0.07
Nodes (9): newToken(), acceptCancellable(), attempt(), AwareRadio, AttachCallback, DiscoverySessionCallback, DiscoverySessionCallback, NetworkCallback (+1 more)

### Community 68 - "PeerId"
Cohesion: 0.18
Nodes (4): PeerId, Candidate, CommunityDoc, GatewayBeacon

### Community 80 - "Id"
Cohesion: 0.12
Nodes (11): FileInfo, FileState, Expired, NoRoom, Ready, Receiving, Removed, Sending (+3 more)

### Community 103 - "Link"
Cohesion: 0.17
Nodes (8): InFlight, Link, LinkUpdate, Phase, Broken, Handshake, Open, State

### Community 104 - "ffi/files.rs"
Cohesion: 0.13
Nodes (13): FILE_PART, FILE_WAIT_MS, FILE_PRIORITY, clean_name(), MAX_FILE, MAX_FILE_NAME, MAX_VOICE, names_are_made_safe() (+5 more)

### Community 106 - "ConversationScreen.kt"
Cohesion: 0.13
Nodes (12): Bubble(), CallButton(), ConversationScreen(), DeliveryTick(), FileContent(), isMoving(), isStuck(), RecordingRow() (+4 more)

### Community 107 - "kotlin"
Cohesion: 0.12
Nodes (14): `addContact`(), callWithHandle(), `chats`(), `contactCode`(), CoreInterface, `fileContent`(), `markRead`(), `openLink`() (+6 more)

### Community 108 - "only_message"
Cohesion: 0.25
Nodes (23): beacons_spread_and_count_hops(), befriend(), broken_or_hostile_links_die(), call_signals_cross_between_contacts_on_wifi_only(), connect(), conservation_pauses_files_but_not_messages(), conservation_still_sends_and_relays(), file() (+15 more)

### Community 109 - "UniffiLib"
Cohesion: 0.04
Nodes (7): FfiConverterRustBuffer, RustBuffer, ByReference, ByValue, uniffiEnsureInitialized(), UniffiLib, UniffiRustFutureContinuationCallback

### Community 116 - "CallSignal"
Cohesion: 0.15
Nodes (12): CallSignal, Answer, Camera, Hangup, IceCandidate, Offer, HangupReason, Busy (+4 more)

### Community 122 - "Delivery"
Cohesion: 0.29
Nodes (5): Delivery, Delivered, Failed, Queued, Sent

### Community 129 - "UniffiCleaner"
Cohesion: 0.27
Nodes (5): create(), UniffiCleaner, Cleanable, UniffiJnaCleanable, UniffiJnaCleaner

### Community 131 - "CoreTest.kt"
Cohesion: 0.05
Nodes (14): Route, Direct, Queued, Relayed, NexusCoreRepository, searchChats(), NexusApplication, escaped() (+6 more)

### Community 132 - "Outcome"
Cohesion: 0.22
Nodes (8): flood_of_relayed_messages_never_blocks_ours(), Outcome, Delivered, FileDone, FilesPaused, Refused, Relayed, relayed_files_never_push_out_messages()

### Community 136 - "BleRadio"
Cohesion: 0.13
Nodes (10): BleRadio, AdvertiseCallback, Seen, Step, Connected, Mtu, Services, Signal (+2 more)

### Community 137 - "SocketPipe"
Cohesion: 0.11
Nodes (4): MediaBridge, Outside, SocketPipe, Phase 6A calls

### Community 140 - "Roadmap"
Cohesion: 0.33
Nodes (5): Optional later: gateway bridge, Phase 6B, built: browser chat over a local hotspot, Phase 6B, built: SMS fallback, Phase 6D, optional: mailbox over the BitTorrent DHT (BEP 44), Roadmap

### Community 152 - "LocalSharing.kt"
Cohesion: 0.11
Nodes (15): credentials(), Hotspot, Failed, Off, On, Starting, LocalAddress, localAddresses() (+7 more)

### Community 157 - "ShardError"
Cohesion: 0.33
Nodes (6): ShardError, BadManifest, Coding, Corrupt, Empty, NotEnoughShards

## Knowledge Gaps
- **128 isolated node(s):** `Off`, `On`, `Denied`, `Chats`, `Mesh` (+123 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 717 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **101 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Core` connect `StorageKey.kt` to `MediaTest.kt`, `kotlin`, `CoreTest.kt`, `nexus_core.kt`?**
  _High betweenness centrality (0.102) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `PeerId` (e.g. with `.receive_part()` and `message()`) actually correct?**
  _`PeerId` has 2 INFERRED edges - model-reasoned connections that need verification._
- **What connects `Off`, `On`, `Denied` to the rest of the system?**
  _128 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ChatsScreen.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.04915514592933948 - nodes in this community are weakly interconnected._
- **Why does `ConversationScreen()` connect `ConversationScreen.kt` to `ChatsScreen.kt`, `AwareRadio.kt`, `NexusApp.kt`, `PhoneInvite.kt`, `link.rs`, `Components.kt`, `.get`, `VoiceRecorder`, `DeviceReader.kt`?**
  _High betweenness centrality (0.056) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `PrivateDb` (e.g. with `.file_record()` and `.receive_part()`) actually correct?**
  _`PrivateDb` has 2 INFERRED edges - model-reasoned connections that need verification._
- **Should `db/mod.rs` be split into smaller, more focused modules?**
  _Cohesion score 0.08739495798319327 - nodes in this community are weakly interconnected._