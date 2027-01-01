# Graph Report - nexus  (2027-01-01)

## Corpus Check
- 73 files · ~69,551 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 42 file(s) not represented in the graph (top: .xml 34, (none) 2, .properties 2)
- WARNING: 42 of 116 files seen (36%) have no supported extractor and are missing from this graph entirely. It may look complete while representing only part of the codebase.

## Summary
- 2139 nodes · 5009 edges · 163 communities (64 shown, 99 thin omitted)
- Extraction: 97% EXTRACTED · 3% INFERRED · 0% AMBIGUOUS · INFERRED: 133 edges (avg confidence: 0.78)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `a4a52fba`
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
- Device
- CallScreen.kt
- Components.kt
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
- Identity
- IntegrityCheckingUniffiLib
- ByteBuffer
- Core
- link.rs
- CallService
- uniffiRustCall
- .get
- Mesh.kt
- nexus_core.kt
- UniffiRustCallStatus
- Envelope
- ShareServer.kt
- NsdServiceInfo
- MainActivity
- StorageKey.kt
- .receive_part
- Calls
- shard/mod.rs
- .session
- ViewModels.kt
- AwareRadio.kt
- PeerId
- WebRtcMedia.kt
- DiscoveryListener
- Client
- Id
- AwareRadio
- VoicePlayer
- Link
- ffi/files.rs
- CallPhase
- ConversationScreen.kt
- kotlin
- only_message
- UniffiLib
- signed.rs
- WebRtcMedia
- Observer
- MediaTest.kt
- CallSignal
- ForeignBytes
- Delivery
- FfiConverterUInt
- Step
- UniffiCleaner
- DirectRadio
- CoreTest.kt
- Outcome
- SdpObserver
- MeshService
- .attach
- BleRadio
- MediaBridge
- Roadmap
- CameraSwitchHandler
- .handle_frame
- MediaTest
- VoiceRecorder
- LocalSharing.kt
- .chats
- MeshService.kt
- ShardError

## God Nodes (most connected - your core abstractions)
1. `UniffiLib` - 88 edges
2. `Result` - 73 edges
3. `PeerId` - 61 edges
4. `PrivateDb` - 51 edges
5. `RustBuffer` - 49 edges
6. `SharedDb` - 48 edges
7. `Id` - 41 edges
8. `Calls` - 36 edges
9. `IntegrityCheckingUniffiLib` - 32 edges
10. `WebRtcMedia` - 32 edges

## Surprising Connections (you probably didn't know these)
- `Phase 6A calls` --references--> `MediaBridge`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/calls/MediaBridge.kt
- `Phase 6A calls` --references--> `LanRadio`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/mesh/LanRadio.kt
- `LocalSharing` --calls--> `GuestRoom`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/share/LocalSharing.kt → android/app/src/main/kotlin/org/nexus/app/share/ShareServer.kt
- `ChatsScreen()` --calls--> `AddContactDialog()`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/ui/chats/ChatsScreen.kt → android/app/src/main/kotlin/org/nexus/app/ui/chats/AddContactDialog.kt
- `ChatRow()` --calls--> `DeliveryTick()`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/ui/chats/ChatsScreen.kt → android/app/src/main/kotlin/org/nexus/app/ui/chats/ConversationScreen.kt

