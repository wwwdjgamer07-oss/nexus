# Graph Report - nexus  (2026-12-31)

## Corpus Check
- 55 files · ~47,071 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 30 file(s) not represented in the graph (top: .xml 22, (none) 2, .properties 2)
- WARNING: 30 of 85 files seen (35%) have no supported extractor and are missing from this graph entirely. It may look complete while representing only part of the codebase.

## Summary
- 1696 nodes · 4025 edges · 130 communities (62 shown, 68 thin omitted)
- Extraction: 98% EXTRACTED · 2% INFERRED · 0% AMBIGUOUS · INFERRED: 66 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `64af4e50`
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
- Core
- crypto/mod.rs
- PeerId
- phase2.rs
- CommunityDoc
- CoreTest
- ffi.rs
- Components.kt
- ConversationScreen.kt
- UniffiLib
- ViewModels.kt
- Theme.kt
- Result
- SharedDb
- StorageKey.kt
- Radio
- nexus_core.kt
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
- FfiConverter
- StatusRecord
- Callback
- ByValue
- UniffiRustCallStatus
- BleRadio.kt
- ChatRecord
- .run
- ForeignBytes
- nexus_core.kt
- GatewayRecord
- JvmField
- DeviceProfile
- DeviceTier
- DirectRadio.kt
- LkqKind
- FfiConverterUByte
- FfiConverterUInt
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
- AwareRadio.kt
- Link
- shard/mod.rs
- MainActivity.kt
- ChatsScreen.kt
- kotlin
- only_message
- UniffiRustFutureContinuationCallback
- SocketPipe
- MessageRecord
- LkqKind
- Repo
- FfiConverterByteArray
- LinkUpdate
- ScanCallback

## God Nodes (most connected - your core abstractions)
1. `UniffiLib` - 81 edges
2. `Result` - 70 edges
3. `PeerId` - 56 edges
4. `PrivateDb` - 48 edges
5. `RustBuffer` - 44 edges
6. `SharedDb` - 44 edges
7. `Core` - 31 edges
8. `Link` - 29 edges
9. `FfiConverterRustBuffer` - 27 edges
10. `UniffiRustCallStatus` - 27 edges

## Surprising Connections (you probably didn't know these)
- `Phase 5 transport` --references--> `Link`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/core/ffi/nexus_core.kt
- `read()` --calls--> `DeviceReadings`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/core/DeviceReader.kt → android/app/src/main/kotlin/org/nexus/app/core/Models.kt
- `DirectRadio` --calls--> `newToken()`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/mesh/DirectRadio.kt → android/app/src/main/kotlin/org/nexus/app/mesh/Android.kt
- `NexusApp()` --calls--> `Notice()`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/ui/NexusApp.kt → android/app/src/main/kotlin/org/nexus/app/ui/Components.kt
- `ChatsScreen()` --calls--> `AddContactDialog()`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/ui/chats/ChatsScreen.kt → android/app/src/main/kotlin/org/nexus/app/ui/chats/AddContactDialog.kt

## Import Cycles
- 2-file cycle: `nexus-core/src/db/mod.rs -> nexus-core/src/db/signed.rs -> nexus-core/src/db/mod.rs`

## Communities (130 total, 68 thin omitted)

### Community 1 - "phase1_db.rs"
Cohesion: 0.15
Nodes (19): byte_caps_are_enforced(), CONVERSATION, crash_child(), databases_are_isolated(), envelope(), foreign_keys_are_enforced(), fresh_dir(), late_acknowledgement_cannot_delete_a_newer_item() (+11 more)

### Community 2 - "db/mod.rs"
Cohesion: 0.09
Nodes (17): every_connection_gets_the_required_pragmas(), text_enum!, MAX_BEACON_LIFETIME_MS, newer_schema_is_refused(), phase_1_databases_upgrade_without_losing_rows(), plaintext_phase_1_private_db_is_refused_untouched(), pragma(), PRIVATE_MIGRATIONS (+9 more)

### Community 3 - "NexusApp.kt"
Cohesion: 0.07
Nodes (15): CoreRepository, CommunityAiViewModel, DeviceViewModel, MeshViewModel, NexusApp(), Tab, Ai, Chats (+7 more)

