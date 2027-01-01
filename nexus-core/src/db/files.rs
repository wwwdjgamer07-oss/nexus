//! Files in conversations: sealed like messages, and limited by `max_shard_bytes`.

use super::*;
use crate::shard::{DATA_SHARDS, TOTAL_SHARDS};

/// Content of one part. With its header and envelope it fits one Noise message.
pub const FILE_PART: usize = 60_000;
/// Senders give up after 7 days; one more for clocks that differ.
const FILE_WAIT_MS: i64 = 8 * 24 * 60 * 60 * 1_000;

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum FileState {
    Sending,
    /// Waits until this device has room for it.
    NoRoom,
    Receiving,
    Ready,
    /// Deleted or cancelled on this device.
    Removed,
    /// Never completed.
    Expired,
}
text_enum!(FileState {
    Sending => "sending",
    NoRoom => "no_room",
    Receiving => "receiving",
    Ready => "ready",
    Removed => "removed",
    Expired => "expired",
});

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct FileInfo {
    pub hash: Hash,
    pub name: String,
    pub size: u64,
    pub state: FileState,
}

impl FileInfo {
    pub fn shard_len(&self) -> usize {
        (self.size as usize).div_ceil(DATA_SHARDS)
    }

    /// Parts in each shard.
    pub fn parts(&self) -> usize {
        self.shard_len().div_ceil(FILE_PART)
    }
}

fn part_row(id: &Id, shard: u8, part: u16) -> Vec<u8> {
    [&id[..], &[shard], &part.to_be_bytes()].concat()
}

impl PrivateDb {
    /// One transaction, and so one write to the flash, for everything in `work`. Undone if it fails.
    /// Inside another one it is simply part of that.
    pub fn atomic<T, E: From<DbError>>(
        &self,
        work: impl FnOnce() -> std::result::Result<T, E>,
    ) -> std::result::Result<T, E> {
        if !self.conn.is_autocommit() {
            return work();
        }
        let tx = Transaction::new_unchecked(&self.conn, TransactionBehavior::Immediate)
            .map_err(DbError::from)?;
        let done = work()?;
        tx.commit().map_err(DbError::from)?;
        Ok(done)
    }

    /// Saves a message together with the file it announces. `content` is for files of ours that
    /// must stay readable here.
    pub fn insert_file(
        &self,
        m: &Message,
        file: &FileInfo,
        content: Option<&[u8]>,
        now: i64,
    ) -> Result<()> {
        let content = content
            .map(|c| self.seal("files.content", &m.id, c))
            .transpose()?;
        self.atomic(|| {
            self.insert_message(m)?;
            let meta = [&file.hash[..], file.name.as_bytes()].concat();
            self.conn.execute(
                "INSERT INTO files (message_id, meta, size, started_at, state, content)
             VALUES (?1, ?2, ?3, ?4, ?5, ?6)",
                params![
                    m.id,
                    self.seal("files.meta", &m.id, &meta)?,
                    file.size as i64,
                    now,
                    file.state,
                    content
                ],
            )?;
            Ok(())
        })
    }

    pub fn file(&self, id: &Id) -> Result<Option<FileInfo>> {
        let row: Option<(Vec<u8>, i64, FileState)> = self
            .conn
            .query_row(
                "SELECT meta, size, state FROM files WHERE message_id = ?1",
                [id],
                |r| Ok((r.get(0)?, r.get(1)?, r.get(2)?)),
            )
            .optional()?;
        let Some((sealed, size, state)) = row else {
            return Ok(None);
        };
        let meta = self.unseal("files.meta", id, &sealed)?;
        let broken = || DbError::Crypto(CryptoError::Decrypt);
        let (hash, name) = meta.split_first_chunk().ok_or_else(broken)?;
        Ok(Some(FileInfo {
            hash: *hash,
            name: String::from_utf8(name.to_vec()).map_err(|_| broken())?,
            size: size as u64,
            state,
        }))
    }

    pub fn delete_message(&self, id: &Id) -> Result<()> {
        self.conn
            .execute("DELETE FROM messages WHERE id = ?1", [id])?;
        Ok(())
    }

