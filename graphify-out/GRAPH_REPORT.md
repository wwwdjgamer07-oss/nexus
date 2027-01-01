# Graph Report - nexus  (2027-01-01)

## Corpus Check
- 122 files · ~151,156 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 48 file(s) not represented in the graph (top: .xml 36, (none) 6, .properties 2)

## Summary
- 3266 nodes · 8135 edges · 219 communities (88 shown, 131 thin omitted)
- Extraction: 96% EXTRACTED · 4% INFERRED · 0% AMBIGUOUS · INFERRED: 294 edges (avg confidence: 0.79)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `24e67bfb`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- phase1_db.rs
- PhoneInvite.kt
- db/mod.rs
- CoreError
- CLAUDE.md
- .claude/CLAUDE.md
- nexus-core
- ConversationScreen.kt
- crypto/mod.rs
- RoutingTable
- phase2.rs
- ChatExtras.kt
- Phase 1 audit (2026-12-31)
- Result
- LocalSharing.kt
- uniffiRustCallWithError
- CoreRepository
- Gateway.kt
- Result
- SharedDb
- Components.kt
- ScanScreen.kt
- steps
- Files.kt
- ShareServer.kt
- routing/mod.rs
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
- SupportSheet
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
- meet
- .sync_friend
- ffi/files.rs
- DirectRadio.kt
- CoreError
- MeshService
- ViewModels.kt
- ffi/mail.rs
- StickerFiles.kt
- Id
- ffi/chat.rs
- test_calc_contributors.py
- VoicePlayer
- Link
- db/chat.rs
- PeerId
- ChatsScreen.kt
- kotlin
- only_message
- UniffiLib
- WebRtcMedia
- Observer
- MediaTest.kt
- CryptoError
- CallSignal
- split
- Mesh.kt
- ffi/stickers.rs
- UniffiCleaner
- materialtheme
- AwareRadio.kt
- Purpose
- Outcome
- SdpObserver
- Client
- CoreTest.kt
- src/mail.rs
- Step
- CameraSwitchHandler
- a_gateway_serves_friends_and_only_while_it_is_on
- MediaTest
- MeshService.kt
- Shape
- MainActivity
- FriendRequest
- DonationIntegrity.kt
- VideoFeed
- DonationTest.kt
- BleRadio
- How donations are split
- payment-suggestion.md
- PeerStatus
- from_hex
- Core
- NEXUS
- CoreRepository
- Rules for AI agents
- Rules for GitHub Copilot
- Energy-proportional design
- Roadmap
- Reach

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
- `How shares are calculated` --references--> `main()`  [INFERRED]
  CONTRIBUTING_PAYOUTS.md → scripts/calc_contributors.py
- `1. The wall between the two databases` --references--> `Repo`  [INFERRED]
  docs/PHASE7_SWARM_AI.md → android/app/src/main/kotlin/org/nexus/app/core/Models.kt
- `Phase 6A calls` --references--> `LanRadio`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/mesh/LanRadio.kt
- `Phase 6A calls` --references--> `MediaBridge`  [INFERRED]
  docs/PHASE1_AUDIT.md → android/app/src/main/kotlin/org/nexus/app/calls/MediaBridge.kt
- `links_cannot_flood_the_chats_and_can_be_removed()` --calls--> `to_hex()`  [INFERRED]
  nexus-core/src/ffi/chat.rs → nexus-core/src/ffi.rs

## Import Cycles
- 1-file cycle: `nexus-core/src/crypto/mod.rs -> nexus-core/src/crypto/mod.rs`
- 2-file cycle: `nexus-core/src/db/mod.rs -> nexus-core/src/db/signed.rs -> nexus-core/src/db/mod.rs`
- 2-file cycle: `nexus-core/src/db/chat.rs -> nexus-core/src/db/mod.rs -> nexus-core/src/db/chat.rs`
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

## Communities (219 total, 131 thin omitted)

