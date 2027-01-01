# Graph Report - nexus  (2027-01-01)

## Corpus Check
- 117 files · ~149,219 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 47 file(s) not represented in the graph (top: .xml 36, (none) 5, .properties 2)

## Summary
- 3226 nodes · 8082 edges · 217 communities (81 shown, 136 thin omitted)
- Extraction: 96% EXTRACTED · 4% INFERRED · 0% AMBIGUOUS · INFERRED: 288 edges (avg confidence: 0.8)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `c2e39192`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- MeshWifi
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
- UniffiRustCallStatus
- Phase 1 audit (2026-12-31)
- RustBuffer
- LocalSharing.kt
- uniffiRustCallWithError
- CoreRepository
- Gateway.kt
- Result
- SharedDb
- ProfileSection.kt
- ScanScreen.kt
- Files.kt
- BleRadio.kt
- Core
- Call
- CargoNdkBuild
- Android.kt
- IntegrityCheckingUniffiLib
- ByteBuffer
- WorldRelay.kt
- ffi.rs
- link.rs
- calc_contributors.py
- CoroutineScope
- PeerId
- .get
- nexus_core.kt
- Components.kt
- privacy.rs
- LanRadio
- Gateway.kt
- StorageKey.kt
- NsdServiceInfo
- Calls
- Context
- UniffiRustFutureContinuationCallback
- .sync_friend
- ffi/files.rs
- WebRtcMedia.kt
- DirectRadio.kt
- CoreError
- DiscoveryListener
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
- .lowerIntoRustBuffer
- Mesh.kt
- ffi/stickers.rs
- UniffiCleaner
- materialtheme
- AwareRadio.kt
- Outcome
- SdpObserver
- Client
- CoreTest.kt
- src/mail.rs
- Phase 7: swarm AI
- CameraSwitchHandler
- a_gateway_serves_friends_and_only_while_it_is_on
- MediaTest
- MeshService.kt
- ForeignBytes
- MainActivity
- DonationIntegrity.kt
- MediaDrawer.kt
- DonationTest.kt
- BleRadio
- How donations are split
- FfiConverterUInt
- MediaBridge
- from_hex
- Core
- NEXUS
- CoreRepository
- Repo
- NetworkCallback
- Avatars
- Energy-proportional design
- Roadmap
- Reach
- DonationConfig.kt
- .from
- Starred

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
- `SupportSheet()` --calls--> `Tab`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/donate/SupportSheet.kt → android/app/src/main/kotlin/org/nexus/app/ui/NexusApp.kt
- `ChatsScreen()` --calls--> `PickPhoneNumber`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/ui/chats/ChatsScreen.kt → android/app/src/main/kotlin/org/nexus/app/ui/chats/PhoneInvite.kt

