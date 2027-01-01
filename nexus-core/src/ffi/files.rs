//! Files in conversations. A file is split into 6 shards, and each shard into parts that travel
//! as sealed envelopes through the outbox, like messages. Any 4 shards rebuild the file.

use super::stickers::{Media, media};
use super::*;
use crate::db::{FILE_PART, FILE_PRIORITY, FileInfo, FileState};
use crate::shard::{DATA_SHARDS, ShardedObject, TOTAL_SHARDS, reconstruct, split};
use crate::{crypto::Hash, crypto::sha256, db::ShardManifest};

// shortcut: a file is held in memory a few times over, stream it before raising this
const MAX_FILE: usize = 16 * 1024 * 1024;
/// Its shards stay in memory until the next file. Fits every photo and voice note.
const MAX_KEPT: usize = 2 * 1024 * 1024;
const MAX_FILE_NAME: usize = 120;
/// Over 5 minutes of speech. Small enough to travel like a message, even while saving power.
const MAX_VOICE: usize = 1024 * 1024;
/// After messages, before everything else. Also for stickers.
pub(super) const VOICE_PRIORITY: u8 = 90;
/// In place of the sent time, which is never negative. It tells a part from a message.
const PART_MARK: [u8; 8] = [0xff; 8];
/// Message ID, mark, sent time, SHA-256 of the file, its size, shard, part, length of the name.
const PART_HEADER: usize = 16 + 8 + 8 + 32 + 4 + 1 + 2 + 1;
const _: () = assert!(PART_HEADER + MAX_FILE_NAME + FILE_PART <= HEADER + MAX_TEXT);

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct FileRecord {
    pub name: String,
    pub size: u64,
    /// Whole shards received, or handed on. `SHARDS_NEEDED` are enough.
    pub shards: u8,
    /// Progress in finer steps: a shard can be 4 MB.
    pub percent: u8,
    pub state: FileState,
    /// Length of a voice note; `None` for other files.
    pub voice_ms: Option<u32>,
    /// Set for stickers and GIFs.
    pub media: Option<Media>,
}

#[uniffi::export]
pub fn shards_needed() -> u8 {
    DATA_SHARDS as u8
}

/// The largest file that fits an empty outbox: half of it, minus parity and packaging.
#[uniffi::export]
pub fn max_file_bytes(device: DeviceLimits) -> u32 {
    let shards = device.max_lkq_bytes / 2 * 98 / 100;
    (shards * DATA_SHARDS as u64 / TOTAL_SHARDS as u64).min(MAX_FILE as u64) as u32
}

/// The name says that a file is a voice note, so older versions still show it as a file.
fn voice_ms(name: &str, size: u64) -> Option<u32> {
    let ms = name.strip_prefix("voice-")?.strip_suffix(".m4a")?;
    ms.parse().ok().filter(|_| size <= MAX_VOICE as u64)
}

/// Safe to show and to use as a file name: no path, no control or text-direction characters.
fn clean_name(name: &str) -> String {
    let safe = name.trim().chars().map(|c| match c {
        '/' | '\\' | ':' | '*' | '?' | '"' | '<' | '>' | '|' => '_',
        '\u{200e}' | '\u{200f}' | '\u{202a}'..='\u{202e}' | '\u{2066}'..='\u{2069}' => '_',
        c if c.is_control() => '_',
        c => c,
    });
    let safe: String = safe.collect();
    let safe = safe.trim().trim_start_matches('.');
    // Too long: keep the end, because it says what kind of file this is.
    let mut start = safe.len().saturating_sub(MAX_FILE_NAME);
    while !safe.is_char_boundary(start) {
        start += 1;
    }
    match &safe[start..] {
        "" => "file".into(),
        name => name.into(),
    }
}

pub(super) struct Part<'a> {
    id: Id,
    sent_at: i64,
    hash: Hash,
    size: u32,
    shard: u8,
    part: u16,
    name: String,
    data: &'a [u8],
}

impl<'a> Part<'a> {
    fn encode(&self) -> Zeroizing<Vec<u8>> {
        Zeroizing::new(
            [
                &self.id[..],
                &PART_MARK,
                &self.sent_at.to_be_bytes(),
                &self.hash,
                &self.size.to_be_bytes(),
                &[self.shard],
                &self.part.to_be_bytes(),
                &[self.name.len() as u8],
                self.name.as_bytes(),
                self.data,
            ]
            .concat(),
        )
    }

