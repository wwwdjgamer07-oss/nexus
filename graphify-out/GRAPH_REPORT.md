# Graph Report - nexus  (2027-01-01)

## Corpus Check
- 87 files · ~94,423 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 45 file(s) not represented in the graph (top: .xml 35, (none) 4, .properties 2)
- WARNING: 45 of 134 files seen (34%) have no supported extractor and are missing from this graph entirely. It may look complete while representing only part of the codebase.

## Summary
- 2617 nodes · 6364 edges · 182 communities (65 shown, 117 thin omitted)
- Extraction: 97% EXTRACTED · 3% INFERRED · 0% AMBIGUOUS · INFERRED: 171 edges (avg confidence: 0.8)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `e3d96fc2`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- MeshWifi.kt
- Components.kt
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
- NexusApplication.kt
- phase1_db.rs
- Files.kt
- BleRadio.kt
- .handle_frame
- Call
- CargoNdkBuild
- Android.kt
- IntegrityCheckingUniffiLib
- ByteBuffer
- WorldRelay.kt
- ffi.rs
- link.rs
- LanRadio.kt
- uniffiRustCall
- NsdServiceInfo
- .get
- nexus_core.kt
- friends.rs
- Core
- LanRadio.kt
- Theme.kt
- StorageKey.kt
- DbError
- Calls
- src/mail.rs
- .write
- shard/mod.rs
- DirectRadio.kt
- CryptoError
- SocketPipe
- CoreRepository
- DhtNode
- Request
- Id
- ViewModels.kt
- VoicePlayer
- Link
- ffi/files.rs
- PeerId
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
- CallMedia
- MeshService
- device/mod.rs
- .run
- AwareRadio.kt
- CoreTest.kt
- Outcome
- SdpObserver
- PowerMode
- CallPhase
- Reach
- VideoFeed
- OwnDht
- Roadmap
- CameraSwitchHandler
- .handle_frame
- MediaTest
- CallService
- MainActivity
- UniffiCleaner
- FfiConverterUShort
- VoiceRecorder

## God Nodes (most connected - your core abstractions)
1. `UniffiLib` - 108 edges
2. `PeerId` - 87 edges
3. `Result` - 82 edges
4. `PrivateDb` - 66 edges
5. `RustBuffer` - 61 edges
6. `SharedDb` - 50 edges
7. `IntegrityCheckingUniffiLib` - 47 edges
8. `Id` - 45 edges
9. `uniffiCheckApiChecksums()` - 42 edges
10. `Calls` - 39 edges

## Surprising Connections (you probably didn't know these)
- `Phase 6A calls` --references--> `MediaBridge`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/calls/MediaBridge.kt
- `Phase 6A calls` --references--> `LanRadio`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/mesh/LanRadio.kt
- `read()` --calls--> `DeviceReadings`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/core/DeviceReader.kt → android/app/src/main/kotlin/org/nexus/app/core/Models.kt
- `DirectRadio` --calls--> `newToken()`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/mesh/DirectRadio.kt → android/app/src/main/kotlin/org/nexus/app/mesh/Android.kt
- `SocketPipe` --calls--> `CallPath`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/mesh/SocketPipe.kt → android/app/src/main/kotlin/org/nexus/app/mesh/Mesh.kt

## Import Cycles
- 1-file cycle: `nexus-core/src/crypto/mod.rs -> nexus-core/src/crypto/mod.rs`
- 2-file cycle: `nexus-core/src/db/mod.rs -> nexus-core/src/db/signed.rs -> nexus-core/src/db/mod.rs`
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/friends.rs -> nexus-core/src/ffi.rs`
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi.rs`
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/mail.rs -> nexus-core/src/ffi.rs`
- 3-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/mail.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi.rs`
- 3-file cycle: `nexus-core/src/db/files.rs -> nexus-core/src/shard/mod.rs -> nexus-core/src/db/mod.rs -> nexus-core/src/db/files.rs`

## Communities (182 total, 117 thin omitted)

