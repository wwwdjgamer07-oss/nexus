//! Two SQLite databases on two connections. They are never attached to each other.

use std::path::Path;

use rusqlite::types::{Assign, FromSql, FromSqlError, FromSqlResult, ToSql, ValueRef};
use rusqlite::{Connection, OptionalExtension, Row, Transaction, TransactionBehavior, params};

use zeroize::Zeroizing;

use crate::crypto::{CryptoError, Envelope, SealedIdentity, seal, unseal};
pub use crate::crypto::{Hash, PeerId, Signature};
use crate::device::{DeviceProfile, DeviceTier, PowerMode};

mod signed;
pub use chat::{Details, Privacy};
pub use files::{FILE_PART, FileInfo, FileState};
pub use signed::{CommunityDoc, GatewayBeacon};

const PRIVATE_MIGRATIONS: &[&str] = &[
    include_str!("migrations/private_001.sql"),
    include_str!("migrations/private_002.sql"),
    include_str!("migrations/private_003.sql"),
    include_str!("migrations/private_004.sql"),
    include_str!("migrations/private_005.sql"),
    include_str!("migrations/private_006.sql"),
    include_str!("migrations/private_007.sql"),
    include_str!("migrations/private_008.sql"),
    include_str!("migrations/private_009.sql"),
    include_str!("migrations/private_010.sql"),
];
const SHARED_MIGRATIONS: &[&str] = &[
    include_str!("migrations/shared_001.sql"),
    include_str!("migrations/shared_002.sql"),
    include_str!("migrations/shared_003.sql"),
    include_str!("migrations/shared_004.sql"),
];

pub type Id = [u8; 16];

/// User messages at or below this priority are parts of files. They yield to messages
/// and pause in Conservation mode.
pub const FILE_PRIORITY: u8 = 20;

/// A gateway must renew its beacon at least this often.
const MAX_BEACON_LIFETIME_MS: i64 = 24 * 60 * 60 * 1_000;

// Shares of `max_community_bytes`. Keys are free to create, so all unknown authors together
// are also held to half of it; the other half is always available to trusted peers.
const TRUSTED_AUTHOR_SHARE: u64 = 4;
const UNKNOWN_AUTHOR_SHARE: u64 = 64;
const UNKNOWN_POOL_SHARE: u64 = 2;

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
    #[error("signature is not valid")]
    InvalidSignature,
    #[error(transparent)]
    Crypto(CryptoError),
    #[error("private.db was created with a different key")]
    WrongKey,
    #[error("user messages must be sealed: use enqueue_message")]
    UnsealedMessage,
    #[error("author is over their allowance of {0} bytes")]
    AuthorOverAllowance(u64),
    #[error("no free gateway slot")]
    GatewaysFull,
    #[error("document payload is malformed")]
    MalformedDoc,
    #[error("quarantine entry {0} is missing or already reviewed")]
    NotPending(i64),
    #[error("beacon is expired or lasts longer than 24 hours")]
    BadBeaconExpiry,
}

