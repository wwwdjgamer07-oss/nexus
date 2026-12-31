# Graph Report - nexus  (2027-01-01)

## Corpus Check
- 63 files · ~56,194 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 38 file(s) not represented in the graph (top: .xml 30, (none) 2, .properties 2)
- WARNING: 38 of 101 files seen (38%) have no supported extractor and are missing from this graph entirely. It may look complete while representing only part of the codebase.

## Summary
- 2035 nodes · 4790 edges · 158 communities (67 shown, 91 thin omitted)
- Extraction: 98% EXTRACTED · 2% INFERRED · 0% AMBIGUOUS · INFERRED: 76 edges (avg confidence: 0.86)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `c35519d3`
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
- crypto/mod.rs
- PeerId
- phase2.rs
- CommunityDoc
- Phase 1 audit (2026-12-31)
- ffi.rs
- Components.kt
- CallScreen.kt
- UniffiLib
- ViewModels.kt
- Theme.kt
- Result
- SharedDb
- StorageKey.kt
- Radio
- FfiConverterString
- BleRadio
- device/mod.rs
- FfiConverterRustBuffer
- CargoNdkBuild
- IntegrityCheckingUniffiLib
- ByteBuffer
- Link
- Core
- link.rs
- CoreTest.kt
- CoreException
- ULong
- Mesh.kt
- Callback
- ByValue
- UniffiRustCallStatus
- BleRadio.kt
- ChatRecord
- .run
- ForeignBytes
- nexus_core.kt
- Calls
- JvmField
- NsdServiceInfo
- NexusCoreRepository.kt
- AwareRadio.kt
- LkqKind
- FfiConverterUByte
- WebRtcMedia.kt
- MeshService.kt
- UniffiForeignFutureResultF64
- UniffiForeignFutureResultI16
- UniffiForeignFutureResultI8
- UniffiForeignFutureResultRustBuffer
- UniffiForeignFutureResultU16
- UniffiForeignFutureResultU32
- UniffiForeignFutureResultU64
- UniffiForeignFutureResultU8
- Structure
- Delivery
- AwareRadio
- Link
- shard/mod.rs
- ConversationScreen.kt
- kotlin
- only_message
- UniffiLib
- SocketPipe
- Delivery
- WebRtcMedia
- Observer
- StorageKey.kt
- CallSignal
- CallSignal
- DirectRadio
- FakeMedia
- .handle_frame
- UniffiCleaner
- MeshService
- CallPhase
- FfiConverterUShort
- Step
- SdpObserver
- .attach
- Roadmap
- CameraSwitchHandler
- .save_routes

## God Nodes (most connected - your core abstractions)
1. `UniffiLib` - 82 edges
2. `Result` - 70 edges
3. `PeerId` - 56 edges
4. `PrivateDb` - 48 edges
5. `RustBuffer` - 45 edges
6. `SharedDb` - 44 edges
7. `Calls` - 36 edges
8. `WebRtcMedia` - 32 edges
9. `Core` - 31 edges
10. `FfiConverterRustBuffer` - 30 edges

## Surprising Connections (you probably didn't know these)
- `Phase 5 transport` --references--> `Link`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/core/ffi/nexus_core.kt
- `Phase 6A calls` --references--> `CallSignal`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/core/ffi/nexus_core.kt
- `Phase 6A calls` --references--> `LanRadio`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/mesh/LanRadio.kt
- `Phase 6A calls` --references--> `MediaBridge`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/calls/MediaBridge.kt
- `WebRtcMedia` --calls--> `MediaBridge`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/calls/WebRtcMedia.kt → android/app/src/main/kotlin/org/nexus/app/calls/MediaBridge.kt

## Import Cycles
- 2-file cycle: `nexus-core/src/db/mod.rs -> nexus-core/src/db/signed.rs -> nexus-core/src/db/mod.rs`

## Communities (158 total, 91 thin omitted)

### Community 0 - "ChatsScreen.kt"
Cohesion: 0.06
Nodes (3): AddContactDialog(), Peer(), signalLabel()

