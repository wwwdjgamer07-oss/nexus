# Graph Report - nexus  (2027-01-01)

## Corpus Check
- 105 files · ~139,106 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 46 file(s) not represented in the graph (top: .xml 36, (none) 4, .properties 2)

## Summary
- 3037 nodes · 7555 edges · 201 communities (71 shown, 130 thin omitted)
- Extraction: 97% EXTRACTED · 3% INFERRED · 0% AMBIGUOUS · INFERRED: 248 edges (avg confidence: 0.79)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `4f2078db`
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
- .status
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
- BleRadio.kt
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
- crypto/mod.rs
- NsdServiceInfo
- .get
- nexus_core.kt
- ChatsScreen
- Core
- LanRadio.kt
- Theme.kt
- StorageKey.kt
- BleRadio
- Calls
- SettingsScreen.kt
- Internet.kt
- verify
- ffi/files.rs
- WebRtcMedia.kt
- DirectRadio.kt
- CoreError
- Step
- CoreRepository
- ffi/mail.rs
- StickerFiles.kt
- Id
- NetworkCallback
- Delivery
- VoicePlayer
- Link
- PrivateDb
- Core
- ChatExtras.kt
- kotlin
- only_message
- UniffiLib
- WebRtcMedia
- Observer
- MediaTest.kt
- WifiOffer
- CallSignal
- ForeignBytes
- Mesh.kt
- ffi/stickers.rs
- .from
- AwareRadio.kt
- CoreTest.kt
- Outcome
- SdpObserver
- ioexception
- Phase 7: swarm AI
- CameraSwitchHandler
- .handle_frame
- MediaTest
- MainActivity
- MeshService
- UniffiCleaner
- NexusApplication.kt
- Android.kt
- ffi/chat.rs
- src/mail.rs
- uniffiRustCall
- CryptoError
- friends.rs

## God Nodes (most connected - your core abstractions)
1. `UniffiLib` - 125 edges
2. `PeerId` - 99 edges
3. `Result` - 84 edges
4. `RustBuffer` - 78 edges
5. `PrivateDb` - 75 edges
6. `Id` - 67 edges
7. `IntegrityCheckingUniffiLib` - 64 edges
8. `uniffiCheckApiChecksums()` - 59 edges
9. `SharedDb` - 54 edges
10. `CoreRepository` - 39 edges

## Surprising Connections (you probably didn't know these)
- `1. The wall between the two databases` --references--> `Repo`  [INFERRED]
  docs/PHASE7_SWARM_AI.md → android/app/src/main/kotlin/org/nexus/app/core/Models.kt
- `Phase 6A calls` --references--> `LanRadio`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/mesh/LanRadio.kt
- `Phase 6A calls` --references--> `MediaBridge`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/calls/MediaBridge.kt
- `read()` --calls--> `DeviceReadings`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/core/DeviceReader.kt → android/app/src/main/kotlin/org/nexus/app/core/Models.kt
- `ConversationScreen()` --calls--> `close()`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/ui/chats/ConversationScreen.kt → android/app/src/main/kotlin/org/nexus/app/core/ffi/nexus_core.kt

## Import Cycles
- 1-file cycle: `nexus-core/src/crypto/mod.rs -> nexus-core/src/crypto/mod.rs`
- 2-file cycle: `nexus-core/src/db/chat.rs -> nexus-core/src/db/mod.rs -> nexus-core/src/db/chat.rs`
- 2-file cycle: `nexus-core/src/db/mod.rs -> nexus-core/src/db/signed.rs -> nexus-core/src/db/mod.rs`
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/friends.rs -> nexus-core/src/ffi.rs`
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi.rs`
- 2-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/mail.rs -> nexus-core/src/ffi.rs`
- 3-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/files.rs -> nexus-core/src/ffi/stickers.rs -> nexus-core/src/ffi.rs`
- 3-file cycle: `nexus-core/src/ffi.rs -> nexus-core/src/ffi/mail.rs -> nexus-core/src/ffi/link.rs -> nexus-core/src/ffi.rs`
- 3-file cycle: `nexus-core/src/db/files.rs -> nexus-core/src/shard/mod.rs -> nexus-core/src/db/mod.rs -> nexus-core/src/db/files.rs`

## Communities (201 total, 130 thin omitted)