impl From<CryptoError> for DbError {
    fn from(e: CryptoError) -> Self {
        match e {
            CryptoError::InvalidSignature => Self::InvalidSignature,
            other => Self::Crypto(other),
        }
    }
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

// Below the macro it uses.
mod chat;
mod files;
mod mail;
mod stickers;

text_enum!(DeviceTier { Low => "Low", Mid => "Mid", High => "High" });
text_enum!(PowerMode {
    Conservation => "Conservation",
    Balanced => "Balanced",
    HighPerf => "HighPerf",
});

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

/// Message text, conversation titles, peer names and embeddings are encrypted with `key`.
/// IDs, timestamps and routes stay readable, because SQLite has to index them.
pub struct PrivateDb {
    conn: Connection,
    key: Zeroizing<[u8; 32]>,
    profile: DeviceProfile,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum Delivery {
    Queued,
    /// Handed to another device that will carry it on.
    Sent,
    Delivered,
    /// Expired or impossible to send.
    Failed,
}
text_enum!(Delivery {
    Queued => "queued",
    Sent => "sent",
    Delivered => "delivered",
    Failed => "failed",
});

/// Where a friend request stands. Friends have none.
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum FriendRequest {
    Sent,
    Received,
    /// By us. They are not told, and cannot ask again.
    Declined,
    /// Added by a link from outside the app, which proves nothing. Waits for the user to confirm.
    Invited,
}
text_enum!(FriendRequest {
    Sent => "sent",
    Received => "received",
    Declined => "declined",
    Invited => "invited",
});

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Conversation {
    pub id: Id,
    /// `None` = group.
    pub peer_id: Option<PeerId>,
    pub title: String,
    pub unread: u32,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Message {
    pub id: Id,
    pub conversation_id: Id,
    /// `None` = written on this device.
    pub sender_id: Option<PeerId>,
    pub body: String,
    pub sent_at: i64,
    pub delivery: Delivery,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Peer {
    pub id: PeerId,
    pub x25519_public: [u8; 32],
    pub display_name: String,
    pub trusted: bool,
    pub last_seen_at: Option<i64>,
}

/// One PRoPHETv2 table entry.
#[derive(Debug, Clone, PartialEq)]
pub struct Route {
    pub peer_id: PeerId,
    pub predictability: f64,
    /// `None` = known only through other peers.
    pub last_encounter_at: Option<i64>,
}

impl PrivateDb {
    /// `key` must come from the platform keystore and never be written to disk in the clear.
    /// Losing it loses the data.
    pub fn open(path: impl AsRef<Path>, profile: DeviceProfile, key: &[u8; 32]) -> Result<Self> {
        let conn = open(path.as_ref(), &profile, PRIVATE_MIGRATIONS)?;
        conn.execute(
            "INSERT INTO key_check VALUES (1, ?1) ON CONFLICT DO NOTHING",
            [seal(key, b"key_check", b"")?],
        )?;
        let check: Vec<u8> = conn.query_row("SELECT sealed FROM key_check", [], |r| r.get(0))?;
        unseal(key, b"key_check", &check).map_err(|_| DbError::WrongKey)?;
        Ok(Self {
            conn,
            key: Zeroizing::new(*key),
            profile,
        })
    }

    fn seal(&self, column: &str, row: &[u8], plain: &[u8]) -> Result<Vec<u8>> {
        Ok(seal(&self.key, &[column.as_bytes(), row].concat(), plain)?)
    }

    fn unseal(&self, column: &str, row: &[u8], sealed: &[u8]) -> Result<Vec<u8>> {
        Ok(unseal(&self.key, &[column.as_bytes(), row].concat(), sealed)?.to_vec())
    }

    fn unseal_text(&self, column: &str, row: &[u8], sealed: &[u8]) -> Result<String> {
        String::from_utf8(self.unseal(column, row, sealed)?)
            .map_err(|_| DbError::Crypto(CryptoError::Decrypt))
    }

    /// Call when battery, thermal state or free storage changes.
    pub fn set_profile(&mut self, profile: DeviceProfile) -> Result<()> {
        apply_limits(&self.conn, &profile)?;
        self.profile = profile;
        Ok(())
    }

    pub fn save_device_config(&self, p: &DeviceProfile, now: i64) -> Result<()> {
        self.conn.execute(
            "INSERT OR REPLACE INTO device_config
                 (id, ram_mb, free_storage_mb, cpu_cores, has_wifi_aware, has_strongbox,
                  device_tier, power_mode, updated_at)
             VALUES (1, ?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8)",
            params![
                p.ram_mb,
                // Saturates: no real device has 2^63 MB free.
                i64::try_from(p.free_storage_mb).unwrap_or(i64::MAX),
                p.cpu_cores,
                p.has_wifi_aware,
                p.has_strongbox,
                p.device_tier,
                p.power_mode,
                now
            ],
        )?;
        Ok(())
    }

    pub fn device_config(&self) -> Result<Option<DeviceProfile>> {
        Ok(self
            .conn
            .query_row(
                "SELECT ram_mb, free_storage_mb, cpu_cores, has_wifi_aware, has_strongbox,
                        device_tier, power_mode FROM device_config",
                [],
                |r| {
                    Ok(DeviceProfile {
                        ram_mb: r.get(0)?,
                        free_storage_mb: r.get::<_, i64>(1)?.max(0) as u64,
                        cpu_cores: r.get(2)?,
                        has_wifi_aware: r.get(3)?,
                        has_strongbox: r.get(4)?,
                        device_tier: r.get(5)?,
                        power_mode: r.get(6)?,
                    })
                },
            )
            .optional()?)
    }

    /// Fails if an identity already exists: replacing it would lose the old keys for good.
    pub fn save_identity(&self, identity: &SealedIdentity, now: i64) -> Result<()> {
        self.conn.execute(
            "INSERT INTO identity (id, ed25519_public, x25519_public, wrapped_secret, created_at)
             VALUES (1, ?1, ?2, ?3, ?4)",
            params![
                identity.ed25519_public,
                identity.x25519_public,
                identity.wrapped_secret,
                now
            ],
        )?;
        Ok(())
    }

    pub fn identity(&self) -> Result<Option<SealedIdentity>> {
        Ok(self
            .conn
            .query_row(
                "SELECT ed25519_public, x25519_public, wrapped_secret FROM identity",
                [],
                |r| {
                    Ok(SealedIdentity {
                        ed25519_public: r.get(0)?,
                        x25519_public: r.get(1)?,
                        wrapped_secret: r.get(2)?,
                    })
                },
            )
            .optional()?)
    }

    /// Inserts or fully replaces a peer.
    pub fn put_peer(&self, p: &Peer) -> Result<()> {
        self.conn.execute(
            "INSERT INTO peers (id, x25519_public, display_name, trusted, last_seen_at)
             VALUES (?1, ?2, ?3, ?4, ?5)
             ON CONFLICT (id) DO UPDATE SET
                 x25519_public = excluded.x25519_public, display_name = excluded.display_name,
                 trusted = excluded.trusted, last_seen_at = excluded.last_seen_at",
            params![
                p.id,
                p.x25519_public,
                self.seal("peers.display_name", &p.id, p.display_name.as_bytes())?,
                p.trusted,
                p.last_seen_at
            ],
        )?;
        Ok(())
    }

    pub fn peer(&self, id: &PeerId) -> Result<Option<Peer>> {
        Ok(self.select_peers("WHERE id = ?1", [id])?.pop())
    }

    pub fn peers(&self) -> Result<Vec<Peer>> {
        self.select_peers("", [])
    }

    /// `filter` must be a constant; values go in `values`.
    fn select_peers(
        &self,
        filter: &'static str,
        values: impl rusqlite::Params,
    ) -> Result<Vec<Peer>> {
        let mut statement = self.conn.prepare(&format!(
            "SELECT id, x25519_public, trusted, last_seen_at, display_name FROM peers {filter}"
        ))?;
        let mut rows = statement.query(values)?;
        let mut found = Vec::new();
        while let Some(r) = rows.next()? {
            let id: PeerId = r.get(0)?;
            let name: Vec<u8> = r.get(4)?;
            found.push(Peer {
                id,
                x25519_public: r.get(1)?,
                trusted: r.get(2)?,
                last_seen_at: r.get(3)?,
                display_name: self.unseal_text("peers.display_name", &id, &name)?,
            });
        }
        Ok(found)
    }

    /// False for unknown peers.
    pub fn is_trusted(&self, id: &PeerId) -> Result<bool> {
        Ok(self
            .conn
            .query_row("SELECT trusted FROM peers WHERE id = ?1", [id], |r| {
                r.get(0)
            })
            .optional()?
            .unwrap_or(false))
    }

    /// Empty if the user has not set one.
    pub fn own_name(&self) -> Result<String> {
        let sealed: Option<Vec<u8>> = self
            .conn
            .query_row("SELECT name FROM own_profile", [], |r| r.get(0))
            .optional()?;
        sealed.map_or(Ok(String::new()), |s| {
            self.unseal_text("own_profile.name", b"", &s)
        })
    }

    pub fn set_own_name(&self, name: &str) -> Result<()> {
        self.conn.execute(
            "INSERT INTO own_profile (id, name) VALUES (1, ?1)
             ON CONFLICT DO UPDATE SET name = excluded.name",
            [self.seal("own_profile.name", b"", name.as_bytes())?],
        )?;
        Ok(())
    }

    pub fn friend_request(&self, id: &PeerId) -> Result<Option<FriendRequest>> {
        Ok(self
            .conn
            .query_row(
                "SELECT state FROM friend_requests WHERE peer_id = ?1",
                [id],
                |r| r.get(0),
            )
            .optional()?)
    }

    pub fn count_requests(&self, state: FriendRequest) -> Result<u32> {
        Ok(self.conn.query_row(
            "SELECT COUNT(*) FROM friend_requests WHERE state = ?1",
            [state],
            |r| r.get(0),
        )?)
    }

    /// `None` once they are a friend.
    pub fn set_friend_request(&self, id: &PeerId, state: Option<FriendRequest>) -> Result<()> {
        match state {
            Some(state) => self.conn.execute(
                "INSERT OR REPLACE INTO friend_requests VALUES (?1, ?2)",
                params![id, state],
            )?,
            None => self
                .conn
                .execute("DELETE FROM friend_requests WHERE peer_id = ?1", [id])?,
        };
        Ok(())
    }

    /// Deletes what a stranger sent and remembers the refusal. Somebody from a link did not ask, so
    /// nothing is held against them. Never touches a friend.
    pub fn decline_request(&self, id: &PeerId) -> Result<()> {
        let tx = Transaction::new_unchecked(&self.conn, TransactionBehavior::Immediate)?;
        let received = tx.execute(
            "UPDATE friend_requests SET state = 'declined'
             WHERE peer_id = ?1 AND state = 'received'",
            [id],
        )?;
        let invited = tx.execute(
            "DELETE FROM friend_requests WHERE peer_id = ?1 AND state = 'invited'",
            [id],
        )?;
        if received + invited > 0 {
            tx.execute("DELETE FROM conversations WHERE peer_id = ?1", [id])?;
            tx.execute("DELETE FROM peers WHERE id = ?1 AND trusted = 0", [id])?;
        }
        tx.commit()?;
        Ok(())
    }

    /// Adds to what a friend used of this phone's internet on `day`, and returns the day's total.
    pub fn add_gateway_use(&self, id: &PeerId, day: i64, bytes: u32) -> Result<u64> {
        let total: i64 = self.conn.query_row(
            "INSERT INTO gateway_use VALUES (?1, ?2, ?3)
             ON CONFLICT (peer_id) DO UPDATE SET
                 bytes = excluded.bytes + CASE WHEN day = excluded.day THEN bytes ELSE 0 END,
                 day = excluded.day
             RETURNING bytes",
            params![id, day, bytes],
            |r| r.get(0),
        )?;
        Ok(total as u64)
    }

    /// Everybody together.
    pub fn gateway_use(&self, day: i64) -> Result<u64> {
        let total: i64 = self.conn.query_row(
            "SELECT COALESCE(SUM(bytes), 0) FROM gateway_use WHERE day = ?1",
            [day],
            |r| r.get(0),
        )?;
        Ok(total as u64)
    }

    /// Replaces the whole routing table.
    pub fn save_routes<'a>(
        &self,
        routes: impl IntoIterator<Item = &'a Route>,
        aged_at: i64,
    ) -> Result<()> {
        let tx = Transaction::new_unchecked(&self.conn, TransactionBehavior::Immediate)?;
        tx.execute("DELETE FROM routes", [])?;
        {
            let mut insert = tx.prepare("INSERT INTO routes VALUES (?1, ?2, ?3, ?4)")?;
            for r in routes {
                insert.execute(params![
                    r.peer_id,
                    r.predictability,
                    r.last_encounter_at,
                    aged_at
                ])?;
            }
        }
        tx.commit()?;
        Ok(())
    }

    /// Routes and the time they were last aged (`None` if there are none).
    pub fn routes(&self) -> Result<(Vec<Route>, Option<i64>)> {
        let mut aged_at = None;
        let routes = self
            .conn
            .prepare("SELECT peer_id, predictability, last_encounter_at, aged_at FROM routes")?
            .query_map([], |r| {
                aged_at = Some(r.get(3)?);
                Ok(Route {
                    peer_id: r.get(0)?,
                    predictability: r.get(1)?,
                    last_encounter_at: r.get(2)?,
                })
            })?
            .collect::<rusqlite::Result<_>>()?;
        Ok((routes, aged_at))
    }

    /// Random ID for a new conversation or message. Not for key material.
    pub fn new_id(&self) -> Result<Id> {
        Ok(self
            .conn
            .query_row("SELECT randomblob(16)", [], |r| r.get(0))?)
    }

    pub fn insert_conversation(
        &self,
        id: &Id,
        peer_id: Option<&PeerId>,
        title: &str,
        created_at: i64,
    ) -> Result<()> {
        self.conn.execute(
            "INSERT INTO conversations (id, title, created_at, peer_id) VALUES (?1, ?2, ?3, ?4)",
            params![
                id,
                self.seal("conversations.title", id, title.as_bytes())?,
                created_at,
                peer_id
            ],
        )?;
        Ok(())
    }

    pub fn conversation_title(&self, id: &Id) -> Result<Option<String>> {
        let sealed: Option<Vec<u8>> = self
            .conn
            .query_row("SELECT title FROM conversations WHERE id = ?1", [id], |r| {
                r.get(0)
            })
            .optional()?;
        sealed
            .map(|s| self.unseal_text("conversations.title", id, &s))
            .transpose()
    }

    pub fn insert_message(&self, m: &Message) -> Result<()> {
        self.conn.execute(
            "INSERT INTO messages (rowid, id, conversation_id, sender_id, body, sent_at, delivery)
             VALUES (1 + MAX((SELECT COALESCE(MAX(rowid), 0) FROM messages),
                             (SELECT number FROM last_message)), ?1, ?2, ?3, ?4, ?5, ?6)",
            params![
                m.id,
                m.conversation_id,
                m.sender_id,
                self.seal("messages.body", &m.id, m.body.as_bytes())?,
                m.sent_at,
                m.delivery
            ],
        )?;
        Ok(())
    }

    pub fn message(&self, id: &Id) -> Result<Option<Message>> {
        Ok(self.message_with_outbox(id)?.map(|(m, _)| m))
    }

    pub fn message_with_outbox(&self, id: &Id) -> Result<Option<(Message, Option<i64>)>> {
        Ok(self.select_messages("WHERE id = ?1", [id])?.pop())
    }

    /// Newest `limit` messages of a conversation, oldest first, each with its outbox ID.
    pub fn messages(&self, conversation: &Id, limit: u32) -> Result<Vec<(Message, Option<i64>)>> {
        let mut found = self.select_messages(
            "WHERE conversation_id = ?1 ORDER BY sent_at DESC, rowid DESC LIMIT ?2",
            params![conversation, limit],
        )?;
        found.reverse();
        Ok(found)
    }

    /// Outgoing messages that never reached the outbox, oldest first.
    pub fn unqueued_messages(&self) -> Result<Vec<Message>> {
        let found = self.select_messages(
            "WHERE delivery = 'queued' AND outbox_id IS NULL ORDER BY rowid",
            [],
        )?;
        Ok(found.into_iter().map(|(m, _)| m).collect())
    }

    /// `filter` must be a constant; values go in `values`.
    fn select_messages(
        &self,
        filter: &'static str,
        values: impl rusqlite::Params,
    ) -> Result<Vec<(Message, Option<i64>)>> {
        let mut statement = self.conn.prepare(&format!(
            "SELECT id, conversation_id, sender_id, sent_at, delivery, outbox_id, body
             FROM messages {filter}"
        ))?;
        let mut rows = statement.query(values)?;
        let mut found = Vec::new();
        while let Some(r) = rows.next()? {
            let id: Id = r.get(0)?;
            let body: Vec<u8> = r.get(6)?;
            let message = Message {
                id,
                conversation_id: r.get(1)?,
                sender_id: r.get(2)?,
                sent_at: r.get(3)?,
                delivery: r.get(4)?,
                body: self.unseal_text("messages.body", &id, &body)?,
            };
            found.push((message, r.get(5)?));
        }
        Ok(found)
    }

    /// Records which outbox item carries a message.
    pub fn link_outbox(&self, message: &Id, outbox_id: i64) -> Result<()> {
        self.conn.execute(
            "UPDATE messages SET outbox_id = ?2 WHERE id = ?1",
            params![message, outbox_id],
        )?;
        Ok(())
    }

    pub fn set_delivery(&self, message: &Id, delivery: Delivery) -> Result<()> {
        self.conn.execute(
            "UPDATE messages SET delivery = ?2 WHERE id = ?1",
            params![message, delivery],
        )?;
        Ok(())
    }

    /// Updates the message that `outbox_id` carried. False if it was not one of ours.
    pub fn set_delivery_by_outbox(&self, outbox_id: i64, delivery: Delivery) -> Result<bool> {
        Ok(self.conn.execute(
            "UPDATE messages SET delivery = ?2 WHERE outbox_id = ?1 AND delivery IN ('queued', 'sent')",
            params![outbox_id, delivery],
        )? > 0)
    }

    pub fn conversations(&self) -> Result<Vec<Conversation>> {
        let mut statement = self.conn.prepare(
            "SELECT id, peer_id, title,
                 (SELECT COUNT(*) FROM messages m WHERE m.conversation_id = c.id
                      AND m.sender_id IS NOT NULL AND m.rowid > c.read_up_to)
             FROM conversations c",
        )?;
        let mut rows = statement.query([])?;
        let mut found = Vec::new();
        while let Some(r) = rows.next()? {
            let id: Id = r.get(0)?;
            let title: Vec<u8> = r.get(2)?;
            found.push(Conversation {
                id,
                peer_id: r.get(1)?,
                title: self.unseal_text("conversations.title", &id, &title)?,
                unread: r.get(3)?,
            });
        }
        Ok(found)
    }

    /// The one-to-one conversation with a peer.
    pub fn conversation_with(&self, peer: &PeerId) -> Result<Option<Id>> {
        Ok(self
            .conn
            .query_row(
                "SELECT id FROM conversations WHERE peer_id = ?1",
                [peer],
                |r| r.get(0),
            )
            .optional()?)
    }

    pub fn rename_conversation(&self, id: &Id, title: &str) -> Result<()> {
        self.conn.execute(
            "UPDATE conversations SET title = ?2 WHERE id = ?1",
            params![id, self.seal("conversations.title", id, title.as_bytes())?],
        )?;
        Ok(())
    }

    /// Messages from others that the user did not see yet, oldest first.
    pub fn unread(&self, id: &Id) -> Result<Vec<Id>> {
        Ok(self
            .conn
            .prepare(
                "SELECT m.id FROM messages m JOIN conversations c ON c.id = m.conversation_id
                 WHERE c.id = ?1 AND m.sender_id IS NOT NULL AND m.rowid > c.read_up_to
                 ORDER BY m.rowid",
            )?
            .query_map([id], |r| r.get(0))?
            .collect::<rusqlite::Result<_>>()?)
    }

    pub fn mark_read(&self, id: &Id) -> Result<()> {
        self.conn.execute(
            "UPDATE conversations SET read_up_to = COALESCE(
                 (SELECT MAX(rowid) FROM messages WHERE conversation_id = ?1), read_up_to)
             WHERE id = ?1",
            [id],
        )?;
        Ok(())
    }

    /// Intelligence Plane.
    pub fn put_embedding(&self, message_id: &Id, model: &str, vector: &[f32]) -> Result<()> {
        require_intelligence(&self.profile)?;
        let row = [&message_id[..], model.as_bytes()].concat();
        self.conn.execute(
            "INSERT INTO private_embeddings (message_id, model, vector) VALUES (?1, ?2, ?3)
             ON CONFLICT (message_id, model) DO UPDATE SET vector = excluded.vector",
            params![
                message_id,
                model,
                self.seal("private_embeddings.vector", &row, &vector_bytes(vector))?
            ],
        )?;
        Ok(())
    }

    pub fn embedding(&self, message_id: &Id, model: &str) -> Result<Option<Vec<f32>>> {
        let sealed: Option<Vec<u8>> = self
            .conn
            .query_row(
                "SELECT vector FROM private_embeddings WHERE message_id = ?1 AND model = ?2",
                params![message_id, model],
                |r| r.get(0),
            )
            .optional()?;
        let Some(sealed) = sealed else {
            return Ok(None);
        };
        let row = [&message_id[..], model.as_bytes()].concat();
        let bytes = self.unseal("private_embeddings.vector", &row, &sealed)?;
        let (floats, _) = bytes.as_chunks::<4>();
        Ok(Some(
            floats.iter().map(|b| f32::from_le_bytes(*b)).collect(),
        ))
    }
}

// ---- Database B -----------------------------------------------------------

pub struct SharedDb {
    conn: Connection,
    profile: DeviceProfile,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Record)]
pub struct SharedCounts {
    /// Without parts of files.
    pub queued_messages: u32,
    /// Messages carried for other people, without parts of files.
    pub relaying: u32,
    pub queued_intel: u32,
    pub quarantine_pending: u32,
    pub community_docs: u32,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum LkqKind {
    /// User Plane: always allowed.
    UserMessage,
    /// Intelligence Plane: paused in Conservation mode.
    IntelDoc,
    /// Intelligence Plane: paused in Conservation mode.
    EmbeddingSync,
}
text_enum!(LkqKind {
    UserMessage => "user_message",
    IntelDoc => "intel_doc",
    EmbeddingSync => "embedding_sync",
});

/// A queued message that could go to a connected peer.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct Candidate {
    pub id: i64,
    pub dest_id: PeerId,
    pub payload_bytes: u64,
    /// Part of a file.
    pub is_file: bool,
    /// False while the item waits for its next retry.
    pub due: bool,
}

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

fn usage(conn: &Connection, store: &str) -> Result<i64> {
    Ok(conn.query_row(
        "SELECT bytes FROM storage_usage WHERE store = ?1",
        [store],
        |r| r.get(0),
    )?)
}

/// The only way into `community_docs`, so an unverified document cannot be stored.
/// When space runs out, the oldest documents by unknown authors make room.
fn upsert_doc(tx: &Transaction, doc: &CommunityDoc, trusted: bool, cap_bytes: u64) -> Result<bool> {
    doc.verify()?;
    let id = doc.id();
    let (known_version, old_size, was_trusted) = tx
        .query_row(
            "SELECT version, size_bytes, trusted FROM community_docs WHERE id = ?1",
            [id],
            |r| Ok((Some(r.get::<_, u32>(0)?), r.get(1)?, r.get(2)?)),
        )
        .optional()?
        .unwrap_or((None, 0i64, false));
    if known_version.is_some_and(|known| known >= doc.version) {
        return Ok(false);
    }

    let size = (doc.title.len() + doc.body.len() + 512) as i64;
    let share = if trusted {
        TRUSTED_AUTHOR_SHARE
    } else {
        UNKNOWN_AUTHOR_SHARE
    };
    let by_author: i64 = tx.query_row(
        "SELECT COALESCE(SUM(size_bytes), 0) FROM community_docs WHERE author_id = ?1",
        [doc.author_id],
        |r| r.get(0),
    )?;
    if by_author - old_size + size > (cap_bytes / share) as i64 {
        return Err(DbError::AuthorOverAllowance(cap_bytes / share));
    }

    let mut to_free = usage(tx, "community_docs")? - old_size + size - cap_bytes as i64;
    if !trusted {
        let old_unknown = if was_trusted { 0 } else { old_size };
        let pool = (cap_bytes / UNKNOWN_POOL_SHARE) as i64;
        to_free = to_free.max(usage(tx, "community_unknown")? - old_unknown + size - pool);
    }
    if to_free > 0 {
        let mut victims: Vec<Hash> = Vec::new();
        let mut oldest = tx.prepare(
            "SELECT id, size_bytes FROM community_docs WHERE trusted = 0 AND id <> ?1 ORDER BY rowid",
        )?;
        let mut rows = oldest.query([id])?;
        while to_free > 0
            && let Some(row) = rows.next()?
        {
            victims.push(row.get(0)?);
            to_free -= row.get::<_, i64>(1)?;
        }
        if to_free > 0 {
            return Err(DbError::CapExceeded {
                store: "community_docs",
                cap_bytes,
            });
        }
        let mut delete = tx.prepare("DELETE FROM community_docs WHERE id = ?1")?;
        for victim in victims {
            delete.execute([victim])?;
        }
    }

    tx.execute(
        "INSERT INTO community_docs
             (id, author_id, doc_key, version, updated_at, title, body, signature, trusted)
         VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8, ?9)
         ON CONFLICT (id) DO UPDATE SET
             version = excluded.version, updated_at = excluded.updated_at, title = excluded.title,
             body = excluded.body, signature = excluded.signature, trusted = excluded.trusted",
        params![
            id,
            doc.author_id,
            doc.key,
            doc.version,
            doc.updated_at,
            doc.title,
            doc.body,
            doc.signature,
            trusted
        ],
    )?;
    // Embeddings of the previous text no longer match.
    tx.execute("DELETE FROM shared_embeddings WHERE doc_id = ?1", [id])?;
    Ok(true)
}