### Community 1 - "phase1_db.rs"
Cohesion: 0.16
Nodes (19): byte_caps_are_enforced(), CONVERSATION, crash_child(), databases_are_isolated(), envelope(), foreign_keys_are_enforced(), fresh_dir(), late_acknowledgement_cannot_delete_a_newer_item() (+11 more)

### Community 2 - "db/mod.rs"
Cohesion: 0.08
Nodes (20): every_connection_gets_the_required_pragmas(), lkq_item(), LkqItem, text_enum!, MAX_BEACON_LIFETIME_MS, newer_schema_is_refused(), phase_1_databases_upgrade_without_losing_rows(), plaintext_phase_1_private_db_is_refused_untouched() (+12 more)

### Community 3 - "NexusApp.kt"
Cohesion: 0.06
Nodes (18): CoreRepository, CommunityAiViewModel, DeviceViewModel, MeshViewModel, MeshSwitch, Denied, Off, On (+10 more)

### Community 4 - "DbError"
Cohesion: 0.05
Nodes (39): CryptoError, BadRecipientKey, Decrypt, Encrypt, HandshakeIncomplete, InvalidSignature, MalformedEnvelope, MalformedHandshake (+31 more)

### Community 5 - "CLAUDE.md"
Cohesion: 0.40
Nodes (4): Current Build Order (STRICT), graphify, Non-Negotiable Architecture Constraints, Rules (Ponytail Lite)

### Community 10 - "crypto/mod.rs"
Cohesion: 0.06
Nodes (37): claiming_someone_elses_identity_fails(), connect(), each_session_has_its_own_keys(), Envelope, envelope_is_unreadable_to_anyone_but_the_recipient(), envelope_key(), ENVELOPE_OVERHEAD, envelope_round_trips_and_names_its_sender() (+29 more)

### Community 11 - "PeerId"
Cohesion: 0.11
Nodes (22): AGING_UNIT_MS, B, BETA, C, close(), encounters_follow_equation_1(), forwarding_weighs_battery_signal_and_buffer(), GAMMA (+14 more)

### Community 12 - "phase2.rs"
Cohesion: 0.14
Nodes (22): review_quarantine(), ReviewReport, beacons_are_verified_and_expire(), conservation_leaves_docs_pending(), coordinator_gives_trusted_peers_the_larger_allowance(), coordinator_promotes_only_validly_signed_docs(), db_path(), doc_of() (+14 more)

### Community 13 - "CommunityDoc"
Cohesion: 0.11
Nodes (8): PeerId, SealedIdentity, Signature, Candidate, QuarantineItem, CommunityDoc, GatewayBeacon, ME

### Community 14 - "Phase 1 audit (2026-12-31)"
Cohesion: 0.12
Nodes (16): Considered and rejected, Crates and platform, Encryption at rest for `private.db`, Helpers, LKQ split by plane, Open, Phase 1 audit (2026-12-31), Phase 2 hardening (+8 more)

### Community 15 - "ffi.rs"
Cohesion: 0.08
Nodes (18): ChatRecord, CONTACT_PREFIX, DAY, device_limits(), device_profile(), dir(), GatewayRecord, HEADER (+10 more)

### Community 16 - "Components.kt"
Cohesion: 0.17
Nodes (17): Device, CommunityAiScreen(), ChatsScreen(), Avatar(), Composer(), ConservationBanner(), DeviceBadge(), Fact() (+9 more)

### Community 17 - "CallScreen.kt"
Cohesion: 0.09
Nodes (11): Call, CallActions, CallScreen(), Controls(), IncomingControls(), Labelled(), Preview(), Round() (+3 more)

### Community 18 - "UniffiLib"
Cohesion: 0.07
Nodes (3): RustBuffer, ByReference, ByValue

### Community 19 - "ViewModels.kt"
Cohesion: 0.11
Nodes (7): Answer, Repo, Private, Shared, AiState, attempt(), ChatsViewModel

### Community 22 - "Result"
Cohesion: 0.14
Nodes (10): apply_limits(), Conversation, Id, Message, migrate(), open(), Peer, private_text_is_unreadable_on_disk_and_bound_to_its_row() (+2 more)

### Community 23 - "SharedDb"
Cohesion: 0.12
Nodes (11): counters_always_equal_the_real_sums(), NotPending, LkqKind, EmbeddingSync, IntelDoc, UserMessage, require_intelligence(), ShardManifest (+3 more)