### Community 4 - "DbError"
Cohesion: 0.06
Nodes (38): CryptoError, BadRecipientKey, Decrypt, Encrypt, HandshakeIncomplete, InvalidSignature, MalformedEnvelope, MalformedHandshake (+30 more)

### Community 5 - "CLAUDE.md"
Cohesion: 0.40
Nodes (4): Current Build Order (STRICT), graphify, Non-Negotiable Architecture Constraints, Rules (Ponytail Lite)

### Community 9 - "Core"
Cohesion: 0.13
Nodes (5): Core, Disposable, FfiConverterTypeCore, findLibraryName(), use()

### Community 10 - "crypto/mod.rs"
Cohesion: 0.06
Nodes (37): claiming_someone_elses_identity_fails(), connect(), each_session_has_its_own_keys(), Envelope, envelope_is_unreadable_to_anyone_but_the_recipient(), envelope_key(), ENVELOPE_OVERHEAD, envelope_round_trips_and_names_its_sender() (+29 more)

### Community 11 - "PeerId"
Cohesion: 0.10
Nodes (24): AGING_UNIT_MS, B, BETA, C, close(), encounters_follow_equation_1(), forwarding_weighs_battery_signal_and_buffer(), GAMMA (+16 more)

### Community 12 - "phase2.rs"
Cohesion: 0.14
Nodes (22): review_quarantine(), beacons_are_verified_and_expire(), conservation_leaves_docs_pending(), coordinator_gives_trusted_peers_the_larger_allowance(), coordinator_promotes_only_validly_signed_docs(), db_path(), doc(), doc_of() (+14 more)

### Community 13 - "CommunityDoc"
Cohesion: 0.12
Nodes (8): PeerId, SealedIdentity, Signature, Candidate, Conversation, QuarantineItem, CommunityDoc, GatewayBeacon

### Community 14 - "CoreTest"
Cohesion: 0.10
Nodes (21): DeviceReadings, check(), CoreTest, Phone, TestPipe, Considered and rejected, Crates and platform, Encryption at rest for `private.db` (+13 more)

### Community 15 - "ffi.rs"
Cohesion: 0.09
Nodes (16): CONTACT_PREFIX, DAY, device_limits(), device_profile(), dir(), GatewayRecord, HEADER, MAX_NAME_CHARS (+8 more)

### Community 16 - "Components.kt"
Cohesion: 0.15
Nodes (22): Device, CommunityAiScreen(), ChatsScreen(), ConversationScreen(), Avatar(), Composer(), ConservationBanner(), DeviceBadge() (+14 more)

### Community 17 - "ConversationScreen.kt"
Cohesion: 0.16
Nodes (6): Attachment, Message, Bubble(), DeliveryTick(), ShardProgress(), timeLabel()

### Community 18 - "UniffiLib"
Cohesion: 0.05
Nodes (5): RustBuffer, ByReference, ByValue, uniffiEnsureInitialized(), UniffiLib

### Community 19 - "ViewModels.kt"
Cohesion: 0.31
Nodes (3): attempt(), ChatsViewModel, AddContactDialog()

### Community 22 - "Result"
Cohesion: 0.16
Nodes (7): Id, Message, Peer, private_text_is_unreadable_on_disk_and_bound_to_its_row(), PrivateDb, Result, Route

### Community 23 - "SharedDb"
Cohesion: 0.14
Nodes (7): counters_always_equal_the_real_sums(), NotPending, require_intelligence(), ShardManifest, SharedCounts, SharedDb, usage()

### Community 24 - "StorageKey.kt"
Cohesion: 0.07
Nodes (9): deviceReadings(), BroadcastReceiver, read(), createWrappingKey(), storageKey(), wrappingKey(), broadcasts(), BroadcastReceiver (+1 more)

### Community 25 - "Radio"
Cohesion: 0.12
Nodes (18): Contact, Gateway, MeshState, Neighbour, Radio, Ble, WifiAware, WifiDirect (+10 more)

### Community 26 - "nexus_core.kt"
Cohesion: 0.13
Nodes (6): FfiConverterBoolean, InternalException, UniffiHandleMap, UniffiNullRustCallStatusErrorHandler, UniffiRustCallStatusBuffer, UniffiRustCallStatusErrorHandler

### Community 28 - "BleRadio"
Cohesion: 0.08
Nodes (14): BleRadio, AdvertiseCallback, Client, Seen, Server, ServerPipe, Step, Connected (+6 more)