// Each cap is checked inside the INSERT itself, so two writers cannot both slip under it.
// Triggers keep `storage_usage` in step with the rows, whatever changes them.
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

    /// User Plane. Takes only sealed messages, because `shared.db` is not encrypted.
    pub fn enqueue_message(
        &self,
        dest_id: &PeerId,
        envelope: &Envelope,
        priority: u8,
        now: i64,
        ttl_ms: u32,
    ) -> Result<i64> {
        let kind = LkqKind::UserMessage;
        self.enqueue(
            kind,
            Some(dest_id),
            priority,
            envelope.as_bytes(),
            now,
            ttl_ms,
            false,
        )
    }

    /// Space for other people's messages: half the outbox, so ours always fit.
    pub fn relay_pool_bytes(&self) -> u64 {
        self.profile.limits().max_lkq_bytes / 2
    }

    /// Files wait while the device saves power; messages do not.
    pub fn limits(&self) -> crate::device::DeviceLimits {
        self.profile.limits()
    }

    pub fn files_paused(&self) -> bool {
        self.profile.power_mode == PowerMode::Conservation
    }

    fn own_file_bytes(&self) -> Result<i64> {
        Ok(self.conn.query_row(
            "SELECT COALESCE(SUM(size_bytes), 0) FROM lkq_outbox INDEXED BY lkq_outbox_order
             WHERE kind = 'user_message' AND relayed = 0 AND priority <= ?1",
            [FILE_PRIORITY],
            |r| r.get(0),
        )?)
    }

    /// User Plane. Queues all parts of a file, or none. Returns their IDs, in order.
    /// At [`FILE_PRIORITY`] they may fill half of the outbox at most, so that messages still fit.
    pub fn enqueue_file(
        &self,
        dest_id: &PeerId,
        parts: &[Envelope],
        priority: u8,
        now: i64,
        ttl_ms: u32,
    ) -> Result<Vec<i64>> {
        let kind = LkqKind::UserMessage;
        let cap_bytes = self.profile.limits().max_lkq_bytes / 2;
        let tx = Transaction::new_unchecked(&self.conn, TransactionBehavior::Immediate)?;
        self.prune_lkq(now)?;
        let used = self.own_file_bytes()?;
        let new: usize = parts.iter().map(|p| p.as_bytes().len() + 256).sum();
        if priority <= FILE_PRIORITY && used as u64 + new as u64 > cap_bytes {
            return Err(DbError::CapExceeded {
                store: "lkq_outbox",
                cap_bytes,
            });
        }
        let mut ids = Vec::with_capacity(parts.len());
        for part in parts {
            let payload = part.as_bytes();
            ids.push(self.insert_item(
                &tx,
                kind,
                Some(dest_id),
                priority,
                payload,
                now,
                ttl_ms,
                false,
            )?);
        }
        tx.commit()?;
        Ok(ids)
    }

    /// User Plane. Takes a message for somebody else. When the pool is full, items of the same or
    /// lower priority make room, oldest first, so a flood cannot block relaying for good and files
    /// never push out messages. Known items are not stored twice.
    pub fn enqueue_relayed(
        &self,
        dest_id: &PeerId,
        envelope: &Envelope,
        priority: u8,
        now: i64,
        ttl_ms: u32,
    ) -> Result<()> {
        let payload = envelope.as_bytes();
        let known: bool = self.conn.query_row(
            "SELECT EXISTS (SELECT 1 FROM lkq_outbox
                 WHERE dest_id = ?1 AND substr(payload, 1, 32) = substr(?2, 1, 32) AND payload = ?2)",
            params![dest_id, payload],
            |r| r.get(0),
        )?;
        if known {
            return Ok(());
        }
        let used: i64 = self.conn.query_row(
            "SELECT COALESCE(SUM(size_bytes), 0) FROM lkq_outbox INDEXED BY lkq_outbox_relayed
             WHERE relayed = 1",
            [],
            |r| r.get(0),
        )?;
        let mut to_free = used + payload.len() as i64 + 256 - self.relay_pool_bytes() as i64;
        while to_free > 0 {
            let oldest: Option<i64> = self
                .conn
                .query_row(
                    "DELETE FROM lkq_outbox WHERE id =
                         (SELECT id FROM lkq_outbox WHERE relayed = 1 AND priority <= ?1
                          ORDER BY priority, id LIMIT 1)
                     RETURNING size_bytes",
                    [priority],
                    |r| r.get(0),
                )
                .optional()?;
            let Some(freed) = oldest else {
                return Err(DbError::CapExceeded {
                    store: "lkq_outbox",
                    cap_bytes: self.relay_pool_bytes(),
                });
            };
            to_free -= freed;
        }
        let kind = LkqKind::UserMessage;
        self.enqueue(kind, Some(dest_id), priority, payload, now, ttl_ms, true)?;
        Ok(())
    }

    /// Queued messages that could go to `peer`, those addressed to it first. Items for others are
    /// listed only when due; the caller decides which are worth handing over.
    // shortcut: walks the whole queue, filter by reachable destinations if it holds many thousands
    pub fn candidates(&self, peer: &PeerId, max_bytes: u64, now: i64) -> Result<Vec<Candidate>> {
        Ok(self
            .conn
            .prepare(
                // The index holds every column used here, so no payload is read.
                "SELECT id, dest_id, size_bytes - 256, next_attempt_at <= ?2, priority
                 FROM lkq_outbox INDEXED BY lkq_outbox_order
                 WHERE kind = 'user_message' AND expires_at > ?2 AND size_bytes - 256 <= ?3
                     AND (next_attempt_at <= ?2 OR dest_id = ?1)
                 ORDER BY dest_id = ?1 DESC, priority DESC, id",
            )?
            .query_map(params![peer, now, max_bytes as i64], |r| {
                Ok(Candidate {
                    id: r.get(0)?,
                    dest_id: r.get(1)?,
                    payload_bytes: r.get::<_, i64>(2)? as u64,
                    due: r.get(3)?,
                    is_file: r.get::<_, u8>(4)? <= FILE_PRIORITY,
                })
            })?
            .collect::<rusqlite::Result<_>>()?)
    }

    pub fn lkq_item(&self, id: i64) -> Result<Option<LkqItem>> {
        Ok(self
            .conn
            .query_row(
                "SELECT id, kind, dest_id, priority, payload, created_at, expires_at, retry_count
                 FROM lkq_outbox WHERE id = ?1",
                [id],
                lkq_item,
            )
            .optional()?)
    }

    /// Intelligence Plane. User messages are refused; see [`Self::enqueue_message`].
    pub fn enqueue_lkq(
        &self,
        kind: LkqKind,
        dest_id: Option<&PeerId>,
        priority: u8,
        payload: &[u8],
        now: i64,
        ttl_ms: u32,
    ) -> Result<i64> {
        if kind == LkqKind::UserMessage {
            return Err(DbError::UnsealedMessage);
        }
        require_intelligence(&self.profile)?;
        self.enqueue(kind, dest_id, priority, payload, now, ttl_ms, false)
    }

    /// Drops expired items, then queues this one if it fits. A user message may evict
    /// Intelligence Plane items, lowest priority first, and then other people's messages.
    #[allow(clippy::too_many_arguments)]
    fn enqueue(
        &self,
        kind: LkqKind,
        dest_id: Option<&PeerId>,
        priority: u8,
        payload: &[u8],
        now: i64,
        ttl_ms: u32,
        relayed: bool,
    ) -> Result<i64> {
        // Any early return rolls back, so a message that cannot fit evicts nothing.
        let tx = Transaction::new_unchecked(&self.conn, TransactionBehavior::Immediate)?;
        self.prune_lkq(now)?;
        let id = self.insert_item(&tx, kind, dest_id, priority, payload, now, ttl_ms, relayed)?;
        tx.commit()?;
        Ok(id)
    }

    #[allow(clippy::too_many_arguments)]
    fn insert_item(
        &self,
        tx: &Transaction,
        kind: LkqKind,
        dest_id: Option<&PeerId>,
        priority: u8,
        payload: &[u8],
        now: i64,
        ttl_ms: u32,
        relayed: bool,
    ) -> Result<i64> {
        let mut cap_bytes = self.profile.limits().max_lkq_bytes;
        if kind == LkqKind::UserMessage && priority > FILE_PRIORITY && self.files_paused() {
            // Files queued before the cap was halved cannot leave now. Messages must still fit.
            cap_bytes += self.own_file_bytes()? as u64;
        }
        let insert = || {
            tx.execute(
                "INSERT INTO lkq_outbox
                     (kind, dest_id, priority, payload, created_at, expires_at, relayed)
                 SELECT ?1, ?2, ?3, ?4, ?5, ?5 + ?6, ?8
                 WHERE (SELECT bytes FROM storage_usage WHERE store = 'lkq_outbox') + length(?4) + 256 <= ?7",
                params![kind, dest_id, priority, payload, now, ttl_ms, cap_bytes as i64, relayed],
            )
        };
        let mut inserted = insert()?;
        if inserted == 0 && kind == LkqKind::UserMessage {
            let used = usage(tx, "lkq_outbox")?;
            let mut to_free = used + payload.len() as i64 + 256 - cap_bytes as i64;
            let mut victims = Vec::new();
            let mut lowest = tx.prepare(
                "SELECT id, size_bytes FROM lkq_outbox
                 WHERE kind <> 'user_message' OR (relayed = 1 AND priority <= ?1)
                 ORDER BY relayed, priority, id DESC",
            )?;
            let mut rows = lowest.query([priority])?;
            while to_free > 0
                && let Some(row) = rows.next()?
            {
                victims.push(row.get::<_, i64>(0)?);
                to_free -= row.get::<_, i64>(1)?;
            }
            // Not enough even without them: evict nothing and report the cap below.
            if to_free <= 0 {
                let mut delete = tx.prepare("DELETE FROM lkq_outbox WHERE id = ?1")?;
                for id in victims {
                    delete.execute([id])?;
                }
                inserted = insert()?;
            }
        }
        if inserted == 0 {
            return Err(DbError::CapExceeded {
                store: "lkq_outbox",
                cap_bytes,
            });
        }
        Ok(tx.last_insert_rowid())
    }

    /// False once the item was acknowledged or has expired.
    pub fn is_queued(&self, id: i64, now: i64) -> Result<bool> {
        Ok(self.conn.query_row(
            "SELECT EXISTS (SELECT 1 FROM lkq_outbox WHERE id = ?1 AND expires_at > ?2)",
            [id, now],
            |r| r.get(0),
        )?)
    }

    pub fn counts(&self, now: i64) -> Result<SharedCounts> {
        Ok(self.conn.query_row(
            "SELECT
                 (SELECT COUNT(*) FROM lkq_outbox INDEXED BY lkq_outbox_order
                      WHERE kind = 'user_message' AND relayed = 0 AND expires_at > ?1 AND priority > ?2),
                 (SELECT COUNT(*) FROM lkq_outbox INDEXED BY lkq_outbox_order
                      WHERE relayed = 1 AND expires_at > ?1 AND priority > ?2),
                 (SELECT COUNT(*) FROM lkq_outbox INDEXED BY lkq_outbox_order
                      WHERE kind <> 'user_message' AND expires_at > ?1),
                 (SELECT COUNT(*) FROM quarantine_inbox WHERE status = 'pending'),
                 (SELECT COUNT(*) FROM community_docs)",
            params![now, FILE_PRIORITY],
            |r| {
                Ok(SharedCounts {
                    queued_messages: r.get(0)?,
                    relaying: r.get(1)?,
                    queued_intel: r.get(2)?,
                    quarantine_pending: r.get(3)?,
                    community_docs: r.get(4)?,
                })
            },
        )?)
    }

    /// Highest-priority item that is unexpired and due, oldest first within a priority.
    /// Follow up with `ack_lkq` or `retry_lkq`, or the same item comes back.
    /// Conservation mode returns user messages only.
    pub fn next_lkq(&self, now: i64) -> Result<Option<LkqItem>> {
        Ok(self
            .conn
            .query_row(
                "SELECT id, kind, dest_id, priority, payload, created_at, expires_at, retry_count
                 FROM lkq_outbox
                 WHERE expires_at > ?1 AND next_attempt_at <= ?1 AND (kind = 'user_message' OR NOT ?2)
                 ORDER BY priority DESC, id LIMIT 1",
                params![now, self.profile.intelligence_paused()],
                lkq_item,
            )
            .optional()?)
    }

    /// Deletes expired items and returns how many. Enqueueing also does this.
    pub fn prune_lkq(&self, now: i64) -> Result<usize> {
        Ok(self
            .conn
            .execute("DELETE FROM lkq_outbox WHERE expires_at <= ?1", [now])?)
    }

    /// Delivered: removes the item. False if it was already gone.
    pub fn ack_lkq(&self, id: i64) -> Result<bool> {
        Ok(self
            .conn
            .execute("DELETE FROM lkq_outbox WHERE id = ?1", [id])?
            > 0)
    }

    /// Like [`Self::ack_lkq`] for many, in one write.
    pub fn ack_lkq_all(&self, ids: &[i64]) -> Result<()> {
        let tx = Transaction::new_unchecked(&self.conn, TransactionBehavior::Immediate)?;
        for &id in ids {
            self.ack_lkq(id)?;
        }
        Ok(tx.commit()?)
    }

    /// Not delivered: tries again after 5 s, 10 s, 20 s and so on, up to about 85 minutes.
    /// The item's TTL ends the retries. False if it was already gone.
    pub fn retry_lkq(&self, id: i64, now: i64) -> Result<bool> {
        Ok(self.conn.execute(
            "UPDATE lkq_outbox SET next_attempt_at = ?2 + (5000 << MIN(retry_count, 10)),
                 retry_count = retry_count + 1
             WHERE id = ?1",
            params![id, now],
        )? > 0)
    }

    /// Stores unverified remote input as `pending`. It has its own `max_lkq_bytes` budget,
    /// so a flooding peer cannot fill the disk or starve the outbox. When full, entries that
    /// were already reviewed are dropped to make room.
    pub fn quarantine(
        &self,
        sender_id: &PeerId,
        signature: &Signature,
        payload: &[u8],
        received_at: i64,
    ) -> Result<i64> {
        let cap_bytes = self.profile.limits().max_lkq_bytes;
        let tx = Transaction::new_unchecked(&self.conn, TransactionBehavior::Immediate)?;
        let insert = || {
            tx.execute(
                "INSERT INTO quarantine_inbox (sender_id, signature, payload, received_at)
                 SELECT ?1, ?2, ?3, ?4
                 WHERE (SELECT bytes FROM storage_usage WHERE store = 'quarantine_inbox') + length(?3) + 256 <= ?5",
                params![sender_id, signature, payload, received_at, cap_bytes as i64],
            )
        };
        let mut inserted = insert()?;
        if inserted == 0 {
            tx.execute("DELETE FROM quarantine_inbox WHERE status <> 'pending'", [])?;
            inserted = insert()?;
        }
        if inserted == 0 {
            return Err(DbError::CapExceeded {
                store: "quarantine_inbox",
                cap_bytes,
            });
        }
        let id = tx.last_insert_rowid();
        tx.commit()?;
        Ok(id)
    }

    /// Entries waiting for review and their claimed senders, oldest first.
    pub fn pending_quarantine(&self, limit: u32) -> Result<Vec<(i64, PeerId)>> {
        Ok(self
            .conn
            .prepare(
                "SELECT id, sender_id FROM quarantine_inbox WHERE status = 'pending' ORDER BY id LIMIT ?1",
            )?
            .query_map([limit], |r| Ok((r.get(0)?, r.get(1)?)))?
            .collect::<rusqlite::Result<_>>()?)
    }

    /// Intelligence Plane. Checks the signature, then stores the document and marks the entry
    /// verified in one transaction. False if this or a newer version is already stored.
    /// `trusted` says whether the sender is a trusted peer. On any error the entry stays pending.
    pub fn approve_quarantine(&self, id: i64, trusted: bool) -> Result<bool> {
        require_intelligence(&self.profile)?;
        let tx = Transaction::new_unchecked(&self.conn, TransactionBehavior::Immediate)?;
        let entry = self
            .quarantined(id)?
            .filter(|e| e.status == "pending")
            .ok_or(DbError::NotPending(id))?;
        let doc = CommunityDoc::decode(entry.sender_id, entry.signature, &entry.payload)
            .ok_or(DbError::MalformedDoc)?;
        let stored = upsert_doc(
            &tx,
            &doc,
            trusted,
            self.profile.limits().max_community_bytes,
        )?;
        tx.execute(
            "UPDATE quarantine_inbox SET status = 'verified' WHERE id = ?1",
            [id],
        )?;
        tx.commit()?;
        Ok(stored)
    }

    pub fn reject_quarantine(&self, id: i64) -> Result<()> {
        let changed = self.conn.execute(
            "UPDATE quarantine_inbox SET status = 'rejected' WHERE id = ?1 AND status = 'pending'",
            [id],
        )?;
        if changed == 0 {
            Err(DbError::NotPending(id))
        } else {
            Ok(())
        }
    }

    /// False if it was already gone.
    pub fn delete_quarantine(&self, id: i64) -> Result<bool> {
        Ok(self
            .conn
            .execute("DELETE FROM quarantine_inbox WHERE id = ?1", [id])?
            > 0)
    }

    /// Intelligence Plane. Refuses a bad signature. False if this or a newer version is stored.
    /// Pass `trusted` for this device's own documents and those of trusted peers.
    pub fn put_community_doc(&self, doc: &CommunityDoc, trusted: bool) -> Result<bool> {
        require_intelligence(&self.profile)?;
        let tx = Transaction::new_unchecked(&self.conn, TransactionBehavior::Immediate)?;
        let stored = upsert_doc(&tx, doc, trusted, self.profile.limits().max_community_bytes)?;
        tx.commit()?;
        Ok(stored)
    }

    /// Call when the user trusts or stops trusting a peer, so what is already stored moves to
    /// the right allowance.
    pub fn set_author_trusted(&self, author: &PeerId, trusted: bool) -> Result<()> {
        let tx = Transaction::new_unchecked(&self.conn, TransactionBehavior::Immediate)?;
        tx.execute(
            "UPDATE community_docs SET trusted = ?2 WHERE author_id = ?1",
            params![author, trusted],
        )?;
        tx.execute(
            "UPDATE gateway_beacons SET trusted = ?2 WHERE gateway_id = ?1",
            params![author, trusted],
        )?;
        tx.commit()?;
        Ok(())
    }

    pub fn community_doc(&self, id: &Hash) -> Result<Option<CommunityDoc>> {
        Ok(self
            .conn
            .query_row(
                "SELECT author_id, doc_key, version, updated_at, title, body, signature
                 FROM community_docs WHERE id = ?1",
                [id],
                |r| {
                    Ok(CommunityDoc {
                        author_id: r.get(0)?,
                        key: r.get(1)?,
                        version: r.get(2)?,
                        updated_at: r.get(3)?,
                        title: r.get(4)?,
                        body: r.get(5)?,
                        signature: r.get(6)?,
                    })
                },
            )
            .optional()?)
    }

    /// Refuses a bad signature or expiry, and drops expired beacons.
    /// False if a fresher or closer copy is already stored. Unknown gateways share half the
    /// slots; when those run out, the one heard from longest ago is replaced.
    pub fn put_beacon(&self, b: &GatewayBeacon, trusted: bool, now: i64) -> Result<bool> {
        if b.expires_at <= now || b.expires_at > now.saturating_add(MAX_BEACON_LIFETIME_MS) {
            return Err(DbError::BadBeaconExpiry);
        }
        b.verify()?;
        let slots = self.profile.limits().max_gateway_beacons;
        let tx = Transaction::new_unchecked(&self.conn, TransactionBehavior::Immediate)?;
        tx.execute("DELETE FROM gateway_beacons WHERE expires_at <= ?1", [now])?;
        let (all, unknown): (u32, u32) = tx.query_row(
            "SELECT COUNT(*), COUNT(*) FILTER (WHERE trusted = 0)
             FROM gateway_beacons WHERE gateway_id <> ?1",
            [b.gateway_id],
            |r| Ok((r.get(0)?, r.get(1)?)),
        )?;
        let over_total = (all + 1).saturating_sub(slots);
        let over_pool = if trusted {
            0
        } else {
            (unknown + 1).saturating_sub(slots / 2)
        };
        let excess = over_total.max(over_pool);
        if excess > unknown {
            return Err(DbError::GatewaysFull);
        }
        tx.execute(
            "DELETE FROM gateway_beacons WHERE gateway_id IN (
                 SELECT gateway_id FROM gateway_beacons WHERE trusted = 0 AND gateway_id <> ?1
                 ORDER BY last_seen_at LIMIT ?2)",
            params![b.gateway_id, excess],
        )?;
        let stored = tx.execute(
            "INSERT INTO gateway_beacons
                 (gateway_id, signature, hops, last_seen_at, expires_at, trusted)
             VALUES (?1, ?2, ?3, ?4, ?5, ?6)
             ON CONFLICT (gateway_id) DO UPDATE SET
                 signature = excluded.signature, hops = excluded.hops, trusted = excluded.trusted,
                 last_seen_at = excluded.last_seen_at, expires_at = excluded.expires_at
             WHERE excluded.expires_at > expires_at
                OR (excluded.expires_at = expires_at AND excluded.hops < hops)",
            params![
                b.gateway_id,
                b.signature,
                b.hops,
                b.last_seen_at,
                b.expires_at,
                trusted
            ],
        )? > 0;
        tx.commit()?;
        Ok(stored)
    }

    /// The gateway itself said that it stopped.
    pub fn remove_beacon(&self, gateway: &PeerId) -> Result<bool> {
        Ok(self.conn.execute(
            "DELETE FROM gateway_beacons WHERE gateway_id = ?1",
            [gateway],
        )? > 0)
    }

    /// Live gateways: trusted ones first, since hop counts can be faked, then the nearest.
    pub fn gateways(&self, now: i64) -> Result<Vec<GatewayBeacon>> {
        Ok(self
            .conn
            .prepare(
                "SELECT gateway_id, signature, hops, last_seen_at, expires_at
                 FROM gateway_beacons WHERE expires_at > ?1
                 ORDER BY trusted DESC, hops, last_seen_at DESC",
            )?
            .query_map([now], |r| {
                Ok(GatewayBeacon {
                    gateway_id: r.get(0)?,
                    signature: r.get(1)?,
                    hops: r.get(2)?,
                    last_seen_at: r.get(3)?,
                    expires_at: r.get(4)?,
                })
            })?
            .collect::<rusqlite::Result<_>>()?)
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

    /// Stores all rows or none.
    pub fn insert_shards(&self, shards: &[ShardManifest]) -> Result<()> {
        let tx = Transaction::new_unchecked(&self.conn, TransactionBehavior::Immediate)?;
        for shard in shards {
            self.insert_shard(shard)?;
        }
        tx.commit()?;
        Ok(())
    }

    /// Manifest rows of one object, by shard index.
    pub fn shards(&self, object_id: &Hash) -> Result<Vec<ShardManifest>> {
        Ok(self
            .conn
            .prepare(
                "SELECT object_id, shard_index, object_bytes, shard_bytes, shard_hash, holder_id
                 FROM shard_manifests WHERE object_id = ?1 ORDER BY shard_index",
            )?
            .query_map([object_id], |r| {
                Ok(ShardManifest {
                    object_id: r.get(0)?,
                    shard_index: r.get(1)?,
                    object_bytes: r.get(2)?,
                    shard_bytes: r.get(3)?,
                    shard_hash: r.get(4)?,
                    holder_id: r.get(5)?,
                })
            })?
            .collect::<rusqlite::Result<_>>()?)
    }

    pub fn insert_shard(&self, s: &ShardManifest) -> Result<()> {
        let cap_bytes = self.profile.limits().max_shard_bytes;
        let inserted = self.conn.execute(
            "INSERT INTO shard_manifests
                 (object_id, shard_index, object_bytes, shard_bytes, shard_hash, holder_id)
             SELECT ?1, ?2, ?3, ?4, ?5, ?6
             WHERE ?6 IS NOT NULL OR
                 (SELECT bytes FROM storage_usage WHERE store = 'shard_manifests')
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
    fn phase_1_databases_upgrade_without_losing_rows() {
        let path = temp_db("upgrade");
        let old = open(
            &path,
            &profile(PowerMode::Balanced),
            &SHARED_MIGRATIONS[..1],
        )
        .unwrap();
        old.execute(
            "INSERT INTO lkq_outbox (kind, priority, payload, created_at, expires_at)
             VALUES ('background', 1, x'01', 0, 10)",
            [],
        )
        .unwrap();
        drop(old);
        let db = SharedDb::open(&path, profile(PowerMode::Balanced)).unwrap();
        let item = db.next_lkq(0).unwrap().unwrap();
        assert_eq!((item.kind, item.payload), (LkqKind::IntelDoc, vec![1]));
        assert_eq!(
            usage(&db, "lkq_outbox"),
            257,
            "counter must start from existing rows"
        );
    }

    fn usage(db: &SharedDb, store: &str) -> i64 {
        super::usage(&db.conn, store).unwrap()
    }

    #[test]
    fn counters_always_equal_the_real_sums() {
        let db = SharedDb::open(temp_db("counters"), profile(PowerMode::Balanced)).unwrap();
        let check = |step: &str| {
            for (store, sum) in [
                (
                    "community_docs",
                    "SELECT COALESCE(SUM(size_bytes), 0) FROM community_docs",
                ),
                (
                    "community_unknown",
                    "SELECT COALESCE(SUM(size_bytes), 0) FROM community_docs WHERE trusted = 0",
                ),
                (
                    "lkq_outbox",
                    "SELECT COALESCE(SUM(size_bytes), 0) FROM lkq_outbox",
                ),
                (
                    "quarantine_inbox",
                    "SELECT COALESCE(SUM(size_bytes), 0) FROM quarantine_inbox",
                ),
                (
                    "shard_manifests",
                    "SELECT COALESCE(SUM(shard_bytes), 0) FROM shard_manifests WHERE holder_id IS NULL",
                ),
            ] {
                let real: i64 = db.conn.query_row(sum, [], |r| r.get(0)).unwrap();
                assert_eq!(usage(&db, store), real, "{store} after {step}");
            }
        };
        let item = db
            .enqueue_lkq(LkqKind::IntelDoc, None, 1, &[0; 500], 0, 10)
            .unwrap();
        db.enqueue_lkq(LkqKind::EmbeddingSync, None, 1, &[0; 70], 0, 99)
            .unwrap();
        let held = db.quarantine(&[1; 32], &[0; 64], &[0; 900], 0).unwrap();
        for (shard_index, holder_id) in [(0, None), (1, None), (2, Some([1; 32]))] {
            db.insert_shard(&ShardManifest {
                object_id: [1; 32],
                shard_index,
                object_bytes: 4_000,
                shard_bytes: 1_000,
                shard_hash: [0; 32],
                holder_id,
            })
            .unwrap();
        }
        assert_eq!(usage(&db, "shard_manifests"), 2_000);
        let author = crate::crypto::Identity::generate().unwrap();
        // Multi-byte text: sizes must be bytes, not characters.
        let doc = |key, version, body: &str| {
            CommunityDoc::sign(&author, [key; 16], version, 0, "é".into(), body.into())
        };
        db.put_community_doc(&doc(1, 1, "नमस्ते"), false).unwrap();
        db.put_community_doc(&doc(2, 1, "b"), true).unwrap();
        assert_eq!(usage(&db, "community_unknown"), 512 + 2 + 18);
        check("inserts");
        db.put_community_doc(&doc(1, 2, "longer text"), false)
            .unwrap();
        check("doc update");
        db.set_author_trusted(&author.peer_id(), true).unwrap();
        assert_eq!(usage(&db, "community_unknown"), 0);
        check("trust change");
        db.conn
            .execute_batch(
                "UPDATE lkq_outbox SET payload = x'00';
                 UPDATE quarantine_inbox SET payload = x'0000';
                 UPDATE shard_manifests SET holder_id = zeroblob(32) WHERE shard_index = 0;
                 UPDATE shard_manifests SET holder_id = NULL, shard_bytes = 1500 WHERE shard_index = 2;",
            )
            .unwrap();
        check("updates");
        db.retry_lkq(item, 0).unwrap();
        db.reject_quarantine(held).unwrap();
        check("status changes");
        // A rolled-back write must roll its counter change back too.
        let tx = db.conn.unchecked_transaction().unwrap();
        tx.execute("DELETE FROM lkq_outbox", []).unwrap();
        assert_eq!(usage(&db, "lkq_outbox"), 0);
        drop(tx);
        check("rollback");
        assert_eq!(db.prune_lkq(10).unwrap(), 1);
        db.delete_quarantine(held).unwrap();
        db.conn.execute("DELETE FROM shard_manifests", []).unwrap();
        db.conn.execute("DELETE FROM community_docs", []).unwrap();
        check("deletes");
        assert_eq!(usage(&db, "lkq_outbox"), 257);
    }

    #[test]
    fn private_text_is_unreadable_on_disk_and_bound_to_its_row() {
        let path = temp_db("sealed");
        let key = [7; 32];
        let db = PrivateDb::open(&path, profile(PowerMode::Balanced), &key).unwrap();
        let secret = "SECRET-MARKER";
        let peer = Peer {
            id: [1; 32],
            x25519_public: [2; 32],
            display_name: secret.into(),
            trusted: false,
            last_seen_at: None,
        };
        let message = |n: u8| Message {
            id: [n; 16],
            conversation_id: [1; 16],
            sender_id: Some(peer.id),
            body: format!("{secret} {n}"),
            sent_at: 0,
            delivery: Delivery::Delivered,
        };
        let vector = [1234.5, -0.25];
        db.put_peer(&peer).unwrap();
        db.insert_conversation(&[1; 16], None, secret, 0).unwrap();
        db.insert_message(&message(1)).unwrap();
        db.insert_message(&message(2)).unwrap();
        db.put_embedding(&[1; 16], "m", &vector).unwrap();

        // Both the WAL and, after a checkpoint, the main file.
        let on_disk = |needle: &[u8]| {
            ["", "-wal"].iter().any(|suffix| {
                let bytes = std::fs::read(format!("{}{suffix}", path.display())).unwrap();
                bytes.windows(needle.len()).any(|w| w == needle)
            })
        };
        assert!(
            on_disk(&peer.id),
            "search must be able to find stored bytes"
        );
        assert!(!on_disk(secret.as_bytes()) && !on_disk(&vector_bytes(&vector)));
        db.conn
            .query_row("PRAGMA wal_checkpoint(TRUNCATE)", [], |_| Ok(()))
            .unwrap();
        assert!(!on_disk(secret.as_bytes()) && !on_disk(&vector_bytes(&vector)));

        assert_eq!(db.peer(&peer.id).unwrap(), Some(peer.clone()));
        assert_eq!(
            db.conversation_title(&[1; 16]).unwrap().as_deref(),
            Some(secret)
        );
        assert_eq!(db.message(&[2; 16]).unwrap(), Some(message(2)));
        assert_eq!(
            db.embedding(&[1; 16], "m").unwrap().as_deref(),
            Some(&vector[..])
        );

        // Copying a sealed body into another row is detected.
        db.conn
            .execute(
                "UPDATE messages SET body = (SELECT body FROM messages WHERE id = ?1) WHERE id = ?2",
                [[1u8; 16], [2u8; 16]],
            )
            .unwrap();
        assert!(matches!(
            db.message(&[2; 16]),
            Err(DbError::Crypto(CryptoError::Decrypt))
        ));

        drop(db);
        let wrong = PrivateDb::open(&path, profile(PowerMode::Balanced), &[8; 32]);
        assert!(matches!(wrong.err(), Some(DbError::WrongKey)));
        assert!(PrivateDb::open(&path, profile(PowerMode::Balanced), &key).is_ok());
    }

    #[test]
    fn plaintext_phase_1_private_db_is_refused_untouched() {
        let path = temp_db("plaintext");
        let old = open(
            &path,
            &profile(PowerMode::Balanced),
            &PRIVATE_MIGRATIONS[..1],
        )
        .unwrap();
        old.execute(
            "INSERT INTO conversations VALUES (zeroblob(16), NULL, 'old', 0)",
            [],
        )
        .unwrap();
        assert!(PrivateDb::open(&path, profile(PowerMode::Balanced), &[0; 32]).is_err());
        let title: String = old
            .query_row("SELECT title FROM conversations", [], |r| r.get(0))
            .unwrap();
        assert_eq!((title.as_str(), pragma(&old, "user_version")), ("old", 1));
    }

    #[test]
    fn newer_schema_is_refused() {
        let path = temp_db("newer");
        Connection::open(&path)
            .unwrap()
            .execute_batch("PRAGMA user_version=99")
            .unwrap();
        let err = PrivateDb::open(&path, profile(PowerMode::Balanced), &[0; 32])
            .err()
            .unwrap();
        assert!(matches!(err, DbError::SchemaTooNew { found: 99, .. }));
    }

    #[test]
    fn shared_embedding_is_stored_and_replaced() {
        let db = SharedDb::open(temp_db("embed"), profile(PowerMode::Balanced)).unwrap();
        let author = crate::crypto::Identity::generate().unwrap();
        let doc =
            |version| CommunityDoc::sign(&author, [1; 16], version, 0, "t".into(), "b".into());
        let id = doc(1).id();
        db.put_community_doc(&doc(1), false).unwrap();
        db.put_embedding(&id, "m", &[0.0]).unwrap();
        db.put_embedding(&id, "m", &[1.5, -2.0]).unwrap();
        let stored: Vec<u8> = db
            .conn
            .query_row("SELECT vector FROM shared_embeddings", [], |r| r.get(0))
            .unwrap();
        assert_eq!(stored, vector_bytes(&[1.5, -2.0]));

        // A new version of the text makes the old embedding stale.
        db.put_community_doc(&doc(2), false).unwrap();
        let left: i64 = db
            .conn
            .query_row("SELECT COUNT(*) FROM shared_embeddings", [], |r| r.get(0))
            .unwrap();
        assert_eq!(left, 0);
    }
}
