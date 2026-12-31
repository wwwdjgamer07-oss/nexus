# Graph Report - nexus  (2026-12-31)

## Corpus Check
- 37 files · ~21,783 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 28 file(s) not represented in the graph (top: .xml 22, (none) 2, .properties 2)
- WARNING: 28 of 65 files seen (43%) have no supported extractor and are missing from this graph entirely. It may look complete while representing only part of the codebase.

## Summary
- 659 nodes · 1534 edges · 45 communities (21 shown, 24 thin omitted)
- Extraction: 98% EXTRACTED · 2% INFERRED · 0% AMBIGUOUS · INFERRED: 31 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `8e6dcb48`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- ChatsScreen.kt
- phase1_db.rs
- Result
- NexusApp.kt
- DbError
- CLAUDE.md
- .claude/CLAUDE.md
- nexus-core
- shard/mod.rs
- crypto/mod.rs
- PeerId
- phase2.rs
- signed.rs
- Phase 1 audit (2026-12-31)
- Components.kt
- ConversationScreen.kt
- .seal_for
- ViewModels.kt
- CoreTest.kt
- Theme.kt
- Identity
- Result
- DeviceReader.kt
- Repo
- Models.kt
- MockCore
- CoreTest
- ChatsViewModel
- Session

## God Nodes (most connected - your core abstractions)
1. `Result` - 53 edges
2. `PeerId` - 41 edges
3. `SharedDb` - 35 edges
4. `PrivateDb` - 33 edges
5. `MockCore` - 24 edges
6. `DeviceProfile` - 23 edges
7. `Identity` - 21 edges
8. `DbError` - 20 edges
9. `DeviceProfile` - 19 edges
10. `Result` - 18 edges

## Surprising Connections (you probably didn't know these)
- `ChatRow()` --calls--> `DeliveryTick()`  [INFERRED]
  android/app/src/main/kotlin/org/nexus/app/ui/chats/ChatsScreen.kt → android/app/src/main/kotlin/org/nexus/app/ui/chats/ConversationScreen.kt
- `shared_embedding_is_stored_and_replaced()` --calls--> `doc()`  [INFERRED]
  nexus-core/src/db/mod.rs → nexus-core/tests/phase2.rs
- `counters_always_equal_the_real_sums()` --calls--> `doc()`  [INFERRED]
  nexus-core/src/db/mod.rs → nexus-core/tests/phase2.rs
- `readDeviceProfile()` --references--> `DeviceProfile`  [EXTRACTED]
  android/app/src/main/kotlin/org/nexus/app/core/DeviceReader.kt → android/app/src/main/kotlin/org/nexus/app/core/Models.kt
- `MockCore` --references--> `Chat`  [EXTRACTED]
  android/app/src/main/kotlin/org/nexus/app/core/MockCore.kt → android/app/src/main/kotlin/org/nexus/app/core/Models.kt

## Import Cycles
- 2-file cycle: `nexus-core/src/db/mod.rs -> nexus-core/src/db/signed.rs -> nexus-core/src/db/mod.rs`

## Communities (45 total, 24 thin omitted)

### Community 1 - "phase1_db.rs"
Cohesion: 0.08
Nodes (30): caps_follow_tier_and_shrink_with_free_storage(), DeviceLimits, DeviceTier, High, Low, Mid, MB, PowerMode (+22 more)

### Community 2 - "Result"
Cohesion: 0.05
Nodes (38): apply_limits(), counters_always_equal_the_real_sums(), NotPending, WalUnavailable, every_connection_gets_the_required_pragmas(), Id, LkqItem, LkqKind (+30 more)

### Community 3 - "NexusApp.kt"
Cohesion: 0.06
Nodes (14): DeviceProfile, DeviceViewModel, MainActivity, NexusApp(), Tab, Ai, Chats, Mesh (+6 more)

### Community 4 - "DbError"
Cohesion: 0.09
Nodes (24): CryptoError, BadRecipientKey, Decrypt, Encrypt, HandshakeIncomplete, InvalidSignature, MalformedEnvelope, MalformedHandshake (+16 more)

### Community 5 - "CLAUDE.md"
Cohesion: 0.40
Nodes (4): Current Build Order (STRICT), graphify, Non-Negotiable Architecture Constraints, Rules (Ponytail Lite)

### Community 9 - "shard/mod.rs"
Cohesion: 0.18
Nodes (20): Hash, sha256(), ShardManifest, any_two_shards_can_be_lost(), corrupt_shards_count_as_missing(), DATA_SHARDS, empty_payload_and_mixed_manifests_are_refused(), PARITY_SHARDS (+12 more)

