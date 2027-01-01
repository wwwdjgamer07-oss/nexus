//! What belongs to chats besides the messages: reactions, replies, stars, looks, and profiles.

use std::collections::{HashMap, HashSet};

use rusqlite::{OptionalExtension, params};

use super::{Id, Message, PrivateDb, Result};
use crate::crypto::{Hash, PeerId, sha256};

/// Outbox items live 7 days; one more for clocks that differ.
const TRAVEL_MS: i64 = 8 * 24 * 60 * 60 * 1_000;

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct ChatSettings {
    pub pinned: Option<Id>,
    pub wallpaper: u32,
    /// How long new messages stay. `None` = forever.
    pub keep_ms: Option<i64>,
}

/// Ours, then theirs.
pub type Reactions = (Option<String>, Option<String>);

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct Details {
    pub about: String,
    pub avatar: Option<Vec<u8>>,
}

/// What the user shares with friends, and what may arrive.
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Record)]
pub struct Privacy {
    pub read_receipts: bool,
    pub typing: bool,
    /// Online, and last seen.
    pub presence: bool,
    /// Photos and files also come over Bluetooth, not only over Wi-Fi. Voice notes and
    /// stickers are small and always come.
    pub media_always: bool,
}

/// Waits to be queued.
pub struct Signal {
    pub id: Id,
    pub conversation_id: Id,
    pub body: Vec<u8>,
}

fn reaction_row(message: &Id, mine: bool) -> Vec<u8> {
    [&message[..], &[mine.into()]].concat()
}

impl PrivateDb {
    /// An empty `emoji` takes it back. False if a newer change is known already.
    pub fn set_reaction(
        &self,
        chat: &Id,
        message: &Id,
        mine: bool,
        emoji: &str,
        at: i64,
    ) -> Result<bool> {
        let sealed = self.seal(
            "reactions.emoji",
            &reaction_row(message, mine),
            emoji.as_bytes(),
        )?;
        Ok(self.conn.execute(
            "INSERT INTO reactions VALUES (?1, ?2, ?3, ?4, ?5)
             ON CONFLICT DO UPDATE SET emoji = excluded.emoji, changed_at = excluded.changed_at
                 WHERE excluded.changed_at > changed_at",
            params![message, chat, mine, sealed, at],
        )? > 0)
    }

    /// When our reaction changed last.
    pub fn reacted_at(&self, chat: &Id, message: &Id) -> Result<Option<i64>> {
        Ok(self
            .conn
            .query_row(
                "SELECT changed_at FROM reactions
                 WHERE message_id = ?1 AND conversation_id = ?2 AND mine = 1",
                [message, chat],
                |r| r.get(0),
            )
            .optional()?)
    }

    pub fn reactions(&self, chat: &Id) -> Result<HashMap<Id, Reactions>> {
        let mut statement = self
            .conn
            .prepare("SELECT message_id, mine, emoji FROM reactions WHERE conversation_id = ?1")?;
        let mut rows = statement.query([chat])?;
        let mut found: HashMap<Id, Reactions> = HashMap::new();
        while let Some(r) = rows.next()? {
            let (id, mine, sealed): (Id, bool, Vec<u8>) = (r.get(0)?, r.get(1)?, r.get(2)?);
            let emoji = self.unseal_text("reactions.emoji", &reaction_row(&id, mine), &sealed)?;
            let both = found.entry(id).or_default();
            *(if mine { &mut both.0 } else { &mut both.1 }) = Some(emoji).filter(|e| !e.is_empty());
        }
        Ok(found)
    }

    pub fn set_reply(&self, chat: &Id, message: &Id, target: &Id) -> Result<()> {
        self.conn.execute(
            "INSERT OR IGNORE INTO replies VALUES (?1, ?2, ?3)",
            params![message, chat, target],
        )?;
        Ok(())
    }

    /// What each message answers.
    pub fn replies(&self, chat: &Id) -> Result<HashMap<Id, Id>> {
        Ok(self
            .conn
            .prepare("SELECT message_id, target_id FROM replies WHERE conversation_id = ?1")?
            .query_map([chat], |r| Ok((r.get(0)?, r.get(1)?)))?
            .collect::<rusqlite::Result<_>>()?)
    }

    pub fn set_starred(&self, message: &Id, on: bool) -> Result<()> {
        self.conn.execute(
            "UPDATE messages SET starred = ?2 WHERE id = ?1",
            params![message, on],
        )?;
        Ok(())
    }