### Community 24 - "StorageKey.kt"
Cohesion: 0.06
Nodes (8): deviceReadings(), BroadcastReceiver, read(), DeviceReadings, MainActivity, broadcasts(), BroadcastReceiver, granted()

### Community 25 - "Radio"
Cohesion: 0.13
Nodes (17): Contact, Gateway, MeshState, Neighbour, Radio, Ble, Lan, WifiAware (+9 more)

### Community 28 - "BleRadio"
Cohesion: 0.13
Nodes (6): Client, Server, ServerPipe, check(), quietly(), usable()

### Community 29 - "device/mod.rs"
Cohesion: 0.11
Nodes (13): caps_follow_tier_and_shrink_with_free_storage(), DeviceLimits, DeviceProfile, DeviceTier, High, Low, Mid, LOW_BATTERY_PCT (+5 more)

### Community 30 - "FfiConverterRustBuffer"
Cohesion: 0.11
Nodes (15): DeviceLimits, FfiConverterRustBuffer, FfiConverterSequenceTypeGatewayRecord, FfiConverterSequenceTypePeerRecord, FfiConverterTypeDeviceLimits, FfiConverterTypeGatewayRecord, FfiConverterTypeLinkUpdate, FfiConverterTypePeerRecord (+7 more)

### Community 45 - "IntegrityCheckingUniffiLib"
Cohesion: 0.16
Nodes (3): IntegrityCheckingUniffiLib, uniffiCheckApiChecksums(), uniffiCheckContractApiVersion()

### Community 46 - "ByteBuffer"
Cohesion: 0.08
Nodes (6): FfiConverter, FfiConverterBoolean, FfiConverterDouble, FfiConverterLong, FfiConverterShort, FfiConverterUInt

### Community 47 - "Link"
Cohesion: 0.12
Nodes (11): Core, `deviceLimits`(), `deviceProfile`(), Disposable, FfiConverterTypeCore, FfiConverterTypeLink, findLibraryName(), Link (+3 more)

### Community 48 - "Core"
Cohesion: 0.17
Nodes (13): bad_input_is_refused(), Core, data_survives_reopening_and_needs_the_right_key(), expired_message_is_shown_as_failed(), flush(), from_hex(), lock(), message_saved_before_a_crash_is_queued_on_the_next_start() (+5 more)

### Community 49 - "link.rs"
Cohesion: 0.06
Nodes (25): ACK, ACK_TIMEOUT_MS, BEACON, CALL_ANSWER, CALL_CAMERA, CALL_CANDIDATE, CALL_HANGUP, CALL_OFFER (+17 more)

### Community 51 - "CoreException"
Cohesion: 0.12
Nodes (19): CoreException, BadKeyLength, Crypto, InvalidContact, InvalidEnvelope, InvalidMessage, InvalidName, NoCallLink (+11 more)

### Community 53 - "Mesh.kt"
Cohesion: 0.10
Nodes (8): MediaState, Connected, Interrupted, CallMessage, CallPath, Mesh, Entry, Pipe

### Community 54 - "Callback"
Cohesion: 0.18
Nodes (5): UniffiCallbackInterfaceClone, UniffiCallbackInterfaceFree, UniffiForeignFutureCompleteI32, UniffiForeignFutureCompleteI64, UniffiForeignFutureDroppedCallback

### Community 55 - "ByValue"
Cohesion: 0.20
Nodes (7): ByValue, UniffiForeignFutureCompleteF32, UniffiByValue, UniffiForeignFutureResultF32, UniffiByValue, UniffiByValue, UniffiByValue

### Community 56 - "UniffiRustCallStatus"
Cohesion: 0.27
Nodes (5): uniffiHandleCallError(), UniffiRustCallStatus, ByValue, uniffiTraitInterfaceCall(), uniffiTraitInterfaceCallWithError()

### Community 57 - "BleRadio.kt"
Cohesion: 0.08
Nodes (3): BleRadio, ScanCallback, Seen

### Community 58 - "ChatRecord"
Cohesion: 0.39
Nodes (3): ChatRecord, FfiConverterSequenceTypeChatRecord, FfiConverterTypeChatRecord

