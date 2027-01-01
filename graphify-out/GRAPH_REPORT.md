# Graph Report - nexus  (2027-01-01)

## Corpus Check
- 96 files · ~104,069 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 46 file(s) not represented in the graph (top: .xml 36, (none) 4, .properties 2)
- WARNING: 46 of 144 files seen (32%) have no supported extractor and are missing from this graph entirely. It may look complete while representing only part of the codebase.

## Summary
- 2809 nodes · 6864 edges · 199 communities (70 shown, 129 thin omitted)
- Extraction: 97% EXTRACTED · 3% INFERRED · 0% AMBIGUOUS · INFERRED: 198 edges (avg confidence: 0.8)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `1cb9d73d`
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
- MediaDrawer.kt
- MeshService.kt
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
- Calls.kt
- Identity
- src/mail.rs
- shard/mod.rs
- WebRtcMedia.kt
- DirectRadio.kt
- CoreError
- Step
- CoreRepository
- DhtNode
- StickerFiles.kt
- Id
- NexusCoreRepository.kt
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
- MediaTest.kt
- CallSignal
- ForeignBytes
- Mesh.kt
- ffi/stickers.rs
- device/mod.rs
- Result
- AwareRadio.kt
- CoreTest.kt
- Outcome
- SdpObserver
- Reach
- CallPath
- Phase 7: swarm AI
- CameraSwitchHandler
- .handle_frame
- MediaTest
- Envelope
- MainActivity
- Signature
- MeshService
- UniffiCleaner
- SocketPipe
- NexusApplication.kt
- Internet.kt
- NetworkCallback
- PrivateDb
- StickerMaker
- Route
- .run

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
- `Phase 6A calls` --references--> `LanRadio`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/mesh/LanRadio.kt
- `1. The wall between the two databases` --references--> `Repo`  [INFERRED]
  docs/PHASE7_SWARM_AI.md → android/app/src/main/kotlin/org/nexus/app/core/Models.kt
- `Phase 6A calls` --references--> `MediaBridge`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/calls/MediaBridge.kt
- `ScreenTitle()` --calls--> `heading()`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/ui/Components.kt → android/app/src/main/kotlin/org/nexus/app/ui/chats/MediaDrawer.kt
- `Section()` --calls--> `heading()`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/ui/Components.kt → android/app/src/main/kotlin/org/nexus/app/ui/chats/MediaDrawer.kt