    pub fn set_file_state(&self, id: &Id, state: FileState) -> Result<()> {
        self.conn.execute(
            "UPDATE files SET state = ?2 WHERE message_id = ?1",
            params![id, state],
        )?;
        Ok(())
    }

    /// Whole shards here (incoming), or handed on at least as far as `handed` (outgoing).
    pub fn whole_shards(&self, id: &Id, file: &FileInfo, handed: u8) -> Result<Vec<u8>> {
        Ok(self
            .conn
            .prepare(
                "SELECT shard FROM file_parts WHERE message_id = ?1 AND handed >= ?2
                 GROUP BY shard HAVING COUNT(*) = ?3 ORDER BY shard",
            )?
            .query_map(params![id, handed, file.parts() as i64], |r| r.get(0))?
            .collect::<rusqlite::Result<_>>()?)
    }

    /// How much of what is needed has arrived, or was handed on.
    pub fn percent(&self, id: &Id, file: &FileInfo, handed: u8) -> Result<u8> {
        let done: i64 = self.conn.query_row(
            "SELECT COUNT(*) FROM file_parts WHERE message_id = ?1 AND handed >= ?2",
            params![id, handed],
            |r| r.get(0),
        )?;
        let needed = (DATA_SHARDS * file.parts()) as i64;
        Ok((done.min(needed) * 100 / needed) as u8)
    }

    // ---- Outgoing

    /// `outbox_ids` in the order of the parts: shard by shard.
    pub fn link_file(&self, id: &Id, file: &FileInfo, outbox_ids: &[i64]) -> Result<()> {
        let tx = Transaction::new_unchecked(&self.conn, TransactionBehavior::Immediate)?;
        {
            let mut insert = tx.prepare(
                "INSERT INTO file_parts (message_id, shard, part, outbox_id) VALUES (?1, ?2, ?3, ?4)",
            )?;
            for (i, outbox_id) in outbox_ids.iter().enumerate() {
                let (shard, part) = (i / file.parts(), i % file.parts());
                insert.execute(params![id, shard as i64, part as i64, outbox_id])?;
            }
        }
        // The last part leaves last. Once it is gone without the recipient confirming the file,
        // the file has failed, just like a message.
        if let Some(last) = outbox_ids.last() {
            self.link_outbox(id, *last)?;
        }
        tx.commit()?;
        Ok(())
    }

    /// The file that an outbox item is part of, if it is one of ours.
    pub fn file_of_outbox(&self, outbox_id: i64) -> Result<Option<Id>> {
        Ok(self
            .conn
            .query_row(
                "SELECT message_id FROM file_parts WHERE outbox_id = ?1",
                [outbox_id],
                |r| r.get(0),
            )
            .optional()?)
    }

    /// Records how far a part got. Enough shards with relays make the file "sent".
    pub fn hand_part(&self, id: &Id, outbox_id: i64, handed: u8) -> Result<()> {
        self.conn.execute(
            "UPDATE file_parts SET handed = MAX(handed, ?2) WHERE outbox_id = ?1",
            params![outbox_id, handed],
        )?;
        if let Some(file) = self.file(id)?
            && self.whole_shards(id, &file, 1)?.len() >= DATA_SHARDS
        {
            self.conn.execute(
                "UPDATE messages SET delivery = 'sent' WHERE id = ?1 AND delivery = 'queued'",
                [id],
            )?;
        }
        Ok(())
    }

    /// Ends a transfer and returns the outbox items that are no longer needed.
    pub fn end_sending(&self, id: &Id, delivery: Delivery) -> Result<Vec<i64>> {
        let tx = Transaction::new_unchecked(&self.conn, TransactionBehavior::Immediate)?;
        self.set_delivery(id, delivery)?;
        let left = tx
            .prepare(
                "DELETE FROM file_parts WHERE message_id = ?1 AND outbox_id IS NOT NULL
                 RETURNING outbox_id",
            )?
            .query_map([id], |r| r.get(0))?
            .collect::<rusqlite::Result<_>>()?;
        tx.commit()?;
        Ok(left)
    }