### Community 1 - "ProfileSection.kt"
Cohesion: 0.11
Nodes (8): Avatar(), Avatars, initials(), drawMiddle(), drawnAvatar(), picture(), ProfileEditor(), ProfileSection()

### Community 2 - "db/mod.rs"
Cohesion: 0.05
Nodes (36): apply_limits(), Conversation, AuthorOverAllowance, every_connection_gets_the_required_pragmas(), lkq_item(), text_enum!, MAX_BEACON_LIFETIME_MS, migrate() (+28 more)

### Community 3 - "NexusApp.kt"
Cohesion: 0.05
Nodes (17): DeviceViewModel, askForBluetooth(), granted(), ContactDraft, contactCodeIn(), NexusApp(), Screens(), Tab (+9 more)

### Community 4 - "CoreError"
Cohesion: 0.15
Nodes (13): DbError, BadBeaconExpiry, CapExceeded, Crypto, GatewaysFull, IntelligencePaused, InvalidSignature, MalformedDoc (+5 more)

### Community 5 - "CLAUDE.md"
Cohesion: 0.40
Nodes (4): Current Build Order (STRICT), graphify, Non-Negotiable Architecture Constraints, Rules (Ponytail Lite)

### Community 9 - "ConversationScreen.kt"
Cohesion: 0.05
Nodes (4): AddContactDialog(), MicButton(), timeLabel(), StarredScreen()

### Community 10 - "Identity"
Cohesion: 0.13
Nodes (17): claiming_someone_elses_identity_fails(), connect(), each_session_has_its_own_keys(), Envelope, envelope_is_unreadable_to_anyone_but_the_recipient(), envelope_round_trips_and_names_its_sender(), envelope_statement(), envelope_tampering_is_detected_everywhere() (+9 more)

### Community 11 - "PeerId"
Cohesion: 0.08
Nodes (27): PeerId, SealedIdentity, PrivateDb, Candidate, AGING_UNIT_MS, B, BETA, C (+19 more)

### Community 12 - "phase2.rs"
Cohesion: 0.07
Nodes (48): PowerMode, Balanced, Conservation, HighPerf, device_profile(), power_mode(), review_quarantine(), ReviewReport (+40 more)

### Community 13 - ".status"
Cohesion: 0.29
Nodes (4): StrangerRecord, GatewayRecord, PeerRecord, StatusRecord

### Community 14 - "Phase 1 audit (2026-12-31)"
Cohesion: 0.12
Nodes (16): Considered and rejected, Crates and platform, Encryption at rest for `private.db`, Helpers, LKQ split by plane, Open, Phase 1 audit (2026-12-31), Phase 2 hardening (+8 more)

### Community 16 - "PhoneInvite.kt"
Cohesion: 0.11
Nodes (12): MyCodeSheet(), Choice(), composeSms(), invitation(), inviteLink(), inviteWithQr(), openWhatsApp(), PhoneContact (+4 more)

### Community 17 - "LocalSharing.kt"
Cohesion: 0.09
Nodes (18): credentials(), escaped(), Hotspot, Failed, Off, On, Starting, LocalAddress (+10 more)

### Community 18 - "uniffiRustCallWithError"
Cohesion: 0.08
Nodes (26): `addContact`(), `avatar`(), callWithHandle(), `chats`(), `fileContent`(), `markRead`(), `openLink`(), `ownProfile`() (+18 more)

### Community 19 - "CoreRepository"
Cohesion: 0.08
Nodes (24): Answer, Contact, Gateway, MeshState, Neighbour, Radio, Ble, Lan (+16 more)

### Community 21 - "Gateway.kt"
Cohesion: 0.08
Nodes (9): connectTarget(), Gateway, Budget, Dht, Key, Stream, parseTarget(), readHead() (+1 more)

### Community 22 - "Result"
Cohesion: 0.09
Nodes (11): FriendRequest, Declined, Received, Sent, Message, Peer, private_text_is_unreadable_on_disk_and_bound_to_its_row(), PrivateDb (+3 more)

### Community 23 - "SharedDb"
Cohesion: 0.07
Nodes (13): Signature, counters_always_equal_the_real_sums(), NotPending, LkqItem, LkqKind, EmbeddingSync, IntelDoc, UserMessage (+5 more)

