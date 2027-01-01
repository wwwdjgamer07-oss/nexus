# Graph Report - nexus  (2027-01-01)

## Corpus Check
- 108 files · ~145,812 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 46 file(s) not represented in the graph (top: .xml 36, (none) 4, .properties 2)

## Summary
- 3138 nodes · 7847 edges · 211 communities (81 shown, 130 thin omitted)
- Extraction: 96% EXTRACTED · 4% INFERRED · 0% AMBIGUOUS · INFERRED: 282 edges (avg confidence: 0.79)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `454d56b1`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- MeshWifi.kt
- PhoneInvite.kt
- db/mod.rs
- NexusApp.kt
- CoreError
- CLAUDE.md
- .claude/CLAUDE.md
- nexus-core
- ConversationScreen.kt
- crypto/mod.rs
- routing/mod.rs
- phase2.rs
- PeerId
- Phase 1 audit (2026-12-31)
- RustBuffer
- LocalSharing.kt
- uniffiRustCallWithError
- CoreRepository
- Gateway.kt
- Result
- SharedDb
- MediaDrawer.kt
- ScanScreen.kt
- FileState
- Files.kt
- BleRadio.kt
- Core
- Call
- CargoNdkBuild
- NexusApplication.kt
- IntegrityCheckingUniffiLib
- ByteBuffer
- WorldRelay.kt
- ffi.rs
- link.rs
- RoutingTable
- Android.kt
- .get
- nexus_core.kt
- Components.kt
- privacy.rs
- LanRadio.kt
- SettingsScreen.kt
- StorageKey.kt
- GifTab
- Calls
- meet
- src/mail.rs
- .sync_friend
- ffi/files.rs
- WebRtcMedia.kt
- DirectRadio.kt
- CoreError
- Step
- ViewModels.kt
- ffi/mail.rs
- StickerFiles.kt
- Id
- ffi/chat.rs
- .write
- VoicePlayer
- Link
- db/chat.rs
- Core
- ChatExtras.kt
- kotlin
- only_message
- UniffiLib
- WebRtcMedia
- Observer
- MediaTest.kt
- CryptoError
- CallSignal
- UniffiRustCallStatus
- Mesh.kt
- ffi/stickers.rs
- UniffiCleaner
- .lowerIntoRustBuffer
- AwareRadio.kt
- Outcome
- SdpObserver
- SocketPipe
- CoreTest.kt
- Request
- Phase 7: swarm AI
- CameraSwitchHandler
- a_gateway_serves_friends_and_only_while_it_is_on
- MediaTest
- MeshService.kt
- ForeignBytes
- MainActivity
- MeshService
- OpenMoji.kt
- CallMedia
- FfiConverterUByte
- FfiConverterUShort
- CallPhase
- Delivery
- from_hex
- Shape
- CoreRepository
- Reach
- Avatars
- FriendRequest

## God Nodes (most connected - your core abstractions)
1. `UniffiLib` - 133 edges
2. `PeerId` - 106 edges
3. `Result` - 85 edges
4. `RustBuffer` - 83 edges
5. `PrivateDb` - 77 edges
6. `IntegrityCheckingUniffiLib` - 72 edges
7. `Id` - 71 edges
8. `uniffiCheckApiChecksums()` - 67 edges
9. `SharedDb` - 54 edges
10. `CoreInterface` - 45 edges

## Surprising Connections (you probably didn't know these)
- `1. The wall between the two databases` --references--> `Repo`  [INFERRED]
  docs/PHASE7_SWARM_AI.md → android/app/src/main/kotlin/org/nexus/app/core/Models.kt
- `Phase 6A calls` --references--> `LanRadio`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/mesh/LanRadio.kt
- `Phase 6A calls` --references--> `MediaBridge`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/calls/MediaBridge.kt
- `read()` --calls--> `DeviceReadings`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/core/DeviceReader.kt → android/app/src/main/kotlin/org/nexus/app/core/Models.kt
- `SocketPipe` --calls--> `CallPath`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/mesh/SocketPipe.kt → android/app/src/main/kotlin/org/nexus/app/mesh/Mesh.kt