### Community 10 - "crypto/mod.rs"
Cohesion: 0.08
Nodes (10): ENVELOPE_OVERHEAD, MAX_MESSAGE, NOISE_MAX, NOISE_PATTERN, NOISE_PROLOGUE, NONCE, PROOF, SENDER (+2 more)

### Community 11 - "PeerId"
Cohesion: 0.12
Nodes (26): PeerId, Route, AGING_UNIT_MS, B, BETA, C, close(), encounters_follow_equation_1() (+18 more)

### Community 12 - "phase2.rs"
Cohesion: 0.11
Nodes (24): CommunityDoc, review_quarantine(), ReviewReport, beacons_are_verified_and_expire(), conservation_leaves_docs_pending(), coordinator_gives_trusted_peers_the_larger_allowance(), coordinator_promotes_only_validly_signed_docs(), db_path() (+16 more)

### Community 13 - "signed.rs"
Cohesion: 0.18
Nodes (10): Purpose, Beacon, Document, Envelope, NoiseKey, Signature, signatures_bind_signer_message_and_purpose(), verify() (+2 more)

### Community 14 - "Phase 1 audit (2026-12-31)"
Cohesion: 0.13
Nodes (14): Considered and rejected, Crates and platform, Encryption at rest for `private.db`, Helpers, LKQ split by plane, Open, Phase 1 audit (2026-12-31), Phase 2 hardening (+6 more)

### Community 16 - "Components.kt"
Cohesion: 0.13
Nodes (18): CommunityAiScreen(), ChatRow(), ChatsScreen(), preview(), Avatar(), Composer(), ConservationBanner(), DeviceBadge() (+10 more)

### Community 17 - "ConversationScreen.kt"
Cohesion: 0.12
Nodes (10): Chat, Route, Direct, Queued, Relayed, Bubble(), ConversationScreen(), DeliveryTick() (+2 more)

### Community 18 - ".seal_for"
Cohesion: 0.18
Nodes (11): each_session_has_its_own_keys(), Envelope, envelope_is_unreadable_to_anyone_but_the_recipient(), envelope_key(), envelope_round_trips_and_names_its_sender(), envelope_statement(), envelope_tampering_is_detected_everywhere(), noise_xx_authenticates_both_peers_and_round_trips() (+3 more)

### Community 20 - "CoreTest.kt"
Cohesion: 0.12
Nodes (12): Delivery, Delivered, Queued, Sent, DeviceTier, High, Low, Mid (+4 more)

### Community 22 - "Identity"
Cohesion: 0.22
Nodes (3): Identity, sealed_identity_hides_secrets_and_detects_tampering(), SealedIdentity

### Community 23 - "Result"
Cohesion: 0.44
Nodes (4): claiming_someone_elses_identity_fails(), connect(), Handshake, Result

### Community 25 - "Repo"
Cohesion: 0.31
Nodes (6): Answer, Repo, Private, Shared, AiState, CommunityAiViewModel

### Community 26 - "Models.kt"
Cohesion: 0.33
Nodes (8): sampleMesh(), Gateway, MeshState, NearbyPeer, Radio, Ble, WifiAware, WifiDirect

### Community 27 - "MockCore"
Cohesion: 0.43
Nodes (3): MockCore, sampleChats(), Message

### Community 29 - "ChatsViewModel"
Cohesion: 0.33
Nodes (3): Attachment, ChatsViewModel, searchChats()

## Knowledge Gaps
- **61 isolated node(s):** `Low`, `Mid`, `High`, `Conservation`, `Balanced` (+56 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 252 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **24 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `PeerId` connect `PeerId` to `Result`, `shard/mod.rs`, `crypto/mod.rs`, `phase2.rs`, `signed.rs`, `.seal_for`, `Identity`, `Result`, `Session`?**
  _High betweenness centrality (0.109) - this node is a cross-community bridge._
- **What connects `Low`, `Mid`, `High` to the rest of the system?**
  _61 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ChatsScreen.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.07227891156462585 - nodes in this community are weakly interconnected._
- **Why does `DeviceProfile` connect `NexusApp.kt` to `ChatsScreen.kt`, `Components.kt`, `CoreTest.kt`, `DeviceReader.kt`, `Models.kt`, `MockCore`, `CoreTest`?**
  _High betweenness centrality (0.067) - this node is a cross-community bridge._
- **Should `phase1_db.rs` be split into smaller, more focused modules?**
  _Cohesion score 0.07624113475177305 - nodes in this community are weakly interconnected._
- **Why does `DbError` connect `DbError` to `phase1_db.rs`, `Result`, `PeerId`, `phase2.rs`?**
  _High betweenness centrality (0.056) - this node is a cross-community bridge._
- **Should `Result` be split into smaller, more focused modules?**
  _Cohesion score 0.051756785188302123 - nodes in this community are weakly interconnected._