### Community 24 - "MediaDrawer.kt"
Cohesion: 0.09
Nodes (10): EmojiGrid(), GifTab(), kept(), MediaDrawer(), phoneEmoji(), RemoveDialog(), StickerImage(), StickerTab() (+2 more)

### Community 25 - "ScanScreen.kt"
Cohesion: 0.07
Nodes (3): decodeQr(), readQr(), ScanScreen()

### Community 27 - "Files.kt"
Cohesion: 0.18
Nodes (7): compressPhoto(), decodeOnAndroid8(), decodePhoto(), openFile(), photoSize(), readAttachment(), readFile()

### Community 28 - "BleRadio.kt"
Cohesion: 0.09
Nodes (4): ScanCallback, Server, ServerPipe, usable()

### Community 30 - "Call"
Cohesion: 0.10
Nodes (10): CallActions, CallScreen(), Controls(), IncomingControls(), Labelled(), Preview(), Round(), Status() (+2 more)

### Community 44 - "DeviceReader.kt"
Cohesion: 0.18
Nodes (3): deviceReadings(), BroadcastReceiver, read()

### Community 45 - "IntegrityCheckingUniffiLib"
Cohesion: 0.06
Nodes (3): IntegrityCheckingUniffiLib, uniffiCheckApiChecksums(), uniffiCheckContractApiVersion()

### Community 46 - "ByteBuffer"
Cohesion: 0.05
Nodes (10): FfiConverter, FfiConverterBoolean, FfiConverterDouble, FfiConverterLong, FfiConverterShort, FfiConverterString, FfiConverterUByte, FfiConverterUInt (+2 more)

### Community 47 - "WorldRelay.kt"
Cohesion: 0.08
Nodes (10): untilNext(), Dht, OwnDht, RelayState, Friend, NoInternet, Off, Own (+2 more)

### Community 48 - "ffi.rs"
Cohesion: 0.09
Nodes (26): bad_input_is_refused(), flush_signals(), StarredRecord, ChatRecord, CONTACT_PREFIX, Core, data_survives_reopening_and_needs_the_right_key(), DAY (+18 more)

### Community 49 - "link.rs"
Cohesion: 0.04
Nodes (43): max_file_bytes(), ACK, ACK_TIMEOUT_MS, all_links_say_hello_at_the_same_moment(), announced_limit_really_fits(), AVATAR, AVATAR_WANTED, BEACON (+35 more)

### Community 50 - "ShareServer.kt"
Cohesion: 0.14
Nodes (6): GuestMessage, GuestRoom, json(), quoted(), ShareServer, Request

### Community 51 - "crypto/mod.rs"
Cohesion: 0.07
Nodes (14): envelope_key(), ENVELOPE_OVERHEAD, MailKeys, MAX_MESSAGE, NOISE_MAX, NOISE_PATTERN, NOISE_PROLOGUE, NONCE (+6 more)

### Community 53 - "NsdServiceInfo"
Cohesion: 0.17
Nodes (3): ResolveListener, DiscoveryListener, RegistrationListener

### Community 54 - ".get"
Cohesion: 0.10
Nodes (7): FfiConverterByteArray, FfiConverterCallbackInterface, FfiConverterRustBuffer, InternalException, UniffiHandleMap, UniffiNullRustCallStatusErrorHandler, UniffiRustCallStatusBuffer

### Community 55 - "nexus_core.kt"
Cohesion: 0.04
Nodes (55): close(), destroy(), Disposable, findLibraryName(), ByValue, NoHandle, UniffiCallbackInterfaceClone, UniffiCallbackInterfaceFree (+47 more)

### Community 56 - "ChatsScreen"
Cohesion: 0.07
Nodes (37): Device, Route, Direct, Internet, Queued, Relayed, CommunityAiScreen(), ChatsScreen() (+29 more)

### Community 57 - "Core"
Cohesion: 0.27
Nodes (5): Core, Round, Stop, Failed, Unreachable

### Community 58 - "LanRadio.kt"
Cohesion: 0.14
Nodes (7): covers(), LanRadio, LocalNetwork, localNetwork(), sameNetwork(), wifi(), NetworkCallback

### Community 60 - "StorageKey.kt"
Cohesion: 0.15
Nodes (4): createWrappingKey(), openCore(), storageKey(), wrappingKey()