### Community 1 - "Components.kt"
Cohesion: 0.10
Nodes (23): Chat, Device, Route, Direct, Internet, Queued, Relayed, CommunityAiScreen() (+15 more)

### Community 2 - "db/mod.rs"
Cohesion: 0.10
Nodes (18): every_connection_gets_the_required_pragmas(), text_enum!, MAX_BEACON_LIFETIME_MS, newer_schema_is_refused(), phase_1_databases_upgrade_without_losing_rows(), plaintext_phase_1_private_db_is_refused_untouched(), pragma(), PRIVATE_MIGRATIONS (+10 more)

### Community 3 - "NexusApp.kt"
Cohesion: 0.04
Nodes (15): DeviceViewModel, askForBluetooth(), granted(), MeshWifi, ContactDraft, NexusApp(), Tab, Ai (+7 more)

### Community 4 - "CoreError"
Cohesion: 0.10
Nodes (21): CoreError, BadKeyLength, Crypto, InvalidContact, InvalidEnvelope, InvalidFile, InvalidMessage, InvalidName (+13 more)

### Community 5 - "CLAUDE.md"
Cohesion: 0.40
Nodes (4): Current Build Order (STRICT), graphify, Non-Negotiable Architecture Constraints, Rules (Ponytail Lite)

### Community 9 - "ShareScreen.kt"
Cohesion: 0.05
Nodes (6): GuestMessage, decodeQr(), readQr(), ScanScreen(), GuestBubble(), ShareScreen()

### Community 10 - "crypto/mod.rs"
Cohesion: 0.06
Nodes (39): claiming_someone_elses_identity_fails(), connect(), each_session_has_its_own_keys(), Envelope, envelope_is_unreadable_to_anyone_but_the_recipient(), envelope_key(), ENVELOPE_OVERHEAD, envelope_round_trips_and_names_its_sender() (+31 more)

### Community 11 - "PeerId"
Cohesion: 0.11
Nodes (23): AGING_UNIT_MS, B, BETA, C, close(), encounters_follow_equation_1(), forwarding_weighs_battery_signal_and_buffer(), GAMMA (+15 more)

### Community 12 - "phase2.rs"
Cohesion: 0.14
Nodes (23): review_quarantine(), ReviewReport, beacons_are_verified_and_expire(), conservation_leaves_docs_pending(), coordinator_gives_trusted_peers_the_larger_allowance(), coordinator_promotes_only_validly_signed_docs(), db_path(), doc() (+15 more)

### Community 13 - "ffi/mail.rs"
Cohesion: 0.17
Nodes (16): dir(), carriers_learn_nothing_and_their_failures_lose_nothing(), friends(), GRACE, link(), MailReport, messages_fail_over_to_the_internet_and_back_without_duplicates(), MINUTE (+8 more)

### Community 14 - "Phase 1 audit (2026-12-31)"
Cohesion: 0.12
Nodes (16): Considered and rejected, Crates and platform, Encryption at rest for `private.db`, Helpers, LKQ split by plane, Open, Phase 1 audit (2026-12-31), Phase 2 hardening (+8 more)

### Community 16 - "PhoneInvite.kt"
Cohesion: 0.07
Nodes (16): AddContactDialog(), MyCodeSheet(), Choice(), composeSms(), contactCodeIn(), invitation(), inviteLink(), inviteWithQr() (+8 more)

### Community 17 - "LocalSharing.kt"
Cohesion: 0.10
Nodes (17): sameNetwork(), credentials(), escaped(), Hotspot, Failed, Off, On, Starting (+9 more)

### Community 19 - "CoreRepository"
Cohesion: 0.08
Nodes (22): Answer, Contact, Gateway, MeshState, Neighbour, Radio, Ble, Lan (+14 more)

### Community 21 - "Gateway.kt"
Cohesion: 0.05
Nodes (15): connectTarget(), Gateway, Budget, Dht, Key, Stream, parseTarget(), readHead() (+7 more)

### Community 22 - "Result"
Cohesion: 0.10
Nodes (5): Conversation, Message, Peer, PrivateDb, Route