### Community 0 - "phase1_db.rs"
Cohesion: 0.08
Nodes (35): caps_follow_tier_and_shrink_with_free_storage(), DeviceLimits, DeviceTier, High, Low, Mid, LOW_BATTERY_PCT, MB (+27 more)

### Community 1 - "PhoneInvite.kt"
Cohesion: 0.05
Nodes (11): Choice(), composeSms(), inviteLink(), inviteWithQr(), openWhatsApp(), PhoneContact, PhoneSheet(), PickPhoneNumber (+3 more)

### Community 2 - "db/mod.rs"
Cohesion: 0.11
Nodes (18): every_connection_gets_the_required_pragmas(), text_enum!, MAX_BEACON_LIFETIME_MS, newer_schema_is_refused(), phase_1_databases_upgrade_without_losing_rows(), plaintext_phase_1_private_db_is_refused_untouched(), pragma(), PRIVATE_MIGRATIONS (+10 more)

### Community 4 - "CoreError"
Cohesion: 0.14
Nodes (14): DbError, AuthorOverAllowance, BadBeaconExpiry, CapExceeded, Crypto, GatewaysFull, IntelligencePaused, InvalidSignature (+6 more)

### Community 5 - "CLAUDE.md"
Cohesion: 0.33
Nodes (5): Current Build Order (STRICT), graphify, Non-Negotiable Architecture Constraints, Payment files: AI agents must not edit them, Rules (Ponytail Lite)

### Community 9 - "ConversationScreen.kt"
Cohesion: 0.05
Nodes (6): askForBluetooth(), askForWifi(), granted(), GuestMessage, StarredScreen(), GuestBubble()

### Community 10 - "crypto/mod.rs"
Cohesion: 0.08
Nodes (21): Envelope, envelope_is_unreadable_to_anyone_but_the_recipient(), envelope_key(), ENVELOPE_OVERHEAD, envelope_round_trips_and_names_its_sender(), envelope_statement(), envelope_tampering_is_detected_everywhere(), Identity (+13 more)

### Community 11 - "RoutingTable"
Cohesion: 0.27
Nodes (8): close(), encounters_follow_equation_1(), forwarding_weighs_battery_signal_and_buffer(), invented_destinations_cannot_push_out_met_peers(), routes_age_out_and_survive_clock_rollback(), RoutingTable, table(), transitive_routes_follow_equation_3_and_ignore_bad_input()

### Community 12 - "phase2.rs"
Cohesion: 0.12
Nodes (22): review_quarantine(), beacons_are_verified_and_expire(), conservation_leaves_docs_pending(), coordinator_gives_trusted_peers_the_larger_allowance(), coordinator_promotes_only_validly_signed_docs(), db_path(), doc(), doc_of() (+14 more)

### Community 13 - "ChatExtras.kt"
Cohesion: 0.07
Nodes (7): Quote(), ReactionPicker(), Reactions(), swipeToReply(), wallpaper(), Linked(), Toggle()

### Community 14 - "Phase 1 audit (2026-12-31)"
Cohesion: 0.12
Nodes (16): Considered and rejected, Crates and platform, Encryption at rest for `private.db`, Helpers, LKQ split by plane, Open, Phase 1 audit (2026-12-31), Phase 2 hardening (+8 more)

### Community 16 - "Result"
Cohesion: 0.15
Nodes (11): claiming_someone_elses_identity_fails(), connect(), each_session_has_its_own_keys(), Handshake, noise_xx_authenticates_both_peers_and_round_trips(), Result, Session, .MAX_PLAINTEXT (+3 more)

### Community 17 - "LocalSharing.kt"
Cohesion: 0.10
Nodes (17): sameNetwork(), credentials(), escaped(), Hotspot, Failed, Off, On, Starting (+9 more)

### Community 18 - "uniffiRustCallWithError"
Cohesion: 0.08
Nodes (25): `addContact`(), `avatar`(), callWithHandle(), `chats`(), `fileContent`(), `openLink`(), `ownProfile`(), `pinMessage`() (+17 more)