### Community 29 - "device/mod.rs"
Cohesion: 0.11
Nodes (13): caps_follow_tier_and_shrink_with_free_storage(), DeviceLimits, DeviceProfile, DeviceTier, High, Low, Mid, LOW_BATTERY_PCT (+5 more)

### Community 30 - "FfiConverterRustBuffer"
Cohesion: 0.13
Nodes (8): FfiConverterOptionalByteArray, FfiConverterOptionalString, FfiConverterRustBuffer, FfiConverterSequenceString, FfiConverterSequenceTypePeerRecord, FfiConverterTypeDeviceProfile, FfiConverterTypePeerRecord, PeerRecord

### Community 45 - "IntegrityCheckingUniffiLib"
Cohesion: 0.16
Nodes (3): IntegrityCheckingUniffiLib, uniffiCheckApiChecksums(), uniffiCheckContractApiVersion()

### Community 46 - "ByteBuffer"
Cohesion: 0.10
Nodes (9): Delivery, DELIVERED, FAILED, QUEUED, SENT, FfiConverterDouble, FfiConverterShort, FfiConverterTypeDelivery (+1 more)

### Community 47 - "Link"
Cohesion: 0.21
Nodes (8): `deviceLimits`(), DeviceProfile, `deviceProfile`(), FfiConverterTypeLink, Link, `powerMode`(), uniffiRustCall(), uniffiRustCallWithError()

### Community 48 - "Core"
Cohesion: 0.13
Nodes (15): bad_input_is_refused(), ChatRecord, Core, data_survives_reopening_and_needs_the_right_key(), expired_message_is_shown_as_failed(), flush(), from_hex(), lock() (+7 more)

### Community 49 - "link.rs"
Cohesion: 0.07
Nodes (24): ACK, ACK_TIMEOUT_MS, BEACON, DEFAULT_RSSI, flood_of_relayed_messages_never_blocks_ours(), HELLO, HELLO_INTERVAL_MS, MAX_ENVELOPE (+16 more)

### Community 50 - "CoreTest.kt"
Cohesion: 0.08
Nodes (5): StorageKeyTest, PowerMode, BALANCED, CONSERVATION, HIGH_PERF

### Community 51 - "CoreException"
Cohesion: 0.23
Nodes (14): CoreException, BadKeyLength, Crypto, InvalidContact, InvalidEnvelope, InvalidMessage, InvalidName, Protocol (+6 more)

### Community 52 - "FfiConverter"
Cohesion: 0.14
Nodes (3): FfiConverter, FfiConverterLong, FfiConverterULong

### Community 53 - "StatusRecord"
Cohesion: 0.33
Nodes (4): FfiConverterTypeSharedCounts, FfiConverterTypeStatusRecord, SharedCounts, StatusRecord

### Community 54 - "Callback"
Cohesion: 0.18
Nodes (5): UniffiCallbackInterfaceClone, UniffiCallbackInterfaceFree, UniffiForeignFutureCompleteI32, UniffiForeignFutureCompleteI64, UniffiForeignFutureDroppedCallback

### Community 55 - "ByValue"
Cohesion: 0.20
Nodes (7): ByValue, UniffiForeignFutureCompleteF32, UniffiByValue, UniffiForeignFutureResultF32, UniffiByValue, UniffiByValue, UniffiByValue

### Community 56 - "UniffiRustCallStatus"
Cohesion: 0.27
Nodes (5): uniffiHandleCallError(), UniffiRustCallStatus, ByValue, uniffiTraitInterfaceCall(), uniffiTraitInterfaceCallWithError()

### Community 58 - "ChatRecord"
Cohesion: 0.39
Nodes (3): ChatRecord, FfiConverterSequenceTypeChatRecord, FfiConverterTypeChatRecord

### Community 61 - "nexus_core.kt"
Cohesion: 0.11
Nodes (9): create(), DeviceLimits, FfiConverterTypeDeviceLimits, NoHandle, UniffiCleaner, Cleanable, UniffiJnaCleanable, UniffiJnaCleaner (+1 more)

### Community 62 - "GatewayRecord"
Cohesion: 0.39
Nodes (3): FfiConverterSequenceTypeGatewayRecord, FfiConverterTypeGatewayRecord, GatewayRecord

