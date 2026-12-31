# Graph Report - nexus  (2026-12-31)

## Corpus Check
- 46 files · ~35,807 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 30 file(s) not represented in the graph (top: .xml 22, (none) 2, .properties 2)
- WARNING: 30 of 76 files seen (39%) have no supported extractor and are missing from this graph entirely. It may look complete while representing only part of the codebase.

## Summary
- 1314 nodes · 3105 edges · 103 communities (50 shown, 53 thin omitted)
- Extraction: 99% EXTRACTED · 1% INFERRED · 0% AMBIGUOUS · INFERRED: 34 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `cd79ee08`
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
- kotlin
- crypto/mod.rs
- PeerId
- phase2.rs
- CommunityDoc
- Phase 1 audit (2026-12-31)
- ffi.rs
- Components.kt
- ConversationScreen.kt
- UniffiLib
- ViewModels.kt
- CoreTest.kt
- Theme.kt
- Result
- SharedDb
- DeviceReader.kt
- CoreRepository
- nexus_core.kt
- RustBuffer
- device/mod.rs
- .read
- CargoNdkBuild
- IntegrityCheckingUniffiLib
- Delivery
- ByteBuffer
- StorageKey.kt
- StorageKeyTest.kt
- CoreException
- ULong
- StatusRecord
- Callback
- ByValue
- UniffiRustCallStatus
- ChatRecord
- FfiConverterString
- ForeignBytes
- OutgoingRecord
- GatewayRecord
- JvmField
- DeviceProfile
- DeviceTier
- FfiConverterRustBuffer
- LkqKind
- FfiConverterUByte
- FfiConverterUInt
- NexusApplication.kt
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

## God Nodes (most connected - your core abstractions)
1. `UniffiLib` - 75 edges
2. `Result` - 67 edges
3. `PrivateDb` - 48 edges
4. `PeerId` - 47 edges
5. `RustBuffer` - 43 edges
6. `SharedDb` - 40 edges
7. `Core` - 34 edges
8. `UniffiRustCallStatus` - 27 edges
9. `FfiConverterRustBuffer` - 26 edges
10. `Identity` - 25 edges

## Surprising Connections (you probably didn't know these)
- `read()` --calls--> `DeviceReadings`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/core/DeviceReader.kt → android/app/src/main/kotlin/org/nexus/app/core/Models.kt
- `onReadings()` --calls--> `openCore()`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/core/NexusCoreRepository.kt → android/app/src/main/kotlin/org/nexus/app/core/StorageKey.kt
- `NexusApp()` --calls--> `Notice()`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/ui/NexusApp.kt → android/app/src/main/kotlin/org/nexus/app/ui/Components.kt
- `ChatsScreen()` --calls--> `AddContactDialog()`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/ui/chats/ChatsScreen.kt → android/app/src/main/kotlin/org/nexus/app/ui/chats/AddContactDialog.kt
- `parse_contact()` --calls--> `verify_key_proof()`  [INFERRED]
  nexus-core/src/ffi.rs → nexus-core/src/crypto/mod.rs

## Import Cycles
- 2-file cycle: `nexus-core/src/db/mod.rs -> nexus-core/src/db/signed.rs -> nexus-core/src/db/mod.rs`

## Communities (103 total, 53 thin omitted)

### Community 1 - "phase1_db.rs"
Cohesion: 0.17
Nodes (19): byte_caps_are_enforced(), CONVERSATION, crash_child(), databases_are_isolated(), envelope(), foreign_keys_are_enforced(), fresh_dir(), late_acknowledgement_cannot_delete_a_newer_item() (+11 more)

### Community 2 - "db/mod.rs"
Cohesion: 0.09
Nodes (21): every_connection_gets_the_required_pragmas(), lkq_item(), LkqItem, text_enum!, MAX_BEACON_LIFETIME_MS, newer_schema_is_refused(), phase_1_databases_upgrade_without_losing_rows(), plaintext_phase_1_private_db_is_refused_untouched() (+13 more)

### Community 3 - "NexusApp.kt"
Cohesion: 0.06
Nodes (13): DeviceViewModel, MeshViewModel, MainActivity, NexusApp(), Tab, Ai, Chats, Mesh (+5 more)