### Community 61 - "BleRadio"
Cohesion: 0.16
Nodes (6): BleRadio, AdvertiseCallback, Client, Seen, check(), quietly()

### Community 62 - "Calls"
Cohesion: 0.08
Nodes (15): Call, CallMedia, CallPhase, Calling, Connected, Connecting, Ended, Reconnecting (+7 more)

### Community 66 - "verify"
Cohesion: 0.31
Nodes (7): Purpose, Beacon, Document, Envelope, NoiseKey, signatures_bind_signer_message_and_purpose(), verify()

### Community 68 - "ffi/files.rs"
Cohesion: 0.05
Nodes (43): Hash, sha256(), FILE_PART, FILE_WAIT_MS, FILE_PRIORITY, clean_name(), Core, FileRecord (+35 more)

### Community 71 - "CoreError"
Cohesion: 0.08
Nodes (25): CoreError, BadKeyLength, Crypto, InvalidAbout, InvalidAvatar, InvalidContact, InvalidEnvelope, InvalidFile (+17 more)

### Community 72 - "Step"
Cohesion: 0.29
Nodes (7): Step, Connected, Mtu, Services, Signal, Subscribed, Written

### Community 73 - "CoreRepository"
Cohesion: 0.05
Nodes (16): CoreRepository, Starred, attempt(), markRead(), openFile(), pin(), react(), removeFile() (+8 more)

### Community 75 - "ffi/mail.rs"
Cohesion: 0.10
Nodes (25): gateway_use_is_counted_per_day(), carriers_learn_nothing_and_their_failures_lose_nothing(), DhtNode, FakeDht, friends(), GRACE, link(), MailCarrier (+17 more)

### Community 76 - "StickerFiles.kt"
Cohesion: 0.12
Nodes (13): animatedWebp(), Crop, decodeSticker(), drawCaption(), drawCropped(), gifToWebp(), square(), starterSticker() (+5 more)

### Community 80 - "Id"
Cohesion: 0.05
Nodes (18): ChatSettings, Details, PrivateDb, reaction_row(), Reactions, Signal, TRAVEL_MS, FileInfo (+10 more)

### Community 100 - "Delivery"
Cohesion: 0.33
Nodes (5): Delivery, Delivered, Failed, Queued, Sent

### Community 102 - "VoicePlayer"
Cohesion: 0.17
Nodes (4): VoiceNote, VoicePlayer, Bytes, VoiceRecorder

### Community 103 - "Link"
Cohesion: 0.19
Nodes (8): beacon_frame(), InFlight, Link, Phase, Broken, Handshake, Open, State

### Community 105 - "Core"
Cohesion: 0.18
Nodes (3): clean_name(), Core, open_chat()

### Community 106 - "ChatExtras.kt"
Cohesion: 0.06
Nodes (22): Chat, Message, ChatInfo(), Look, preview(), Quote(), ReactionPicker(), Reactions() (+14 more)

### Community 108 - "only_message"
Cohesion: 0.17
Nodes (30): a_gateway_serves_friends_and_only_while_it_is_on(), beacons_spread_and_count_hops(), befriend(), broken_or_hostile_links_die(), connect(), conservation_pauses_files_but_not_messages(), conservation_still_sends_and_relays(), file() (+22 more)

### Community 109 - "UniffiLib"
Cohesion: 0.04
Nodes (6): RustBuffer, ByReference, ByValue, uniffiEnsureInitialized(), UniffiLib, UniffiRustFutureContinuationCallback

### Community 116 - "CallSignal"
Cohesion: 0.13
Nodes (14): CallSignal, Answer, Camera, Direct, Hangup, IceCandidate, Offer, Ringing (+6 more)

### Community 121 - "Mesh.kt"
Cohesion: 0.14
Nodes (4): Mesh, Entry, Pipe, TunnelMessage

### Community 122 - "ffi/stickers.rs"
Cohesion: 0.14
Nodes (14): is_avatar(), dir(), animated(), Core, is_safe_sticker(), MAX_ANIMATED, MAX_EDGE, MAX_KEPT (+6 more)

### Community 130 - "AwareRadio.kt"
Cohesion: 0.08
Nodes (8): newToken(), acceptCancellable(), attempt(), AwareRadio, AttachCallback, DiscoverySessionCallback, DiscoverySessionCallback, host()