### Community 19 - "CoreRepository"
Cohesion: 0.07
Nodes (14): Contact, Gateway, MeshState, Neighbour, RadioState, NoNetwork, NoPermission, Off (+6 more)

### Community 21 - "Gateway.kt"
Cohesion: 0.15
Nodes (5): Gateway, Budget, Dht, Key, Stream

### Community 22 - "Result"
Cohesion: 0.08
Nodes (12): Conversation, Delivery, Delivered, Failed, Queued, Sent, Message, Peer (+4 more)

### Community 23 - "SharedDb"
Cohesion: 0.09
Nodes (17): apply_limits(), counters_always_equal_the_real_sums(), NotPending, lkq_item(), LkqItem, LkqKind, EmbeddingSync, IntelDoc (+9 more)

### Community 24 - "Components.kt"
Cohesion: 0.06
Nodes (8): Avatar(), Avatars, initials(), drawMiddle(), drawnAvatar(), picture(), ProfileEditor(), ProfileSection()

### Community 25 - "ScanScreen.kt"
Cohesion: 0.05
Nodes (6): preview(), decodeQr(), readQr(), ScanScreen(), durationLabel(), MicButton()

### Community 26 - "steps"
Cohesion: 0.09
Nodes (21): APPROVED, AUTHOR, jobs, protect-payment, name, on, pull_request, permissions (+13 more)

### Community 27 - "Files.kt"
Cohesion: 0.24
Nodes (7): compressPhoto(), decodeOnAndroid8(), decodePhoto(), openFile(), photoSize(), readAttachment(), readFile()

### Community 28 - "ShareServer.kt"
Cohesion: 0.13
Nodes (5): GuestRoom, json(), quoted(), ShareServer, Request

### Community 29 - "routing/mod.rs"
Cohesion: 0.12
Nodes (14): AGING_UNIT_MS, B, BETA, C, GAMMA, MAX_ROUTES, ME, MINUTE (+6 more)

### Community 30 - "Call"
Cohesion: 0.09
Nodes (10): CallActions, CallScreen(), Controls(), IncomingControls(), Labelled(), Preview(), Round(), Status() (+2 more)

### Community 44 - "Android.kt"
Cohesion: 0.08
Nodes (9): deviceReadings(), BroadcastReceiver, read(), bluetoothOn(), broadcasts(), BroadcastReceiver, wifiOn(), Internet (+1 more)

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
Cohesion: 0.06
Nodes (43): bad_input_is_refused(), StarredRecord, ChatRecord, CONTACT_PREFIX, Core, data_survives_reopening_and_needs_the_right_key(), DAY, expired_message_is_shown_as_failed() (+35 more)

### Community 49 - "link.rs"
Cohesion: 0.04
Nodes (45): ACK, ACK_TIMEOUT_MS, all_links_say_hello_at_the_same_moment(), announced_limit_really_fits(), AVATAR, AVATAR_WANTED, BEACON, CALL_ANSWER (+37 more)

### Community 50 - "calc_contributors.py"
Cohesion: 0.24
Nodes (4): check(), digest(), main(), handle()

### Community 51 - "CoroutineScope"
Cohesion: 0.22
Nodes (3): Server, ServerPipe, usable()

### Community 53 - "SupportSheet"
Cohesion: 0.19
Nodes (13): AmountPicker(), SupportSheet(), Upi(), upiAmount(), UpiCode(), upiReference(), upiUri(), view() (+5 more)

### Community 54 - ".get"
Cohesion: 0.08
Nodes (10): FfiConverterByteArray, FfiConverterCallbackInterface, FfiConverterRustBuffer, InternalException, UniffiCleanAction, uniffiCloneHandle(), UniffiHandleMap, UniffiNullRustCallStatusErrorHandler (+2 more)

### Community 55 - "nexus_core.kt"
Cohesion: 0.04
Nodes (56): close(), destroy(), Disposable, FfiConverterByRefBytes, findLibraryName(), ForeignBytes, ByValue, NoHandle (+48 more)

