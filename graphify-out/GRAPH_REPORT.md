# Graph Report - nexus  (2027-01-01)

## Corpus Check
- 112 files · ~146,952 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 46 file(s) not represented in the graph (top: .xml 36, (none) 4, .properties 2)

## Summary
- 3169 nodes · 7958 edges · 215 communities (81 shown, 134 thin omitted)
- Extraction: 96% EXTRACTED · 4% INFERRED · 0% AMBIGUOUS · INFERRED: 285 edges (avg confidence: 0.8)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `560df72b`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- MeshWifi
- PhoneInvite.kt
- DeviceProfile
- NexusApp.kt
- CoreError
- CLAUDE.md
- .claude/CLAUDE.md
- nexus-core
- ConversationScreen.kt
- crypto/mod.rs
- routing/mod.rs
- phase2.rs
- phase1_db.rs
- Phase 1 audit (2026-12-31)
- PrivateDb
- LocalSharing.kt
- uniffiRustCallWithError
- CoreRepository
- Gateway.kt
- Result
- SharedDb
- Components.kt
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
- shard/mod.rs
- CoroutineScope
- Android.kt
- .get
- nexus_core.kt
- Components.kt
- privacy.rs
- LanRadio
- SettingsScreen.kt
- StorageKey.kt
- NsdServiceInfo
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
- PeerId
- ffi/chat.rs
- .write
- VoicePlayer
- Link
- sha256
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
- LanRadio.kt
- Mesh.kt
- ffi/stickers.rs
- UniffiCleaner
- materialtheme
- AwareRadio.kt
- Outcome
- SdpObserver
- Client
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
- DonationIntegrity.kt
- OpenMoji.kt
- DonationTest.kt
- BleRadio
- .handle_frame
- CallPhase
- MediaBridge
- from_hex
- Shape
- .receive_part
- CoreRepository
- FileState
- NetworkCallback
- NetworkCallback
- ShardError
- .close
- DonationConfig.kt
- .from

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
- `max_file_bytes()` --references--> `DeviceLimits`  [INFERRED]
  nexus-core/src/ffi/files.rs → nexus-core/src/device/mod.rs
- `SupportSheet()` --calls--> `Tab`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/donate/SupportSheet.kt → android/app/src/main/kotlin/org/nexus/app/ui/NexusApp.kt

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

## Communities (215 total, 134 thin omitted)

### Community 1 - "PhoneInvite.kt"
Cohesion: 0.06
Nodes (17): Sponsors(), SupportSheet(), view(), AddContactDialog(), MyCodeSheet(), Choice(), composeSms(), invitation() (+9 more)

### Community 2 - "DeviceProfile"
Cohesion: 0.09
Nodes (19): apply_limits(), migrate(), open(), caps_follow_tier_and_shrink_with_free_storage(), DeviceLimits, DeviceProfile, DeviceTier, High (+11 more)

### Community 3 - "NexusApp.kt"
Cohesion: 0.05
Nodes (16): DeviceViewModel, ContactDraft, contactCodeIn(), inviteIn(), short(), NexusApp(), Screens(), Tab (+8 more)

### Community 4 - "CoreError"
Cohesion: 0.14
Nodes (14): DbError, AuthorOverAllowance, BadBeaconExpiry, CapExceeded, Crypto, GatewaysFull, IntelligencePaused, InvalidSignature (+6 more)

### Community 5 - "CLAUDE.md"
Cohesion: 0.40
Nodes (4): Current Build Order (STRICT), graphify, Non-Negotiable Architecture Constraints, Rules (Ponytail Lite)

### Community 9 - "ConversationScreen.kt"
Cohesion: 0.05
Nodes (4): askForBluetooth(), askForWifi(), granted(), StarredScreen()

### Community 10 - "crypto/mod.rs"
Cohesion: 0.06
Nodes (39): claiming_someone_elses_identity_fails(), connect(), each_session_has_its_own_keys(), Envelope, envelope_is_unreadable_to_anyone_but_the_recipient(), envelope_key(), ENVELOPE_OVERHEAD, envelope_round_trips_and_names_its_sender() (+31 more)

### Community 11 - "routing/mod.rs"
Cohesion: 0.11
Nodes (24): AGING_UNIT_MS, B, BETA, C, close(), encounters_follow_equation_1(), forwarding_weighs_battery_signal_and_buffer(), GAMMA (+16 more)