    pub(super) fn is_part(content: &[u8]) -> bool {
        content.get(16..24) == Some(&PART_MARK[..])
    }

    /// `None` if anything about it is wrong, down to the length of the data.
    pub(super) fn parse(content: &'a [u8]) -> Option<Self> {
        let (id, rest) = content.split_first_chunk()?;
        let (_, rest) = rest.split_first_chunk::<8>()?;
        let (sent_at, rest) = rest.split_first_chunk()?;
        let (hash, rest) = rest.split_first_chunk()?;
        let (size, rest) = rest.split_first_chunk()?;
        let (&shard, rest) = rest.split_first()?;
        let (part, rest) = rest.split_first_chunk()?;
        let (&name_len, rest) = rest.split_first()?;
        let (name, data) = rest.split_at_checked(name_len.into())?;
        let parsed = Self {
            id: *id,
            sent_at: i64::from_be_bytes(*sent_at),
            hash: *hash,
            size: u32::from_be_bytes(*size),
            shard,
            part: u16::from_be_bytes(*part),
            name: clean_name(std::str::from_utf8(name).ok()?),
            data,
        };
        if !(1..=MAX_FILE).contains(&(parsed.size as usize))
            || usize::from(shard) >= TOTAL_SHARDS
            || parsed.sent_at < 0
        {
            return None;
        }
        let info = parsed.info(FileState::Receiving);
        let start = usize::from(parsed.part) * FILE_PART;
        let expected = info.shard_len().checked_sub(start)?.min(FILE_PART);
        (expected > 0 && data.len() == expected).then_some(parsed)
    }

    fn info(&self, state: FileState) -> FileInfo {
        FileInfo {
            hash: self.hash,
            name: self.name.clone(),
            size: self.size.into(),
            state,
        }
    }
}

#[uniffi::export]
impl Core {
    /// Splits, seals and queues a file. If this fails, nothing was saved.
    pub fn send_file(
        &self,
        chat_id: String,
        name: String,
        content: Vec<u8>,
        now: i64,
    ) -> Result<()> {
        self.send(&chat_id, &name, &content, FILE_PRIORITY, now)
    }

    /// Like a file, but it does not wait while a phone saves power, and it stays playable here.
    pub fn send_voice(
        &self,
        chat_id: String,
        duration_ms: u32,
        content: Vec<u8>,
        now: i64,
    ) -> Result<()> {
        if content.len() > MAX_VOICE {
            return Err(CoreError::InvalidFile);
        }
        let name = format!("voice-{duration_ms}.m4a");
        self.send(&chat_id, &name, &content, VOICE_PRIORITY, now)
    }

    /// A complete file that somebody sent us, or a voice note of ours.
    pub fn file_content(&self, message_id: String) -> Result<Vec<u8>> {
        let id = from_hex(&message_id).ok_or(CoreError::UnknownFile)?;
        lock(&self.private)
            .file_content(&id)?
            .ok_or(CoreError::UnknownFile)
    }

    /// Deletes a received file from this device, or stops sending one of ours.
    pub fn remove_file(&self, message_id: String) -> Result<()> {
        let id = from_hex(&message_id).ok_or(CoreError::UnknownFile)?;
        let private = lock(&self.private);
        let file = private.file(&id)?.ok_or(CoreError::UnknownFile)?;
        let unfinished = private
            .message(&id)?
            .is_some_and(|m| matches!(m.delivery, Delivery::Queued | Delivery::Sent));
        if file.state == FileState::Sending && unfinished {
            let shared = lock(&self.shared);
            shared.ack_lkq_all(&private.end_sending(&id, Delivery::Failed)?)?;
        }
        Ok(private.remove_file(&id)?)
    }
}

/// Not exported: only links and other parts of the bridge call these.
impl Core {
    /// Sending the same photo to a second friend needs no second Reed-Solomon run.
    fn encode(&self, content: &[u8]) -> Result<Arc<ShardedObject>> {
        let mut last = lock(&self.encoded);
        if let Some(object) = &*last
            && object.object_id == sha256(&[content])
        {
            return Ok(object.clone());
        }
        let object = Arc::new(split(content)?);
        *last = (content.len() <= MAX_KEPT).then(|| object.clone());
        Ok(object)
    }

