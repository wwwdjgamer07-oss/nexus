//! Bookkeeping for the DHT mailboxes in `private.db`.

use rusqlite::{OptionalExtension, params};

use super::{PrivateDb, Result};
use crate::crypto::PeerId;

impl PrivateDb {
    /// Our undelivered texts to `peer`, oldest first, then reactions and the like: cursor and outbox
    /// ID. A cursor is never used again. Those of signals are negative.
    pub fn mail_outgoing(&self, peer: &PeerId) -> Result<Vec<(i64, i64)>> {
        let mut waiting: Vec<(i64, i64)> = self
            .conn
            .prepare(
                "SELECT m.rowid AS cursor, m.outbox_id FROM messages m
                 JOIN conversations c ON c.id = m.conversation_id
                 WHERE c.peer_id = ?1 AND m.sender_id IS NULL AND m.outbox_id IS NOT NULL
                     AND m.delivery IN ('queued', 'sent')
                     AND NOT EXISTS (SELECT 1 FROM files f WHERE f.message_id = m.id)
                 UNION ALL
                 SELECT -s.number, s.outbox_id FROM signals s
                 JOIN conversations c ON c.id = s.conversation_id
                 WHERE c.peer_id = ?1 AND s.outbox_id IS NOT NULL",
            )?
            .query_map([peer], |r| Ok((r.get(0)?, r.get(1)?)))?
            .collect::<rusqlite::Result<_>>()?;
        waiting.sort_unstable_by_key(|(cursor, _)| (*cursor < 0, cursor.abs()));
        Ok(waiting)
    }

    pub fn mail_received(&self, peer: &PeerId) -> Result<Vec<i64>> {
        Ok(self
            .conn
            .prepare("SELECT cursor FROM mail_received WHERE peer_id = ?1 ORDER BY cursor")?
            .query_map([peer], |r| r.get(0))?
            .collect::<rusqlite::Result<_>>()?)
    }

    /// Replaces the list.
    pub fn set_mail_received(&self, peer: &PeerId, cursors: &[i64]) -> Result<()> {
        self.atomic(|| {
            self.conn
                .execute("DELETE FROM mail_received WHERE peer_id = ?1", [peer])?;
            for cursor in cursors {
                self.conn.execute(
                    "INSERT OR IGNORE INTO mail_received VALUES (?1, ?2)",
                    params![peer, cursor],
                )?;
            }
            Ok(())
        })
    }

    /// Sequence number of our last index for `peer`, and whether it listed anything.
    pub fn mail_state(&self, peer: &PeerId) -> Result<(i64, bool)> {
        Ok(self
            .conn
            .query_row(
                "SELECT seq, listed FROM mail_state WHERE peer_id = ?1",
                [peer],
                |r| Ok((r.get(0)?, r.get(1)?)),
            )
            .optional()?
            .unwrap_or((0, false)))
    }

    pub fn set_mail_state(&self, peer: &PeerId, seq: i64, listed: bool) -> Result<()> {
        self.conn.execute(
            "INSERT INTO mail_state VALUES (?1, ?2, ?3)
             ON CONFLICT (peer_id) DO UPDATE SET seq = ?2, listed = ?3",
            params![peer, seq, listed],
        )?;
        Ok(())
    }
}