### Community 4 - "DbError"
Cohesion: 0.06
Nodes (35): CryptoError, BadRecipientKey, Decrypt, Encrypt, HandshakeIncomplete, InvalidSignature, MalformedEnvelope, MalformedHandshake (+27 more)

### Community 5 - "CLAUDE.md"
Cohesion: 0.40
Nodes (4): Current Build Order (STRICT), graphify, Non-Negotiable Architecture Constraints, Rules (Ponytail Lite)

### Community 9 - "kotlin"
Cohesion: 0.08
Nodes (22): Core, CoreInterface, create(), `deviceLimits`(), DeviceProfile, `deviceProfile`(), Disposable, FfiConverterTypeCore (+14 more)

### Community 10 - "crypto/mod.rs"
Cohesion: 0.05
Nodes (38): claiming_someone_elses_identity_fails(), connect(), each_session_has_its_own_keys(), Envelope, envelope_is_unreadable_to_anyone_but_the_recipient(), envelope_key(), ENVELOPE_OVERHEAD, envelope_round_trips_and_names_its_sender() (+30 more)

### Community 11 - "PeerId"
Cohesion: 0.07
Nodes (44): Hash, PeerId, sha256(), ShardManifest, AGING_UNIT_MS, B, BETA, C (+36 more)

### Community 12 - "phase2.rs"
Cohesion: 0.12
Nodes (23): review_quarantine(), ReviewReport, beacons_are_verified_and_expire(), conservation_leaves_docs_pending(), coordinator_gives_trusted_peers_the_larger_allowance(), coordinator_promotes_only_validly_signed_docs(), db_path(), doc() (+15 more)

### Community 13 - "CommunityDoc"
Cohesion: 0.21
Nodes (3): Signature, CommunityDoc, GatewayBeacon

### Community 14 - "Phase 1 audit (2026-12-31)"
Cohesion: 0.12
Nodes (15): Considered and rejected, Crates and platform, Encryption at rest for `private.db`, Helpers, LKQ split by plane, Open, Phase 1 audit (2026-12-31), Phase 2 hardening (+7 more)

### Community 15 - "ffi.rs"
Cohesion: 0.08
Nodes (34): ChatRecord, conservation_still_sends_messages(), CONTACT_PREFIX, Core, data_survives_reopening_and_needs_the_right_key(), DAY, device_limits(), device_profile() (+26 more)

### Community 16 - "Components.kt"
Cohesion: 0.17
Nodes (18): Device, CommunityAiScreen(), ChatsScreen(), ConversationScreen(), Avatar(), Composer(), ConservationBanner(), DeviceBadge() (+10 more)

### Community 17 - "ConversationScreen.kt"
Cohesion: 0.13
Nodes (10): Attachment, Chat, Message, searchChats(), ChatRow(), preview(), Bubble(), DeliveryTick() (+2 more)

### Community 18 - "UniffiLib"
Cohesion: 0.06
Nodes (3): uniffiEnsureInitialized(), UniffiLib, UniffiRustFutureContinuationCallback

### Community 19 - "ViewModels.kt"
Cohesion: 0.15
Nodes (3): attempt(), ChatsViewModel, AddContactDialog()

### Community 20 - "CoreTest.kt"
Cohesion: 0.14
Nodes (4): DeviceReadings, onReadings(), CoreTest, Phone

### Community 22 - "Result"
Cohesion: 0.14
Nodes (7): Conversation, Id, Message, Peer, PrivateDb, Result, Route

### Community 23 - "SharedDb"
Cohesion: 0.11
Nodes (10): counters_always_equal_the_real_sums(), NotPending, LkqKind, EmbeddingSync, IntelDoc, UserMessage, QuarantineItem, SharedCounts (+2 more)

### Community 24 - "DeviceReader.kt"
Cohesion: 0.16
Nodes (3): deviceReadings(), BroadcastReceiver, read()

### Community 25 - "CoreRepository"
Cohesion: 0.09
Nodes (19): CoreRepository, Answer, Contact, Gateway, Link, MeshState, Radio, Ble (+11 more)

### Community 26 - "nexus_core.kt"
Cohesion: 0.11
Nodes (7): InternalException, NoHandle, UniffiHandleMap, UniffiNullRustCallStatusErrorHandler, UniffiRustCallStatusBuffer, UniffiRustCallStatusErrorHandler, UniffiWithHandle