    /// Newest first, from all chats.
    pub fn starred(&self) -> Result<Vec<(Message, Option<i64>)>> {
        self.select_messages("WHERE starred = 1 ORDER BY sent_at DESC, rowid DESC", [])
    }

    pub fn starred_ids(&self, chat: &Id) -> Result<HashSet<Id>> {
        Ok(self
            .conn
            .prepare("SELECT id FROM messages WHERE starred = 1 AND conversation_id = ?1")?
            .query_map([chat], |r| r.get(0))?
            .collect::<rusqlite::Result<_>>()?)
    }

    pub fn chat_settings(&self, chat: &Id) -> Result<ChatSettings> {
        Ok(self
            .conn
            .query_row(
                "SELECT pinned, wallpaper, keep_ms FROM conversations WHERE id = ?1",
                [chat],
                |r| {
                    Ok(ChatSettings {
                        pinned: r.get(0)?,
                        wallpaper: r.get(1)?,
                        keep_ms: r.get(2)?,
                    })
                },
            )
            .optional()?
            .unwrap_or_default())
    }

    /// Only a message of this chat can be pinned to it.
    pub fn pin(&self, chat: &Id, message: Option<&Id>) -> Result<()> {
        self.conn.execute(
            "UPDATE conversations SET pinned =
                 (SELECT id FROM messages WHERE id = ?2 AND conversation_id = ?1) WHERE id = ?1",
            params![chat, message],
        )?;
        Ok(())
    }

    pub fn set_wallpaper(&self, chat: &Id, wallpaper: u32) -> Result<()> {
        self.conn.execute(
            "UPDATE conversations SET wallpaper = ?2 WHERE id = ?1",
            params![chat, wallpaper],
        )?;
        Ok(())
    }

    /// Messages from before it was turned on stay.
    pub fn set_keep(&self, chat: &Id, keep_ms: Option<i64>, now: i64) -> Result<()> {
        self.conn.execute(
            "UPDATE conversations SET keep_ms = ?2,
                 keep_from = IIF(?2 IS NULL, NULL, COALESCE(keep_from, ?3)) WHERE id = ?1",
            params![chat, keep_ms, now],
        )?;
        Ok(())
    }

    /// Its time here starts now, however long it travelled.
    pub fn message_arrived(&self, id: &Id, now: i64) -> Result<()> {
        self.conn.execute(
            "UPDATE messages SET added_at = ?2 WHERE id = ?1",
            params![id, now],
        )?;
        Ok(())
    }