### Community 63 - "JvmField"
Cohesion: 0.28
Nodes (4): UniffiForeignFutureDroppedCallbackStruct, UniffiForeignFutureResultI32, UniffiForeignFutureResultI64, UniffiByValue

### Community 64 - "DeviceProfile"
Cohesion: 0.33
Nodes (3): apply_limits(), migrate(), open()

### Community 65 - "DeviceTier"
Cohesion: 0.32
Nodes (5): DeviceTier, HIGH, LOW, MID, FfiConverterTypeDeviceTier

### Community 66 - "DirectRadio.kt"
Cohesion: 0.13
Nodes (3): attempt(), DirectRadio, Group

### Community 67 - "LkqKind"
Cohesion: 0.32
Nodes (5): FfiConverterTypeLkqKind, LkqKind, EMBEDDING_SYNC, INTEL_DOC, USER_MESSAGE

### Community 70 - "MeshService.kt"
Cohesion: 0.08
Nodes (4): onReadings(), openCore(), MeshService, NexusApplication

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

### Community 99 - "AwareRadio.kt"
Cohesion: 0.07
Nodes (7): newToken(), acceptCancellable(), AwareRadio, AttachCallback, DiscoverySessionCallback, DiscoverySessionCallback, NetworkCallback

### Community 103 - "Link"
Cohesion: 0.17
Nodes (7): Link, Phase, Broken, Handshake, Open, Reader, State

### Community 104 - "shard/mod.rs"
Cohesion: 0.17
Nodes (19): Hash, sha256(), any_two_shards_can_be_lost(), corrupt_shards_count_as_missing(), DATA_SHARDS, empty_payload_and_mixed_manifests_are_refused(), PARITY_SHARDS, reconstruct() (+11 more)

### Community 106 - "ChatsScreen.kt"
Cohesion: 0.12
Nodes (8): Chat, Route, Direct, Queued, Relayed, searchChats(), ChatRow(), preview()

### Community 108 - "only_message"
Cohesion: 0.26
Nodes (14): beacons_spread_and_count_hops(), befriend(), broken_or_hostile_links_die(), connect(), conservation_still_sends_and_relays(), LinkUpdate, message_crosses_the_smallest_and_largest_packets(), nothing_goes_to_a_device_that_never_met_the_recipient() (+6 more)

### Community 111 - "MessageRecord"
Cohesion: 0.39
Nodes (3): FfiConverterSequenceTypeMessageRecord, FfiConverterTypeMessageRecord, MessageRecord

### Community 112 - "LkqKind"
Cohesion: 0.29
Nodes (6): lkq_item(), LkqItem, LkqKind, EmbeddingSync, IntelDoc, UserMessage

### Community 113 - "Repo"
Cohesion: 0.47
Nodes (5): Answer, Repo, Private, Shared, AiState

## Knowledge Gaps
- **100 isolated node(s):** `Direct`, `Relayed`, `Queued`, `WifiAware`, `WifiDirect` (+95 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 505 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **68 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `DeviceProfile` connect `Link` to `DeviceTier`, `MeshService.kt`, `kotlin`, `Components.kt`, `CoreTest.kt`, `StorageKey.kt`, `Radio`, `nexus_core.kt`, `FfiConverterRustBuffer`, `BleRadio.kt`?**
  _High betweenness centrality (0.058) - this node is a cross-community bridge._
- **What connects `Direct`, `Relayed`, `Queued` to the rest of the system?**
  _100 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ChatsScreen.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.06334841628959276 - nodes in this community are weakly interconnected._
- **Why does `PowerMode` connect `CoreTest.kt` to `ByteBuffer`, `Link`, `Components.kt`, `Radio`, `nexus_core.kt`?**
  _High betweenness centrality (0.057) - this node is a cross-community bridge._
- **Should `phase1_db.rs` be split into smaller, more focused modules?**
  _Cohesion score 0.14942528735632185 - nodes in this community are weakly interconnected._
- **Why does `Link` connect `Link` to `Core`, `kotlin`, `CoreTest`, `BleRadio.kt`, `.run`, `nexus_core.kt`, `Radio`?**
  _High betweenness centrality (0.054) - this node is a cross-community bridge._
- **Should `db/mod.rs` be split into smaller, more focused modules?**
  _Cohesion score 0.09475806451612903 - nodes in this community are weakly interconnected._