## Import Cycles
- 1-file cycle: `nexus-core/src/crypto/mod.rs -> nexus-core/src/crypto/mod.rs`
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/friends.rs -> nexus-core/src/ffi.rs`
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi.rs`
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/mail.rs -> nexus-core/src/ffi.rs`
- 2-file cycle: `nexus-core/src/db/mod.rs -> nexus-core/src/db/signed.rs -> nexus-core/src/db/mod.rs`
- 2-file cycle: `nexus-core/src/db/chat.rs -> nexus-core/src/db/mod.rs -> nexus-core/src/db/chat.rs`
- 3-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/files.rs -> nexus-core/src/ffi/stickers.rs -> nexus-core/src/ffi.rs`
- 3-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/mail.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi.rs`
- 3-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi/privacy.rs -> nexus-core/src/ffi.rs`
- 3-file cycle: `nexus-core/src/db/files.rs -> nexus-core/src/shard/mod.rs -> nexus-core/src/db/mod.rs -> nexus-core/src/db/files.rs`
- 4-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/mail.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi/privacy.rs -> nexus-core/src/ffi.rs`
- 4-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi/privacy.rs -> nexus-core/src/ffi/chat.rs -> nexus-core/src/ffi.rs`
- 4-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi/privacy.rs -> nexus-core/src/ffi/friends.rs -> nexus-core/src/ffi.rs`
- 5-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/mail.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi/privacy.rs -> nexus-core/src/ffi/chat.rs -> nexus-core/src/ffi.rs`
- 5-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/mail.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi/privacy.rs -> nexus-core/src/ffi/friends.rs -> nexus-core/src/ffi.rs`

## Communities (211 total, 130 thin omitted)

### Community 1 - "PhoneInvite.kt"
Cohesion: 0.06
Nodes (13): AddContactDialog(), MyCodeSheet(), Choice(), composeSms(), invitation(), inviteLink(), inviteWithQr(), openWhatsApp() (+5 more)

### Community 2 - "db/mod.rs"
Cohesion: 0.06
Nodes (36): apply_limits(), counters_always_equal_the_real_sums(), WalUnavailable, every_connection_gets_the_required_pragmas(), text_enum!, MAX_BEACON_LIFETIME_MS, migrate(), newer_schema_is_refused() (+28 more)

### Community 3 - "NexusApp.kt"
Cohesion: 0.06
Nodes (12): DeviceViewModel, ContactDraft, contactCodeIn(), inviteIn(), short(), MeshSwitch, Denied, Off (+4 more)

### Community 4 - "CoreError"
Cohesion: 0.15
Nodes (13): DbError, AuthorOverAllowance, BadBeaconExpiry, CapExceeded, Crypto, GatewaysFull, IntelligencePaused, InvalidSignature (+5 more)

### Community 5 - "CLAUDE.md"
Cohesion: 0.40
Nodes (4): Current Build Order (STRICT), graphify, Non-Negotiable Architecture Constraints, Rules (Ponytail Lite)

### Community 9 - "ConversationScreen.kt"
Cohesion: 0.06
Nodes (4): askForBluetooth(), askForWifi(), granted(), StarredScreen()

### Community 10 - "crypto/mod.rs"
Cohesion: 0.05
Nodes (45): claiming_someone_elses_identity_fails(), connect(), each_session_has_its_own_keys(), Envelope, envelope_is_unreadable_to_anyone_but_the_recipient(), envelope_key(), ENVELOPE_OVERHEAD, envelope_round_trips_and_names_its_sender() (+37 more)

### Community 11 - "routing/mod.rs"
Cohesion: 0.12
Nodes (15): AGING_UNIT_MS, B, BETA, C, GAMMA, GOOD, MAX_ROUTES, ME (+7 more)

### Community 12 - "phase2.rs"
Cohesion: 0.07
Nodes (48): PowerMode, Balanced, Conservation, HighPerf, device_profile(), power_mode(), review_quarantine(), ReviewReport (+40 more)

### Community 13 - "PeerId"
Cohesion: 0.09
Nodes (6): PeerId, PrivateDb, Candidate, Conversation, CommunityDoc, GatewayBeacon

### Community 14 - "Phase 1 audit (2026-12-31)"
Cohesion: 0.12
Nodes (16): Considered and rejected, Crates and platform, Encryption at rest for `private.db`, Helpers, LKQ split by plane, Open, Phase 1 audit (2026-12-31), Phase 2 hardening (+8 more)

### Community 16 - "RustBuffer"
Cohesion: 0.05
Nodes (3): RustBuffer, ByReference, ByValue

### Community 17 - "LocalSharing.kt"
Cohesion: 0.10
Nodes (17): sameNetwork(), credentials(), escaped(), Hotspot, Failed, Off, On, Starting (+9 more)

### Community 18 - "uniffiRustCallWithError"
Cohesion: 0.21
Nodes (25): `addContact`(), `avatar`(), callWithHandle(), `chats`(), `contactCode`(), `fileContent`(), `openLink`(), `ownProfile`() (+17 more)

### Community 19 - "CoreRepository"
Cohesion: 0.07
Nodes (23): Answer, Contact, Gateway, MeshState, Neighbour, Radio, Ble, Lan (+15 more)

### Community 21 - "Gateway.kt"
Cohesion: 0.06
Nodes (14): connectTarget(), Gateway, Budget, Dht, Key, Stream, parseTarget(), readHead() (+6 more)

### Community 22 - "Result"
Cohesion: 0.10
Nodes (5): Message, Peer, PrivateDb, Result, Route

### Community 23 - "SharedDb"
Cohesion: 0.09
Nodes (10): NotPending, lkq_item(), LkqItem, LkqKind, EmbeddingSync, IntelDoc, UserMessage, ShardManifest (+2 more)

### Community 24 - "MediaDrawer.kt"
Cohesion: 0.07
Nodes (7): Avatar(), initials(), drawMiddle(), drawnAvatar(), picture(), ProfileEditor(), ProfileSection()

### Community 25 - "ScanScreen.kt"
Cohesion: 0.05
Nodes (4): decodeQr(), readQr(), ScanScreen(), MicButton()

### Community 26 - "FileState"
Cohesion: 0.11
Nodes (14): FileState, Expired, NoRoom, Ready, Receiving, Removed, Sending, FileRecord (+6 more)

### Community 27 - "Files.kt"
Cohesion: 0.24
Nodes (7): compressPhoto(), decodeOnAndroid8(), decodePhoto(), openFile(), photoSize(), readAttachment(), readFile()

### Community 28 - "BleRadio.kt"
Cohesion: 0.07
Nodes (10): BleRadio, AdvertiseCallback, Client, ScanCallback, Seen, Server, ServerPipe, check() (+2 more)

### Community 29 - "Core"
Cohesion: 0.27
Nodes (13): carriers_learn_nothing_and_their_failures_lose_nothing(), Core, friends(), link(), MailReport, messages_fail_over_to_the_internet_and_back_without_duplicates(), off_or_saving_power_means_no_requests(), reach() (+5 more)

### Community 30 - "Call"
Cohesion: 0.09
Nodes (10): CallActions, CallScreen(), Controls(), IncomingControls(), Labelled(), Preview(), Round(), Status() (+2 more)

### Community 44 - "NexusApplication.kt"
Cohesion: 0.10
Nodes (6): deviceReadings(), BroadcastReceiver, read(), Internet, isPublic(), NexusApplication

### Community 45 - "IntegrityCheckingUniffiLib"
Cohesion: 0.06
Nodes (3): IntegrityCheckingUniffiLib, uniffiCheckApiChecksums(), uniffiCheckContractApiVersion()

### Community 46 - "ByteBuffer"
Cohesion: 0.06
Nodes (9): FfiConverter, FfiConverterBoolean, FfiConverterDouble, FfiConverterLong, FfiConverterShort, FfiConverterString, FfiConverterUInt, FfiConverterULong (+1 more)

### Community 47 - "WorldRelay.kt"
Cohesion: 0.09
Nodes (11): untilNext(), Dht, Logged, OwnDht, RelayState, Friend, NoInternet, Off (+3 more)

### Community 48 - "ffi.rs"
Cohesion: 0.06
Nodes (39): bad_input_is_refused(), StarredRecord, ChatRecord, CONTACT_PREFIX, Core, data_survives_reopening_and_needs_the_right_key(), DAY, expired_message_is_shown_as_failed() (+31 more)

### Community 49 - "link.rs"
Cohesion: 0.04
Nodes (45): ACK, ACK_TIMEOUT_MS, all_links_say_hello_at_the_same_moment(), announced_limit_really_fits(), AVATAR, AVATAR_WANTED, BEACON, CALL_ANSWER (+37 more)

### Community 51 - "RoutingTable"
Cohesion: 0.27
Nodes (8): close(), encounters_follow_equation_1(), forwarding_weighs_battery_signal_and_buffer(), invented_destinations_cannot_push_out_met_peers(), routes_age_out_and_survive_clock_rollback(), RoutingTable, table(), transitive_routes_follow_equation_3_and_ignore_bad_input()

### Community 53 - "Android.kt"
Cohesion: 0.17
Nodes (5): bluetoothOn(), broadcasts(), BroadcastReceiver, newToken(), wifiOn()

### Community 54 - ".get"
Cohesion: 0.16
Nodes (5): FfiConverterByteArray, FfiConverterCallbackInterface, InternalException, UniffiHandleMap, UniffiRustCallStatusBuffer

### Community 55 - "nexus_core.kt"
Cohesion: 0.05
Nodes (27): close(), destroy(), Disposable, findLibraryName(), NoHandle, UniffiCallbackInterfaceClone, UniffiCallbackInterfaceFree, UniffiCallbackInterfaceMailCarrierMethod0 (+19 more)

### Community 56 - "Components.kt"
Cohesion: 0.09
Nodes (30): Device, wifiQr(), GuestMessage, CommunityAiScreen(), ChatsScreen(), NamePrompt(), heading(), Composer() (+22 more)

### Community 57 - "privacy.rs"
Cohesion: 0.12
Nodes (12): Privacy, insert_receipts(), ALL, AWAY, Core, friends_see_who_is_there_and_strangers_do_not(), Here, here() (+4 more)

### Community 58 - "LanRadio.kt"
Cohesion: 0.08
Nodes (9): covers(), LanRadio, ResolveListener, DiscoveryListener, RegistrationListener, LocalNetwork, localNetwork(), wifi() (+1 more)

### Community 59 - "SettingsScreen.kt"
Cohesion: 0.08
Nodes (8): Linked(), SettingsScreen(), Toggle(), animated(), NexusTheme, Dark, Light, Palette

### Community 60 - "StorageKey.kt"
Cohesion: 0.15
Nodes (4): createWrappingKey(), openCore(), storageKey(), wrappingKey()

### Community 61 - "GifTab"
Cohesion: 0.17
Nodes (12): EmojiGrid(), GifTab(), kept(), MediaDrawer(), phoneEmoji(), RemoveDialog(), StickerImage(), Tab (+4 more)

### Community 62 - "Calls"
Cohesion: 0.18
Nodes (3): Call, Calls, DirectLink

### Community 63 - "meet"
Cohesion: 0.32
Nodes (13): a_dead_link_is_noticed_but_an_old_version_is_not_taken_for_dead(), an_invitation_names_the_friend_until_they_speak_for_themselves(), chat(), friends(), meet(), older_versions_and_strangers_see_no_signals_as_messages(), profiles_reach_friends_only_and_follow_changes(), reactions_and_replies_reach_the_friend_even_through_a_relay() (+5 more)

### Community 64 - "src/mail.rs"
Cohesion: 0.18
Nodes (8): DAY_MS, hostile_requests_and_indexes_are_refused(), MAX_ACKS, MAX_CHUNKS, MAX_ITEM, SEALED, Target, target()

### Community 66 - ".sync_friend"
Cohesion: 0.35
Nodes (4): Round, Stop, Failed, Unreachable

### Community 68 - "ffi/files.rs"
Cohesion: 0.07
Nodes (35): sha256(), FILE_PART, FILE_WAIT_MS, FILE_PRIORITY, clean_name(), Core, malformed_parts_are_refused(), MAX_FILE (+27 more)

### Community 71 - "CoreError"
Cohesion: 0.08
Nodes (26): CoreError, BadKeyLength, Crypto, InvalidAbout, InvalidAvatar, InvalidContact, InvalidEnvelope, InvalidFile (+18 more)

### Community 72 - "Step"
Cohesion: 0.29
Nodes (7): Step, Connected, Mtu, Services, Signal, Subscribed, Written

### Community 73 - "ViewModels.kt"
Cohesion: 0.10
Nodes (21): acceptFriend(), addInvited(), attempt(), contactCode(), declineFriend(), markRead(), openFile(), pin() (+13 more)

### Community 75 - "ffi/mail.rs"
Cohesion: 0.13
Nodes (7): DhtNode, FakeDht, GRACE, MailCarrier, MINUTE, RENEW_MS, YESTERDAY_MS

### Community 76 - "StickerFiles.kt"
Cohesion: 0.15
Nodes (13): animatedWebp(), Crop, decodeSticker(), drawCaption(), drawCropped(), gifToWebp(), square(), starterSticker() (+5 more)

### Community 80 - "Id"
Cohesion: 0.06
Nodes (10): ChatSettings, Details, PrivateDb, reaction_row(), Signal, FileInfo, part_row(), PrivateDb (+2 more)

### Community 99 - "ffi/chat.rs"
Cohesion: 0.12
Nodes (14): AVATAR_EDGE, HOUR, MAX_ABOUT_CHARS, MAX_AVATAR, MAX_EMOJI, MAX_KEEP_HOURS, MAX_READ, NOT_TEXT (+6 more)

### Community 100 - ".write"
Cohesion: 0.36
Nodes (4): Entry, Index, MailKeys, only_the_two_friends_share_an_address_that_changes_daily()

### Community 102 - "VoicePlayer"
Cohesion: 0.18
Nodes (3): VoicePlayer, Bytes, VoiceRecorder

### Community 103 - "Link"
Cohesion: 0.11
Nodes (10): beacon_frame(), InFlight, Link, Phase, Broken, Handshake, Open, Reader (+2 more)

### Community 104 - "db/chat.rs"
Cohesion: 0.13
Nodes (5): Hash, Reactions, TRAVEL_MS, PrivateDb, Sticker

### Community 105 - "Core"
Cohesion: 0.18
Nodes (3): clean_name(), Core, open_chat()

### Community 106 - "ChatExtras.kt"
Cohesion: 0.05
Nodes (27): Chat, Message, Route, Direct, Internet, Queued, Relayed, Switching (+19 more)

### Community 108 - "only_message"
Cohesion: 0.21
Nodes (27): beacons_spread_and_count_hops(), befriend(), broken_or_hostile_links_die(), call_signals_cross_between_contacts_only(), connect(), conservation_pauses_files_but_not_messages(), conservation_still_sends_and_relays(), file() (+19 more)

### Community 109 - "UniffiLib"
Cohesion: 0.04
Nodes (3): uniffiEnsureInitialized(), UniffiLib, UniffiRustFutureContinuationCallback

### Community 115 - "CryptoError"
Cohesion: 0.18
Nodes (11): CryptoError, BadRecipientKey, Decrypt, Encrypt, HandshakeIncomplete, InvalidSignature, MalformedEnvelope, MalformedHandshake (+3 more)

### Community 116 - "CallSignal"
Cohesion: 0.12
Nodes (16): CallSignal, Answer, Camera, Direct, Hangup, IceCandidate, Offer, Ringing (+8 more)

### Community 117 - "UniffiRustCallStatus"
Cohesion: 0.08
Nodes (32): ByValue, UniffiForeignFutureDroppedCallbackStruct, UniffiByValue, UniffiForeignFutureResultF32, UniffiByValue, UniffiForeignFutureResultF64, UniffiByValue, UniffiForeignFutureResultI16 (+24 more)

### Community 121 - "Mesh.kt"
Cohesion: 0.13
Nodes (6): CallMessage, CallPath, Mesh, Entry, Pipe, TunnelMessage

### Community 122 - "ffi/stickers.rs"
Cohesion: 0.14
Nodes (13): is_avatar(), dir(), animated(), Core, is_safe_sticker(), MAX_ANIMATED, MAX_EDGE, MAX_KEPT (+5 more)

### Community 126 - "UniffiCleaner"
Cohesion: 0.27
Nodes (5): create(), UniffiCleaner, Cleanable, UniffiJnaCleanable, UniffiJnaCleaner

### Community 130 - "AwareRadio.kt"
Cohesion: 0.07
Nodes (8): acceptCancellable(), attempt(), AwareRadio, AttachCallback, DiscoverySessionCallback, DiscoverySessionCallback, NetworkCallback, host()

### Community 132 - "Outcome"
Cohesion: 0.22
Nodes (8): flood_of_relayed_messages_never_blocks_ours(), Outcome, Delivered, FileDone, FilesPaused, Refused, Relayed, relayed_files_never_push_out_messages()

### Community 137 - "CoreTest.kt"
Cohesion: 0.06
Nodes (11): MediaState, Connected, Interrupted, MediaBridge, Outside, DeviceReadings, CoreTest, Phone (+3 more)

### Community 138 - "Request"
Cohesion: 0.29
Nodes (7): Request, GetChunk, GetIndex, PutChunk, PutIndex, signable(), SignedItem

### Community 140 - "Phase 7: swarm AI"
Cohesion: 0.06
Nodes (28): Energy-proportional design, How to measure, Not done, Targets, When Wi-Fi does not sleep, Where the energy went, and what changed, 1. The wall between the two databases, 2. Models (+20 more)

### Community 142 - "a_gateway_serves_friends_and_only_while_it_is_on"
Cohesion: 0.24
Nodes (9): a_gateway_serves_friends_and_only_while_it_is_on(), tunnel(), TunnelFrame, TunnelKind, Ack, Close, Data, Open (+1 more)

### Community 147 - "MeshService.kt"
Cohesion: 0.06
Nodes (4): CallEffects, CallService, announceRequests(), requestTitle()

### Community 170 - "OpenMoji.kt"
Cohesion: 0.31
Nodes (4): StickerTab(), matching(), OpenMoji, OpenMojiPack

### Community 178 - "CallPhase"
Cohesion: 0.29
Nodes (7): CallPhase, Calling, Connected, Connecting, Ended, Reconnecting, Ringing

### Community 179 - "Delivery"
Cohesion: 0.33
Nodes (5): Delivery, Delivered, Failed, Queued, Sent

### Community 183 - "from_hex"
Cohesion: 0.26
Nodes (6): Core, disappearing_messages_stay_gone_and_their_numbers_are_not_reused(), stars_pins_and_looks_are_kept_per_chat(), from_hex(), gateway_use_is_counted_per_day(), recipient()

### Community 185 - "Shape"
Cohesion: 0.33
Nodes (6): Look, Shape, Circles, Plus, Squares, Waves

### Community 189 - "Reach"
Cohesion: 0.33
Nodes (5): Reach, InternetSync, LocalMesh, MeshOutOfReach, Queued

### Community 200 - "FriendRequest"
Cohesion: 0.33
Nodes (6): FriendRequest, Declined, Received, Sent, strangers(), strangers_become_friends_only_if_both_want_it()

## Knowledge Gaps
- **164 isolated node(s):** `Ringing`, `Calling`, `Connecting`, `Connected`, `Reconnecting` (+159 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 928 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **130 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `ConversationScreen()` connect `ChatExtras.kt` to `PhoneInvite.kt`, `AwareRadio.kt`, `NexusApp.kt`, `VoicePlayer`, `ViewModels.kt`, `ConversationScreen.kt`, `NexusApplication.kt`, `WorldRelay.kt`, `Components.kt`, `ScanScreen.kt`, `ffi/stickers.rs`, `CoreRepository`, `GifTab`, `Calls`?**
  _High betweenness centrality (0.079) - this node is a cross-community bridge._
- **Are the 10 inferred relationships involving `PeerId` (e.g. with `.avatar_for()` and `.details_for()`) actually correct?**
  _`PeerId` has 10 INFERRED edges - model-reasoned connections that need verification._
- **What connects `Ringing`, `Calling`, `Connecting` to the rest of the system?**
  _164 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `MeshWifi.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.1422924901185771 - nodes in this community are weakly interconnected._
- **Why does `PeerId` connect `PeerId` to `db/mod.rs`, `Outcome`, `crypto/mod.rs`, `routing/mod.rs`, `Result`, `SharedDb`, `Core`, `ffi.rs`, `link.rs`, `RoutingTable`, `from_hex`, `privacy.rs`, `Reach`, `.sync_friend`, `ffi/files.rs`, `ffi/mail.rs`, `Id`, `Link`, `db/chat.rs`, `Core`, `ffi/stickers.rs`?**
  _High betweenness centrality (0.065) - this node is a cross-community bridge._
- **Should `PhoneInvite.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.06009783368273934 - nodes in this community are weakly interconnected._
- **Why does `CoreInterface` connect `kotlin` to `nexus_core.kt`?**
  _High betweenness centrality (0.041) - this node is a cross-community bridge._