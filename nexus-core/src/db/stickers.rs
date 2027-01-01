//! The user's own collection of stickers and GIFs in `private.db`.

use rusqlite::{OptionalExtension, params};

use super::{PrivateDb, Result};
use crate::crypto::{Hash, sha256};

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Sticker {
    pub id: Hash,
    pub animated: bool,
    pub gif: bool,
    pub custom: bool,
}

impl PrivateDb {
    /// Keyed: plain hashes would show which well-known stickers are kept.
    pub fn sticker_id(&self, content: &[u8]) -> Hash {
        sha256(&[&*self.key, b"stickers", content])
    }

    /// False if it is there already.
    pub fn save_sticker(
        &self,
        content: &[u8],
        animated: bool,
        gif: bool,
        custom: bool,
        now: i64,
    ) -> Result<bool> {
        let id = self.sticker_id(content);
        let sealed = self.seal("stickers.content", &id, content)?;
        Ok(self.conn.execute(
            "INSERT OR IGNORE INTO stickers VALUES (?1, ?2, ?3, ?4, ?5, ?6)",
            params![id, animated, gif, custom, now, sealed],
        )? > 0)
    }

    /// Newest first.
    pub fn stickers(&self) -> Result<Vec<Sticker>> {
        Ok(self
            .conn
            .prepare(
                "SELECT id, animated, gif, custom FROM stickers ORDER BY added_at DESC, rowid DESC",
            )?
            .query_map([], |r| {
                Ok(Sticker {
                    id: r.get(0)?,
                    animated: r.get(1)?,
                    gif: r.get(2)?,
                    custom: r.get(3)?,
                })
            })?
            .collect::<rusqlite::Result<_>>()?)
    }

    pub fn sticker(&self, id: &Hash) -> Result<Option<Vec<u8>>> {
        let sealed: Option<Vec<u8>> = self
            .conn
            .query_row("SELECT content FROM stickers WHERE id = ?1", [id], |r| {
                r.get(0)
            })
            .optional()?;
        sealed
            .map(|s| self.unseal("stickers.content", id, &s))
            .transpose()
    }

    pub fn remove_sticker(&self, id: &Hash) -> Result<()> {
        self.conn
            .execute("DELETE FROM stickers WHERE id = ?1", [id])?;
        Ok(())
    }
}