### Community 131 - "CoreTest.kt"
Cohesion: 0.06
Nodes (4): DeviceReadings, CoreTest, Phone, stop()

### Community 132 - "Outcome"
Cohesion: 0.22
Nodes (8): flood_of_relayed_messages_never_blocks_ours(), Outcome, Delivered, FileDone, FilesPaused, Refused, Relayed, relayed_files_never_push_out_messages()

### Community 137 - "ioexception"
Cohesion: 0.07
Nodes (6): MediaBridge, Outside, CallPath, SocketPipe, FakeMedia, Phase 6A calls

### Community 140 - "Phase 7: swarm AI"
Cohesion: 0.06
Nodes (27): Energy-proportional design, How to measure, Not done, Targets, When Wi-Fi does not sleep, Where the energy went, and what changed, 2. Models, 3. When it may work (+19 more)

### Community 142 - ".handle_frame"
Cohesion: 0.25
Nodes (7): LinkUpdate, TunnelFrame, TunnelKind, Ack, Close, Data, Open

### Community 171 - "UniffiCleaner"
Cohesion: 0.27
Nodes (5): create(), UniffiCleaner, Cleanable, UniffiJnaCleanable, UniffiJnaCleaner

### Community 179 - "Android.kt"
Cohesion: 0.17
Nodes (5): askForWifi(), bluetoothOn(), broadcasts(), BroadcastReceiver, wifiOn()

### Community 183 - "ffi/chat.rs"
Cohesion: 0.11
Nodes (25): AVATAR_EDGE, chat(), Core, disappearing_messages_stay_gone_and_their_numbers_are_not_reused(), friends(), HOUR, MAX_ABOUT_CHARS, MAX_AVATAR (+17 more)

### Community 185 - "src/mail.rs"
Cohesion: 0.11
Nodes (19): DAY_MS, Entry, hostile_requests_and_indexes_are_refused(), Index, MailKeys, MAX_ACKS, MAX_CHUNKS, MAX_ITEM (+11 more)

### Community 186 - "uniffiRustCall"
Cohesion: 0.22
Nodes (4): `contactCode`(), UniffiCleanAction, uniffiCloneHandle(), uniffiRustCall()

### Community 199 - "CryptoError"
Cohesion: 0.18
Nodes (11): CryptoError, BadRecipientKey, Decrypt, Encrypt, HandshakeIncomplete, InvalidSignature, MalformedEnvelope, MalformedHandshake (+3 more)

### Community 200 - "friends.rs"
Cohesion: 0.13
Nodes (12): fits_request(), MAX_MET, MAX_REQUEST_MESSAGES, MAX_REQUEST_TEXT, MAX_REQUESTS, UNNAMED, MAX_NAME_CHARS, parse_content() (+4 more)

## Knowledge Gaps
- **163 isolated node(s):** `Direct`, `Relayed`, `Internet`, `Queued`, `WifiAware` (+158 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 916 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **130 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `ConversationScreen()` connect `ChatExtras.kt` to `AwareRadio.kt`, `NexusApp.kt`, `VoicePlayer`, `ffi/stickers.rs`, `CoreRepository`, `ConversationScreen.kt`, `DeviceReader.kt`, `PhoneInvite.kt`, `nexus_core.kt`, `MediaDrawer.kt`, `ChatsScreen`, `Calls`?**
  _High betweenness centrality (0.162) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `PeerId` (e.g. with `.avatar_for()` and `.details_for()`) actually correct?**
  _`PeerId` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `Direct`, `Relayed`, `Internet` to the rest of the system?**
  _163 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `MeshWifi.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.1422924901185771 - nodes in this community are weakly interconnected._
- **Why does `close()` connect `nexus_core.kt` to `ChatExtras.kt`?**
  _High betweenness centrality (0.118) - this node is a cross-community bridge._
- **Should `ProfileSection.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.10574712643678161 - nodes in this community are weakly interconnected._
- **Why does `UniffiLib` connect `UniffiLib` to `UniffiCleaner`, `uniffiRustCallWithError`, `ForeignBytes`, `.get`, `nexus_core.kt`, `uniffiRustCall`?**
  _High betweenness centrality (0.076) - this node is a cross-community bridge._