    pub(super) fn send(
        &self,
        chat_id: &str,
        name: &str,
        content: &[u8],
        priority: u8,
        now: i64,
    ) -> Result<()> {
        if content.is_empty() || content.len() > MAX_FILE {
            return Err(CoreError::InvalidFile);
        }
        let object = self.encode(content)?;
        let file = FileInfo {
            hash: object.object_id,
            name: clean_name(name),
            size: content.len() as u64,
            state: FileState::Sending,
        };
        let private = lock(&self.private);
        let (chat, peer) = recipient(&private, chat_id)?;
        let kept = (priority == VOICE_PRIORITY).then_some(content);
        if kept.is_some() && !private.has_file_room(file.size)? {
            return Err(CoreError::NoRoomForFile);
        }
        let id = private.new_id()?;
        let mut envelopes = Vec::with_capacity(TOTAL_SHARDS * file.parts());
        for (shard, bytes) in (0u8..).zip(&object.shards) {
            for (part, data) in (0u16..).zip(bytes.chunks(FILE_PART)) {
                let part = Part {
                    id,
                    sent_at: now,
                    hash: file.hash,
                    size: content.len() as u32,
                    shard,
                    part,
                    name: file.name.clone(),
                    data,
                };
                envelopes.push(
                    self.identity
                        .seal_for(&peer.x25519_public, &part.encode())?,
                );
            }
        }
        // Saved before it is queued: after a crash in between, `flush` shows it as failed.
        private.insert_file(&message(id, chat, None, now), &file, kept, now)?;
        let shared = lock(&self.shared);
        match shared.enqueue_file(&peer.id, &envelopes, priority, now, MESSAGE_TTL_MS) {
            Ok(outbox_ids) => Ok(private.link_file(&id, &file, &outbox_ids)?),
            Err(e) => {
                private.delete_message(&id)?;
                Err(match e {
                    DbError::CapExceeded { .. } => CoreError::NoRoomForFile,
                    other => other.into(),
                })
            }
        }
    }

    /// Stores one part, and the file once 4 shards are whole.
    pub(super) fn receive_part(
        &self,
        private: &PrivateDb,
        sender: PeerId,
        chat: Id,
        part: &Part,
        now: i64,
    ) -> Result<Received> {
        let mut file = match private.file(&part.id)? {
            Some(file) => {
                // A contact must not be able to add to somebody else's file.
                let ours = private
                    .message(&part.id)?
                    .is_some_and(|m| m.conversation_id == chat && m.sender_id == Some(sender));
                if !ours || file.hash != part.hash || file.size != u64::from(part.size) {
                    return Err(CoreError::InvalidEnvelope);
                }
                file
            }
            None if private.is_gone(&part.id)? => return Ok(Received::File),
            None => {
                private.expire_files(now)?;
                let file = part.info(FileState::NoRoom);
                let sent_at = part.sent_at.min(now);
                let message = message(part.id, chat, Some(sender), sent_at);
                private.insert_file(&message, &file, None, now)?;
                private.message_arrived(&part.id, now)?;
                file
            }
        };
        match file.state {
            // Deleted here counts as arrived, or the sender would keep trying for a week.
            FileState::Ready | FileState::Removed => return Ok(Received::File),
            FileState::Expired => return Err(CoreError::InvalidEnvelope),
            FileState::NoRoom => {
                if !private.has_file_room(file.size)? {
                    return Ok(Received::NoRoom);
                }
                file.state = FileState::Receiving;
                private.set_file_state(&part.id, file.state)?;
            }
            FileState::Receiving => {}
            FileState::Sending => return Err(CoreError::InvalidEnvelope),
        }
        private.insert_part(&part.id, part.shard, part.part, part.data)?;
        let whole = private.whole_shards(&part.id, &file, 0)?;
        if whole.len() < DATA_SHARDS {
            return Ok(Received::Saved);
        }
        let shards = private.read_shards(&part.id, &whole)?;
        let manifests: Vec<_> = (0u8..)
            .zip(&shards)
            .filter_map(|(shard_index, shard)| {
                shard.as_ref().map(|bytes| ShardManifest {
                    object_id: file.hash,
                    shard_index,
                    object_bytes: file.size as i64,
                    shard_bytes: bytes.len() as i64,
                    shard_hash: sha256(&[bytes]),
                    holder_id: None,
                })
            })
            .collect();
        private.finish_file(&part.id, &reconstruct(&manifests, shards)?)?;
        Ok(Received::File)
    }