### Community 23 - "SharedDb"
Cohesion: 0.08
Nodes (19): apply_limits(), counters_always_equal_the_real_sums(), NotPending, WalUnavailable, lkq_item(), LkqItem, LkqKind, EmbeddingSync (+11 more)

### Community 25 - "phase1_db.rs"
Cohesion: 0.17
Nodes (19): byte_caps_are_enforced(), CONVERSATION, crash_child(), databases_are_isolated(), envelope(), foreign_keys_are_enforced(), fresh_dir(), late_acknowledgement_cannot_delete_a_newer_item() (+11 more)

### Community 27 - "Files.kt"
Cohesion: 0.18
Nodes (6): compressPhoto(), decodeOnAndroid8(), openFile(), photoSize(), readAttachment(), readFile()

### Community 28 - "BleRadio.kt"
Cohesion: 0.06
Nodes (17): BleRadio, AdvertiseCallback, Client, ScanCallback, Seen, Server, ServerPipe, Step (+9 more)

### Community 30 - "Call"
Cohesion: 0.09
Nodes (10): CallActions, CallScreen(), Controls(), IncomingControls(), Labelled(), Preview(), Round(), Status() (+2 more)

### Community 44 - "Android.kt"
Cohesion: 0.11
Nodes (7): deviceReadings(), BroadcastReceiver, read(), bluetoothOn(), broadcasts(), BroadcastReceiver, wifiOn()

### Community 45 - "IntegrityCheckingUniffiLib"
Cohesion: 0.09
Nodes (3): IntegrityCheckingUniffiLib, uniffiCheckApiChecksums(), uniffiCheckContractApiVersion()

### Community 46 - "ByteBuffer"
Cohesion: 0.06
Nodes (9): FfiConverter, FfiConverterBoolean, FfiConverterDouble, FfiConverterLong, FfiConverterShort, FfiConverterString, FfiConverterUByte, FfiConverterUInt (+1 more)

### Community 47 - "WorldRelay.kt"
Cohesion: 0.12
Nodes (8): Dht, RelayState, Friend, NoInternet, Off, Own, Paused, WorldRelay

### Community 48 - "ffi.rs"
Cohesion: 0.06
Nodes (39): verify_key_proof(), Delivery, Delivered, Failed, Queued, Sent, SharedCounts, bad_input_is_refused() (+31 more)

### Community 49 - "link.rs"
Cohesion: 0.05
Nodes (36): ACK, ACK_TIMEOUT_MS, BEACON, CALL_ANSWER, CALL_CAMERA, CALL_CANDIDATE, CALL_DIRECT, CALL_HANGUP (+28 more)

### Community 51 - "uniffiRustCall"
Cohesion: 0.26
Nodes (3): FfiConverterByteArray, FfiConverterRustBuffer, UniffiRustCallStatusBuffer

### Community 53 - "NsdServiceInfo"
Cohesion: 0.17
Nodes (3): ResolveListener, DiscoveryListener, RegistrationListener

### Community 54 - ".get"
Cohesion: 0.16
Nodes (5): FfiConverterCallbackInterface, InternalException, UniffiHandleMap, UniffiNullRustCallStatusErrorHandler, UniffiRustCallStatusErrorHandler

### Community 55 - "nexus_core.kt"
Cohesion: 0.04
Nodes (57): close(), destroy(), Disposable, findLibraryName(), ByValue, NoHandle, UniffiCallbackInterfaceClone, UniffiCallbackInterfaceFree (+49 more)

### Community 56 - "friends.rs"
Cohesion: 0.10
Nodes (12): clean_name(), Core, fits_request(), MAX_MET, MAX_REQUEST_MESSAGES, MAX_REQUEST_TEXT, MAX_REQUESTS, open_chat() (+4 more)

### Community 57 - "Core"
Cohesion: 0.27
Nodes (5): Core, Round, Stop, Failed, Unreachable

### Community 58 - "LanRadio.kt"
Cohesion: 0.14
Nodes (7): covers(), LanRadio, LocalNetwork, localNetwork(), wifi(), NetworkCallback, Phase 6A calls