### Community 27 - "RustBuffer"
Cohesion: 0.11
Nodes (3): RustBuffer, ByReference, ByValue

### Community 29 - "device/mod.rs"
Cohesion: 0.11
Nodes (13): caps_follow_tier_and_shrink_with_free_storage(), DeviceLimits, DeviceProfile, DeviceTier, High, Low, Mid, LOW_BATTERY_PCT (+5 more)

### Community 30 - ".read"
Cohesion: 0.20
Nodes (6): DeviceLimits, FfiConverterOptionalString, FfiConverterSequenceTypePeerRecord, FfiConverterTypeDeviceLimits, FfiConverterTypePeerRecord, PeerRecord

### Community 45 - "IntegrityCheckingUniffiLib"
Cohesion: 0.19
Nodes (3): IntegrityCheckingUniffiLib, uniffiCheckApiChecksums(), uniffiCheckContractApiVersion()

### Community 46 - "Delivery"
Cohesion: 0.16
Nodes (9): Delivery, DELIVERED, FAILED, QUEUED, SENT, FfiConverterSequenceTypeMessageRecord, FfiConverterTypeDelivery, FfiConverterTypeMessageRecord (+1 more)

### Community 48 - "ByteBuffer"
Cohesion: 0.14
Nodes (3): FfiConverterBoolean, FfiConverterLong, FfiConverterTypeDeviceProfile

### Community 49 - "StorageKey.kt"
Cohesion: 0.15
Nodes (3): createWrappingKey(), storageKey(), wrappingKey()

### Community 51 - "CoreException"
Cohesion: 0.26
Nodes (12): CoreException, BadKeyLength, Crypto, InvalidContact, InvalidEnvelope, InvalidMessage, InvalidName, Storage (+4 more)

### Community 53 - "StatusRecord"
Cohesion: 0.29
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

### Community 61 - "OutgoingRecord"
Cohesion: 0.39
Nodes (3): FfiConverterOptionalTypeOutgoingRecord, FfiConverterTypeOutgoingRecord, OutgoingRecord

### Community 62 - "GatewayRecord"
Cohesion: 0.39
Nodes (3): FfiConverterSequenceTypeGatewayRecord, FfiConverterTypeGatewayRecord, GatewayRecord

### Community 63 - "JvmField"
Cohesion: 0.28
Nodes (4): UniffiForeignFutureDroppedCallbackStruct, UniffiForeignFutureResultI32, UniffiForeignFutureResultI64, UniffiByValue

### Community 64 - "DeviceProfile"
Cohesion: 0.36
Nodes (4): apply_limits(), WalUnavailable, migrate(), open()

### Community 65 - "DeviceTier"
Cohesion: 0.32
Nodes (5): DeviceTier, HIGH, LOW, MID, FfiConverterTypeDeviceTier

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
Cohesion: 0.40
Nodes (5): Delivery, Delivered, Failed, Queued, Sent

## Knowledge Gaps
- **78 isolated node(s):** `Direct`, `Relayed`, `Queued`, `WifiAware`, `WifiDirect` (+73 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 415 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **53 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Delivery` connect `Delivery` to `CoreRepository`, `nexus_core.kt`, `CoreTest.kt`, `ConversationScreen.kt`?**
  _High betweenness centrality (0.129) - this node is a cross-community bridge._
- **What connects `Direct`, `Relayed`, `Queued` to the rest of the system?**
  _78 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ChatsScreen.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.05764145954521417 - nodes in this community are weakly interconnected._
- **Why does `PowerMode` connect `kotlin` to `Components.kt`, `StorageKeyTest.kt`, `CoreTest.kt`, `CoreRepository`, `nexus_core.kt`?**
  _High betweenness centrality (0.111) - this node is a cross-community bridge._
- **Should `db/mod.rs` be split into smaller, more focused modules?**
  _Cohesion score 0.09365079365079365 - nodes in this community are weakly interconnected._
- **Why does `DeviceTier` connect `DeviceTier` to `Components.kt`, `kotlin`, `nexus_core.kt`, `CoreTest.kt`?**
  _High betweenness centrality (0.096) - this node is a cross-community bridge._
- **Should `NexusApp.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.05877551020408163 - nodes in this community are weakly interconnected._