    pub(super) fn file_record(&self, private: &PrivateDb, id: &Id) -> Result<Option<FileRecord>> {
        let Some(file) = private.file(id)? else {
            return Ok(None);
        };
        let handed = u8::from(file.state == FileState::Sending);
        let shards = private.whole_shards(id, &file, handed)?.len() as u8;
        let percent = private.percent(id, &file, handed)?;
        Ok(Some(FileRecord {
            voice_ms: voice_ms(&file.name, file.size),
            media: media(&file.name, file.size),
            name: file.name,
            size: file.size,
            shards,
            percent,
            state: file.state,
        }))
    }
}

/// The message that stands for a file in the conversation.
fn message(id: Id, conversation_id: Id, sender_id: Option<PeerId>, sent_at: i64) -> Message {
    let delivery = match sender_id {
        Some(_) => Delivery::Delivered,
        None => Delivery::Queued,
    };
    Message {
        id,
        conversation_id,
        sender_id,
        body: String::new(),
        sent_at,
        delivery,
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn the_same_file_is_split_once() {
        let core = super::super::tests::open(&super::super::tests::dir("split-once"));
        let first = core.encode(&[7; 100_000]).unwrap();
        assert!(Arc::ptr_eq(&first, &core.encode(&[7; 100_000]).unwrap()));
        let other = core.encode(&[8; 100_000]).unwrap();
        assert_ne!(other.object_id, first.object_id);
        // Large ones would take too much memory.
        core.encode(&vec![9; MAX_KEPT + 1]).unwrap();
        assert!(lock(&core.encoded).is_none());
    }

    #[test]
    fn a_failed_batch_leaves_nothing_behind() {
        let core = super::super::tests::open(&super::super::tests::dir("batch"));
        let private = lock(&core.private);
        let result = private.atomic(|| {
            private.atomic(|| private.set_mail_received(&[1; 32], &[1, 2]))?;
            Err::<(), _>(CoreError::InvalidMessage)
        });
        assert!(result.is_err());
        assert!(private.mail_received(&[1; 32]).unwrap().is_empty());
    }

    #[test]
    fn names_are_made_safe() {
        for (name, clean) in [
            ("photo.jpg", "photo.jpg"),
            ("../../etc/passwd", "_.._etc_passwd"),
            ("a\u{202e}gpj.exe", "a_gpj.exe"),
            (" \n", "file"),
            ("", "file"),
            ("..", "file"),
        ] {
            assert_eq!(clean_name(name), clean, "{name:?}");
        }
        let long = clean_name(&format!("{}.pdf", "न".repeat(200)));
        assert!(long.len() <= MAX_FILE_NAME && long.ends_with(".pdf"));
    }

    #[test]
    fn malformed_parts_are_refused() {
        let good = |shard, part, size, data: &[u8]| {
            Part {
                id: [1; 16],
                sent_at: 5,
                hash: [2; 32],
                size,
                shard,
                part,
                name: "a.txt".into(),
                data,
            }
            .encode()
        };
        assert!(Part::is_part(&good(0, 0, 8, &[1, 2])));
        assert!(Part::parse(&good(5, 0, 8, &[1, 2])).is_some());
        for bad in [
            good(6, 0, 8, &[1, 2]),
            good(0, 1, 8, &[1, 2]),
            good(0, 0, 8, &[1]),
            good(0, 0, 0, &[]),
            good(0, 0, u32::MAX, &[1; FILE_PART]),
            good(0, u16::MAX, MAX_FILE as u32, &[1; FILE_PART]),
        ] {
            assert!(Part::parse(&bad).is_none());
        }
        for len in 0..PART_HEADER + 5 {
            assert!(Part::parse(&good(0, 0, 8, &[1, 2])[..len]).is_none());
        }
    }
}