### Community 12 - "phase2.rs"
Cohesion: 0.10
Nodes (26): Signature, QuarantineItem, CommunityDoc, GatewayBeacon, review_quarantine(), beacons_are_verified_and_expire(), conservation_leaves_docs_pending(), coordinator_gives_trusted_peers_the_larger_allowance() (+18 more)

### Community 13 - "phase1_db.rs"
Cohesion: 0.16
Nodes (19): byte_caps_are_enforced(), CONVERSATION, crash_child(), databases_are_isolated(), envelope(), foreign_keys_are_enforced(), fresh_dir(), late_acknowledgement_cannot_delete_a_newer_item() (+11 more)

### Community 14 - "Phase 1 audit (2026-12-31)"
Cohesion: 0.12
Nodes (16): Considered and rejected, Crates and platform, Encryption at rest for `private.db`, Helpers, LKQ split by plane, Open, Phase 1 audit (2026-12-31), Phase 2 hardening (+8 more)

### Community 17 - "LocalSharing.kt"
Cohesion: 0.09
Nodes (19): sameNetwork(), credentials(), escaped(), Hotspot, Failed, Off, On, Starting (+11 more)

### Community 18 - "uniffiRustCallWithError"
Cohesion: 0.08
Nodes (25): `addContact`(), `avatar`(), callWithHandle(), `chats`(), `fileContent`(), `openLink`(), `ownProfile`(), `pinMessage`() (+17 more)

### Community 19 - "CoreRepository"
Cohesion: 0.07
Nodes (23): Answer, Contact, Gateway, MeshState, Neighbour, Radio, Ble, Lan (+15 more)

### Community 21 - "Gateway.kt"
Cohesion: 0.05
Nodes (15): connectTarget(), Gateway, Budget, Dht, Key, Stream, parseTarget(), readHead() (+7 more)

### Community 22 - "Result"
Cohesion: 0.08
Nodes (10): Delivery, Delivered, Failed, Queued, Sent, Message, Peer, PrivateDb (+2 more)

### Community 23 - "SharedDb"
Cohesion: 0.07
Nodes (30): counters_always_equal_the_real_sums(), NotPending, every_connection_gets_the_required_pragmas(), lkq_item(), LkqItem, LkqKind, EmbeddingSync, IntelDoc (+22 more)

### Community 24 - "Components.kt"
Cohesion: 0.04
Nodes (16): Route, Direct, Internet, Queued, Relayed, Switching, MicButton(), Avatar() (+8 more)

### Community 25 - "ScanScreen.kt"
Cohesion: 0.07
Nodes (3): decodeQr(), readQr(), ScanScreen()

### Community 26 - "FileState"
Cohesion: 0.18
Nodes (7): FileRecord, Part<'a>, voice_ms(), Media, media(), Gif, Sticker

### Community 27 - "Files.kt"
Cohesion: 0.20
Nodes (7): compressPhoto(), decodeOnAndroid8(), decodePhoto(), openFile(), photoSize(), readAttachment(), readFile()

### Community 29 - "Core"
Cohesion: 0.24
Nodes (13): carriers_learn_nothing_and_their_failures_lose_nothing(), Core, friends(), link(), MailReport, messages_fail_over_to_the_internet_and_back_without_duplicates(), off_or_saving_power_means_no_requests(), reach() (+5 more)

### Community 30 - "Call"
Cohesion: 0.09
Nodes (10): CallActions, CallScreen(), Controls(), IncomingControls(), Labelled(), Preview(), Round(), Status() (+2 more)

### Community 44 - "NexusApplication.kt"
Cohesion: 0.10
Nodes (5): deviceReadings(), BroadcastReceiver, read(), Internet, NexusApplication

### Community 45 - "IntegrityCheckingUniffiLib"
Cohesion: 0.06
Nodes (3): IntegrityCheckingUniffiLib, uniffiCheckApiChecksums(), uniffiCheckContractApiVersion()

### Community 46 - "ByteBuffer"
Cohesion: 0.05
Nodes (11): `contactCode`(), FfiConverter, FfiConverterBoolean, FfiConverterDouble, FfiConverterLong, FfiConverterShort, FfiConverterString, FfiConverterUByte (+3 more)

