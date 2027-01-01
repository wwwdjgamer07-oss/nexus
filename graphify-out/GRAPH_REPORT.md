# Graph Report - nexus  (2027-01-01)

## Corpus Check
- 99 files · ~129,815 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 46 file(s) not represented in the graph (top: .xml 36, (none) 4, .properties 2)

## Summary
- 2839 nodes · 6933 edges · 212 communities (79 shown, 133 thin omitted)
- Extraction: 97% EXTRACTED · 3% INFERRED · 0% AMBIGUOUS · INFERRED: 199 edges (avg confidence: 0.81)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `f9d7e9ed`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- MeshWifi.kt
- ChatsScreen.kt
- db/mod.rs
- NexusApp.kt
- CoreError
- CLAUDE.md
- .claude/CLAUDE.md
- nexus-core
- MeshScreen.kt
- crypto/mod.rs
- RoutingTable
- phase2.rs
- ffi/mail.rs
- Phase 1 audit (2026-12-31)
- PhoneInvite.kt
- LocalSharing.kt
- nexus_core.kt
- CoreRepository
- Gateway.kt
- Result
- SharedDb
- MediaDrawer.kt
- CallScreen.kt
- MeshService.kt
- Files.kt
- Server
- .handle_frame
- Call
- CargoNdkBuild
- DeviceReader.kt
- IntegrityCheckingUniffiLib
- ByteBuffer
- WorldRelay.kt
- ffi.rs
- link.rs
- ShareServer.kt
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
- CallPhase
- phase1_db.rs
- .write
- ffi/files.rs
- WebRtcMedia.kt
- DirectRadio.kt
- CoreError
- Step
- CoreRepository
- DhtNode
- StickerFiles.kt
- Id
- FileState
- VoicePlayer
- Link
- CallMedia
- PeerId
- ConversationScreen.kt
- kotlin
- only_message
- UniffiLib
- WebRtcMedia
- Observer
- CallSignal
- ForeignBytes
- Mesh.kt
- ffi/stickers.rs
- device/mod.rs
- shard/mod.rs
- AwareRadio.kt
- CoreTest.kt
- Outcome
- SdpObserver
- ViewModels.kt
- CallPath
- Phase 7: swarm AI
- CameraSwitchHandler
- .handle_frame
- MediaTest
- CallEffects.kt
- MainActivity
- CommunityDoc
- MeshService
- UniffiCleaner
- SocketPipe
- NexusApplication.kt
- StickerTab
- routing/mod.rs
- Android.kt
- from_hex
- src/mail.rs
- .run
- BleRadio
- CryptoError
- .receive_part
- Request
- FfiConverterUInt
- .scan
- to_hex
- PeerStatus

## God Nodes (most connected - your core abstractions)
1. `UniffiLib` - 115 edges
2. `PeerId` - 87 edges
3. `Result` - 83 edges
4. `RustBuffer` - 68 edges
5. `PrivateDb` - 68 edges
6. `IntegrityCheckingUniffiLib` - 54 edges
7. `SharedDb` - 51 edges
8. `uniffiCheckApiChecksums()` - 49 edges
9. `Id` - 45 edges
10. `Calls` - 39 edges

## Surprising Connections (you probably didn't know these)
- `1. The wall between the two databases` --references--> `Repo`  [INFERRED]
  docs/PHASE7_SWARM_AI.md → android/app/src/main/kotlin/org/nexus/app/core/Models.kt
- `Phase 6A calls` --references--> `LanRadio`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/mesh/LanRadio.kt
- `Phase 6A calls` --references--> `MediaBridge`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/calls/MediaBridge.kt
- `ChatsScreen()` --calls--> `AddContactDialog()`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/ui/chats/ChatsScreen.kt → android/app/src/main/kotlin/org/nexus/app/ui/chats/AddContactDialog.kt
- `ChatsScreen()` --calls--> `MyCodeSheet()`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/ui/chats/ChatsScreen.kt → android/app/src/main/kotlin/org/nexus/app/ui/chats/AddContactDialog.kt