## Import Cycles
- 1-file cycle: `nexus-core/src/crypto/mod.rs -> nexus-core/src/crypto/mod.rs`
- 2-file cycle: `nexus-core/src/db/mod.rs -> nexus-core/src/db/signed.rs -> nexus-core/src/db/mod.rs`
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi.rs`
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/friends.rs -> nexus-core/src/ffi.rs`
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/mail.rs -> nexus-core/src/ffi.rs`
- 2-file cycle: `nexus-core/src/db/chat.rs -> nexus-core/src/db/mod.rs -> nexus-core/src/db/chat.rs`
- 3-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/files.rs -> nexus-core/src/ffi/stickers.rs -> nexus-core/src/ffi.rs`
- 3-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/mail.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi.rs`
- 3-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi/privacy.rs -> nexus-core/src/ffi.rs`
- 3-file cycle: `nexus-core/src/db/files.rs -> nexus-core/src/shard/mod.rs -> nexus-core/src/db/mod.rs -> nexus-core/src/db/files.rs`
- 4-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/mail.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi/privacy.rs -> nexus-core/src/ffi.rs`
- 4-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi/privacy.rs -> nexus-core/src/ffi/friends.rs -> nexus-core/src/ffi.rs`
- 4-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi/privacy.rs -> nexus-core/src/ffi/chat.rs -> nexus-core/src/ffi.rs`
- 5-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/mail.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi/privacy.rs -> nexus-core/src/ffi/friends.rs -> nexus-core/src/ffi.rs`
- 5-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/mail.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi/privacy.rs -> nexus-core/src/ffi/chat.rs -> nexus-core/src/ffi.rs`

## Communities (217 total, 136 thin omitted)

### Community 1 - "PhoneInvite.kt"
Cohesion: 0.07
Nodes (15): AddContactDialog(), MyCodeSheet(), Choice(), composeSms(), invitation(), inviteLink(), inviteWithQr(), openWhatsApp() (+7 more)

### Community 2 - "db/mod.rs"
Cohesion: 0.06
Nodes (33): apply_limits(), WalUnavailable, every_connection_gets_the_required_pragmas(), text_enum!, MAX_BEACON_LIFETIME_MS, migrate(), newer_schema_is_refused(), open() (+25 more)

### Community 3 - "NexusApp.kt"
Cohesion: 0.07
Nodes (18): DeviceViewModel, ContactDraft, contactCodeIn(), inviteIn(), short(), MeshSwitch, Denied, Off (+10 more)

### Community 4 - "CoreError"
Cohesion: 0.15
Nodes (13): DbError, AuthorOverAllowance, BadBeaconExpiry, CapExceeded, Crypto, GatewaysFull, IntelligencePaused, InvalidSignature (+5 more)

### Community 5 - "CLAUDE.md"
Cohesion: 0.40
Nodes (4): Current Build Order (STRICT), graphify, Non-Negotiable Architecture Constraints, Rules (Ponytail Lite)

### Community 10 - "crypto/mod.rs"
Cohesion: 0.05
Nodes (40): claiming_someone_elses_identity_fails(), connect(), each_session_has_its_own_keys(), envelope_is_unreadable_to_anyone_but_the_recipient(), envelope_key(), ENVELOPE_OVERHEAD, envelope_round_trips_and_names_its_sender(), envelope_statement() (+32 more)

### Community 11 - "routing/mod.rs"
Cohesion: 0.11
Nodes (24): AGING_UNIT_MS, B, BETA, C, close(), encounters_follow_equation_1(), forwarding_weighs_battery_signal_and_buffer(), GAMMA (+16 more)

### Community 12 - "phase2.rs"
Cohesion: 0.07
Nodes (47): PowerMode, Balanced, Conservation, HighPerf, device_profile(), power_mode(), review_quarantine(), byte_caps_are_enforced() (+39 more)

### Community 13 - "UniffiRustCallStatus"
Cohesion: 0.08
Nodes (32): ByValue, UniffiForeignFutureDroppedCallbackStruct, UniffiByValue, UniffiForeignFutureResultF32, UniffiByValue, UniffiForeignFutureResultF64, UniffiByValue, UniffiForeignFutureResultI16 (+24 more)

### Community 14 - "Phase 1 audit (2026-12-31)"
Cohesion: 0.12
Nodes (16): Considered and rejected, Crates and platform, Encryption at rest for `private.db`, Helpers, LKQ split by plane, Open, Phase 1 audit (2026-12-31), Phase 2 hardening (+8 more)

### Community 16 - "RustBuffer"
Cohesion: 0.05
Nodes (3): RustBuffer, ByReference, ByValue

### Community 17 - "LocalSharing.kt"
Cohesion: 0.09
Nodes (19): sameNetwork(), credentials(), escaped(), Hotspot, Failed, Off, On, Starting (+11 more)

### Community 18 - "uniffiRustCallWithError"
Cohesion: 0.19
Nodes (25): `addContact`(), `avatar`(), callWithHandle(), `chats`(), `contactCode`(), `fileContent`(), `openLink`(), `ownProfile`() (+17 more)

### Community 19 - "CoreRepository"
Cohesion: 0.08
Nodes (19): Contact, Gateway, MeshState, Neighbour, Radio, Ble, Lan, WifiAware (+11 more)

### Community 21 - "Gateway.kt"
Cohesion: 0.11
Nodes (7): Gateway, Budget, Dht, Key, Stream, ShareServer, Request

### Community 22 - "Result"
Cohesion: 0.08
Nodes (11): Conversation, Delivery, Delivered, Failed, Queued, Sent, Message, Peer (+3 more)

### Community 23 - "SharedDb"
Cohesion: 0.10
Nodes (14): Envelope, counters_always_equal_the_real_sums(), NotPending, lkq_item(), LkqItem, LkqKind, EmbeddingSync, IntelDoc (+6 more)

### Community 24 - "ProfileSection.kt"
Cohesion: 0.05
Nodes (11): MicButton(), Avatar(), initials(), drawMiddle(), drawnAvatar(), picture(), ProfileEditor(), ProfileSection() (+3 more)

### Community 25 - "ScanScreen.kt"
Cohesion: 0.07
Nodes (3): decodeQr(), readQr(), ScanScreen()

### Community 27 - "Files.kt"
Cohesion: 0.18
Nodes (7): compressPhoto(), decodeOnAndroid8(), decodePhoto(), openFile(), photoSize(), readAttachment(), readFile()

### Community 28 - "BleRadio.kt"
Cohesion: 0.06
Nodes (5): isPublic(), GuestMessage, GuestRoom, json(), quoted()

### Community 29 - "Core"
Cohesion: 0.24
Nodes (13): gateway_use_is_counted_per_day(), carriers_learn_nothing_and_their_failures_lose_nothing(), Core, friends(), link(), messages_fail_over_to_the_internet_and_back_without_duplicates(), off_or_saving_power_means_no_requests(), reach() (+5 more)

### Community 30 - "Call"
Cohesion: 0.09
Nodes (11): CallActions, CallScreen(), Controls(), IncomingControls(), Labelled(), Preview(), Round(), Status() (+3 more)

### Community 44 - "Android.kt"
Cohesion: 0.08
Nodes (9): deviceReadings(), BroadcastReceiver, read(), askForWifi(), bluetoothOn(), broadcasts(), BroadcastReceiver, wifiOn() (+1 more)

### Community 45 - "IntegrityCheckingUniffiLib"
Cohesion: 0.06
Nodes (3): IntegrityCheckingUniffiLib, uniffiCheckApiChecksums(), uniffiCheckContractApiVersion()

### Community 46 - "ByteBuffer"
Cohesion: 0.06
Nodes (9): FfiConverter, FfiConverterBoolean, FfiConverterDouble, FfiConverterLong, FfiConverterShort, FfiConverterString, FfiConverterULong, FfiConverterUShort (+1 more)

### Community 47 - "WorldRelay.kt"
Cohesion: 0.09
Nodes (11): untilNext(), Dht, Logged, OwnDht, RelayState, Friend, NoInternet, Off (+3 more)

### Community 48 - "ffi.rs"
Cohesion: 0.06
Nodes (43): bad_input_is_refused(), flush_signals(), StarredRecord, ChatRecord, CONTACT_PREFIX, Core, data_survives_reopening_and_needs_the_right_key(), DAY (+35 more)

### Community 49 - "link.rs"
Cohesion: 0.04
Nodes (51): FriendRequest, Declined, Received, Sent, ACK, ACK_TIMEOUT_MS, all_links_say_hello_at_the_same_moment(), announced_limit_really_fits() (+43 more)

### Community 50 - "calc_contributors.py"
Cohesion: 0.10
Nodes (9): check(), digest(), is_ai(), main(), percentages(), read_commits(), split(), handle() (+1 more)

### Community 51 - "CoroutineScope"
Cohesion: 0.18
Nodes (4): Server, ServerPipe, quietly(), usable()

### Community 53 - "PeerId"
Cohesion: 0.10
Nodes (5): PeerId, PrivateDb, Candidate, CommunityDoc, GatewayBeacon

### Community 54 - ".get"
Cohesion: 0.12
Nodes (6): FfiConverterCallbackInterface, FfiConverterUByte, InternalException, UniffiHandleMap, UniffiNullRustCallStatusErrorHandler, UniffiRustCallStatusErrorHandler

### Community 55 - "nexus_core.kt"
Cohesion: 0.05
Nodes (25): close(), destroy(), Disposable, findLibraryName(), NoHandle, UniffiCallbackInterfaceClone, UniffiCallbackInterfaceFree, UniffiCallbackInterfaceMailCarrierMethod0 (+17 more)

### Community 56 - "Components.kt"
Cohesion: 0.10
Nodes (26): Device, CommunityAiScreen(), ChatsScreen(), NamePrompt(), heading(), Composer(), ConservationBanner(), DeviceBadge() (+18 more)

### Community 57 - "privacy.rs"
Cohesion: 0.13
Nodes (11): Privacy, dir(), ALL, AWAY, friends_see_who_is_there_and_strangers_do_not(), Here, here(), HIDDEN (+3 more)

### Community 58 - "LanRadio"
Cohesion: 0.19
Nodes (6): covers(), LanRadio, LocalNetwork, localNetwork(), wifi(), NetworkCallback

### Community 59 - "Gateway.kt"
Cohesion: 0.09
Nodes (4): connectTarget(), parseTarget(), readHead(), SharingState

### Community 60 - "StorageKey.kt"
Cohesion: 0.17
Nodes (4): createWrappingKey(), openCore(), storageKey(), wrappingKey()

### Community 62 - "Calls"
Cohesion: 0.07
Nodes (14): CallEffects, Call, CallMedia, CallPhase, Calling, Connected, Connecting, Ended (+6 more)

### Community 63 - "Context"
Cohesion: 0.21
Nodes (6): Contributor, contributors(), paymentQr(), StickerTab(), OpenMoji, OpenMojiPack

### Community 66 - ".sync_friend"
Cohesion: 0.24
Nodes (8): MailReport, Round, Stop, Failed, Unreachable, hostile_requests_and_indexes_are_refused(), Target, target()

### Community 68 - "ffi/files.rs"
Cohesion: 0.06
Nodes (44): Hash, sha256(), FILE_PART, FILE_WAIT_MS, FILE_PRIORITY, ShardManifest, clean_name(), Core (+36 more)

### Community 71 - "CoreError"
Cohesion: 0.08
Nodes (25): CoreError, BadKeyLength, Crypto, InvalidAbout, InvalidAvatar, InvalidContact, InvalidEnvelope, InvalidFile (+17 more)

### Community 73 - "ViewModels.kt"
Cohesion: 0.10
Nodes (21): acceptFriend(), addInvited(), attempt(), contactCode(), declineFriend(), markRead(), openFile(), pin() (+13 more)

### Community 75 - "ffi/mail.rs"
Cohesion: 0.13
Nodes (7): DhtNode, FakeDht, GRACE, MailCarrier, MINUTE, RENEW_MS, YESTERDAY_MS

### Community 76 - "StickerFiles.kt"
Cohesion: 0.13
Nodes (13): animatedWebp(), Crop, decodeSticker(), drawCaption(), drawCropped(), gifToWebp(), square(), starterSticker() (+5 more)

### Community 80 - "Id"
Cohesion: 0.05
Nodes (16): ChatSettings, Details, PrivateDb, reaction_row(), Signal, FileInfo, FileState, Expired (+8 more)

### Community 99 - "ffi/chat.rs"
Cohesion: 0.13
Nodes (25): a_dead_link_is_noticed_but_an_old_version_is_not_taken_for_dead(), an_invitation_names_the_friend_until_they_speak_for_themselves(), AVATAR_EDGE, chat(), friends(), HOUR, MAX_ABOUT_CHARS, MAX_AVATAR (+17 more)

### Community 100 - ".write"
Cohesion: 0.36
Nodes (4): Entry, Index, MailKeys, only_the_two_friends_share_an_address_that_changes_daily()

### Community 102 - "VoicePlayer"
Cohesion: 0.17
Nodes (4): VoiceNote, VoicePlayer, Bytes, VoiceRecorder

### Community 103 - "Link"
Cohesion: 0.11
Nodes (10): beacon_frame(), InFlight, Link, Phase, Broken, Handshake, Open, Reader (+2 more)

### Community 104 - "db/chat.rs"
Cohesion: 0.13
Nodes (4): Reactions, TRAVEL_MS, PrivateDb, Sticker

### Community 105 - "Core"
Cohesion: 0.15
Nodes (4): is_avatar(), clean_name(), Core, open_chat()

### Community 106 - "ChatExtras.kt"
Cohesion: 0.05
Nodes (30): Chat, Message, Route, Direct, Internet, Queued, Relayed, Switching (+22 more)

### Community 108 - "only_message"
Cohesion: 0.20
Nodes (29): a_gateway_serves_friends_and_only_while_it_is_on(), beacons_spread_and_count_hops(), befriend(), broken_or_hostile_links_die(), call_signals_cross_between_contacts_only(), connect(), conservation_pauses_files_but_not_messages(), conservation_still_sends_and_relays() (+21 more)

### Community 115 - "CryptoError"
Cohesion: 0.18
Nodes (11): CryptoError, BadRecipientKey, Decrypt, Encrypt, HandshakeIncomplete, InvalidSignature, MalformedEnvelope, MalformedHandshake (+3 more)

### Community 116 - "CallSignal"
Cohesion: 0.13
Nodes (14): CallSignal, Answer, Camera, Direct, Hangup, IceCandidate, Offer, Ringing (+6 more)

### Community 117 - ".lowerIntoRustBuffer"
Cohesion: 0.26
Nodes (3): FfiConverterByteArray, FfiConverterRustBuffer, UniffiRustCallStatusBuffer

### Community 121 - "Mesh.kt"
Cohesion: 0.13
Nodes (5): CallPath, Mesh, Entry, Pipe, TunnelMessage

### Community 122 - "ffi/stickers.rs"
Cohesion: 0.19
Nodes (12): animated(), Core, is_safe_sticker(), MAX_ANIMATED, MAX_EDGE, MAX_KEPT, MAX_STICKER, only_small_webp_pictures_are_stickers() (+4 more)

### Community 126 - "UniffiCleaner"
Cohesion: 0.27
Nodes (5): create(), UniffiCleaner, Cleanable, UniffiJnaCleanable, UniffiJnaCleaner

### Community 128 - "materialtheme"
Cohesion: 0.14
Nodes (5): animated(), NexusTheme, Dark, Light, Palette

### Community 130 - "AwareRadio.kt"
Cohesion: 0.07
Nodes (9): acceptCancellable(), attempt(), AwareRadio, AttachCallback, DiscoverySessionCallback, DiscoverySessionCallback, NetworkCallback, host() (+1 more)

### Community 132 - "Outcome"
Cohesion: 0.22
Nodes (8): flood_of_relayed_messages_never_blocks_ours(), Outcome, Delivered, FileDone, FilesPaused, Refused, Relayed, relayed_files_never_push_out_messages()

### Community 137 - "CoreTest.kt"
Cohesion: 0.05
Nodes (8): MediaState, Connected, Interrupted, DeviceReadings, CoreTest, FakeMedia, Phone, stop()

### Community 138 - "src/mail.rs"
Cohesion: 0.13
Nodes (12): DAY_MS, MAX_ACKS, MAX_CHUNKS, MAX_ITEM, Request, GetChunk, GetIndex, PutChunk (+4 more)

### Community 140 - "Phase 7: swarm AI"
Cohesion: 0.22
Nodes (9): 2. Models, 3. When it may work, 4. Learning together, 5. Milestones, 6. Risks and open questions, Attacks, Phase 7: swarm AI, Proof of a real phone (+1 more)

### Community 142 - "a_gateway_serves_friends_and_only_while_it_is_on"
Cohesion: 0.20
Nodes (9): LinkUpdate, PRESENCE, tunnel(), TunnelFrame, TunnelKind, Ack, Close, Data (+1 more)

### Community 147 - "MeshService.kt"
Cohesion: 0.05
Nodes (4): Internet, announceRequests(), requestTitle(), NexusApplication

### Community 170 - "MediaDrawer.kt"
Cohesion: 0.13
Nodes (7): EmojiGrid(), GifTab(), kept(), MediaDrawer(), phoneEmoji(), RemoveDialog(), StickerImage()

### Community 171 - "DonationTest.kt"
Cohesion: 0.13
Nodes (10): shareOf(), AmountPicker(), SupportSheet(), Upi(), upiAmount(), UpiCode(), upiReference(), upiUri() (+2 more)

### Community 174 - "BleRadio"
Cohesion: 0.12
Nodes (11): newToken(), BleRadio, AdvertiseCallback, Seen, Step, Connected, Mtu, Services (+3 more)

### Community 177 - "How donations are split"
Cohesion: 0.20
Nodes (5): AI and bots are never paid, For the maintainer, How donations are split, How shares are calculated, How to get your share

### Community 179 - "MediaBridge"
Cohesion: 0.29
Nodes (3): MediaBridge, Outside, Phase 6A calls

### Community 183 - "from_hex"
Cohesion: 0.25
Nodes (6): Core, disappearing_messages_stay_gone_and_their_numbers_are_not_reused(), ProfileRecord, stars_pins_and_looks_are_kept_per_chat(), from_hex(), recipient()

### Community 186 - "NEXUS"
Cohesion: 0.29
Nodes (7): Build, Features, License, NEXUS, Privacy and security, Roadmap, Support

### Community 189 - "Repo"
Cohesion: 0.40
Nodes (5): Answer, Repo, Private, Shared, 1. The wall between the two databases

### Community 200 - "Energy-proportional design"
Cohesion: 0.33
Nodes (6): Energy-proportional design, How to measure, Not done, Targets, When Wi-Fi does not sleep, Where the energy went, and what changed

### Community 211 - "Roadmap"
Cohesion: 0.33
Nodes (6): Built: internet gateway, Optional later: webhook bridge, Phase 6B, built: browser chat over a local hotspot, Phase 6B, built: SMS fallback, Phase 6D, built: worldwide relay over the BitTorrent DHT (BEP 44), Roadmap

### Community 212 - "Reach"
Cohesion: 0.40
Nodes (5): Reach, InternetSync, LocalMesh, MeshOutOfReach, Queued

## Knowledge Gaps
- **164 isolated node(s):** `Off`, `Starting`, `Beacon`, `Document`, `Envelope` (+159 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 952 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **136 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `ConversationScreen()` connect `ChatExtras.kt` to `ByteArray`, `PhoneInvite.kt`, `AwareRadio.kt`, `NexusApp.kt`, `VoicePlayer`, `ConversationScreen.kt`, `ViewModels.kt`, `MediaDrawer.kt`, `Android.kt`, `WorldRelay.kt`, `Call`, `ProfileSection.kt`, `privacy.rs`, `Components.kt`, `Calls`?**
  _High betweenness centrality (0.076) - this node is a cross-community bridge._
- **Are the 10 inferred relationships involving `PeerId` (e.g. with `.avatar_for()` and `.details_for()`) actually correct?**
  _`PeerId` has 10 INFERRED edges - model-reasoned connections that need verification._
- **What connects `Off`, `Starting`, `Beacon` to the rest of the system?**
  _164 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `PhoneInvite.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.06676342525399129 - nodes in this community are weakly interconnected._
- **Why does `UniffiLib` connect `UniffiLib` to `UniffiRustFutureContinuationCallback`, `RustBuffer`, `nexus_core.kt`, `Pointer`, `UniffiCleaner`?**
  _High betweenness centrality (0.068) - this node is a cross-community bridge._
- **Should `db/mod.rs` be split into smaller, more focused modules?**
  _Cohesion score 0.05701754385964912 - nodes in this community are weakly interconnected._
- **Why does `PeerId` connect `PeerId` to `db/mod.rs`, `Outcome`, `crypto/mod.rs`, `routing/mod.rs`, `Result`, `SharedDb`, `Core`, `ffi.rs`, `link.rs`, `from_hex`, `Core`, `privacy.rs`, `.sync_friend`, `ffi/files.rs`, `ffi/mail.rs`, `Id`, `Link`, `db/chat.rs`, `Core`?**
  _High betweenness centrality (0.047) - this node is a cross-community bridge._