### Community 47 - "WorldRelay.kt"
Cohesion: 0.09
Nodes (11): untilNext(), Dht, Logged, OwnDht, RelayState, Friend, NoInternet, Off (+3 more)

### Community 48 - "ffi.rs"
Cohesion: 0.05
Nodes (45): FriendRequest, Declined, Received, Sent, SharedCounts, bad_input_is_refused(), flush_signals(), CONTACT_PREFIX (+37 more)

### Community 49 - "link.rs"
Cohesion: 0.04
Nodes (46): ACK, ACK_TIMEOUT_MS, all_links_say_hello_at_the_same_moment(), announced_limit_really_fits(), AVATAR, AVATAR_WANTED, BEACON, CALL_ANSWER (+38 more)

### Community 50 - "shard/mod.rs"
Cohesion: 0.23
Nodes (12): FILE_PART, FILE_WAIT_MS, any_two_shards_can_be_lost(), corrupt_shards_count_as_missing(), DATA_SHARDS, empty_payload_and_mixed_manifests_are_refused(), PARITY_SHARDS, reconstruct() (+4 more)

### Community 51 - "CoroutineScope"
Cohesion: 0.18
Nodes (3): Server, ServerPipe, usable()

### Community 53 - "Android.kt"
Cohesion: 0.22
Nodes (4): bluetoothOn(), broadcasts(), BroadcastReceiver, wifiOn()

### Community 54 - ".get"
Cohesion: 0.08
Nodes (10): FfiConverterByteArray, FfiConverterCallbackInterface, FfiConverterRustBuffer, InternalException, UniffiCleanAction, uniffiCloneHandle(), UniffiHandleMap, UniffiNullRustCallStatusErrorHandler (+2 more)

### Community 55 - "nexus_core.kt"
Cohesion: 0.04
Nodes (55): close(), destroy(), Disposable, findLibraryName(), ByValue, NoHandle, UniffiCallbackInterfaceClone, UniffiCallbackInterfaceFree (+47 more)

### Community 56 - "Components.kt"
Cohesion: 0.12
Nodes (37): Chat, Device, CommunityAiScreen(), ChatInfo(), ChatRow(), ChatsScreen(), NamePrompt(), RequestRow() (+29 more)

### Community 57 - "privacy.rs"
Cohesion: 0.12
Nodes (12): Privacy, insert_receipts(), ALL, AWAY, Core, friends_see_who_is_there_and_strangers_do_not(), Here, here() (+4 more)

### Community 58 - "LanRadio"
Cohesion: 0.17
Nodes (7): newToken(), covers(), LanRadio, LocalNetwork, localNetwork(), wifi(), NetworkCallback

### Community 59 - "SettingsScreen.kt"
Cohesion: 0.11
Nodes (3): Linked(), SettingsScreen(), Toggle()

### Community 60 - "StorageKey.kt"
Cohesion: 0.15
Nodes (4): createWrappingKey(), openCore(), storageKey(), wrappingKey()

### Community 61 - "NsdServiceInfo"
Cohesion: 0.17
Nodes (3): ResolveListener, DiscoveryListener, RegistrationListener

### Community 62 - "Calls"
Cohesion: 0.11
Nodes (7): Call, CallMedia, Calls, MediaState, Connected, Interrupted, DirectLink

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
Cohesion: 0.12
Nodes (14): FILE_PRIORITY, clean_name(), malformed_parts_are_refused(), MAX_FILE, max_file_bytes(), MAX_FILE_NAME, MAX_KEPT, MAX_VOICE (+6 more)

### Community 71 - "CoreError"
Cohesion: 0.08
Nodes (25): CoreError, BadKeyLength, Crypto, InvalidAbout, InvalidAvatar, InvalidContact, InvalidEnvelope, InvalidFile (+17 more)

### Community 72 - "Step"
Cohesion: 0.29
Nodes (7): Step, Connected, Mtu, Services, Signal, Subscribed, Written

### Community 73 - "ViewModels.kt"
Cohesion: 0.10
Nodes (21): acceptFriend(), addInvited(), attempt(), contactCode(), declineFriend(), markRead(), openFile(), pin() (+13 more)

### Community 75 - "ffi/mail.rs"
Cohesion: 0.11
Nodes (12): DhtNode, FakeDht, GRACE, MailCarrier, MINUTE, Reach, InternetSync, LocalMesh (+4 more)

