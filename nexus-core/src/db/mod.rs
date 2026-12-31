//! Two SQLite databases on two connections. They are never attached to each other.

use std::path::Path;

use rusqlite::types::{Assign, FromSql, FromSqlError, FromSqlResult, ToSql, ValueRef};
use rusqlite::{Connection, OptionalExtension, Row, Transaction, TransactionBehavior, params};

use crate::device::DeviceProfile;

const PRIVATE_MIGRATIONS: &[&str] = &[include_str!("migrations/private_001.sql")];
const SHARED_MIGRATIONS: &[&str] = &[include_str!("migrations/shared_001.sql")];

pub type Id = [u8; 16];
/// Ed25519 public key.
pub type PeerId = [u8; 32];
pub type Hash = [u8; 32];
pub type Signature = [u8; 64];

#[derive(Debug, thiserror::Error)]
pub enum DbError {
    #[error(transparent)]
    Sqlite(#[from] rusqlite::Error),
    #[error("could not enable WAL (journal mode is {0})")]
    WalUnavailable(String),
    #[error("database schema v{found} is newer than this build supports (v{supported})")]
    SchemaTooNew { found: usize, supported: usize },
    #[error("intelligence-plane writes are paused in Conservation mode")]
    IntelligencePaused,
    #[error("{store} is full (cap {cap_bytes} bytes)")]
    CapExceeded { store: &'static str, cap_bytes: u64 },
}

pub type Result<T> = std::result::Result<T, DbError>;

/// Stores a fieldless enum as TEXT.
macro_rules! text_enum {
    ($type:ident { $($variant:ident => $text:literal),+ $(,)? }) => {
        impl ToSql for $type {
            fn to_sql(&self, a: Assign) -> rusqlite::Result<()> {
                match self { $(Self::$variant => $text),+ }.to_sql(a)
            }
        }
        impl FromSql for $type {
            fn column_result(value: ValueRef<'_>) -> FromSqlResult<Self> {
                match value.as_str()? {
                    $($text => Ok(Self::$variant),)+
                    _ => Err(FromSqlError::InvalidType),
                }
            }
        }
    };
}

fn open(path: &Path, profile: &DeviceProfile, migrations: &[&str]) -> Result<Connection> {
    let mut conn = Connection::open(path)?;
    // SQLite reports a refused WAL switch in the returned row, not as an error.
    let mode: String = conn.query_row("PRAGMA journal_mode=WAL", [], |r| r.get(0))?;
    if mode != "wal" {
        return Err(DbError::WalUnavailable(mode));
    }
    conn.execute_batch("PRAGMA synchronous=FULL; PRAGMA foreign_keys=ON;")?;
    apply_limits(&conn, profile)?;
    migrate(&mut conn, migrations)?;
    Ok(conn)
}

fn apply_limits(conn: &Connection, profile: &DeviceProfile) -> Result<()> {
    let limits = profile.limits();
    // A negative cache_size means KiB rather than pages.
    conn.execute_batch(&format!(
        "PRAGMA cache_size=-{}; PRAGMA journal_size_limit={};",
        limits.sqlite_cache_kb, limits.max_lkq_bytes
    ))?;
    Ok(())
}

fn migrate(conn: &mut Connection, migrations: &[&str]) -> Result<()> {
    let tx = conn.transaction_with_behavior(TransactionBehavior::Immediate)?;
    let found: usize = tx.query_row("PRAGMA user_version", [], |r| r.get::<_, u32>(0))? as usize;
    let supported = migrations.len();
    if found > supported {
        return Err(DbError::SchemaTooNew { found, supported });
    }
    if found < supported {
        for sql in &migrations[found..] {
            tx.execute_batch(sql)?;
        }
        tx.execute_batch(&format!("PRAGMA user_version={supported}"))?;
    }
    tx.commit()?;
    Ok(())
}

fn require_intelligence(profile: &DeviceProfile) -> Result<()> {
    if profile.intelligence_paused() {
        return Err(DbError::IntelligencePaused);
    }
    Ok(())
}

fn vector_bytes(vector: &[f32]) -> Vec<u8> {
    vector.iter().flat_map(|v| v.to_le_bytes()).collect()
}

// ---- Database A -----------------------------------------------------------

pub struct PrivateDb {
    conn: Connection,
    profile: DeviceProfile,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Message {
    pub id: Id,
    pub conversation_id: Id,
    /// `None` = written on this device.
    pub sender_id: Option<PeerId>,
    pub body: String,
    pub sent_at: i64,
}

impl PrivateDb {
    pub fn open(path: impl AsRef<Path>, profile: DeviceProfile) -> Result<Self> {
        let conn = open(path.as_ref(), &profile, PRIVATE_MIGRATIONS)?;
        Ok(Self { conn, profile })
    }

    /// Call when battery, thermal state or free storage changes.
    pub fn set_profile(&mut self, profile: DeviceProfile) -> Result<()> {
        apply_limits(&self.conn, &profile)?;
        self.profile = profile;
        Ok(())
    }

    /// Random ID for a new conversation or message. Not for key material.
    pub fn new_id(&self) -> Result<Id> {
        Ok(self
            .conn
            .query_row("SELECT randomblob(16)", [], |r| r.get(0))?)
    }

    pub fn insert_conversation(&self, id: &Id, title: &str, created_at: i64) -> Result<()> {
        self.conn.execute(
            "INSERT INTO conversations (id, title, created_at) VALUES (?1, ?2, ?3)",
            params![id, title, created_at],
        )?;
        Ok(())
    }

    pub fn insert_message(&self, m: &Message) -> Result<()> {
        self.conn.execute(
            "INSERT INTO messages (id, conversation_id, sender_id, body, sent_at)
             VALUES (?1, ?2, ?3, ?4, ?5)",
            params![m.id, m.conversation_id, m.sender_id, m.body, m.sent_at],
        )?;
        Ok(())
    }

    pub fn message(&self, id: &Id) -> Result<Option<Message>> {
        Ok(self
            .conn
            .query_row(
                "SELECT id, conversation_id, sender_id, body, sent_at FROM messages WHERE id = ?1",
                [id],
                |r| {
                    Ok(Message {
                        id: r.get(0)?,
                        conversation_id: r.get(1)?,
                        sender_id: r.get(2)?,
                        body: r.get(3)?,
                        sent_at: r.get(4)?,
                    })
                },
            )
            .optional()?)
    }

    /// Intelligence Plane.
    pub fn put_embedding(&self, message_id: &Id, model: &str, vector: &[f32]) -> Result<()> {
        require_intelligence(&self.profile)?;
        self.conn.execute(
            "INSERT INTO private_embeddings (message_id, model, vector) VALUES (?1, ?2, ?3)
             ON CONFLICT (message_id, model) DO UPDATE SET vector = excluded.vector",
            params![message_id, model, vector_bytes(vector)],
        )?;
        Ok(())
    }
}

// ---- Database B -----------------------------------------------------------

pub struct SharedDb {
    conn: Connection,
    profile: DeviceProfile,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum LkqKind {
    /// User Plane: always allowed.
    UserMessage,
    /// Intelligence Plane (docs, embeddings): paused in Conservation mode.
    Background,
}
text_enum!(LkqKind { UserMessage => "user_message", Background => "background" });

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct LkqItem {
    pub id: i64,
    pub kind: LkqKind,
    /// `None` = broadcast.
    pub dest_id: Option<PeerId>,
    pub priority: u8,
    pub payload: Vec<u8>,
    pub created_at: i64,
    pub expires_at: i64,
    pub retry_count: u32,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct QuarantineItem {
    pub id: i64,
    pub sender_id: PeerId,
    pub signature: Signature,
    pub payload: Vec<u8>,
    pub status: String,
    pub received_at: i64,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ShardManifest {
    pub object_id: Hash,
    /// 0-3 data, 4-5 parity.
    pub shard_index: u8,
    pub object_bytes: i64,
    pub shard_bytes: i64,
    pub shard_hash: Hash,
    /// `None` = stored on this device, which counts toward `max_shard_bytes`.
    pub holder_id: Option<PeerId>,
}

fn lkq_item(r: &Row) -> rusqlite::Result<LkqItem> {
    Ok(LkqItem {
        id: r.get(0)?,
        kind: r.get(1)?,
        dest_id: r.get(2)?,
        priority: r.get(3)?,
        payload: r.get(4)?,
        created_at: r.get(5)?,
        expires_at: r.get(6)?,
        retry_count: r.get(7)?,
    })
}

// Each cap is checked inside the INSERT itself, so two writers cannot both slip under it.
// shortcut: every capped insert sums the size index, keep a running total if queues pass ~100k rows
impl SharedDb {
    pub fn open(path: impl AsRef<Path>, profile: DeviceProfile) -> Result<Self> {
        let conn = open(path.as_ref(), &profile, SHARED_MIGRATIONS)?;
        Ok(Self { conn, profile })
    }

    /// Call when battery, thermal state or free storage changes.
    pub fn set_profile(&mut self, profile: DeviceProfile) -> Result<()> {
        apply_limits(&self.conn, &profile)?;
        self.profile = profile;
        Ok(())
    }

    /// Drops expired items, then queues this one if it fits. A user message may evict
    /// background items, lowest priority first, so background work never blocks it.
    pub fn enqueue_lkq(
        &self,
        kind: LkqKind,
        dest_id: Option<&PeerId>,
        priority: u8,
        payload: &[u8],
        now: i64,
        ttl_ms: u32,
    ) -> Result<i64> {
        if kind == LkqKind::Background {
            require_intelligence(&self.profile)?;
        }
        let cap_bytes = self.profile.limits().max_lkq_bytes;
        // Any early return rolls back, so a message that cannot fit evicts nothing.
        let tx = Transaction::new_unchecked(&self.conn, TransactionBehavior::Immediate)?;
        tx.execute("DELETE FROM lkq_outbox WHERE expires_at <= ?1", [now])?;
        let insert = || {
            tx.execute(
                "INSERT INTO lkq_outbox (kind, dest_id, priority, payload, created_at, expires_at)
                 SELECT ?1, ?2, ?3, ?4, ?5, ?5 + ?6
                 WHERE (SELECT COALESCE(SUM(size_bytes), 0) FROM lkq_outbox) + length(?4) + 256 <= ?7",
                params![kind, dest_id, priority, payload, now, ttl_ms, cap_bytes as i64],
            )
        };
        let mut inserted = insert()?;
        if inserted == 0 && kind == LkqKind::UserMessage {
            tx.execute(
                "DELETE FROM lkq_outbox WHERE kind = 'background' AND id IN (
                     SELECT id FROM (
                         SELECT id, SUM(size_bytes) OVER (
                             ORDER BY kind = 'user_message' DESC, priority DESC, id
                         ) AS running FROM lkq_outbox
                     ) WHERE running + length(?1) + 256 > ?2)",
                params![payload, cap_bytes as i64],
            )?;
            inserted = insert()?;
        }
        if inserted == 0 {
            return Err(DbError::CapExceeded {
                store: "lkq_outbox",
                cap_bytes,
            });
        }
        let id = tx.last_insert_rowid();
        tx.commit()?;
        Ok(id)
    }

    /// Highest-priority unexpired item, oldest first within a priority.
    /// Conservation mode returns user messages only.
    pub fn next_lkq(&self, now: i64) -> Result<Option<LkqItem>> {
        Ok(self
            .conn
            .query_row(
                "SELECT id, kind, dest_id, priority, payload, created_at, expires_at, retry_count
                 FROM lkq_outbox
                 WHERE expires_at > ?1 AND (kind = 'user_message' OR NOT ?2)
                 ORDER BY priority DESC, id LIMIT 1",
                params![now, self.profile.intelligence_paused()],
                lkq_item,
            )
            .optional()?)
    }

    /// Stores unverified remote input as `pending`. It has its own `max_lkq_bytes` budget,
    /// so a flooding peer cannot fill the disk or starve the outbox.
    pub fn quarantine(
        &self,
        sender_id: &PeerId,
        signature: &Signature,
        payload: &[u8],
        received_at: i64,
    ) -> Result<i64> {
        let cap_bytes = self.profile.limits().max_lkq_bytes;
        let inserted = self.conn.execute(
            "INSERT INTO quarantine_inbox (sender_id, signature, payload, received_at)
             SELECT ?1, ?2, ?3, ?4
             WHERE (SELECT COALESCE(SUM(size_bytes), 0) FROM quarantine_inbox) + length(?3) + 256 <= ?5",
            params![sender_id, signature, payload, received_at, cap_bytes as i64],
        )?;
        if inserted == 0 {
            return Err(DbError::CapExceeded {
                store: "quarantine_inbox",
                cap_bytes,
            });
        }
        Ok(self.conn.last_insert_rowid())
    }

    pub fn quarantined(&self, id: i64) -> Result<Option<QuarantineItem>> {
        Ok(self
            .conn
            .query_row(
                "SELECT id, sender_id, signature, payload, status, received_at
                 FROM quarantine_inbox WHERE id = ?1",
                [id],
                |r| {
                    Ok(QuarantineItem {
                        id: r.get(0)?,
                        sender_id: r.get(1)?,
                        signature: r.get(2)?,
                        payload: r.get(3)?,
                        status: r.get(4)?,
                        received_at: r.get(5)?,
                    })
                },
            )
            .optional()?)
    }

    pub fn insert_shard(&self, s: &ShardManifest) -> Result<()> {
        let cap_bytes = self.profile.limits().max_shard_bytes;
        let inserted = self.conn.execute(
            "INSERT INTO shard_manifests
                 (object_id, shard_index, object_bytes, shard_bytes, shard_hash, holder_id)
             SELECT ?1, ?2, ?3, ?4, ?5, ?6
             WHERE ?6 IS NOT NULL OR
                 (SELECT COALESCE(SUM(shard_bytes), 0) FROM shard_manifests WHERE holder_id IS NULL)
                 + ?4 <= ?7",
            params![
                s.object_id,
                s.shard_index,
                s.object_bytes,
                s.shard_bytes,
                s.shard_hash,
                s.holder_id,
                cap_bytes as i64
            ],
        )?;
        if inserted == 0 {
            return Err(DbError::CapExceeded {
                store: "shard_manifests",
                cap_bytes,
            });
        }
        Ok(())
    }

    /// Intelligence Plane.
    pub fn put_embedding(&self, doc_id: &Hash, model: &str, vector: &[f32]) -> Result<()> {
        require_intelligence(&self.profile)?;
        self.conn.execute(
            "INSERT INTO shared_embeddings (doc_id, model, vector) VALUES (?1, ?2, ?3)
             ON CONFLICT (doc_id, model) DO UPDATE SET vector = excluded.vector",
            params![doc_id, model, vector_bytes(vector)],
        )?;
        Ok(())
    }
}

// Per-connection state that integration tests cannot see from outside.
#[cfg(test)]
mod tests {
    use super::*;
    use crate::device::PowerMode;

    fn profile(mode: PowerMode) -> DeviceProfile {
        DeviceProfile::new(4_000, 100_000, 8, false, false, mode)
    }

    fn temp_db(name: &str) -> std::path::PathBuf {
        let dir = std::env::temp_dir().join(format!("nexus-{name}-{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&dir);
        std::fs::create_dir_all(&dir).unwrap();
        dir.join("test.db")
    }

    fn pragma(conn: &Connection, name: &str) -> i64 {
        conn.query_row(&format!("PRAGMA {name}"), [], |r| r.get(0))
            .unwrap()
    }

    #[test]
    fn every_connection_gets_the_required_pragmas() {
        let path = temp_db("pragmas");
        // Opened twice: these settings are per connection, not stored in the file.
        for _ in 0..2 {
            let conn = open(&path, &profile(PowerMode::Balanced), SHARED_MIGRATIONS).unwrap();
            assert_eq!(pragma(&conn, "synchronous"), 2);
            assert_eq!(pragma(&conn, "foreign_keys"), 1);
            assert_eq!(pragma(&conn, "cache_size"), -2_048);
        }
        let mut db = SharedDb::open(&path, profile(PowerMode::Balanced)).unwrap();
        db.set_profile(profile(PowerMode::Conservation)).unwrap();
        assert_eq!(pragma(&db.conn, "cache_size"), -1_024);
    }

    #[test]
    fn newer_schema_is_refused() {
        let path = temp_db("newer");
        Connection::open(&path)
            .unwrap()
            .execute_batch("PRAGMA user_version=99")
            .unwrap();
        let err = PrivateDb::open(&path, profile(PowerMode::Balanced))
            .err()
            .unwrap();
        assert!(matches!(err, DbError::SchemaTooNew { found: 99, .. }));
    }

    #[test]
    fn shared_embedding_is_stored_and_replaced() {
        let db = SharedDb::open(temp_db("embed"), profile(PowerMode::Balanced)).unwrap();
        db.conn
            .execute(
                "INSERT INTO community_docs (id, author_id, signature, title, body, updated_at)
                 VALUES (?1, ?1, ?2, 't', 'b', 0)",
                params![[1u8; 32], [2u8; 64]],
            )
            .unwrap();
        db.put_embedding(&[1; 32], "m", &[0.0]).unwrap();
        db.put_embedding(&[1; 32], "m", &[1.5, -2.0]).unwrap();
        let stored: Vec<u8> = db
            .conn
            .query_row("SELECT vector FROM shared_embeddings", [], |r| r.get(0))
            .unwrap();
        assert_eq!(stored, vector_bytes(&[1.5, -2.0]));
    }
}