    // ---- Incoming

    /// Whether `size` more bytes fit. Unfinished files count half again, for their parity.
    pub fn has_file_room(&self, size: u64) -> Result<bool> {
        let used: i64 = self.conn.query_row(
            "SELECT COALESCE(SUM(CASE state WHEN 'ready' THEN size WHEN 'receiving' THEN size * 3 / 2
                 ELSE IIF(content IS NULL, 0, size) END), 0) FROM files",
            [],
            |r| r.get(0),
        )?;
        Ok(used as u64 + size * 3 / 2 <= self.profile.limits().max_shard_bytes)
    }

    /// Repeats are ignored.
    pub fn insert_part(&self, id: &Id, shard: u8, part: u16, data: &[u8]) -> Result<()> {
        let sealed = self.seal("file_parts.data", &part_row(id, shard, part), data)?;
        self.conn.execute(
            "INSERT OR IGNORE INTO file_parts (message_id, shard, part, data) VALUES (?1, ?2, ?3, ?4)",
            params![id, shard, part, sealed],
        )?;
        Ok(())
    }

    /// The shards listed in `whole`; the others stay empty.
    pub fn read_shards(&self, id: &Id, whole: &[u8]) -> Result<[Option<Vec<u8>>; TOTAL_SHARDS]> {
        let mut shards = [const { None }; TOTAL_SHARDS];
        let mut statement = self.conn.prepare(
            "SELECT part, data FROM file_parts WHERE message_id = ?1 AND shard = ?2 ORDER BY part",
        )?;
        for &shard in whole.iter().take(DATA_SHARDS) {
            let mut bytes = Vec::new();
            let mut rows = statement.query(params![id, shard])?;
            while let Some(r) = rows.next()? {
                let row = part_row(id, shard, r.get(0)?);
                bytes.extend(self.unseal("file_parts.data", &row, &r.get::<_, Vec<u8>>(1)?)?);
            }
            shards[usize::from(shard)] = Some(bytes);
        }
        Ok(shards)
    }

    /// Replaces the parts with the complete file.
    pub fn finish_file(&self, id: &Id, content: &[u8]) -> Result<()> {
        let sealed = self.seal("files.content", id, content)?;
        self.end_receiving(id, FileState::Ready, Some(sealed))
    }

    /// Frees the space; the conversation still shows that there was a file.
    pub fn remove_file(&self, id: &Id) -> Result<()> {
        self.end_receiving(id, FileState::Removed, None)
    }

    fn end_receiving(&self, id: &Id, state: FileState, content: Option<Vec<u8>>) -> Result<()> {
        self.atomic(|| {
            self.conn.execute(
                "UPDATE files SET state = ?2, content = ?3 WHERE message_id = ?1",
                params![id, state, content],
            )?;
            self.conn
                .execute("DELETE FROM file_parts WHERE message_id = ?1", [id])?;
            Ok(())
        })
    }

    /// `None` unless the whole file is here.
    pub fn file_content(&self, id: &Id) -> Result<Option<Vec<u8>>> {
        let sealed: Option<Vec<u8>> = self
            .conn
            .query_row(
                "SELECT content FROM files WHERE message_id = ?1 AND content IS NOT NULL",
                [id],
                |r| r.get(0),
            )
            .optional()?;
        sealed
            .map(|s| self.unseal("files.content", id, &s))
            .transpose()
    }

    /// Gives up on incoming files whose sender has given up too.
    pub fn expire_files(&self, now: i64) -> Result<()> {
        self.atomic(|| {
            self.conn.execute(
                "UPDATE files SET state = 'expired'
             WHERE state IN ('receiving', 'no_room') AND started_at <= ?1",
                [now.saturating_sub(FILE_WAIT_MS)],
            )?;
            self.conn.execute(
                "DELETE FROM file_parts WHERE message_id IN
                 (SELECT message_id FROM files WHERE state = 'expired')",
                [],
            )?;
            Ok(())
        })
    }
}