### Community 76 - "StickerFiles.kt"
Cohesion: 0.17
Nodes (13): animatedWebp(), Crop, decodeSticker(), drawCaption(), drawCropped(), gifToWebp(), square(), starterSticker() (+5 more)

### Community 80 - "PeerId"
Cohesion: 0.05
Nodes (15): Hash, PeerId, ChatSettings, Details, PrivateDb, reaction_row(), Reactions, Signal (+7 more)

### Community 99 - "ffi/chat.rs"
Cohesion: 0.09
Nodes (18): AVATAR_EDGE, HOUR, MAX_ABOUT_CHARS, MAX_AVATAR, MAX_EMOJI, MAX_KEEP_HOURS, MAX_READ, NOT_TEXT (+10 more)

### Community 100 - ".write"
Cohesion: 0.36
Nodes (4): Entry, Index, MailKeys, only_the_two_friends_share_an_address_that_changes_daily()

### Community 102 - "VoicePlayer"
Cohesion: 0.18
Nodes (3): VoicePlayer, Bytes, VoiceRecorder

### Community 103 - "Link"
Cohesion: 0.15
Nodes (8): beacon_frame(), InFlight, Link, Phase, Broken, Handshake, Open, State

### Community 104 - "sha256"
Cohesion: 0.20
Nodes (3): sha256(), PrivateDb, Sticker

### Community 106 - "ChatExtras.kt"
Cohesion: 0.08
Nodes (13): Message, Starred, preview(), Quote(), ReactionPicker(), Reactions(), swipeToReply(), wallpaper() (+5 more)

### Community 108 - "only_message"
Cohesion: 0.19
Nodes (30): a_gateway_serves_friends_and_only_while_it_is_on(), beacons_spread_and_count_hops(), befriend(), broken_or_hostile_links_die(), call_signals_cross_between_contacts_only(), connect(), conservation_pauses_files_but_not_messages(), conservation_still_sends_and_relays() (+22 more)

### Community 109 - "UniffiLib"
Cohesion: 0.04
Nodes (6): RustBuffer, ByReference, ByValue, uniffiEnsureInitialized(), UniffiLib, UniffiRustFutureContinuationCallback

### Community 115 - "CryptoError"
Cohesion: 0.18
Nodes (11): CryptoError, BadRecipientKey, Decrypt, Encrypt, HandshakeIncomplete, InvalidSignature, MalformedEnvelope, MalformedHandshake (+3 more)

### Community 116 - "CallSignal"
Cohesion: 0.13
Nodes (14): CallSignal, Answer, Camera, Direct, Hangup, IceCandidate, Offer, Ringing (+6 more)

### Community 121 - "Mesh.kt"
Cohesion: 0.13
Nodes (6): CallMessage, CallPath, Mesh, Entry, Pipe, TunnelMessage

### Community 122 - "ffi/stickers.rs"
Cohesion: 0.13
Nodes (13): is_avatar(), dir(), animated(), Core, is_safe_sticker(), MAX_ANIMATED, MAX_EDGE, MAX_KEPT (+5 more)

### Community 126 - "UniffiCleaner"
Cohesion: 0.27
Nodes (5): create(), UniffiCleaner, Cleanable, UniffiJnaCleanable, UniffiJnaCleaner

### Community 130 - "AwareRadio.kt"
Cohesion: 0.09
Nodes (7): acceptCancellable(), attempt(), AwareRadio, AttachCallback, DiscoverySessionCallback, DiscoverySessionCallback, host()

### Community 132 - "Outcome"
Cohesion: 0.22
Nodes (8): flood_of_relayed_messages_never_blocks_ours(), Outcome, Delivered, FileDone, FilesPaused, Refused, Relayed, relayed_files_never_push_out_messages()

### Community 137 - "CoreTest.kt"
Cohesion: 0.04
Nodes (7): DeviceReadings, SocketPipe, inviteLink(), CoreTest, FakeMedia, Phone, stop()

### Community 138 - "Request"
Cohesion: 0.29
Nodes (7): Request, GetChunk, GetIndex, PutChunk, PutIndex, signable(), SignedItem