### Community 61 - "nexus_core.kt"
Cohesion: 0.07
Nodes (21): DeviceProfile, DeviceTier, HIGH, LOW, MID, FfiConverterTypeDeviceProfile, FfiConverterTypeDeviceTier, FfiConverterTypeHangupReason (+13 more)

### Community 63 - "JvmField"
Cohesion: 0.28
Nodes (4): UniffiForeignFutureDroppedCallbackStruct, UniffiForeignFutureResultI32, UniffiForeignFutureResultI64, UniffiByValue

### Community 64 - "NsdServiceInfo"
Cohesion: 0.11
Nodes (5): LanRadio, ResolveListener, DiscoveryListener, RegistrationListener, NetworkCallback

### Community 66 - "AwareRadio.kt"
Cohesion: 0.07
Nodes (5): acceptCancellable(), NetworkCallback, host(), covers(), sameNetwork()

### Community 67 - "LkqKind"
Cohesion: 0.32
Nodes (5): FfiConverterTypeLkqKind, LkqKind, EMBEDDING_SYNC, INTEL_DOC, USER_MESSAGE

### Community 71 - "UniffiForeignFutureResultF64"
Cohesion: 0.40
Nodes (3): UniffiForeignFutureCompleteF64, UniffiForeignFutureResultF64, UniffiByValue

### Community 72 - "UniffiForeignFutureResultI16"
Cohesion: 0.40
Nodes (3): UniffiForeignFutureCompleteI16, UniffiForeignFutureResultI16, UniffiByValue

### Community 73 - "UniffiForeignFutureResultI8"
Cohesion: 0.40
Nodes (3): UniffiForeignFutureCompleteI8, UniffiForeignFutureResultI8, UniffiByValue

### Community 74 - "UniffiForeignFutureResultRustBuffer"
Cohesion: 0.40
Nodes (3): UniffiForeignFutureCompleteRustBuffer, UniffiForeignFutureResultRustBuffer, UniffiByValue

### Community 75 - "UniffiForeignFutureResultU16"
Cohesion: 0.40
Nodes (3): UniffiForeignFutureCompleteU16, UniffiForeignFutureResultU16, UniffiByValue

### Community 76 - "UniffiForeignFutureResultU32"
Cohesion: 0.40
Nodes (3): UniffiForeignFutureCompleteU32, UniffiForeignFutureResultU32, UniffiByValue

### Community 77 - "UniffiForeignFutureResultU64"
Cohesion: 0.40
Nodes (3): UniffiForeignFutureCompleteU64, UniffiForeignFutureResultU64, UniffiByValue

### Community 78 - "UniffiForeignFutureResultU8"
Cohesion: 0.40
Nodes (3): UniffiForeignFutureCompleteU8, UniffiForeignFutureResultU8, UniffiByValue

### Community 80 - "Delivery"
Cohesion: 0.33
Nodes (5): Delivery, Delivered, Failed, Queued, Sent

### Community 99 - "AwareRadio"
Cohesion: 0.14
Nodes (4): use(), AwareRadio, DiscoverySessionCallback, DiscoverySessionCallback

### Community 103 - "Link"
Cohesion: 0.18
Nodes (6): Link, Phase, Broken, Handshake, Open, State

### Community 104 - "shard/mod.rs"
Cohesion: 0.17
Nodes (19): Hash, sha256(), any_two_shards_can_be_lost(), corrupt_shards_count_as_missing(), DATA_SHARDS, empty_payload_and_mixed_manifests_are_refused(), PARITY_SHARDS, reconstruct() (+11 more)

### Community 106 - "ConversationScreen.kt"
Cohesion: 0.07
Nodes (17): Attachment, Chat, Message, Route, Direct, Queued, Relayed, searchChats() (+9 more)

### Community 107 - "kotlin"
Cohesion: 0.11
Nodes (5): CoreInterface, FfiConverterOptionalByteArray, FfiConverterOptionalString, FfiConverterSequenceString, LinkInterface