### Community 56 - "Components.kt"
Cohesion: 0.10
Nodes (44): Device, DeviceViewModel, MeshWifi, wifiQr(), CommunityAiScreen(), AddContactDialog(), ContactDraft, MyCodeSheet() (+36 more)

### Community 57 - "privacy.rs"
Cohesion: 0.14
Nodes (10): Privacy, ALL, AWAY, friends_see_who_is_there_and_strangers_do_not(), Here, here(), HIDDEN, ONLINE (+2 more)

### Community 58 - "LanRadio"
Cohesion: 0.16
Nodes (6): covers(), LanRadio, LocalNetwork, localNetwork(), wifi(), NetworkCallback

### Community 59 - "Gateway.kt"
Cohesion: 0.12
Nodes (4): connectTarget(), parseTarget(), readHead(), SharingState

### Community 60 - "StorageKey.kt"
Cohesion: 0.17
Nodes (4): createWrappingKey(), openCore(), storageKey(), wrappingKey()

### Community 61 - "NsdServiceInfo"
Cohesion: 0.17
Nodes (3): ResolveListener, DiscoveryListener, RegistrationListener

### Community 62 - "Calls"
Cohesion: 0.09
Nodes (15): Call, CallMedia, CallPhase, Calling, Connected, Connecting, Ended, Reconnecting (+7 more)

### Community 63 - "Context"
Cohesion: 0.31
Nodes (4): StickerTab(), matching(), OpenMoji, OpenMojiPack

### Community 64 - "meet"
Cohesion: 0.32
Nodes (12): a_dead_link_is_noticed_but_an_old_version_is_not_taken_for_dead(), a_link_from_outside_gives_nothing_away_until_the_user_confirms(), an_invitation_names_the_friend_until_they_speak_for_themselves(), chat(), friends(), meet(), older_versions_and_strangers_see_no_signals_as_messages(), profiles_reach_friends_only_and_follow_changes() (+4 more)

### Community 66 - ".sync_friend"
Cohesion: 0.27
Nodes (5): Core, Round, Stop, Failed, Unreachable

### Community 68 - "ffi/files.rs"
Cohesion: 0.05
Nodes (49): FILE_PART, FILE_WAIT_MS, FileState, Expired, NoRoom, Ready, Receiving, Removed (+41 more)

### Community 70 - "DirectRadio.kt"
Cohesion: 0.08
Nodes (3): DirectRadio, Group, NetworkCallback

### Community 71 - "CoreError"
Cohesion: 0.07
Nodes (27): CoreError, BadKeyLength, Crypto, InvalidAbout, InvalidAvatar, InvalidContact, InvalidEnvelope, InvalidFile (+19 more)

### Community 73 - "ViewModels.kt"
Cohesion: 0.07
Nodes (28): acceptFriend(), addInvited(), attempt(), contactCode(), declineFriend(), markRead(), openFile(), pin() (+20 more)

### Community 75 - "ffi/mail.rs"
Cohesion: 0.12
Nodes (20): carriers_learn_nothing_and_their_failures_lose_nothing(), DhtNode, FakeDht, friends(), GRACE, link(), MailCarrier, MailReport (+12 more)

### Community 76 - "StickerFiles.kt"
Cohesion: 0.15
Nodes (13): animatedWebp(), Crop, decodeSticker(), drawCaption(), drawCropped(), gifToWebp(), square(), starterSticker() (+5 more)

### Community 80 - "Id"
Cohesion: 0.06
Nodes (9): ChatSettings, Details, PrivateDb, reaction_row(), Signal, FileInfo, part_row(), PrivateDb (+1 more)

### Community 99 - "ffi/chat.rs"
Cohesion: 0.11
Nodes (15): AVATAR_EDGE, HOUR, links_cannot_flood_the_chats_and_can_be_removed(), MAX_ABOUT_CHARS, MAX_AVATAR, MAX_EMOJI, MAX_KEEP_HOURS, MAX_READ (+7 more)

### Community 102 - "VoicePlayer"
Cohesion: 0.18
Nodes (3): VoicePlayer, Bytes, VoiceRecorder