    /// Deletes messages whose time is over. Those that still travel wait until they arrive or expire.
    pub fn prune_messages(&self, now: i64) -> Result<()> {
        const OVER: &str = "FROM messages AS m WHERE EXISTS (
                SELECT 1 FROM conversations c WHERE c.id = m.conversation_id AND c.keep_ms IS NOT NULL
                    AND COALESCE(m.added_at, m.sent_at) >= c.keep_from
                    AND COALESCE(m.added_at, m.sent_at) + c.keep_ms <= ?1)
            AND (m.delivery NOT IN ('queued', 'sent') OR m.sent_at + ?2 <= ?1)";
        let limits = params![now, TRAVEL_MS];
        let over: bool =
            self.conn
                .query_row(&format!("SELECT EXISTS (SELECT 1 {OVER})"), limits, |r| {
                    r.get(0)
                })?;
        if over {
            self.atomic(|| {
                self.conn.execute(
                    &format!("INSERT OR IGNORE INTO gone_messages SELECT m.id, ?1 {OVER}"),
                    limits,
                )?;
                self.conn.execute(&format!("DELETE {OVER}"), limits)?;
                Ok::<_, super::DbError>(())
            })?;
        }
        Ok(())
    }

    /// It was here and disappeared.
    pub fn is_gone(&self, id: &Id) -> Result<bool> {
        Ok(self.conn.query_row(
            "SELECT EXISTS (SELECT 1 FROM gone_messages WHERE id = ?1)",
            [id],
            |r| r.get(0),
        )?)
    }

    /// Only a message that we sent in this chat.
    pub fn set_read(&self, chat: &Id, message: &Id) -> Result<()> {
        self.conn.execute(
            "UPDATE messages SET read = 1
             WHERE id = ?1 AND conversation_id = ?2 AND sender_id IS NULL",
            [message, chat],
        )?;
        Ok(())
    }

    /// Our messages that the friend read.
    pub fn read_ids(&self, chat: &Id) -> Result<HashSet<Id>> {
        Ok(self
            .conn
            .prepare("SELECT id FROM messages WHERE read = 1 AND conversation_id = ?1")?
            .query_map([chat], |r| r.get(0))?
            .collect::<rusqlite::Result<_>>()?)
    }

    pub fn privacy(&self) -> Result<Privacy> {
        Ok(self.conn.query_row(
            "SELECT read_receipts, typing, presence, media_always FROM privacy",
            [],
            |r| {
                Ok(Privacy {
                    read_receipts: r.get(0)?,
                    typing: r.get(1)?,
                    presence: r.get(2)?,
                    media_always: r.get(3)?,
                })
            },
        )?)
    }

    pub fn set_privacy(&self, p: &Privacy) -> Result<()> {
        self.conn.execute(
            "UPDATE privacy SET read_receipts = ?1, typing = ?2, presence = ?3, media_always = ?4",
            [p.read_receipts, p.typing, p.presence, p.media_always],
        )?;
        Ok(())
    }

    // ---- Signals

    pub fn insert_signal(&self, chat: &Id, body: &[u8], now: i64) -> Result<()> {
        let id = self.new_id()?;
        self.conn.execute(
            "INSERT INTO signals (id, conversation_id, body, created_at) VALUES (?1, ?2, ?3, ?4)",
            params![id, chat, self.seal("signals.body", &id, body)?, now],
        )?;
        Ok(())
    }

    /// Oldest first.
    pub fn unqueued_signals(&self) -> Result<Vec<Signal>> {
        let mut statement = self.conn.prepare(
            "SELECT id, conversation_id, body FROM signals WHERE outbox_id IS NULL ORDER BY number",
        )?;
        let mut rows = statement.query([])?;
        let mut found = Vec::new();
        while let Some(r) = rows.next()? {
            let (id, sealed): (Id, Vec<u8>) = (r.get(0)?, r.get(2)?);
            found.push(Signal {
                id,
                conversation_id: r.get(1)?,
                body: self.unseal("signals.body", &id, &sealed)?,
            });
        }
        Ok(found)
    }

    pub fn link_signal(&self, id: &Id, outbox_id: i64) -> Result<()> {
        self.conn.execute(
            "UPDATE signals SET outbox_id = ?2 WHERE id = ?1",
            params![id, outbox_id],
        )?;
        Ok(())
    }

    pub fn is_signal(&self, outbox_id: i64) -> Result<bool> {
        Ok(self.conn.query_row(
            "SELECT EXISTS (SELECT 1 FROM signals WHERE outbox_id = ?1)",
            [outbox_id],
            |r| r.get(0),
        )?)
    }

    /// It arrived.
    pub fn end_signal(&self, outbox_id: i64) -> Result<()> {
        self.conn
            .execute("DELETE FROM signals WHERE outbox_id = ?1", [outbox_id])?;
        Ok(())
    }

    pub fn queued_signals(&self) -> Result<u32> {
        Ok(self.conn.query_row(
            "SELECT COUNT(*) FROM signals WHERE outbox_id IS NOT NULL",
            [],
            |r| r.get(0),
        )?)
    }

    /// Forgets what no other phone can still carry.
    pub fn expire_travellers(&self, now: i64) -> Result<()> {
        let before = now.saturating_sub(TRAVEL_MS);
        self.conn
            .execute("DELETE FROM signals WHERE created_at <= ?1", [before])?;
        self.conn
            .execute("DELETE FROM gone_messages WHERE gone_at <= ?1", [before])?;
        Ok(())
    }

    // ---- Profiles

    fn details(
        &self,
        table: &str,
        row: &[u8],
        about: Option<Vec<u8>>,
        avatar: Option<Vec<u8>>,
    ) -> Result<Details> {
        Ok(Details {
            about: about.map_or(Ok(String::new()), |s| {
                self.unseal_text(&format!("{table}.about"), row, &s)
            })?,
            avatar: avatar
                .map(|s| self.unseal(&format!("{table}.avatar"), row, &s))
                .transpose()?,
        })
    }

    pub fn own_details(&self) -> Result<Details> {
        let found = self
            .conn
            .query_row("SELECT about, avatar FROM own_profile", [], |r| {
                Ok((r.get(0)?, r.get(1)?))
            })
            .optional()?;
        let (about, avatar) = found.unwrap_or_default();
        self.details("own_profile", b"", about, avatar)
    }

    pub fn set_own_details(&self, details: &Details) -> Result<()> {
        let avatar = details
            .avatar
            .as_ref()
            .map(|a| self.seal("own_profile.avatar", b"", a))
            .transpose()?;
        self.conn.execute(
            "INSERT INTO own_profile (id, name, about, avatar) VALUES (1, ?1, ?2, ?3)
             ON CONFLICT DO UPDATE SET about = excluded.about, avatar = excluded.avatar",
            params![
                self.seal("own_profile.name", b"", b"")?,
                self.seal("own_profile.about", b"", details.about.as_bytes())?,
                avatar
            ],
        )?;
        Ok(())
    }

    pub fn friend_details(&self, peer: &PeerId) -> Result<Details> {
        let found = self
            .conn
            .query_row(
                "SELECT about, avatar FROM friend_profiles WHERE peer_id = ?1",
                [peer],
                |r| Ok((r.get(0)?, r.get(1)?)),
            )
            .optional()?;
        let (about, avatar) = found.unwrap_or_default();
        self.details("friend_profiles", peer, about, avatar)
    }

    /// What they call themselves.
    pub fn friend_name(&self, peer: &PeerId) -> Result<Option<String>> {
        let sealed: Option<Option<Vec<u8>>> = self
            .conn
            .query_row(
                "SELECT name FROM friend_profiles WHERE peer_id = ?1",
                [peer],
                |r| r.get(0),
            )
            .optional()?;
        sealed
            .flatten()
            .map(|s| self.unseal_text("friend_profiles.name", peer, &s))
            .transpose()
    }

    /// A short text and the hash of the avatar, without loading it.
    pub fn friend_summary(&self, peer: &PeerId) -> Result<(String, Option<Hash>)> {
        let found: Option<(Option<Vec<u8>>, Option<Hash>)> = self
            .conn
            .query_row(
                "SELECT about, avatar_id FROM friend_profiles WHERE peer_id = ?1",
                [peer],
                |r| Ok((r.get(0)?, r.get(1)?)),
            )
            .optional()?;
        let (about, avatar) = found.unwrap_or_default();
        let about = self.details("friend_profiles", peer, about, None)?;
        Ok((about.about, avatar))
    }

    pub fn set_friend_name(&self, peer: &PeerId, name: &str) -> Result<()> {
        self.set_friend("name", peer, name.as_bytes())
    }

    pub fn set_friend_about(&self, peer: &PeerId, about: &str) -> Result<()> {
        self.set_friend("about", peer, about.as_bytes())
    }

    fn set_friend(&self, column: &'static str, peer: &PeerId, value: &[u8]) -> Result<()> {
        self.conn.execute(
            &format!(
                "INSERT INTO friend_profiles (peer_id, {column}) VALUES (?1, ?2)
                 ON CONFLICT DO UPDATE SET {column} = excluded.{column}"
            ),
            params![
                peer,
                self.seal(&format!("friend_profiles.{column}"), peer, value)?
            ],
        )?;
        Ok(())
    }

    pub fn last_seen(&self, peer: &PeerId) -> Result<Option<i64>> {
        let found: Option<Option<i64>> = self
            .conn
            .query_row(
                "SELECT last_seen FROM friend_profiles WHERE peer_id = ?1",
                [peer],
                |r| r.get(0),
            )
            .optional()?;
        Ok(found.flatten())
    }

    pub fn set_last_seen(&self, peer: &PeerId, at: i64) -> Result<()> {
        self.conn.execute(
            "INSERT INTO friend_profiles (peer_id, last_seen) VALUES (?1, ?2)
             ON CONFLICT DO UPDATE SET last_seen = excluded.last_seen",
            params![peer, at],
        )?;
        Ok(())
    }

    /// False if there was nothing to forget.
    pub fn forget_last_seen(&self, peer: &PeerId) -> Result<bool> {
        Ok(self.conn.execute(
            "UPDATE friend_profiles SET last_seen = NULL
             WHERE peer_id = ?1 AND last_seen IS NOT NULL",
            [peer],
        )? > 0)
    }

    /// Plain hashes would show who uses the same picture elsewhere.
    pub fn avatar_id(&self, hash: &Hash) -> Hash {
        sha256(&[&*self.key, b"avatar", hash])
    }

    pub fn set_friend_avatar(&self, peer: &PeerId, avatar: Option<&[u8]>) -> Result<()> {
        let id = avatar.map(|a| self.avatar_id(&sha256(&[a])));
        let sealed = avatar
            .map(|a| self.seal("friend_profiles.avatar", peer, a))
            .transpose()?;
        self.conn.execute(
            "INSERT INTO friend_profiles (peer_id, avatar_id, avatar) VALUES (?1, ?2, ?3)
             ON CONFLICT DO UPDATE SET avatar_id = excluded.avatar_id, avatar = excluded.avatar",
            params![peer, id, sealed],
        )?;
        Ok(())
    }
}