## Import Cycles
- 2-file cycle: `nexus-core/src/db/mod.rs -> nexus-core/src/db/signed.rs -> nexus-core/src/db/mod.rs`
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi.rs`
- 3-file cycle: `nexus-core/src/db/files.rs -> nexus-core/src/shard/mod.rs -> nexus-core/src/db/mod.rs -> nexus-core/src/db/files.rs`

## Communities (163 total, 99 thin omitted)

### Community 1 - "phase1_db.rs"
Cohesion: 0.22
Nodes (19): byte_caps_are_enforced(), CONVERSATION, crash_child(), databases_are_isolated(), envelope(), foreign_keys_are_enforced(), fresh_dir(), late_acknowledgement_cannot_delete_a_newer_item() (+11 more)

### Community 2 - "db/mod.rs"
Cohesion: 0.11
Nodes (19): apply_limits(), every_connection_gets_the_required_pragmas(), text_enum!, MAX_BEACON_LIFETIME_MS, migrate(), newer_schema_is_refused(), open(), phase_1_databases_upgrade_without_losing_rows() (+11 more)

### Community 3 - "NexusApp.kt"
Cohesion: 0.08
Nodes (5): Tab, Ai, Chats, Mesh, Settings

### Community 4 - "DbError"
Cohesion: 0.05
Nodes (41): CryptoError, BadRecipientKey, Decrypt, Encrypt, HandshakeIncomplete, InvalidSignature, MalformedEnvelope, MalformedHandshake (+33 more)

### Community 5 - "CLAUDE.md"
Cohesion: 0.40
Nodes (4): Current Build Order (STRICT), graphify, Non-Negotiable Architecture Constraints, Rules (Ponytail Lite)

### Community 10 - "crypto/mod.rs"
Cohesion: 0.08
Nodes (10): ENVELOPE_OVERHEAD, MAX_MESSAGE, NOISE_MAX, NOISE_PATTERN, NOISE_PROLOGUE, NONCE, PROOF, SENDER (+2 more)

### Community 11 - "PeerId"
Cohesion: 0.12
Nodes (20): AGING_UNIT_MS, BETA, close(), encounters_follow_equation_1(), forwarding_weighs_battery_signal_and_buffer(), GAMMA, GOOD, invented_destinations_cannot_push_out_met_peers() (+12 more)

### Community 12 - "phase2.rs"
Cohesion: 0.09
Nodes (24): CommunityDoc, review_quarantine(), ReviewReport, beacons_are_verified_and_expire(), conservation_leaves_docs_pending(), coordinator_gives_trusted_peers_the_larger_allowance(), coordinator_promotes_only_validly_signed_docs(), db_path() (+16 more)

### Community 13 - "ffi.rs"
Cohesion: 0.11
Nodes (15): CONTACT_PREFIX, data_survives_reopening_and_needs_the_right_key(), DAY, dir(), GatewayRecord, HEADER, MAX_NAME_CHARS, MAX_TEXT (+7 more)

### Community 14 - "Phase 1 audit (2026-12-31)"
Cohesion: 0.11
Nodes (17): Considered and rejected, Crates and platform, Encryption at rest for `private.db`, Helpers, LKQ split by plane, Open, Phase 1 audit (2026-12-31), Phase 2 hardening (+9 more)

### Community 16 - "Device"
Cohesion: 0.13
Nodes (30): Device, DeviceViewModel, MeshViewModel, CommunityAiScreen(), ChatsScreen(), Composer(), ConservationBanner(), DeviceBadge() (+22 more)

### Community 17 - "CallScreen.kt"
Cohesion: 0.09
Nodes (11): Call, CallActions, CallScreen(), Controls(), IncomingControls(), Labelled(), Preview(), Round() (+3 more)

### Community 18 - "Components.kt"
Cohesion: 0.07
Nodes (5): AddContactDialog(), ChatRow(), Avatar(), RoutePill(), timeLabel()

### Community 19 - "CoreRepository"
Cohesion: 0.12
Nodes (3): CoreRepository, attempt(), ChatsViewModel

### Community 22 - "Result"
Cohesion: 0.11
Nodes (7): Crypto, Message, Peer, private_text_is_unreadable_on_disk_and_bound_to_its_row(), PrivateDb, Route, vector_bytes()

### Community 23 - "SharedDb"
Cohesion: 0.09
Nodes (18): Candidate, counters_always_equal_the_real_sums(), AuthorOverAllowance, NotPending, lkq_item(), LkqItem, LkqKind, EmbeddingSync (+10 more)

### Community 24 - "DeviceReader.kt"
Cohesion: 0.22
Nodes (3): deviceReadings(), BroadcastReceiver, read()

### Community 25 - "Radio"
Cohesion: 0.08
Nodes (24): Answer, Chat, Contact, Gateway, MeshState, Message, Neighbour, RadioState (+16 more)

### Community 27 - "Files.kt"
Cohesion: 0.16
Nodes (6): compressPhoto(), decodeOnAndroid8(), openFile(), photoSize(), readAttachment(), readFile()

### Community 28 - "Server"
Cohesion: 0.11
Nodes (3): Server, ServerPipe, usable()

### Community 29 - "device/mod.rs"
Cohesion: 0.09
Nodes (16): caps_follow_tier_and_shrink_with_free_storage(), DeviceLimits, DeviceProfile, DeviceTier, High, Low, Mid, LOW_BATTERY_PCT (+8 more)

### Community 30 - "Android.kt"
Cohesion: 0.23
Nodes (3): broadcasts(), BroadcastReceiver, newToken()

### Community 44 - "Identity"
Cohesion: 0.23
Nodes (7): claiming_someone_elses_identity_fails(), connect(), Handshake, Identity, Result, unseal(), verify_key_proof()

### Community 45 - "IntegrityCheckingUniffiLib"
Cohesion: 0.13
Nodes (3): IntegrityCheckingUniffiLib, uniffiCheckApiChecksums(), uniffiCheckContractApiVersion()

### Community 46 - "ByteBuffer"
Cohesion: 0.05
Nodes (9): FfiConverter, FfiConverterBoolean, FfiConverterDouble, FfiConverterLong, FfiConverterShort, FfiConverterString, FfiConverterUByte, FfiConverterULong (+1 more)

### Community 48 - "Core"
Cohesion: 0.15
Nodes (12): bad_input_is_refused(), Core, expired_message_is_shown_as_failed(), flush(), from_hex(), lock(), message_saved_before_a_crash_is_queued_on_the_next_start(), parse_contact() (+4 more)

### Community 49 - "link.rs"
Cohesion: 0.05
Nodes (31): max_file_bytes(), ACK, ACK_TIMEOUT_MS, announced_limit_really_fits(), BEACON, CALL_ANSWER, CALL_CAMERA, CALL_CANDIDATE (+23 more)

### Community 51 - "uniffiRustCall"
Cohesion: 0.24
Nodes (3): FfiConverterByteArray, FfiConverterRustBuffer, UniffiRustCallStatusBuffer

### Community 52 - ".get"
Cohesion: 0.21
Nodes (5): InternalException, uniffiHandleCallError(), UniffiHandleMap, UniffiNullRustCallStatusErrorHandler, UniffiRustCallStatusErrorHandler

### Community 53 - "Mesh.kt"
Cohesion: 0.09
Nodes (10): Radio, Ble, Lan, WifiAware, WifiDirect, CallPath, Mesh, Entry (+2 more)

### Community 54 - "nexus_core.kt"
Cohesion: 0.06
Nodes (23): close(), Core, destroy(), Disposable, findLibraryName(), NoHandle, UniffiCallbackInterfaceClone, UniffiCallbackInterfaceFree (+15 more)

### Community 55 - "UniffiRustCallStatus"
Cohesion: 0.08
Nodes (30): ByValue, UniffiForeignFutureCompleteF32, UniffiForeignFutureDroppedCallbackStruct, UniffiByValue, UniffiForeignFutureResultF32, UniffiByValue, UniffiForeignFutureResultF64, UniffiByValue (+22 more)

### Community 56 - "Envelope"
Cohesion: 0.18
Nodes (11): each_session_has_its_own_keys(), Envelope, envelope_is_unreadable_to_anyone_but_the_recipient(), envelope_key(), envelope_round_trips_and_names_its_sender(), envelope_statement(), envelope_tampering_is_detected_everywhere(), noise_xx_authenticates_both_peers_and_round_trips() (+3 more)

### Community 57 - "ShareServer.kt"
Cohesion: 0.14
Nodes (6): GuestMessage, GuestRoom, json(), quoted(), ShareServer, Request

### Community 60 - "StorageKey.kt"
Cohesion: 0.15
Nodes (4): createWrappingKey(), openCore(), storageKey(), wrappingKey()

### Community 61 - ".receive_part"
Cohesion: 0.14
Nodes (9): Core, malformed_parts_are_refused(), message(), Part, Part<'a>, Received, File, NoRoom (+1 more)

### Community 62 - "Calls"
Cohesion: 0.16
Nodes (3): CallMedia, Calls, CallMessage

### Community 63 - "shard/mod.rs"
Cohesion: 0.36
Nodes (11): Hash, sha256(), any_two_shards_can_be_lost(), corrupt_shards_count_as_missing(), empty_payload_and_mixed_manifests_are_refused(), PARITY_SHARDS, reconstruct(), Result (+3 more)

### Community 64 - ".session"
Cohesion: 0.22
Nodes (3): LanRadio, wifi(), NetworkCallback

### Community 66 - "AwareRadio.kt"
Cohesion: 0.06
Nodes (5): acceptCancellable(), NetworkCallback, host(), covers(), sameNetwork()

### Community 68 - "PeerId"
Cohesion: 0.18
Nodes (7): PeerId, SealedIdentity, Session, .MAX_PLAINTEXT, B, C, ME

### Community 75 - "Client"
Cohesion: 0.24
Nodes (3): Client, check(), quietly()

### Community 80 - "Id"
Cohesion: 0.10
Nodes (12): FileInfo, FileState, Expired, NoRoom, Ready, Receiving, Removed, Sending (+4 more)

### Community 99 - "AwareRadio"
Cohesion: 0.17
Nodes (3): AwareRadio, DiscoverySessionCallback, DiscoverySessionCallback

### Community 103 - "Link"
Cohesion: 0.19
Nodes (7): InFlight, Link, Phase, Broken, Handshake, Open, State

### Community 104 - "ffi/files.rs"
Cohesion: 0.13
Nodes (13): FILE_PART, FILE_WAIT_MS, FILE_PRIORITY, clean_name(), MAX_FILE, MAX_FILE_NAME, MAX_VOICE, names_are_made_safe() (+5 more)

### Community 105 - "CallPhase"
Cohesion: 0.29
Nodes (7): CallPhase, Calling, Connected, Connecting, Ended, Reconnecting, Ringing

### Community 106 - "ConversationScreen.kt"
Cohesion: 0.10
Nodes (15): preview(), Bubble(), CallButton(), ConversationScreen(), DeliveryTick(), FileContent(), isMoving(), isStuck() (+7 more)

### Community 107 - "kotlin"
Cohesion: 0.10
Nodes (14): `addContact`(), callWithHandle(), `chats`(), CoreInterface, `fileContent`(), `markRead`(), `openLink`(), `sendMessage`() (+6 more)

### Community 108 - "only_message"
Cohesion: 0.25
Nodes (23): beacons_spread_and_count_hops(), befriend(), broken_or_hostile_links_die(), call_signals_cross_between_contacts_on_wifi_only(), connect(), conservation_pauses_files_but_not_messages(), conservation_still_sends_and_relays(), file() (+15 more)

### Community 109 - "UniffiLib"
Cohesion: 0.04
Nodes (8): `contactCode`(), RustBuffer, ByReference, ByValue, uniffiEnsureInitialized(), UniffiLib, uniffiRustCall(), UniffiRustFutureContinuationCallback

### Community 110 - "signed.rs"
Cohesion: 0.29
Nodes (8): Purpose, Beacon, Document, Envelope, NoiseKey, Signature, signatures_bind_signer_message_and_purpose(), verify()

### Community 116 - "CallSignal"
Cohesion: 0.14
Nodes (13): CallSignal, Answer, Camera, Hangup, IceCandidate, Offer, HangupReason, Busy (+5 more)

### Community 122 - "Delivery"
Cohesion: 0.29
Nodes (5): Delivery, Delivered, Failed, Queued, Sent

### Community 126 - "Step"
Cohesion: 0.29
Nodes (7): Step, Connected, Mtu, Services, Signal, Subscribed, Written

### Community 129 - "UniffiCleaner"
Cohesion: 0.27
Nodes (5): create(), UniffiCleaner, Cleanable, UniffiJnaCleanable, UniffiJnaCleaner

### Community 130 - "DirectRadio"
Cohesion: 0.36
Nodes (3): attempt(), DirectRadio, Group

### Community 131 - "CoreTest.kt"
Cohesion: 0.07
Nodes (11): MediaState, Connected, Interrupted, DeviceReadings, escaped(), wifiQr(), CoreTest, FakeMedia (+3 more)

### Community 132 - "Outcome"
Cohesion: 0.22
Nodes (8): flood_of_relayed_messages_never_blocks_ours(), Outcome, Delivered, FileDone, FilesPaused, Refused, Relayed, relayed_files_never_push_out_messages()

### Community 136 - "BleRadio"
Cohesion: 0.24
Nodes (3): BleRadio, AdvertiseCallback, Seen

### Community 140 - "Roadmap"
Cohesion: 0.33
Nodes (5): Optional later: gateway bridge, Phase 6B, built: browser chat over a local hotspot, Phase 6B, built: SMS fallback, Phase 6C, optional: mailbox over the BitTorrent DHT (BEP 44), Roadmap

### Community 152 - "LocalSharing.kt"
Cohesion: 0.10
Nodes (15): credentials(), Hotspot, Failed, Off, On, Starting, LocalAddress, localAddresses() (+7 more)

### Community 154 - ".chats"
Cohesion: 0.40
Nodes (4): ChatRecord, FileRecord, voice_ms(), MessageRecord

### Community 157 - "ShardError"
Cohesion: 0.33
Nodes (6): ShardError, BadManifest, Coding, Corrupt, Empty, NotEnoughShards

## Knowledge Gaps
- **128 isolated node(s):** `Hotspot`, `Wifi`, `Direct`, `Off`, `Starting` (+123 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 694 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **99 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Core` connect `nexus_core.kt` to `ViewModels.kt`, `CoreTest.kt`, `kotlin`, `MediaTest.kt`, `StorageKey.kt`?**
  _High betweenness centrality (0.088) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `PeerId` (e.g. with `.receive_part()` and `message()`) actually correct?**
  _`PeerId` has 2 INFERRED edges - model-reasoned connections that need verification._
- **What connects `Hotspot`, `Wifi`, `Direct` to the rest of the system?**
  _128 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ChatsScreen.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.061495457721872815 - nodes in this community are weakly interconnected._
- **Why does `UniffiLib` connect `UniffiLib` to `UniffiCleaner`, `kotlin`, `ForeignBytes`, `nexus_core.kt`?**
  _High betweenness centrality (0.046) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `PrivateDb` (e.g. with `.file_record()` and `.receive_part()`) actually correct?**
  _`PrivateDb` has 2 INFERRED edges - model-reasoned connections that need verification._
- **Should `db/mod.rs` be split into smaller, more focused modules?**
  _Cohesion score 0.1053763440860215 - nodes in this community are weakly interconnected._