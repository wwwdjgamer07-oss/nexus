# Graph Report - nexus  (2026-12-31)

## Corpus Check
- 11 files · ~4,362 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 1 file(s) not represented in the graph (top: (none) 1)

## Summary
- 122 nodes · 243 edges · 10 communities (7 shown, 3 thin omitted)
- Extraction: 98% EXTRACTED · 2% INFERRED · 0% AMBIGUOUS · INFERRED: 4 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Community Hubs (Navigation)
- db/mod.rs
- phase1_db.rs
- Result
- PowerMode
- DbError
- CLAUDE.md
- .claude/CLAUDE.md
- nexus-core
- PeerId

## God Nodes (most connected - your core abstractions)
1. `Result` - 21 edges
2. `DeviceProfile` - 19 edges
3. `open_both()` - 14 edges
4. `SharedDb` - 13 edges
5. `PrivateDb` - 12 edges
6. `PowerMode` - 11 edges
7. `fresh_dir()` - 9 edges
8. `PeerId` - 7 edges
9. `open()` - 7 edges
10. `apply_limits()` - 7 edges

## Surprising Connections (you probably didn't know these)
- `open_both()` --references--> `PrivateDb`  [EXTRACTED]
  nexus-core/tests/phase1_db.rs → nexus-core/src/db/mod.rs
- `open_both()` --references--> `SharedDb`  [EXTRACTED]
  nexus-core/tests/phase1_db.rs → nexus-core/src/db/mod.rs
- `shard()` --references--> `ShardManifest`  [EXTRACTED]
  nexus-core/tests/phase1_db.rs → nexus-core/src/db/mod.rs
- `profile()` --references--> `DeviceProfile`  [EXTRACTED]
  nexus-core/src/db/mod.rs → nexus-core/src/device/mod.rs
- `profile()` --references--> `PowerMode`  [EXTRACTED]
  nexus-core/src/db/mod.rs → nexus-core/src/device/mod.rs

## Import Cycles
- None detected.

## Communities (10 total, 3 thin omitted)

### Community 0 - "db/mod.rs"
Cohesion: 0.10
Nodes (15): every_connection_gets_the_required_pragmas(), lkq_item(), LkqItem, LkqKind, Background, UserMessage, text_enum!, newer_schema_is_refused() (+7 more)

### Community 1 - "phase1_db.rs"
Cohesion: 0.14
Nodes (17): byte_caps_are_enforced(), CONVERSATION, crash_child(), databases_are_isolated(), foreign_keys_are_enforced(), fresh_dir(), lkq_orders_by_priority_and_expires(), low() (+9 more)

### Community 2 - "Result"
Cohesion: 0.22
Nodes (10): apply_limits(), Id, Message, migrate(), open(), PrivateDb, require_intelligence(), Result (+2 more)

### Community 3 - "PowerMode"
Cohesion: 0.12
Nodes (11): caps_follow_tier_and_shrink_with_free_storage(), DeviceLimits, DeviceTier, High, Low, Mid, MB, PowerMode (+3 more)

### Community 4 - "DbError"
Cohesion: 0.33
Nodes (6): DbError, CapExceeded, IntelligencePaused, SchemaTooNew, Sqlite, WalUnavailable

### Community 5 - "CLAUDE.md"
Cohesion: 0.40
Nodes (4): Current Build Order (STRICT), graphify, Non-Negotiable Architecture Constraints, Rules (Ponytail Lite)

### Community 9 - "PeerId"
Cohesion: 0.29
Nodes (5): Hash, PeerId, QuarantineItem, ShardManifest, Signature

## Knowledge Gaps
- **13 isolated node(s):** `Sqlite`, `SchemaTooNew`, `IntelligencePaused`, `CapExceeded`, `UserMessage` (+8 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 52 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **3 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `DeviceProfile` connect `Result` to `db/mod.rs`, `phase1_db.rs`, `PowerMode`?**
  _High betweenness centrality (0.204) - this node is a cross-community bridge._
- **What connects `Sqlite`, `SchemaTooNew`, `IntelligencePaused` to the rest of the system?**
  _13 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `db/mod.rs` be split into smaller, more focused modules?**
  _Cohesion score 0.0960591133004926 - nodes in this community are weakly interconnected._
- **Why does `PowerMode` connect `PowerMode` to `db/mod.rs`, `phase1_db.rs`, `Result`?**
  _High betweenness centrality (0.112) - this node is a cross-community bridge._
- **Should `phase1_db.rs` be split into smaller, more focused modules?**
  _Cohesion score 0.14285714285714285 - nodes in this community are weakly interconnected._
- **Why does `SharedDb` connect `Result` to `db/mod.rs`, `PeerId`, `phase1_db.rs`?**
  _High betweenness centrality (0.081) - this node is a cross-community bridge._
- **Should `PowerMode` be split into smaller, more focused modules?**
  _Cohesion score 0.12280701754385964 - nodes in this community are weakly interconnected._