## Import Cycles
- 1-file cycle: `nexus-core/src/crypto/mod.rs -> nexus-core/src/crypto/mod.rs`
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi.rs`
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/friends.rs -> nexus-core/src/ffi.rs`
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/mail.rs -> nexus-core/src/ffi.rs`
- 2-file cycle: `nexus-core/src/db/mod.rs -> nexus-core/src/db/signed.rs -> nexus-core/src/db/mod.rs`
- 3-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/files.rs -> nexus-core/src/ffi/stickers.rs -> nexus-core/src/ffi.rs`
- 3-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/mail.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi.rs`
- 3-file cycle: `nexus-core/src/db/files.rs -> nexus-core/src/shard/mod.rs -> nexus-core/src/db/mod.rs -> nexus-core/src/db/files.rs`

## Communities (212 total, 133 thin omitted)

### Community 0 - "MeshWifi.kt"
Cohesion: 0.10
Nodes (3): Internet, isPublic(), NetworkCallback

### Community 1 - "ChatsScreen.kt"
Cohesion: 0.18
Nodes (4): Chat, ChatRow(), RequestRow(), Avatar()

### Community 2 - "db/mod.rs"
Cohesion: 0.10
Nodes (21): apply_limits(), every_connection_gets_the_required_pragmas(), text_enum!, MAX_BEACON_LIFETIME_MS, migrate(), newer_schema_is_refused(), open(), phase_1_databases_upgrade_without_losing_rows() (+13 more)

### Community 3 - "NexusApp.kt"
Cohesion: 0.05
Nodes (13): DeviceViewModel, MeshWifi, ContactDraft, NexusApp(), Tab, Ai, Chats, Mesh (+5 more)

### Community 4 - "CoreError"
Cohesion: 0.14
Nodes (14): DbError, AuthorOverAllowance, BadBeaconExpiry, CapExceeded, Crypto, GatewaysFull, IntelligencePaused, InvalidSignature (+6 more)

### Community 5 - "CLAUDE.md"
Cohesion: 0.40
Nodes (4): Current Build Order (STRICT), graphify, Non-Negotiable Architecture Constraints, Rules (Ponytail Lite)

### Community 10 - "crypto/mod.rs"
Cohesion: 0.06
Nodes (38): claiming_someone_elses_identity_fails(), connect(), each_session_has_its_own_keys(), Envelope, envelope_is_unreadable_to_anyone_but_the_recipient(), envelope_key(), ENVELOPE_OVERHEAD, envelope_round_trips_and_names_its_sender() (+30 more)

### Community 11 - "RoutingTable"
Cohesion: 0.27
Nodes (8): close(), encounters_follow_equation_1(), forwarding_weighs_battery_signal_and_buffer(), invented_destinations_cannot_push_out_met_peers(), routes_age_out_and_survive_clock_rollback(), RoutingTable, table(), transitive_routes_follow_equation_3_and_ignore_bad_input()

### Community 12 - "phase2.rs"
Cohesion: 0.12
Nodes (22): review_quarantine(), beacons_are_verified_and_expire(), conservation_leaves_docs_pending(), coordinator_gives_trusted_peers_the_larger_allowance(), coordinator_promotes_only_validly_signed_docs(), db_path(), doc(), doc_of() (+14 more)

### Community 13 - "ffi/mail.rs"
Cohesion: 0.18
Nodes (17): carriers_learn_nothing_and_their_failures_lose_nothing(), Core, friends(), link(), MailReport, messages_fail_over_to_the_internet_and_back_without_duplicates(), off_or_saving_power_means_no_requests(), Reach (+9 more)

### Community 14 - "Phase 1 audit (2026-12-31)"
Cohesion: 0.12
Nodes (16): Considered and rejected, Crates and platform, Encryption at rest for `private.db`, Helpers, LKQ split by plane, Open, Phase 1 audit (2026-12-31), Phase 2 hardening (+8 more)

### Community 16 - "PhoneInvite.kt"
Cohesion: 0.13
Nodes (14): MyCodeSheet(), Choice(), composeSms(), invitation(), inviteLink(), inviteWithQr(), openWhatsApp(), PhoneContact (+6 more)

### Community 17 - "LocalSharing.kt"
Cohesion: 0.09
Nodes (19): sameNetwork(), credentials(), escaped(), Hotspot, Failed, Off, On, Starting (+11 more)

### Community 18 - "nexus_core.kt"
Cohesion: 0.12
Nodes (27): `addContact`(), `addGatewayUse`(), callWithHandle(), `chats`(), close(), `contactCode`(), `declineFriend`(), destroy() (+19 more)

### Community 19 - "CoreRepository"
Cohesion: 0.06
Nodes (30): Answer, Contact, Gateway, MeshState, Message, Neighbour, Radio, Ble (+22 more)

### Community 21 - "Gateway.kt"
Cohesion: 0.08
Nodes (9): connectTarget(), Gateway, Budget, Dht, Key, Stream, parseTarget(), readHead() (+1 more)

### Community 22 - "Result"
Cohesion: 0.09
Nodes (7): Conversation, Message, Peer, PrivateDb, Route, PrivateDb, Sticker

### Community 23 - "SharedDb"
Cohesion: 0.10
Nodes (14): counters_always_equal_the_real_sums(), NotPending, lkq_item(), LkqItem, LkqKind, EmbeddingSync, IntelDoc, UserMessage (+6 more)

### Community 24 - "MediaDrawer.kt"
Cohesion: 0.08
Nodes (8): StickersViewModel, EmojiGrid(), GifTab(), kept(), MediaDrawer(), phoneEmoji(), RemoveDialog(), StickerImage()

### Community 25 - "CallScreen.kt"
Cohesion: 0.04
Nodes (4): decodeQr(), readQr(), ScanScreen(), MicButton()

### Community 27 - "Files.kt"
Cohesion: 0.20
Nodes (7): compressPhoto(), decodeOnAndroid8(), decodePhoto(), openFile(), photoSize(), readAttachment(), readFile()

### Community 28 - "Server"
Cohesion: 0.18
Nodes (4): Server, ServerPipe, quietly(), usable()

### Community 30 - "Call"
Cohesion: 0.18
Nodes (10): CallActions, CallScreen(), Controls(), IncomingControls(), Labelled(), Preview(), Round(), Status() (+2 more)

### Community 44 - "DeviceReader.kt"
Cohesion: 0.18
Nodes (3): deviceReadings(), BroadcastReceiver, read()

### Community 45 - "IntegrityCheckingUniffiLib"
Cohesion: 0.07
Nodes (3): IntegrityCheckingUniffiLib, uniffiCheckApiChecksums(), uniffiCheckContractApiVersion()

### Community 46 - "ByteBuffer"
Cohesion: 0.06
Nodes (9): FfiConverter, FfiConverterBoolean, FfiConverterDouble, FfiConverterLong, FfiConverterShort, FfiConverterString, FfiConverterUByte, FfiConverterULong (+1 more)

### Community 47 - "WorldRelay.kt"
Cohesion: 0.12
Nodes (9): untilNext(), Dht, RelayState, Friend, NoInternet, Off, Own, Paused (+1 more)

### Community 48 - "ffi.rs"
Cohesion: 0.09
Nodes (26): bad_input_is_refused(), CONTACT_PREFIX, Core, data_survives_reopening_and_needs_the_right_key(), DAY, expired_message_is_shown_as_failed(), flush(), StrangerRecord (+18 more)

### Community 49 - "link.rs"
Cohesion: 0.04
Nodes (42): max_file_bytes(), ACK, ACK_TIMEOUT_MS, all_links_say_hello_at_the_same_moment(), announced_limit_really_fits(), BEACON, CALL_ANSWER, CALL_CAMERA (+34 more)

### Community 50 - "ShareServer.kt"
Cohesion: 0.13
Nodes (6): GuestMessage, GuestRoom, json(), quoted(), ShareServer, Request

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
Nodes (50): ByValue, UniffiCallbackInterfaceClone, UniffiCallbackInterfaceFree, UniffiCallbackInterfaceMailCarrierMethod0, UniffiForeignFutureCompleteF32, UniffiForeignFutureCompleteF64, UniffiForeignFutureCompleteI16, UniffiForeignFutureCompleteI32 (+42 more)

### Community 56 - "ChatsScreen"
Cohesion: 0.09
Nodes (32): Device, CommunityAiScreen(), ChatsScreen(), heading(), Composer(), ConservationBanner(), DeviceBadge(), Fact() (+24 more)

### Community 57 - "Core"
Cohesion: 0.35
Nodes (4): Round, Stop, Failed, Unreachable

### Community 58 - "LanRadio.kt"
Cohesion: 0.17
Nodes (6): covers(), LanRadio, LocalNetwork, localNetwork(), wifi(), NetworkCallback

### Community 60 - "StorageKey.kt"
Cohesion: 0.08
Nodes (7): StorageKeyTest, Core, Disposable, createWrappingKey(), openCore(), storageKey(), wrappingKey()

### Community 62 - "Calls"
Cohesion: 0.17
Nodes (3): Call, Calls, DirectLink

### Community 63 - "CallPhase"
Cohesion: 0.29
Nodes (7): CallPhase, Calling, Connected, Connecting, Ended, Reconnecting, Ringing

### Community 64 - "phase1_db.rs"
Cohesion: 0.20
Nodes (19): byte_caps_are_enforced(), CONVERSATION, crash_child(), databases_are_isolated(), envelope(), foreign_keys_are_enforced(), fresh_dir(), late_acknowledgement_cannot_delete_a_newer_item() (+11 more)

### Community 66 - ".write"
Cohesion: 0.36
Nodes (4): Entry, Index, MailKeys, only_the_two_friends_share_an_address_that_changes_daily()

### Community 68 - "ffi/files.rs"
Cohesion: 0.12
Nodes (14): FILE_PART, FILE_WAIT_MS, FILE_PRIORITY, clean_name(), MAX_FILE, MAX_FILE_NAME, MAX_KEPT, MAX_VOICE (+6 more)

### Community 71 - "CoreError"
Cohesion: 0.09
Nodes (23): CoreError, BadKeyLength, Crypto, InvalidContact, InvalidEnvelope, InvalidFile, InvalidMessage, InvalidName (+15 more)

### Community 72 - "Step"
Cohesion: 0.29
Nodes (7): Step, Connected, Mtu, Services, Signal, Subscribed, Written

### Community 75 - "DhtNode"
Cohesion: 0.13
Nodes (7): DhtNode, FakeDht, GRACE, MailCarrier, MINUTE, RENEW_MS, YESTERDAY_MS

### Community 76 - "StickerFiles.kt"
Cohesion: 0.16
Nodes (13): animatedWebp(), Crop, decodeSticker(), drawCaption(), drawCropped(), gifToWebp(), square(), starterSticker() (+5 more)

### Community 80 - "Id"
Cohesion: 0.09
Nodes (9): FileInfo, part_row(), PrivateDb, Delivery, Delivered, Failed, Queued, Sent (+1 more)

### Community 99 - "FileState"
Cohesion: 0.10
Nodes (16): FileState, Expired, NoRoom, Ready, Receiving, Removed, Sending, ChatRecord (+8 more)

### Community 102 - "VoicePlayer"
Cohesion: 0.17
Nodes (4): VoiceNote, VoicePlayer, Bytes, VoiceRecorder

### Community 103 - "Link"
Cohesion: 0.17
Nodes (8): beacon_frame(), InFlight, Link, Phase, Broken, Handshake, Open, State

### Community 105 - "PeerId"
Cohesion: 0.07
Nodes (18): PeerId, SealedIdentity, PrivateDb, Candidate, FriendRequest, Declined, Received, Sent (+10 more)

### Community 106 - "ConversationScreen.kt"
Cohesion: 0.09
Nodes (17): askForBluetooth(), askForWifi(), granted(), preview(), Bubble(), CallButton(), ConversationScreen(), DeliveryTick() (+9 more)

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
Cohesion: 0.14
Nodes (5): CallMessage, Mesh, Entry, Pipe, TunnelMessage

### Community 122 - "ffi/stickers.rs"
Cohesion: 0.18
Nodes (12): dir(), animated(), Core, is_safe_sticker(), MAX_ANIMATED, MAX_EDGE, MAX_KEPT, MAX_STICKER (+4 more)

### Community 126 - "device/mod.rs"
Cohesion: 0.10
Nodes (16): caps_follow_tier_and_shrink_with_free_storage(), DeviceLimits, DeviceProfile, DeviceTier, High, Low, Mid, LOW_BATTERY_PCT (+8 more)

### Community 128 - "shard/mod.rs"
Cohesion: 0.21
Nodes (16): sha256(), any_two_shards_can_be_lost(), corrupt_shards_count_as_missing(), empty_payload_and_mixed_manifests_are_refused(), PARITY_SHARDS, reconstruct(), Result, ShardedObject (+8 more)

### Community 130 - "AwareRadio.kt"
Cohesion: 0.08
Nodes (9): newToken(), acceptCancellable(), attempt(), AwareRadio, AttachCallback, DiscoverySessionCallback, DiscoverySessionCallback, NetworkCallback (+1 more)

### Community 131 - "CoreTest.kt"
Cohesion: 0.06
Nodes (8): MediaState, Connected, Interrupted, DeviceReadings, CoreTest, FakeMedia, Phone, stop()

### Community 132 - "Outcome"
Cohesion: 0.22
Nodes (8): flood_of_relayed_messages_never_blocks_ours(), Outcome, Delivered, FileDone, FilesPaused, Refused, Relayed, relayed_files_never_push_out_messages()

### Community 136 - "ViewModels.kt"
Cohesion: 0.16
Nodes (7): attempt(), markRead(), openFile(), removeFile(), send(), sendFile(), sendVoice()

### Community 137 - "CallPath"
Cohesion: 0.18
Nodes (4): MediaBridge, Outside, CallPath, Phase 6A calls

### Community 140 - "Phase 7: swarm AI"
Cohesion: 0.06
Nodes (27): Energy-proportional design, How to measure, Not done, Targets, When Wi-Fi does not sleep, Where the energy went, and what changed, 2. Models, 3. When it may work (+19 more)

### Community 142 - ".handle_frame"
Cohesion: 0.17
Nodes (9): LinkUpdate, tunnel(), TunnelFrame, TunnelKind, Ack, Close, Data, Open (+1 more)

### Community 166 - "CommunityDoc"
Cohesion: 0.26
Nodes (5): Hash, Signature, QuarantineItem, CommunityDoc, GatewayBeacon

### Community 171 - "UniffiCleaner"
Cohesion: 0.27
Nodes (5): create(), UniffiCleaner, Cleanable, UniffiJnaCleanable, UniffiJnaCleaner

### Community 175 - "StickerTab"
Cohesion: 0.31
Nodes (4): StickerTab(), matching(), OpenMoji, OpenMojiPack

### Community 177 - "routing/mod.rs"
Cohesion: 0.12
Nodes (14): AGING_UNIT_MS, B, BETA, C, GAMMA, MAX_ROUTES, ME, MINUTE (+6 more)

### Community 179 - "Android.kt"
Cohesion: 0.22
Nodes (4): bluetoothOn(), broadcasts(), BroadcastReceiver, wifiOn()

### Community 183 - "from_hex"
Cohesion: 0.21
Nodes (4): Core, malformed_parts_are_refused(), the_same_file_is_split_once(), from_hex()

### Community 185 - "src/mail.rs"
Cohesion: 0.18
Nodes (8): DAY_MS, hostile_requests_and_indexes_are_refused(), MAX_ACKS, MAX_CHUNKS, MAX_ITEM, SEALED, Target, target()

### Community 193 - "BleRadio"
Cohesion: 0.24
Nodes (3): BleRadio, AdvertiseCallback, Seen

### Community 199 - "CryptoError"
Cohesion: 0.18
Nodes (11): CryptoError, BadRecipientKey, Decrypt, Encrypt, HandshakeIncomplete, InvalidSignature, MalformedEnvelope, MalformedHandshake (+3 more)

### Community 200 - ".receive_part"
Cohesion: 0.24
Nodes (7): message(), Part, parse_content(), Received, File, NoRoom, Saved

### Community 201 - "Request"
Cohesion: 0.29
Nodes (7): Request, GetChunk, GetIndex, PutChunk, PutIndex, signable(), SignedItem

### Community 204 - "to_hex"
Cohesion: 0.33
Nodes (4): one_scan_is_enough_and_messages_wait_as_a_request(), strangers(), strangers_become_friends_only_if_both_want_it(), to_hex()

## Knowledge Gaps
- **156 isolated node(s):** `Off`, `Starting`, `Broken`, `Handshake`, `Declined` (+151 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 886 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **133 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Core` connect `StorageKey.kt` to `CoreTest.kt`, `kotlin`, `SocketPipe`, `WorldRelay.kt`, `nexus_core.kt`?**
  _High betweenness centrality (0.093) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `PeerId` (e.g. with `.receive_part()` and `message()`) actually correct?**
  _`PeerId` has 2 INFERRED edges - model-reasoned connections that need verification._
- **What connects `Off`, `Starting`, `Broken` to the rest of the system?**
  _156 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `MeshWifi.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.09852216748768473 - nodes in this community are weakly interconnected._
- **Why does `UniffiLib` connect `UniffiLib` to `UniffiCleaner`, `nexus_core.kt`, `ForeignBytes`, `nexus_core.kt`, `.run`?**
  _High betweenness centrality (0.056) - this node is a cross-community bridge._
- **Should `db/mod.rs` be split into smaller, more focused modules?**
  _Cohesion score 0.0957983193277311 - nodes in this community are weakly interconnected._
- **Why does `PeerId` connect `PeerId` to `shard/mod.rs`, `db/mod.rs`, `Outcome`, `crypto/mod.rs`, `RoutingTable`, `ffi/mail.rs`, `Result`, `SharedDb`, `.handle_frame`, `CommunityDoc`, `ffi.rs`, `link.rs`, `routing/mod.rs`, `Core`, `.receive_part`, `DhtNode`, `PeerStatus`, `Id`, `Link`?**
  _High betweenness centrality (0.056) - this node is a cross-community bridge._