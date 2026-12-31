# Graph Report - nexus  (2026-12-31)

## Corpus Check
- 19 files · ~15,438 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 1 file(s) not represented in the graph (top: (none) 1)

## Summary
- 383 nodes · 903 edges · 16 communities (12 shown, 4 thin omitted)
- Extraction: 97% EXTRACTED · 3% INFERRED · 0% AMBIGUOUS · INFERRED: 25 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `39c0c816`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- db/mod.rs
- phase1_db.rs
- Result
- PowerMode
- DbError
- CLAUDE.md
- .claude/CLAUDE.md
- nexus-core
- shard/mod.rs
- crypto/mod.rs
- PeerId
- phase2.rs
- CommunityDoc
- Phase 1 audit (2026-12-31)

## God Nodes (most connected - your core abstractions)
1. `Result` - 53 edges
2. `PeerId` - 41 edges
3. `SharedDb` - 35 edges
4. `PrivateDb` - 33 edges
5. `DeviceProfile` - 23 edges
6. `Identity` - 21 edges
7. `DbError` - 20 edges
8. `Result` - 18 edges
9. `CommunityDoc` - 17 edges
10. `open_both()` - 15 edges

## Surprising Connections (you probably didn't know these)
- `counters_always_equal_the_real_sums()` --calls--> `doc()`  [INFERRED]
  nexus-core/src/db/mod.rs → nexus-core/tests/phase2.rs
- `LkqItem` --references--> `PeerId`  [EXTRACTED]
  nexus-core/src/db/mod.rs → nexus-core/src/crypto/mod.rs
- `Message` --references--> `PeerId`  [EXTRACTED]
  nexus-core/src/db/mod.rs → nexus-core/src/crypto/mod.rs
- `Peer` --references--> `PeerId`  [EXTRACTED]
  nexus-core/src/db/mod.rs → nexus-core/src/crypto/mod.rs
- `QuarantineItem` --references--> `PeerId`  [EXTRACTED]
  nexus-core/src/db/mod.rs → nexus-core/src/crypto/mod.rs

## Import Cycles
- 2-file cycle: `nexus-core/src/db/mod.rs -> nexus-core/src/db/signed.rs -> nexus-core/src/db/mod.rs`

## Communities (16 total, 4 thin omitted)

### Community 0 - "db/mod.rs"
Cohesion: 0.09
Nodes (19): every_connection_gets_the_required_pragmas(), lkq_item(), LkqItem, text_enum!, MAX_BEACON_LIFETIME_MS, newer_schema_is_refused(), phase_1_databases_upgrade_without_losing_rows(), plaintext_phase_1_private_db_is_refused_untouched() (+11 more)

### Community 1 - "phase1_db.rs"
Cohesion: 0.16
Nodes (23): PowerMode, Balanced, Conservation, HighPerf, byte_caps_are_enforced(), CONVERSATION, crash_child(), databases_are_isolated() (+15 more)

### Community 2 - "Result"
Cohesion: 0.08
Nodes (22): apply_limits(), counters_always_equal_the_real_sums(), NotPending, WalUnavailable, Id, LkqKind, EmbeddingSync, IntelDoc (+14 more)

### Community 3 - "PowerMode"
Cohesion: 0.15
Nodes (7): caps_follow_tier_and_shrink_with_free_storage(), DeviceLimits, DeviceTier, High, Low, Mid, MB

### Community 4 - "DbError"
Cohesion: 0.09
Nodes (24): CryptoError, BadRecipientKey, Decrypt, Encrypt, HandshakeIncomplete, InvalidSignature, MalformedEnvelope, MalformedHandshake (+16 more)

### Community 5 - "CLAUDE.md"
Cohesion: 0.40
Nodes (4): Current Build Order (STRICT), graphify, Non-Negotiable Architecture Constraints, Rules (Ponytail Lite)

### Community 9 - "shard/mod.rs"
Cohesion: 0.17
Nodes (19): Hash, sha256(), any_two_shards_can_be_lost(), corrupt_shards_count_as_missing(), DATA_SHARDS, empty_payload_and_mixed_manifests_are_refused(), PARITY_SHARDS, reconstruct() (+11 more)

### Community 10 - "crypto/mod.rs"
Cohesion: 0.06
Nodes (37): claiming_someone_elses_identity_fails(), connect(), each_session_has_its_own_keys(), Envelope, envelope_is_unreadable_to_anyone_but_the_recipient(), envelope_key(), ENVELOPE_OVERHEAD, envelope_round_trips_and_names_its_sender() (+29 more)

### Community 11 - "PeerId"
Cohesion: 0.11
Nodes (26): PeerId, Route, AGING_UNIT_MS, B, BETA, C, close(), encounters_follow_equation_1() (+18 more)

### Community 12 - "phase2.rs"
Cohesion: 0.12
Nodes (22): review_quarantine(), ReviewReport, beacons_are_verified_and_expire(), conservation_leaves_docs_pending(), coordinator_gives_trusted_peers_the_larger_allowance(), coordinator_promotes_only_validly_signed_docs(), db_path(), doc_of() (+14 more)

### Community 13 - "CommunityDoc"
Cohesion: 0.17
Nodes (4): Signature, QuarantineItem, CommunityDoc, GatewayBeacon

### Community 14 - "Phase 1 audit (2026-12-31)"
Cohesion: 0.13
Nodes (14): Considered and rejected, Crates and platform, Encryption at rest for `private.db`, Helpers, LKQ split by plane, Open, Phase 1 audit (2026-12-31), Phase 2 hardening (+6 more)

## Knowledge Gaps
- **38 isolated node(s):** `nexus-core`, `Rng`, `InvalidSignature`, `Decrypt`, `Encrypt` (+33 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 141 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **4 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `PeerId` connect `PeerId` to `db/mod.rs`, `Result`, `shard/mod.rs`, `crypto/mod.rs`, `CommunityDoc`?**
  _High betweenness centrality (0.180) - this node is a cross-community bridge._
- **What connects `nexus-core`, `Rng`, `InvalidSignature` to the rest of the system?**
  _38 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `db/mod.rs` be split into smaller, more focused modules?**
  _Cohesion score 0.0873440285204991 - nodes in this community are weakly interconnected._
- **Why does `DbError` connect `DbError` to `db/mod.rs`, `phase1_db.rs`, `Result`, `PeerId`, `phase2.rs`?**
  _High betweenness centrality (0.087) - this node is a cross-community bridge._
- **Should `Result` be split into smaller, more focused modules?**
  _Cohesion score 0.0798076923076923 - nodes in this community are weakly interconnected._
- **Why does `PrivateDb` connect `Result` to `db/mod.rs`, `phase1_db.rs`, `PeerId`, `phase2.rs`?**
  _High betweenness centrality (0.072) - this node is a cross-community bridge._
- **Should `DbError` be split into smaller, more focused modules?**
  _Cohesion score 0.08666666666666667 - nodes in this community are weakly interconnected._