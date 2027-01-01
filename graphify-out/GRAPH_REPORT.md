# Graph Report - nexus  (2027-01-01)

## Corpus Check
- 107 files · ~142,881 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 46 file(s) not represented in the graph (top: .xml 36, (none) 4, .properties 2)

## Summary
- 3103 nodes · 7714 edges · 210 communities (79 shown, 131 thin omitted)
- Extraction: 96% EXTRACTED · 4% INFERRED · 0% AMBIGUOUS · INFERRED: 274 edges (avg confidence: 0.79)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `e5d80499`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- MeshWifi.kt
- ProfileSection.kt
- db/mod.rs
- NexusApp.kt
- CoreError
- CLAUDE.md
- .claude/CLAUDE.md
- nexus-core
- ConversationScreen.kt
- Identity
- PeerId
- phase2.rs
- PeerId
- Phase 1 audit (2026-12-31)
- PhoneInvite.kt
- LocalSharing.kt
- uniffiRustCallWithError
- CoreRepository
- Gateway.kt
- Result
- SharedDb
- MediaDrawer.kt
- ScanScreen.kt
- MeshService.kt
- Files.kt
- Server
- DeviceProfile
- Call
- CargoNdkBuild
- DeviceReader.kt
- IntegrityCheckingUniffiLib
- ByteBuffer
- NexusCoreRepository.kt
- ffi.rs
- link.rs
- BleRadio.kt
- crypto/mod.rs
- NsdServiceInfo
- .get
- nexus_core.kt
- Components.kt
- privacy.rs
- LanRadio.kt
- Theme.kt
- StorageKey.kt
- Client
- Calls
- MeshScreen.kt
- phase1_db.rs
- verify
- ffi/files.rs
- DirectRadio.kt
- CoreError
- BleRadio
- ViewModels.kt
- ffi/mail.rs
- StickerFiles.kt
- Id
- ffi/chat.rs
- Gateway.kt
- VoicePlayer
- Link
- db/chat.rs
- Core
- CallScreen.kt
- kotlin
- only_message
- UniffiLib
- WebRtcMedia
- Observer
- MediaTest.kt
- Identity
- CallSignal
- UniffiRustCallStatus
- Mesh.kt
- ffi/stickers.rs
- StickerMaker
- DiscoveryListener
- AwareRadio.kt
- Outcome
- SdpObserver
- CoreTest.kt
- Energy-proportional design
- CameraSwitchHandler
- .handle_frame
- MediaTest
- MeshService.kt
- MainActivity
- OpenMoji.kt
- CallMedia
- Phase 7: swarm AI
- CallPhase
- Repo
- from_hex
- Shape
- uniffiRustCall
- CoreRepository
- Avatars
- Roadmap
- NEXUS
- VideoFeed
- Session
- friends.rs

## God Nodes (most connected - your core abstractions)
1. `UniffiLib` - 130 edges
2. `PeerId` - 106 edges
3. `Result` - 85 edges
4. `RustBuffer` - 81 edges
5. `PrivateDb` - 77 edges
6. `Id` - 71 edges
7. `IntegrityCheckingUniffiLib` - 69 edges
8. `uniffiCheckApiChecksums()` - 64 edges
9. `SharedDb` - 54 edges
10. `CoreInterface` - 43 edges

## Surprising Connections (you probably didn't know these)
- `1. The wall between the two databases` --references--> `Repo`  [INFERRED]
  docs/PHASE7_SWARM_AI.md → android/app/src/main/kotlin/org/nexus/app/core/Models.kt
- `Phase 6A calls` --references--> `LanRadio`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/mesh/LanRadio.kt
- `Phase 6A calls` --references--> `MediaBridge`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/calls/MediaBridge.kt
- `read()` --calls--> `DeviceReadings`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/core/DeviceReader.kt → android/app/src/main/kotlin/org/nexus/app/core/Models.kt
- `Screens()` --calls--> `Notice()`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/ui/NexusApp.kt → android/app/src/main/kotlin/org/nexus/app/ui/Components.kt