## Import Cycles
- 1-file cycle: `nexus-core/src/crypto/mod.rs -> nexus-core/src/crypto/mod.rs`
- 2-file cycle: `nexus-core/src/db/mod.rs -> nexus-core/src/db/signed.rs -> nexus-core/src/db/mod.rs`
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/friends.rs -> nexus-core/src/ffi.rs`
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi.rs`
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/mail.rs -> nexus-core/src/ffi.rs`
- 3-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/files.rs -> nexus-core/src/ffi/stickers.rs -> nexus-core/src/ffi.rs`
- 3-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/mail.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi.rs`
- 3-file cycle: `nexus-core/src/db/files.rs -> nexus-core/src/shard/mod.rs -> nexus-core/src/db/mod.rs -> nexus-core/src/db/files.rs`

## Communities (199 total, 129 thin omitted)

### Community 1 - "ChatsScreen.kt"
Cohesion: 0.28
Nodes (8): Chat, ChatRow(), ChatsScreen(), preview(), RequestRow(), Avatar(), plainFieldColors(), RoutePill()

### Community 2 - "db/mod.rs"
Cohesion: 0.09
Nodes (23): every_connection_gets_the_required_pragmas(), lkq_item(), LkqItem, LkqKind, EmbeddingSync, IntelDoc, UserMessage, text_enum! (+15 more)

### Community 3 - "NexusApp.kt"
Cohesion: 0.05
Nodes (8): askForBluetooth(), granted(), contactCodeIn(), Tab, Ai, Chats, Mesh, Settings

### Community 4 - "CoreError"
Cohesion: 0.08
Nodes (25): CryptoError, BadRecipientKey, Decrypt, Encrypt, HandshakeIncomplete, InvalidSignature, MalformedEnvelope, MalformedHandshake (+17 more)

### Community 5 - "CLAUDE.md"
Cohesion: 0.40
Nodes (4): Current Build Order (STRICT), graphify, Non-Negotiable Architecture Constraints, Rules (Ponytail Lite)

### Community 9 - "ShareScreen.kt"
Cohesion: 0.07
Nodes (3): decodeQr(), readQr(), ScanScreen()

### Community 10 - "crypto/mod.rs"
Cohesion: 0.09
Nodes (10): ENVELOPE_OVERHEAD, MAX_MESSAGE, NOISE_MAX, NOISE_PATTERN, NOISE_PROLOGUE, NONCE, PROOF, SENDER (+2 more)

### Community 11 - "PeerId"
Cohesion: 0.11
Nodes (23): AGING_UNIT_MS, B, BETA, C, close(), encounters_follow_equation_1(), forwarding_weighs_battery_signal_and_buffer(), GAMMA (+15 more)

### Community 12 - "phase2.rs"
Cohesion: 0.07
Nodes (48): PowerMode, Balanced, Conservation, HighPerf, device_profile(), power_mode(), review_quarantine(), ReviewReport (+40 more)

### Community 13 - "ffi/mail.rs"
Cohesion: 0.28
Nodes (12): carriers_learn_nothing_and_their_failures_lose_nothing(), Core, friends(), link(), MailReport, messages_fail_over_to_the_internet_and_back_without_duplicates(), off_or_saving_power_means_no_requests(), reach() (+4 more)

### Community 14 - "Phase 1 audit (2026-12-31)"
Cohesion: 0.12
Nodes (16): Considered and rejected, Crates and platform, Encryption at rest for `private.db`, Helpers, LKQ split by plane, Open, Phase 1 audit (2026-12-31), Phase 2 hardening (+8 more)

### Community 16 - "PhoneInvite.kt"
Cohesion: 0.07
Nodes (15): AddContactDialog(), ContactDraft, MyCodeSheet(), Choice(), composeSms(), invitation(), inviteLink(), inviteWithQr() (+7 more)

### Community 17 - "LocalSharing.kt"
Cohesion: 0.10
Nodes (16): credentials(), escaped(), Hotspot, Failed, Off, On, Starting, LocalAddress (+8 more)

### Community 19 - "CoreRepository"
Cohesion: 0.08
Nodes (25): Answer, Contact, Gateway, MeshState, Message, Neighbour, Radio, Ble (+17 more)

### Community 21 - "Gateway.kt"
Cohesion: 0.06
Nodes (16): attempt(), markRead(), openFile(), removeFile(), send(), sendFile(), sendVoice(), connectTarget() (+8 more)

### Community 22 - "Result"
Cohesion: 0.09
Nodes (10): Conversation, Delivery, Delivered, Failed, Queued, Sent, Message, Peer (+2 more)

### Community 23 - "SharedDb"
Cohesion: 0.11
Nodes (11): apply_limits(), counters_always_equal_the_real_sums(), NotPending, migrate(), open(), require_intelligence(), Result, ShardManifest (+3 more)

### Community 24 - "MediaDrawer.kt"
Cohesion: 0.09
Nodes (10): StickersViewModel, EmojiGrid(), GifTab(), heading(), kept(), MediaDrawer(), phoneEmoji(), RemoveDialog() (+2 more)

### Community 27 - "Files.kt"
Cohesion: 0.22
Nodes (7): compressPhoto(), decodeOnAndroid8(), decodePhoto(), openFile(), photoSize(), readAttachment(), readFile()

### Community 28 - "BleRadio.kt"
Cohesion: 0.08
Nodes (5): AdvertiseCallback, ScanCallback, Server, ServerPipe, usable()

### Community 30 - "Call"
Cohesion: 0.18
Nodes (10): CallActions, CallScreen(), Controls(), IncomingControls(), Labelled(), Preview(), Round(), Status() (+2 more)

### Community 44 - "Android.kt"
Cohesion: 0.09
Nodes (8): deviceReadings(), BroadcastReceiver, read(), bluetoothOn(), broadcasts(), BroadcastReceiver, newToken(), wifiOn()

### Community 45 - "IntegrityCheckingUniffiLib"
Cohesion: 0.07
Nodes (3): IntegrityCheckingUniffiLib, uniffiCheckApiChecksums(), uniffiCheckContractApiVersion()

### Community 46 - "ByteBuffer"
Cohesion: 0.06
Nodes (9): FfiConverter, FfiConverterBoolean, FfiConverterDouble, FfiConverterLong, FfiConverterShort, FfiConverterString, FfiConverterUInt, FfiConverterULong (+1 more)

### Community 47 - "WorldRelay.kt"
Cohesion: 0.10
Nodes (8): untilNext(), RelayState, Friend, NoInternet, Off, Own, Paused, WorldRelay

### Community 48 - "ffi.rs"
Cohesion: 0.06
Nodes (37): SharedCounts, bad_input_is_refused(), ChatRecord, CONTACT_PREFIX, Core, data_survives_reopening_and_needs_the_right_key(), DAY, expired_message_is_shown_as_failed() (+29 more)

### Community 49 - "link.rs"
Cohesion: 0.04
Nodes (43): max_file_bytes(), ACK, ACK_TIMEOUT_MS, all_links_say_hello_at_the_same_moment(), announced_limit_really_fits(), BEACON, CALL_ANSWER, CALL_CAMERA (+35 more)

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
Cohesion: 0.12
Nodes (6): FfiConverterCallbackInterface, FfiConverterUByte, InternalException, UniffiHandleMap, UniffiNullRustCallStatusErrorHandler, UniffiRustCallStatusErrorHandler

### Community 55 - "nexus_core.kt"
Cohesion: 0.04
Nodes (58): close(), Core, destroy(), Disposable, findLibraryName(), ByValue, NoHandle, UniffiCallbackInterfaceClone (+50 more)

### Community 56 - "ChatsScreen"
Cohesion: 0.12
Nodes (34): Device, DeviceViewModel, wifiQr(), CommunityAiScreen(), Composer(), ConservationBanner(), DeviceBadge(), Fact() (+26 more)

### Community 57 - "Core"
Cohesion: 0.27
Nodes (7): Round, Stop, Failed, Unreachable, hostile_requests_and_indexes_are_refused(), Target, target()

### Community 58 - "LanRadio.kt"
Cohesion: 0.17
Nodes (7): covers(), LanRadio, LocalNetwork, localNetwork(), sameNetwork(), wifi(), NetworkCallback

### Community 60 - "StorageKey.kt"
Cohesion: 0.15
Nodes (4): createWrappingKey(), openCore(), storageKey(), wrappingKey()

### Community 61 - "Client"
Cohesion: 0.16
Nodes (5): BleRadio, Client, Seen, check(), quietly()

### Community 62 - "Calls"
Cohesion: 0.22
Nodes (3): Call, Calls, DirectLink

### Community 63 - "Calls.kt"
Cohesion: 0.11
Nodes (10): CallPhase, Calling, Connected, Connecting, Ended, Reconnecting, Ringing, MediaState (+2 more)

### Community 64 - "Identity"
Cohesion: 0.21
Nodes (4): envelope_key(), Identity, MailKeys, sealed_identity_hides_secrets_and_detects_tampering()

### Community 66 - "src/mail.rs"
Cohesion: 0.12
Nodes (16): DAY_MS, Entry, Index, MailKeys, MAX_ACKS, MAX_CHUNKS, MAX_ITEM, only_the_two_friends_share_an_address_that_changes_daily() (+8 more)

### Community 68 - "shard/mod.rs"
Cohesion: 0.06
Nodes (38): Hash, sha256(), FILE_PART, FILE_WAIT_MS, FILE_PRIORITY, clean_name(), Core, malformed_parts_are_refused() (+30 more)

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
Cohesion: 0.17
Nodes (11): animatedWebp(), Crop, decodeSticker(), drawCaption(), drawCropped(), gifToWebp(), square(), starterSticker() (+3 more)

### Community 80 - "Id"
Cohesion: 0.09
Nodes (11): FileInfo, FileState, Expired, NoRoom, Ready, Receiving, Removed, Sending (+3 more)

### Community 102 - "VoicePlayer"
Cohesion: 0.17
Nodes (4): VoiceNote, VoicePlayer, Bytes, VoiceRecorder

### Community 103 - "Link"
Cohesion: 0.17
Nodes (8): beacon_frame(), InFlight, Link, Phase, Broken, Handshake, Open, State

### Community 105 - "PeerId"
Cohesion: 0.06
Nodes (20): PeerId, SealedIdentity, PrivateDb, Candidate, FriendRequest, Declined, Received, Sent (+12 more)

### Community 106 - "ConversationScreen.kt"
Cohesion: 0.09
Nodes (16): askForWifi(), Bubble(), CallButton(), ConversationScreen(), DeliveryTick(), FileContent(), isMoving(), isStuck() (+8 more)

### Community 107 - "kotlin"
Cohesion: 0.09
Nodes (22): `addContact`(), `addGatewayUse`(), callWithHandle(), `chats`(), `contactCode`(), CoreInterface, `declineFriend`(), `fileContent`() (+14 more)

### Community 108 - "only_message"
Cohesion: 0.20
Nodes (28): a_gateway_serves_friends_and_only_while_it_is_on(), beacons_spread_and_count_hops(), befriend(), broken_or_hostile_links_die(), call_signals_cross_between_contacts_only(), connect(), conservation_pauses_files_but_not_messages(), conservation_still_sends_and_relays() (+20 more)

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
Cohesion: 0.12
Nodes (17): dir(), animated(), Core, is_safe_sticker(), MAX_ANIMATED, MAX_EDGE, MAX_KEPT, MAX_STICKER (+9 more)

### Community 126 - "device/mod.rs"
Cohesion: 0.12
Nodes (10): caps_follow_tier_and_shrink_with_free_storage(), DeviceLimits, DeviceProfile, DeviceTier, High, Low, Mid, LOW_BATTERY_PCT (+2 more)

### Community 128 - "Result"
Cohesion: 0.21
Nodes (8): claiming_someone_elses_identity_fails(), connect(), Handshake, Result, Session, .MAX_PLAINTEXT, unseal(), verify_key_proof()

### Community 130 - "AwareRadio.kt"
Cohesion: 0.09
Nodes (7): acceptCancellable(), attempt(), AwareRadio, AttachCallback, DiscoverySessionCallback, DiscoverySessionCallback, host()

### Community 131 - "CoreTest.kt"
Cohesion: 0.08
Nodes (5): DeviceReadings, CoreTest, Phone, send(), stop()

### Community 132 - "Outcome"
Cohesion: 0.22
Nodes (8): flood_of_relayed_messages_never_blocks_ours(), Outcome, Delivered, FileDone, FilesPaused, Refused, Relayed, relayed_files_never_push_out_messages()

### Community 136 - "Reach"
Cohesion: 0.33
Nodes (5): Reach, InternetSync, LocalMesh, MeshOutOfReach, Queued

### Community 137 - "CallPath"
Cohesion: 0.18
Nodes (4): MediaBridge, Outside, CallPath, Phase 6A calls

### Community 140 - "Phase 7: swarm AI"
Cohesion: 0.06
Nodes (27): Energy-proportional design, How to measure, Not done, Targets, When Wi-Fi does not sleep, Where the energy went, and what changed, 2. Models, 3. When it may work (+19 more)

### Community 142 - ".handle_frame"
Cohesion: 0.17
Nodes (9): LinkUpdate, tunnel(), TunnelFrame, TunnelKind, Ack, Close, Data, Open (+1 more)

### Community 147 - "Envelope"
Cohesion: 0.24
Nodes (9): each_session_has_its_own_keys(), Envelope, envelope_is_unreadable_to_anyone_but_the_recipient(), envelope_round_trips_and_names_its_sender(), envelope_statement(), envelope_tampering_is_detected_everywhere(), noise_xx_authenticates_both_peers_and_round_trips(), recipient_cannot_forward_a_message_as_if_sent_to_someone_else() (+1 more)

### Community 166 - "Signature"
Cohesion: 0.26
Nodes (9): Purpose, Beacon, Document, Envelope, NoiseKey, Signature, signatures_bind_signer_message_and_purpose(), verify() (+1 more)

### Community 171 - "UniffiCleaner"
Cohesion: 0.27
Nodes (5): create(), UniffiCleaner, Cleanable, UniffiJnaCleanable, UniffiJnaCleaner

### Community 185 - "Route"
Cohesion: 0.40
Nodes (5): Route, Direct, Internet, Queued, Relayed

## Knowledge Gaps
- **156 isolated node(s):** `Off`, `On`, `Denied`, `Chats`, `Mesh` (+151 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 867 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **129 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Core` connect `nexus_core.kt` to `NexusCoreRepository.kt`, `CoreTest.kt`, `kotlin`, `MediaTest.kt`, `StorageKey.kt`?**
  _High betweenness centrality (0.089) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `PeerId` (e.g. with `.receive_part()` and `message()`) actually correct?**
  _`PeerId` has 2 INFERRED edges - model-reasoned connections that need verification._
- **What connects `Off`, `On`, `Denied` to the rest of the system?**
  _156 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `db/mod.rs` be split into smaller, more focused modules?**
  _Cohesion score 0.0946969696969697 - nodes in this community are weakly interconnected._
- **Why does `PeerId` connect `PeerId` to `Result`, `db/mod.rs`, `Outcome`, `Reach`, `crypto/mod.rs`, `PeerId`, `ffi/mail.rs`, `Envelope`, `Result`, `SharedDb`, `.handle_frame`, `Signature`, `ffi.rs`, `link.rs`, `Core`, `Identity`, `shard/mod.rs`, `DhtNode`, `Id`, `Link`?**
  _High betweenness centrality (0.055) - this node is a cross-community bridge._
- **Should `NexusApp.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.04653061224489796 - nodes in this community are weakly interconnected._
- **Why does `UniffiLib` connect `UniffiLib` to `.run`, `UniffiCleaner`, `ForeignBytes`, `nexus_core.kt`?**
  _High betweenness centrality (0.045) - this node is a cross-community bridge._