### Community 103 - "Link"
Cohesion: 0.11
Nodes (10): beacon_frame(), InFlight, Link, Phase, Broken, Handshake, Open, Reader (+2 more)

### Community 104 - "db/chat.rs"
Cohesion: 0.10
Nodes (10): Hash, sha256(), Signature, Reactions, TRAVEL_MS, QuarantineItem, CommunityDoc, GatewayBeacon (+2 more)

### Community 105 - "PeerId"
Cohesion: 0.08
Nodes (7): PeerId, SealedIdentity, PrivateDb, Candidate, clean_name(), Core, open_chat()

### Community 106 - "ChatsScreen.kt"
Cohesion: 0.10
Nodes (20): Chat, Message, Route, Direct, Internet, Queued, Relayed, Switching (+12 more)

### Community 108 - "only_message"
Cohesion: 0.18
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

### Community 117 - "split"
Cohesion: 0.25
Nodes (4): is_ai(), percentages(), split(), Contributors

### Community 121 - "Mesh.kt"
Cohesion: 0.07
Nodes (11): Radio, Ble, Lan, WifiAware, WifiDirect, CallPath, Mesh, Entry (+3 more)

### Community 122 - "ffi/stickers.rs"
Cohesion: 0.14
Nodes (14): is_avatar(), dir(), animated(), Core, is_safe_sticker(), MAX_ANIMATED, MAX_EDGE, MAX_KEPT (+6 more)

### Community 126 - "UniffiCleaner"
Cohesion: 0.27
Nodes (5): create(), UniffiCleaner, Cleanable, UniffiJnaCleanable, UniffiJnaCleaner

### Community 128 - "materialtheme"
Cohesion: 0.14
Nodes (5): animated(), NexusTheme, Dark, Light, Palette

### Community 130 - "AwareRadio.kt"
Cohesion: 0.07
Nodes (10): use(), newToken(), acceptCancellable(), attempt(), AwareRadio, AttachCallback, DiscoverySessionCallback, DiscoverySessionCallback (+2 more)

### Community 131 - "Purpose"
Cohesion: 0.29
Nodes (6): Purpose, Beacon, Document, Envelope, NoiseKey, signatures_bind_signer_message_and_purpose()

### Community 132 - "Outcome"
Cohesion: 0.22
Nodes (8): flood_of_relayed_messages_never_blocks_ours(), Outcome, Delivered, FileDone, FilesPaused, Refused, Relayed, relayed_files_never_push_out_messages()

### Community 137 - "CoreTest.kt"
Cohesion: 0.04
Nodes (9): MediaBridge, Outside, DeviceReadings, CoreTest, FakeMedia, Phone, send(), stop() (+1 more)

### Community 138 - "src/mail.rs"
Cohesion: 0.12
Nodes (18): DAY_MS, Entry, hostile_requests_and_indexes_are_refused(), Index, MailKeys, MAX_ACKS, MAX_ITEM, only_the_two_friends_share_an_address_that_changes_daily() (+10 more)

### Community 140 - "Step"
Cohesion: 0.29
Nodes (7): Step, Connected, Mtu, Services, Signal, Subscribed, Written

### Community 142 - "a_gateway_serves_friends_and_only_while_it_is_on"
Cohesion: 0.22
Nodes (9): LinkUpdate, PRESENCE, tunnel(), TunnelFrame, TunnelKind, Ack, Close, Data (+1 more)

### Community 147 - "MeshService.kt"
Cohesion: 0.05
Nodes (6): CallEffects, CallService, DonationConfig, announceRequests(), requestTitle(), NexusApplication

### Community 151 - "Shape"
Cohesion: 0.33
Nodes (6): Look, Shape, Circles, Plus, Squares, Waves

### Community 160 - "FriendRequest"
Cohesion: 0.33
Nodes (6): FriendRequest, Declined, Invited, Received, Sent, strangers()

### Community 171 - "DonationTest.kt"
Cohesion: 0.11
Nodes (4): Contributor, contributors(), paymentQr(), shareOf()