### Community 140 - "Phase 7: swarm AI"
Cohesion: 0.06
Nodes (29): Energy-proportional design, How to measure, Not done, Targets, When Wi-Fi does not sleep, Where the energy went, and what changed, 1. The wall between the two databases, 2. Models (+21 more)

### Community 142 - "a_gateway_serves_friends_and_only_while_it_is_on"
Cohesion: 0.16
Nodes (10): LinkUpdate, PRESENCE, tunnel(), TunnelFrame, TunnelKind, Ack, Close, Data (+2 more)

### Community 147 - "MeshService.kt"
Cohesion: 0.08
Nodes (4): CallEffects, CallService, announceRequests(), requestTitle()

### Community 170 - "OpenMoji.kt"
Cohesion: 0.17
Nodes (11): EmojiGrid(), GifTab(), kept(), MediaDrawer(), phoneEmoji(), RemoveDialog(), StickerImage(), StickerTab() (+3 more)

### Community 171 - "DonationTest.kt"
Cohesion: 0.19
Nodes (4): upiAmount(), upiReference(), upiUri(), DonationTest

### Community 174 - "BleRadio"
Cohesion: 0.24
Nodes (3): BleRadio, AdvertiseCallback, Seen

### Community 178 - "CallPhase"
Cohesion: 0.29
Nodes (7): CallPhase, Calling, Connected, Connecting, Ended, Reconnecting, Ringing

### Community 179 - "MediaBridge"
Cohesion: 0.29
Nodes (3): MediaBridge, Outside, Phase 6A calls

### Community 183 - "from_hex"
Cohesion: 0.30
Nodes (5): Core, disappearing_messages_stay_gone_and_their_numbers_are_not_reused(), stars_pins_and_looks_are_kept_per_chat(), from_hex(), recipient()

### Community 185 - "Shape"
Cohesion: 0.33
Nodes (6): Look, Shape, Circles, Plus, Squares, Waves

### Community 186 - ".receive_part"
Cohesion: 0.31
Nodes (3): Core, message(), Part

### Community 189 - "FileState"
Cohesion: 0.25
Nodes (7): FileState, Expired, NoRoom, Ready, Receiving, Removed, Sending

### Community 211 - "ShardError"
Cohesion: 0.33
Nodes (6): ShardError, BadManifest, Coding, Corrupt, Empty, NotEnoughShards

## Knowledge Gaps
- **164 isolated node(s):** `Off`, `Starting`, `Beacon`, `Document`, `Envelope` (+159 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 932 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **134 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `ConversationScreen()` connect `ChatExtras.kt` to `PhoneInvite.kt`, `AwareRadio.kt`, `NexusApp.kt`, `VoicePlayer`, `ConversationScreen.kt`, `ViewModels.kt`, `OpenMoji.kt`, `NexusApplication.kt`, `WorldRelay.kt`, `Components.kt`, `Components.kt`, `ffi/stickers.rs`, `CoreRepository`, `Calls`?**
  _High betweenness centrality (0.089) - this node is a cross-community bridge._
- **Are the 10 inferred relationships involving `PeerId` (e.g. with `.avatar_for()` and `.details_for()`) actually correct?**
  _`PeerId` has 10 INFERRED edges - model-reasoned connections that need verification._
- **What connects `Off`, `Starting`, `Beacon` to the rest of the system?**
  _164 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `PhoneInvite.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.06370543541788427 - nodes in this community are weakly interconnected._
- **Why does `PeerId` connect `PeerId` to `Outcome`, `crypto/mod.rs`, `routing/mod.rs`, `phase2.rs`, `Result`, `SharedDb`, `Core`, `ffi.rs`, `link.rs`, `.handle_frame`, `shard/mod.rs`, `from_hex`, `privacy.rs`, `.receive_part`, `.sync_friend`, `ffi/mail.rs`, `Link`, `sha256`, `Core`, `ffi/stickers.rs`?**
  _High betweenness centrality (0.054) - this node is a cross-community bridge._
- **Should `DeviceProfile` be split into smaller, more focused modules?**
  _Cohesion score 0.08712121212121213 - nodes in this community are weakly interconnected._
- **Why does `UniffiLib` connect `UniffiLib` to `ByteBuffer`, `uniffiRustCallWithError`, `nexus_core.kt`, `.get`, `ForeignBytes`, `UniffiCleaner`?**
  _High betweenness centrality (0.054) - this node is a cross-community bridge._