### Community 60 - "StorageKey.kt"
Cohesion: 0.13
Nodes (5): Core, createWrappingKey(), openCore(), storageKey(), wrappingKey()

### Community 61 - "DbError"
Cohesion: 0.15
Nodes (13): DbError, AuthorOverAllowance, BadBeaconExpiry, CapExceeded, Crypto, GatewaysFull, IntelligencePaused, InvalidSignature (+5 more)

### Community 62 - "Calls"
Cohesion: 0.14
Nodes (6): Call, Calls, MediaState, Connected, Interrupted, DirectLink

### Community 64 - "src/mail.rs"
Cohesion: 0.18
Nodes (9): MailKeys, DAY_MS, hostile_requests_and_indexes_are_refused(), MAX_ACKS, MAX_CHUNKS, MAX_ITEM, SEALED, Target (+1 more)

### Community 66 - ".write"
Cohesion: 0.32
Nodes (4): Entry, Index, MailKeys, only_the_two_friends_share_an_address_that_changes_daily()

### Community 68 - "shard/mod.rs"
Cohesion: 0.10
Nodes (29): Hash, sha256(), FILE_PART, FILE_WAIT_MS, FILE_PRIORITY, ShardManifest, MAX_FILE, MAX_FILE_NAME (+21 more)

### Community 71 - "CryptoError"
Cohesion: 0.18
Nodes (11): CryptoError, BadRecipientKey, Decrypt, Encrypt, HandshakeIncomplete, InvalidSignature, MalformedEnvelope, MalformedHandshake (+3 more)

### Community 75 - "DhtNode"
Cohesion: 0.20
Nodes (3): DhtNode, FakeDht, MailCarrier

### Community 76 - "Request"
Cohesion: 0.29
Nodes (7): Request, GetChunk, GetIndex, PutChunk, PutIndex, signable(), SignedItem

### Community 80 - "Id"
Cohesion: 0.09
Nodes (13): FileInfo, FileState, Expired, NoRoom, Ready, Receiving, Removed, Sending (+5 more)

### Community 99 - "ViewModels.kt"
Cohesion: 0.19
Nodes (7): attempt(), markRead(), openFile(), removeFile(), send(), sendFile(), sendVoice()

### Community 103 - "Link"
Cohesion: 0.15
Nodes (9): beacon_frame(), InFlight, Link, Phase, Broken, Handshake, Open, State (+1 more)

### Community 104 - "ffi/files.rs"
Cohesion: 0.18
Nodes (6): clean_name(), Core, malformed_parts_are_refused(), names_are_made_safe(), Part<'a>, voice_ms()

### Community 105 - "PeerId"
Cohesion: 0.11
Nodes (9): PeerId, PrivateDb, Candidate, FriendRequest, Declined, Received, Sent, CommunityDoc (+1 more)

### Community 106 - "ConversationScreen.kt"
Cohesion: 0.08
Nodes (15): Message, Bubble(), CallButton(), ConversationScreen(), DeliveryTick(), FileContent(), isMoving(), isStuck() (+7 more)

### Community 107 - "kotlin"
Cohesion: 0.10
Nodes (22): `addContact`(), `addGatewayUse`(), callWithHandle(), `chats`(), `contactCode`(), CoreInterface, `declineFriend`(), `fileContent`() (+14 more)

### Community 108 - "only_message"
Cohesion: 0.15
Nodes (33): a_gateway_serves_friends_and_only_while_it_is_on(), announced_limit_really_fits(), beacons_spread_and_count_hops(), befriend(), broken_or_hostile_links_die(), call_signals_cross_between_contacts_only(), connect(), conservation_pauses_files_but_not_messages() (+25 more)

### Community 109 - "UniffiLib"
Cohesion: 0.04
Nodes (6): RustBuffer, ByReference, ByValue, uniffiEnsureInitialized(), UniffiLib, UniffiRustFutureContinuationCallback