### Community 174 - "BleRadio"
Cohesion: 0.15
Nodes (5): BleRadio, AdvertiseCallback, ScanCallback, Seen, quietly()

### Community 177 - "How donations are split"
Cohesion: 0.33
Nodes (5): AI and bots are never paid, For the maintainer, How donations are split, How shares are calculated, How to get your share

### Community 178 - "payment-suggestion.md"
Cohesion: 0.50
Nodes (3): Proposed diff or idea, Suggested enhancement, Why it helps

### Community 183 - "from_hex"
Cohesion: 0.25
Nodes (7): Core, disappearing_messages_stay_gone_and_their_numbers_are_not_reused(), reactions_and_replies_reach_the_friend_even_through_a_relay(), stars_pins_and_looks_are_kept_per_chat(), from_hex(), gateway_use_is_counted_per_day(), recipient()

### Community 186 - "NEXUS"
Cohesion: 0.29
Nodes (7): Build, Features, License, NEXUS, Privacy and security, Roadmap, Support

### Community 187 - "CoreRepository"
Cohesion: 0.05
Nodes (15): CoreRepository, Answer, Repo, Private, Shared, 1. The wall between the two databases, 2. Models, 3. When it may work (+7 more)

### Community 200 - "Energy-proportional design"
Cohesion: 0.20
Nodes (6): Energy-proportional design, How to measure, Not done, Targets, When Wi-Fi does not sleep, Where the energy went, and what changed

### Community 211 - "Roadmap"
Cohesion: 0.33
Nodes (6): Built: internet gateway, Optional later: webhook bridge, Phase 6B, built: browser chat over a local hotspot, Phase 6B, built: SMS fallback, Phase 6D, built: worldwide relay over the BitTorrent DHT (BEP 44), Roadmap

### Community 212 - "Reach"
Cohesion: 0.40
Nodes (5): Reach, InternetSync, LocalMesh, MeshOutOfReach, Queued

## Knowledge Gaps
- **166 isolated node(s):** `Direct`, `Relayed`, `Switching`, `Internet`, `Queued` (+161 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 977 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **131 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `ConversationScreen()` connect `ChatsScreen.kt` to `PhoneInvite.kt`, `AwareRadio.kt`, `NexusApp.kt`, `VoicePlayer`, `ConversationScreen.kt`, `ViewModels.kt`, `Android.kt`, `ChatExtras.kt`, `WorldRelay.kt`, `nexus_core.kt`, `Components.kt`, `ScanScreen.kt`, `ffi/stickers.rs`, `CoreRepository`, `Calls`?**
  _High betweenness centrality (0.110) - this node is a cross-community bridge._
- **Are the 10 inferred relationships involving `PeerId` (e.g. with `.avatar_for()` and `.details_for()`) actually correct?**
  _`PeerId` has 10 INFERRED edges - model-reasoned connections that need verification._
- **What connects `Direct`, `Relayed`, `Switching` to the rest of the system?**
  _166 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `phase1_db.rs` be split into smaller, more focused modules?**
  _Cohesion score 0.07624113475177305 - nodes in this community are weakly interconnected._
- **Why does `close()` connect `nexus_core.kt` to `ChatsScreen.kt`?**
  _High betweenness centrality (0.075) - this node is a cross-community bridge._
- **Should `PhoneInvite.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.05406746031746032 - nodes in this community are weakly interconnected._
- **Why does `PeerId` connect `PeerId` to `db/mod.rs`, `Outcome`, `crypto/mod.rs`, `RoutingTable`, `Result`, `Result`, `SharedDb`, `routing/mod.rs`, `ffi.rs`, `link.rs`, `PeerStatus`, `from_hex`, `Core`, `privacy.rs`, `.sync_friend`, `ffi/files.rs`, `ffi/mail.rs`, `Id`, `Link`, `db/chat.rs`, `ffi/stickers.rs`?**
  _High betweenness centrality (0.044) - this node is a cross-community bridge._