## Import Cycles
- 1-file cycle: `nexus-core/src/crypto/mod.rs -> nexus-core/src/crypto/mod.rs`
- 2-file cycle: `nexus-core/src/db/chat.rs -> nexus-core/src/db/mod.rs -> nexus-core/src/db/chat.rs`
- 2-file cycle: `nexus-core/src/db/mod.rs -> nexus-core/src/db/signed.rs -> nexus-core/src/db/mod.rs`
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/friends.rs -> nexus-core/src/ffi.rs`
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi.rs`
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/mail.rs -> nexus-core/src/ffi.rs`
- 3-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/files.rs -> nexus-core/src/ffi/stickers.rs -> nexus-core/src/ffi.rs`
- 3-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/mail.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi.rs`
- 3-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi/privacy.rs -> nexus-core/src/ffi.rs`
- 3-file cycle: `nexus-core/src/db/files.rs -> nexus-core/src/shard/mod.rs -> nexus-core/src/db/mod.rs -> nexus-core/src/db/files.rs`
- 4-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/mail.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi/privacy.rs -> nexus-core/src/ffi.rs`
- 4-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi/privacy.rs -> nexus-core/src/ffi/chat.rs -> nexus-core/src/ffi.rs`
- 4-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi/privacy.rs -> nexus-core/src/ffi/friends.rs -> nexus-core/src/ffi.rs`
- 5-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/mail.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi/privacy.rs -> nexus-core/src/ffi/chat.rs -> nexus-core/src/ffi.rs`
- 5-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/mail.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi/privacy.rs -> nexus-core/src/ffi/friends.rs -> nexus-core/src/ffi.rs`

## Communities (210 total, 131 thin omitted)

### Community 1 - "ProfileSection.kt"
Cohesion: 0.07
Nodes (8): AddContactDialog(), Avatar(), initials(), drawMiddle(), drawnAvatar(), picture(), ProfileEditor(), ProfileSection()

### Community 2 - "db/mod.rs"
Cohesion: 0.10
Nodes (21): apply_limits(), every_connection_gets_the_required_pragmas(), text_enum!, MAX_BEACON_LIFETIME_MS, migrate(), newer_schema_is_refused(), open(), phase_1_databases_upgrade_without_losing_rows() (+13 more)

### Community 3 - "NexusApp.kt"
Cohesion: 0.05
Nodes (15): DeviceViewModel, ContactDraft, contactCodeIn(), MeshSwitch, Denied, Off, On, NexusApp() (+7 more)

### Community 4 - "CoreError"
Cohesion: 0.08
Nodes (25): CryptoError, BadRecipientKey, Decrypt, Encrypt, HandshakeIncomplete, InvalidSignature, MalformedEnvelope, MalformedHandshake (+17 more)

### Community 5 - "CLAUDE.md"
Cohesion: 0.40
Nodes (4): Current Build Order (STRICT), graphify, Non-Negotiable Architecture Constraints, Rules (Ponytail Lite)

### Community 9 - "ConversationScreen.kt"
Cohesion: 0.05
Nodes (9): Message, Starred, askForBluetooth(), askForWifi(), granted(), GuestMessage, isStuck(), StarredScreen() (+1 more)

### Community 10 - "Identity"
Cohesion: 0.18
Nodes (12): each_session_has_its_own_keys(), envelope_is_unreadable_to_anyone_but_the_recipient(), envelope_key(), envelope_round_trips_and_names_its_sender(), envelope_statement(), envelope_tampering_is_detected_everywhere(), noise_xx_authenticates_both_peers_and_round_trips(), recipient_cannot_forward_a_message_as_if_sent_to_someone_else() (+4 more)

### Community 11 - "PeerId"
Cohesion: 0.11
Nodes (24): AGING_UNIT_MS, B, BETA, C, close(), encounters_follow_equation_1(), forwarding_weighs_battery_signal_and_buffer(), GAMMA (+16 more)

### Community 12 - "phase2.rs"
Cohesion: 0.14
Nodes (22): review_quarantine(), beacons_are_verified_and_expire(), conservation_leaves_docs_pending(), coordinator_gives_trusted_peers_the_larger_allowance(), coordinator_promotes_only_validly_signed_docs(), db_path(), doc(), doc_of() (+14 more)

### Community 13 - "PeerId"
Cohesion: 0.09
Nodes (9): PeerId, SealedIdentity, Signature, verify(), PrivateDb, Candidate, QuarantineItem, CommunityDoc (+1 more)

### Community 14 - "Phase 1 audit (2026-12-31)"
Cohesion: 0.12
Nodes (16): Considered and rejected, Crates and platform, Encryption at rest for `private.db`, Helpers, LKQ split by plane, Open, Phase 1 audit (2026-12-31), Phase 2 hardening (+8 more)

### Community 16 - "PhoneInvite.kt"
Cohesion: 0.14
Nodes (13): MyCodeSheet(), Choice(), composeSms(), invitation(), inviteLink(), inviteWithQr(), openWhatsApp(), PhoneContact (+5 more)

### Community 17 - "LocalSharing.kt"
Cohesion: 0.10
Nodes (17): sameNetwork(), credentials(), escaped(), Hotspot, Failed, Off, On, Starting (+9 more)

### Community 18 - "uniffiRustCallWithError"
Cohesion: 0.08
Nodes (25): `addContact`(), `avatar`(), callWithHandle(), `chats`(), `fileContent`(), `openLink`(), `ownProfile`(), `pinMessage`() (+17 more)

### Community 19 - "CoreRepository"
Cohesion: 0.08
Nodes (20): Contact, Gateway, MeshState, Neighbour, Radio, Ble, Lan, WifiAware (+12 more)

### Community 21 - "Gateway.kt"
Cohesion: 0.10
Nodes (8): Gateway, Budget, Dht, Key, Stream, GuestRoom, ShareServer, Request

### Community 22 - "Result"
Cohesion: 0.07
Nodes (11): Conversation, Delivery, Delivered, Failed, Queued, Sent, Message, Peer (+3 more)

### Community 23 - "SharedDb"
Cohesion: 0.10
Nodes (14): Envelope, counters_always_equal_the_real_sums(), NotPending, lkq_item(), LkqItem, LkqKind, EmbeddingSync, IntelDoc (+6 more)

### Community 24 - "MediaDrawer.kt"
Cohesion: 0.09
Nodes (10): StickersViewModel, EmojiGrid(), GifTab(), heading(), kept(), MediaDrawer(), phoneEmoji(), RemoveDialog() (+2 more)

### Community 25 - "ScanScreen.kt"
Cohesion: 0.07
Nodes (3): decodeQr(), readQr(), ScanScreen()

### Community 26 - "MeshService.kt"
Cohesion: 0.17
Nodes (3): CallEffects, Call, CallService

### Community 27 - "Files.kt"
Cohesion: 0.22
Nodes (7): compressPhoto(), decodeOnAndroid8(), decodePhoto(), openFile(), photoSize(), readAttachment(), readFile()

### Community 28 - "Server"
Cohesion: 0.18
Nodes (4): Server, ServerPipe, quietly(), usable()

### Community 29 - "DeviceProfile"
Cohesion: 0.09
Nodes (17): caps_follow_tier_and_shrink_with_free_storage(), DeviceLimits, DeviceProfile, DeviceTier, High, Low, Mid, LOW_BATTERY_PCT (+9 more)

### Community 30 - "Call"
Cohesion: 0.18
Nodes (10): CallActions, CallScreen(), Controls(), IncomingControls(), Labelled(), Preview(), Round(), Status() (+2 more)

### Community 44 - "DeviceReader.kt"
Cohesion: 0.10
Nodes (7): deviceReadings(), BroadcastReceiver, read(), bluetoothOn(), broadcasts(), BroadcastReceiver, wifiOn()

### Community 45 - "IntegrityCheckingUniffiLib"
Cohesion: 0.06
Nodes (3): IntegrityCheckingUniffiLib, uniffiCheckApiChecksums(), uniffiCheckContractApiVersion()

### Community 46 - "ByteBuffer"
Cohesion: 0.05
Nodes (10): FfiConverter, FfiConverterBoolean, FfiConverterDouble, FfiConverterLong, FfiConverterShort, FfiConverterString, FfiConverterUByte, FfiConverterUInt (+2 more)

### Community 47 - "NexusCoreRepository.kt"
Cohesion: 0.05
Nodes (11): untilNext(), Dht, OwnDht, RelayState, Friend, NoInternet, Off, Own (+3 more)

### Community 48 - "ffi.rs"
Cohesion: 0.07
Nodes (31): verify_key_proof(), bad_input_is_refused(), StarredRecord, ChatRecord, CONTACT_PREFIX, Core, data_survives_reopening_and_needs_the_right_key(), DAY (+23 more)

### Community 49 - "link.rs"
Cohesion: 0.04
Nodes (42): ACK, ACK_TIMEOUT_MS, all_links_say_hello_at_the_same_moment(), AVATAR, AVATAR_WANTED, BEACON, CALL_ANSWER, CALL_CAMERA (+34 more)

### Community 51 - "crypto/mod.rs"
Cohesion: 0.09
Nodes (11): ENVELOPE_OVERHEAD, MailKeys, MAX_MESSAGE, NOISE_MAX, NOISE_PATTERN, NOISE_PROLOGUE, NONCE, PROOF (+3 more)

### Community 54 - ".get"
Cohesion: 0.10
Nodes (7): FfiConverterByteArray, FfiConverterCallbackInterface, FfiConverterRustBuffer, InternalException, UniffiHandleMap, UniffiNullRustCallStatusErrorHandler, UniffiRustCallStatusBuffer

### Community 55 - "nexus_core.kt"
Cohesion: 0.05
Nodes (30): close(), create(), destroy(), Disposable, findLibraryName(), NoHandle, UniffiCallbackInterfaceClone, UniffiCallbackInterfaceFree (+22 more)

### Community 56 - "Components.kt"
Cohesion: 0.08
Nodes (29): Chat, Device, Route, Direct, Internet, Queued, Relayed, CommunityAiScreen() (+21 more)

### Community 57 - "privacy.rs"
Cohesion: 0.11
Nodes (14): Privacy, insert_receipts(), ALL, AWAY, Core, friends_see_who_is_there_and_strangers_do_not(), Here, here() (+6 more)

### Community 58 - "LanRadio.kt"
Cohesion: 0.11
Nodes (8): Internet, isPublic(), covers(), LanRadio, LocalNetwork, localNetwork(), wifi(), NetworkCallback

### Community 59 - "Theme.kt"
Cohesion: 0.14
Nodes (5): animated(), NexusTheme, Dark, Light, Palette

### Community 60 - "StorageKey.kt"
Cohesion: 0.15
Nodes (4): createWrappingKey(), openCore(), storageKey(), wrappingKey()

### Community 63 - "MeshScreen.kt"
Cohesion: 0.09
Nodes (15): wifiQr(), Fact(), QrCode(), Section(), Discoverable(), GatewaySection(), MeshScreen(), MeshWifiSection() (+7 more)

### Community 64 - "phase1_db.rs"
Cohesion: 0.18
Nodes (19): byte_caps_are_enforced(), CONVERSATION, crash_child(), databases_are_isolated(), envelope(), foreign_keys_are_enforced(), fresh_dir(), late_acknowledgement_cannot_delete_a_newer_item() (+11 more)

### Community 66 - "verify"
Cohesion: 0.29
Nodes (6): Purpose, Beacon, Document, Envelope, NoiseKey, signatures_bind_signer_message_and_purpose()

### Community 68 - "ffi/files.rs"
Cohesion: 0.05
Nodes (50): sha256(), FILE_PART, FILE_WAIT_MS, FileState, Expired, NoRoom, Ready, Receiving (+42 more)

### Community 71 - "CoreError"
Cohesion: 0.08
Nodes (26): CoreError, BadKeyLength, Crypto, InvalidAbout, InvalidAvatar, InvalidContact, InvalidEnvelope, InvalidFile (+18 more)

### Community 72 - "BleRadio"
Cohesion: 0.12
Nodes (11): newToken(), BleRadio, AdvertiseCallback, Seen, Step, Connected, Mtu, Services (+3 more)

### Community 73 - "ViewModels.kt"
Cohesion: 0.13
Nodes (17): acceptFriend(), attempt(), contactCode(), declineFriend(), markRead(), openFile(), pin(), react() (+9 more)

### Community 75 - "ffi/mail.rs"
Cohesion: 0.05
Nodes (48): carriers_learn_nothing_and_their_failures_lose_nothing(), Core, DhtNode, FakeDht, friends(), GRACE, link(), MailCarrier (+40 more)

### Community 76 - "StickerFiles.kt"
Cohesion: 0.22
Nodes (6): animatedWebp(), decodeSticker(), gifToWebp(), toSticker(), webp(), webpUnder()

### Community 80 - "Id"
Cohesion: 0.07
Nodes (9): ChatSettings, Details, PrivateDb, reaction_row(), Signal, FileInfo, part_row(), PrivateDb (+1 more)

### Community 99 - "ffi/chat.rs"
Cohesion: 0.10
Nodes (19): AVATAR_EDGE, HOUR, is_avatar(), MAX_ABOUT_CHARS, MAX_AVATAR, MAX_EMOJI, MAX_KEEP_HOURS, MAX_READ (+11 more)

### Community 100 - "Gateway.kt"
Cohesion: 0.12
Nodes (4): connectTarget(), parseTarget(), readHead(), SharingState

### Community 102 - "VoicePlayer"
Cohesion: 0.18
Nodes (3): VoicePlayer, Bytes, VoiceRecorder

### Community 103 - "Link"
Cohesion: 0.12
Nodes (12): beacon_frame(), InFlight, Link, Phase, Broken, Handshake, Open, PRESENCE (+4 more)

### Community 104 - "db/chat.rs"
Cohesion: 0.15
Nodes (5): Hash, Reactions, TRAVEL_MS, PrivateDb, Sticker

### Community 105 - "Core"
Cohesion: 0.20
Nodes (3): clean_name(), Core, open_chat()

### Community 106 - "CallScreen.kt"
Cohesion: 0.06
Nodes (8): preview(), Quote(), ReactionPicker(), Reactions(), swipeToReply(), wallpaper(), durationLabel(), MicButton()

### Community 108 - "only_message"
Cohesion: 0.15
Nodes (30): a_gateway_serves_friends_and_only_while_it_is_on(), announced_limit_really_fits(), beacons_spread_and_count_hops(), befriend(), broken_or_hostile_links_die(), call_signals_cross_between_contacts_only(), connect(), conservation_pauses_files_but_not_messages() (+22 more)

### Community 109 - "UniffiLib"
Cohesion: 0.04
Nodes (6): RustBuffer, ByReference, ByValue, uniffiEnsureInitialized(), UniffiLib, UniffiRustFutureContinuationCallback

### Community 115 - "Identity"
Cohesion: 0.23
Nodes (4): claiming_someone_elses_identity_fails(), connect(), Handshake, Identity

### Community 116 - "CallSignal"
Cohesion: 0.13
Nodes (14): CallSignal, Answer, Camera, Direct, Hangup, IceCandidate, Offer, Ringing (+6 more)

### Community 117 - "UniffiRustCallStatus"
Cohesion: 0.07
Nodes (32): FfiConverterByRefBytes, ForeignBytes, ByValue, UniffiForeignFutureDroppedCallbackStruct, UniffiByValue, UniffiForeignFutureResultF32, UniffiByValue, UniffiForeignFutureResultF64 (+24 more)

### Community 121 - "Mesh.kt"
Cohesion: 0.09
Nodes (7): CallMessage, CallPath, Mesh, Entry, Pipe, TunnelMessage, SocketPipe

### Community 122 - "ffi/stickers.rs"
Cohesion: 0.17
Nodes (12): dir(), animated(), Core, is_safe_sticker(), MAX_ANIMATED, MAX_EDGE, MAX_KEPT, MAX_STICKER (+4 more)

### Community 126 - "StickerMaker"
Cohesion: 0.27
Nodes (7): Crop, drawCaption(), drawCropped(), square(), starterSticker(), CropSquare(), StickerMaker()

### Community 130 - "AwareRadio.kt"
Cohesion: 0.07
Nodes (8): acceptCancellable(), attempt(), AwareRadio, AttachCallback, DiscoverySessionCallback, DiscoverySessionCallback, NetworkCallback, host()

### Community 132 - "Outcome"
Cohesion: 0.22
Nodes (8): flood_of_relayed_messages_never_blocks_ours(), Outcome, Delivered, FileDone, FilesPaused, Refused, Relayed, relayed_files_never_push_out_messages()

### Community 137 - "CoreTest.kt"
Cohesion: 0.05
Nodes (12): MediaState, Connected, Interrupted, MediaBridge, Outside, DeviceReadings, CoreTest, FakeMedia (+4 more)

### Community 140 - "Energy-proportional design"
Cohesion: 0.20
Nodes (6): Energy-proportional design, How to measure, Not done, Targets, When Wi-Fi does not sleep, Where the energy went, and what changed

### Community 142 - ".handle_frame"
Cohesion: 0.40
Nodes (5): TunnelKind, Ack, Close, Data, Open

### Community 170 - "OpenMoji.kt"
Cohesion: 0.35
Nodes (3): matching(), OpenMoji, OpenMojiPack

### Community 174 - "Phase 7: swarm AI"
Cohesion: 0.22
Nodes (9): 2. Models, 3. When it may work, 4. Learning together, 5. Milestones, 6. Risks and open questions, Attacks, Phase 7: swarm AI, Proof of a real phone (+1 more)

### Community 178 - "CallPhase"
Cohesion: 0.29
Nodes (7): CallPhase, Calling, Connected, Connecting, Ended, Reconnecting, Ringing

### Community 179 - "Repo"
Cohesion: 0.40
Nodes (5): Answer, Repo, Private, Shared, 1. The wall between the two databases

### Community 183 - "from_hex"
Cohesion: 0.19
Nodes (12): chat(), Core, disappearing_messages_stay_gone_and_their_numbers_are_not_reused(), friends(), older_versions_and_strangers_see_no_signals_as_messages(), reactions_and_replies_reach_the_friend_even_through_a_relay(), stars_pins_and_looks_are_kept_per_chat(), take_signal() (+4 more)

### Community 185 - "Shape"
Cohesion: 0.33
Nodes (6): Look, Shape, Circles, Plus, Squares, Waves

### Community 186 - "uniffiRustCall"
Cohesion: 0.22
Nodes (4): `contactCode`(), UniffiCleanAction, uniffiCloneHandle(), uniffiRustCall()

### Community 195 - "Roadmap"
Cohesion: 0.33
Nodes (6): Built: internet gateway, Optional later: webhook bridge, Phase 6B, built: browser chat over a local hotspot, Phase 6B, built: SMS fallback, Phase 6D, built: worldwide relay over the BitTorrent DHT (BEP 44), Roadmap

### Community 196 - "NEXUS"
Cohesion: 0.33
Nodes (6): Build, Features, License, NEXUS, Privacy and security, Roadmap

### Community 200 - "friends.rs"
Cohesion: 0.10
Nodes (19): FriendRequest, Declined, Received, Sent, fits_request(), MAX_MET, MAX_REQUEST_MESSAGES, MAX_REQUEST_TEXT (+11 more)

## Knowledge Gaps
- **163 isolated node(s):** `Direct`, `Relayed`, `Internet`, `Queued`, `WifiAware` (+158 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 924 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **131 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `ConversationScreen()` connect `Components.kt` to `AwareRadio.kt`, `NexusApp.kt`, `VoicePlayer`, `ConversationScreen.kt`, `CallScreen.kt`, `DeviceReader.kt`, `PhoneInvite.kt`, `ByteArray`, `MediaDrawer.kt`, `ffi/stickers.rs`, `Calls`?**
  _High betweenness centrality (0.094) - this node is a cross-community bridge._
- **Are the 10 inferred relationships involving `PeerId` (e.g. with `.avatar_for()` and `.details_for()`) actually correct?**
  _`PeerId` has 10 INFERRED edges - model-reasoned connections that need verification._
- **What connects `Direct`, `Relayed`, `Internet` to the rest of the system?**
  _163 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ProfileSection.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.06887755102040816 - nodes in this community are weakly interconnected._
- **Why does `UniffiLib` connect `UniffiLib` to `uniffiRustCallWithError`, `UniffiRustCallStatus`, `.get`, `nexus_core.kt`, `uniffiRustCall`?**
  _High betweenness centrality (0.065) - this node is a cross-community bridge._
- **Should `db/mod.rs` be split into smaller, more focused modules?**
  _Cohesion score 0.10227272727272728 - nodes in this community are weakly interconnected._
- **Why does `PeerId` connect `PeerId` to `db/mod.rs`, `Outcome`, `Identity`, `PeerId`, `Result`, `SharedDb`, `ffi.rs`, `link.rs`, `crypto/mod.rs`, `from_hex`, `privacy.rs`, `ffi/files.rs`, `Session`, `friends.rs`, `ffi/mail.rs`, `Id`, `ffi/chat.rs`, `Link`, `db/chat.rs`, `Core`, `Identity`?**
  _High betweenness centrality (0.062) - this node is a cross-community bridge._