### Community 115 - "MeshScreen.kt"
Cohesion: 0.08
Nodes (17): askForWifi(), wifiQr(), Fact(), MeshSwitch, Denied, Off, On, Section() (+9 more)

### Community 116 - "CallSignal"
Cohesion: 0.13
Nodes (14): CallSignal, Answer, Camera, Direct, Hangup, IceCandidate, Offer, Ringing (+6 more)

### Community 121 - "Mesh.kt"
Cohesion: 0.13
Nodes (6): CallMessage, CallPath, Mesh, Entry, Pipe, TunnelMessage

### Community 126 - "device/mod.rs"
Cohesion: 0.12
Nodes (10): caps_follow_tier_and_shrink_with_free_storage(), DeviceLimits, DeviceTier, High, Low, Mid, LOW_BATTERY_PCT, MB (+2 more)

### Community 130 - "AwareRadio.kt"
Cohesion: 0.07
Nodes (9): newToken(), acceptCancellable(), attempt(), AwareRadio, AttachCallback, DiscoverySessionCallback, DiscoverySessionCallback, NetworkCallback (+1 more)

### Community 131 - "CoreTest.kt"
Cohesion: 0.06
Nodes (7): MediaBridge, Outside, DeviceReadings, CoreTest, FakeMedia, Phone, stop()

### Community 132 - "Outcome"
Cohesion: 0.22
Nodes (8): flood_of_relayed_messages_never_blocks_ours(), Outcome, Delivered, FileDone, FilesPaused, Refused, Relayed, relayed_files_never_push_out_messages()

### Community 134 - "PowerMode"
Cohesion: 0.29
Nodes (6): PowerMode, Balanced, Conservation, HighPerf, device_profile(), power_mode()

### Community 135 - "CallPhase"
Cohesion: 0.29
Nodes (7): CallPhase, Calling, Connected, Connecting, Ended, Reconnecting, Ringing

### Community 136 - "Reach"
Cohesion: 0.33
Nodes (5): Reach, InternetSync, LocalMesh, MeshOutOfReach, Queued

### Community 140 - "Roadmap"
Cohesion: 0.15
Nodes (11): Built: internet gateway, Optional later: webhook bridge, Phase 6B, built: browser chat over a local hotspot, Phase 6B, built: SMS fallback, Phase 6D, built: worldwide relay over the BitTorrent DHT (BEP 44), Roadmap, Build, Features (+3 more)

### Community 142 - ".handle_frame"
Cohesion: 0.25
Nodes (7): LinkUpdate, TunnelFrame, TunnelKind, Ack, Close, Data, Open

### Community 171 - "UniffiCleaner"
Cohesion: 0.27
Nodes (5): create(), UniffiCleaner, Cleanable, UniffiJnaCleanable, UniffiJnaCleaner

## Knowledge Gaps
- **152 isolated node(s):** `Ringing`, `Calling`, `Connecting`, `Connected`, `Reconnecting` (+147 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 803 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **117 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `ConversationScreen()` connect `ConversationScreen.kt` to `Components.kt`, `AwareRadio.kt`, `NexusApp.kt`, `Android.kt`, `ffi/mail.rs`, `PhoneInvite.kt`, `VoiceRecorder`, `.get`?**
  _High betweenness centrality (0.147) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `PeerId` (e.g. with `.receive_part()` and `message()`) actually correct?**
  _`PeerId` has 2 INFERRED edges - model-reasoned connections that need verification._
- **What connects `Ringing`, `Calling`, `Connecting` to the rest of the system?**
  _152 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `MeshWifi.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.12857142857142856 - nodes in this community are weakly interconnected._
- **Why does `Core` connect `StorageKey.kt` to `CoreTest.kt`, `kotlin`, `MediaTest.kt`, `nexus_core.kt`, `NexusCoreRepository.kt`?**
  _High betweenness centrality (0.068) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `PrivateDb` (e.g. with `.file_record()` and `.receive_part()`) actually correct?**
  _`PrivateDb` has 2 INFERRED edges - model-reasoned connections that need verification._
- **Should `Components.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.10083256244218317 - nodes in this community are weakly interconnected._