### Community 108 - "only_message"
Cohesion: 0.31
Nodes (14): beacons_spread_and_count_hops(), befriend(), broken_or_hostile_links_die(), call_signals_cross_between_contacts_on_wifi_only(), connect(), conservation_still_sends_and_relays(), message_crosses_the_smallest_and_largest_packets(), nothing_goes_to_a_device_that_never_met_the_recipient() (+6 more)

### Community 109 - "UniffiLib"
Cohesion: 0.06
Nodes (3): uniffiEnsureInitialized(), UniffiLib, UniffiRustFutureContinuationCallback

### Community 110 - "SocketPipe"
Cohesion: 0.10
Nodes (4): MediaBridge, Outside, SocketPipe, Phase 6A calls

### Community 111 - "Delivery"
Cohesion: 0.16
Nodes (9): Delivery, DELIVERED, FAILED, QUEUED, SENT, FfiConverterSequenceTypeMessageRecord, FfiConverterTypeDelivery, FfiConverterTypeMessageRecord (+1 more)

### Community 114 - "StorageKey.kt"
Cohesion: 0.15
Nodes (4): createWrappingKey(), openCore(), storageKey(), wrappingKey()

### Community 115 - "CallSignal"
Cohesion: 0.24
Nodes (8): CallSignal, Answer, Camera, Hangup, IceCandidate, Offer, FfiConverterOptionalTypeCallSignal, FfiConverterTypeCallSignal

### Community 116 - "CallSignal"
Cohesion: 0.14
Nodes (13): CallSignal, Answer, Camera, Hangup, IceCandidate, Offer, HangupReason, Busy (+5 more)

### Community 130 - "DirectRadio"
Cohesion: 0.22
Nodes (5): newToken(), attempt(), AdvertiseCallback, DirectRadio, Group

### Community 132 - ".handle_frame"
Cohesion: 0.26
Nodes (6): flood_of_relayed_messages_never_blocks_ours(), Outcome, Delivered, Refused, Relayed, Reader

### Community 133 - "UniffiCleaner"
Cohesion: 0.31
Nodes (5): create(), UniffiCleaner, Cleanable, UniffiJnaCleanable, UniffiJnaCleaner

### Community 135 - "CallPhase"
Cohesion: 0.29
Nodes (7): CallPhase, Calling, Connected, Connecting, Ended, Reconnecting, Ringing

### Community 137 - "Step"
Cohesion: 0.29
Nodes (7): Step, Connected, Mtu, Services, Signal, Subscribed, Written

### Community 140 - "Roadmap"
Cohesion: 0.40
Nodes (4): Optional later: gateway bridge, Phase 6: browser chat over a local hotspot, Quick UI extra: SMS fallback, Roadmap

## Knowledge Gaps
- **126 isolated node(s):** `Ringing`, `Calling`, `Connecting`, `Connected`, `Reconnecting` (+121 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 631 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **91 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `PeerId` connect `CommunityDoc` to `db/mod.rs`, `.handle_frame`, `Link`, `shard/mod.rs`, `crypto/mod.rs`, `PeerId`, `.save_routes`, `ffi.rs`, `Core`, `link.rs`, `Result`, `SharedDb`?**
  _High betweenness centrality (0.057) - this node is a cross-community bridge._
- **What connects `Ringing`, `Calling`, `Connecting` to the rest of the system?**
  _126 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ChatsScreen.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.059932659932659935 - nodes in this community are weakly interconnected._
- **Why does `DeviceTier` connect `nexus_core.kt` to `Components.kt`, `NexusCoreRepository.kt`, `CoreTest.kt`, `WebRtcMedia.kt`?**
  _High betweenness centrality (0.051) - this node is a cross-community bridge._
- **Should `db/mod.rs` be split into smaller, more focused modules?**
  _Cohesion score 0.08403361344537816 - nodes in this community are weakly interconnected._
- **Why does `Radio` connect `Radio` to `ChatsScreen.kt`, `AwareRadio.kt`, `MeshService`, `MeshService.kt`, `SocketPipe`, `CoreTest.kt`, `Mesh.kt`, `BleRadio.kt`?**
  _High betweenness centrality (0.046) - this node is a cross-community bridge._
- **Should `NexusApp.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.06183574879227053 - nodes in this community are weakly interconnected._