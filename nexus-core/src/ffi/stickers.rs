//! Stickers and GIFs. Both are small WebP files that travel like voice notes.

use super::*;

/// The largest edge in pixels. Checked before Android decodes a picture, because a tiny file can claim
/// to be 16383 pixels wide and take a gigabyte.
const MAX_EDGE: u32 = 512;
const MAX_STICKER: usize = 64 * 1024;
const MAX_ANIMATED: usize = 256 * 1024;
const MAX_KEPT: usize = 300;

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum Media {
    Sticker,
    Gif,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct StickerRecord {
    pub id: String,
    pub gif: bool,
    /// Made here. The others were kept from a chat.
    pub custom: bool,
}

/// Whether this is a WebP that is safe to decode here, and animated. `None` if not.
fn animated(content: &[u8]) -> Option<bool> {
    picture(content, MAX_EDGE)
}

/// [`animated`] for another size.
pub(super) fn picture(content: &[u8], max_edge: u32) -> Option<bool> {
    let body = content.strip_prefix(b"RIFF")?.get(4..)?;
    let body = body.strip_prefix(b"WEBP")?;
    let (kind, rest) = body.split_first_chunk::<4>()?;
    let data = rest.get(4..)?;
    let u24 = |at: usize| {
        Some(u32::from_le_bytes([
            *data.get(at)?,
            *data.get(at + 1)?,
            *data.get(at + 2)?,
            0,
        ]))
    };
    let u14 = |at: usize| {
        Some(u32::from(
            u16::from_le_bytes([*data.get(at)?, *data.get(at + 1)?]) & 0x3fff,
        ))
    };
    let (width, height, animated) = match kind {
        b"VP8X" => (u24(4)? + 1, u24(7)? + 1, data.first()? & 2 != 0),
        b"VP8 " if data.get(3..6)? == [0x9d, 1, 0x2a] => (u14(6)?, u14(8)?, false),
        b"VP8L" if *data.first()? == 0x2f => {
            let bits = u32::from_le_bytes(data.get(1..5)?.try_into().ok()?);
            ((bits & 0x3fff) + 1, (bits >> 14 & 0x3fff) + 1, false)
        }
        _ => return None,
    };
    let limit = if animated { MAX_ANIMATED } else { MAX_STICKER };
    let edge = 1..=max_edge;
    (edge.contains(&width) && edge.contains(&height) && content.len() <= limit).then_some(animated)
}

/// Checks what came from another phone before it is decoded.
#[uniffi::export]
pub fn is_safe_sticker(content: Vec<u8>) -> bool {
    animated(&content).is_some()
}

/// The name says what it is, so older versions still show a file.
pub(super) fn media(name: &str, size: u64) -> Option<Media> {
    if size > MAX_ANIMATED as u64 {
        return None;
    }
    match name {
        "sticker.webp" => Some(Media::Sticker),
        "gif.webp" => Some(Media::Gif),
        _ => None,
    }
}

#[uniffi::export]
impl Core {
    /// Goes ahead of files and also while a phone saves power. It stays visible here.
    pub fn send_sticker(
        &self,
        chat_id: String,
        content: Vec<u8>,
        gif: bool,
        now: i64,
    ) -> Result<()> {
        animated(&content).ok_or(CoreError::InvalidSticker)?;
        let name = if gif { "gif.webp" } else { "sticker.webp" };
        self.send(&chat_id, name, &content, files::VOICE_PRIORITY, now)
    }

    /// Adds one to the collection. Nothing happens if it is there already.
    pub fn save_sticker(&self, content: Vec<u8>, gif: bool, custom: bool, now: i64) -> Result<()> {
        let animated = animated(&content).ok_or(CoreError::InvalidSticker)?;
        let private = lock(&self.private);
        if private.stickers()?.len() >= MAX_KEPT {
            return Err(CoreError::TooManyStickers);
        }
        private.save_sticker(&content, animated, gif, custom, now)?;
        Ok(())
    }

    /// Newest first.
    pub fn stickers(&self) -> Result<Vec<StickerRecord>> {
        let kept = lock(&self.private).stickers()?;
        Ok(kept
            .into_iter()
            .map(|s| StickerRecord {
                id: to_hex(&s.id),
                gif: s.gif,
                custom: s.custom,
            })
            .collect())
    }

    /// The one in the collection that looks exactly like this.
    pub fn kept_sticker(&self, content: Vec<u8>) -> Result<Option<StickerRecord>> {
        let id = to_hex(&lock(&self.private).sticker_id(&content));
        Ok(self.stickers()?.into_iter().find(|s| s.id == id))
    }

    pub fn sticker_content(&self, id: String) -> Result<Vec<u8>> {
        let id = from_hex(&id).ok_or(CoreError::UnknownFile)?;
        lock(&self.private)
            .sticker(&id)?
            .ok_or(CoreError::UnknownFile)
    }

    pub fn remove_sticker(&self, id: String) -> Result<()> {
        let id = from_hex(&id).ok_or(CoreError::UnknownFile)?;
        Ok(lock(&self.private).remove_sticker(&id)?)
    }
}

#[cfg(test)]
pub(super) mod tests {
    use super::super::tests::{dir, only_message, open};
    use super::*;
    use crate::db::FileState;

    /// A header that is good enough for the checks.
    pub fn webp(width: u32, height: u32, animated: bool, size: usize) -> Vec<u8> {
        let [w, h] = [width - 1, height - 1].map(u32::to_le_bytes);
        let mut file = [
            &b"RIFF\0\0\0\0WEBPVP8X\x0a\0\0\0"[..],
            &[if animated { 0x12 } else { 0x10 }, 0, 0, 0],
            &w[..3],
            &h[..3],
        ]
        .concat();
        file.resize(size, 7);
        file
    }

    #[test]
    fn only_small_webp_pictures_are_stickers() {
        assert_eq!(animated(&webp(512, 512, false, 40_000)), Some(false));
        assert_eq!(animated(&webp(320, 200, true, 250_000)), Some(true));
        let lossless = [
            &b"RIFF\0\0\0\0WEBPVP8L\0\0\0\0\x2f"[..],
            &(511u32 | 511 << 14).to_le_bytes(),
        ]
        .concat();
        assert_eq!(animated(&lossless), Some(false));
        let lossy = b"RIFF\0\0\0\0WEBPVP8 \0\0\0\0\0\0\0\x9d\x01\x2a\x00\x02\x00\x02";
        assert_eq!(animated(lossy), Some(false));
        for bad in [
            webp(513, 10, false, 1_000),
            webp(10, 16_383, true, 1_000),
            webp(512, 512, false, 70_000),
            webp(512, 512, true, 300_000),
            b"GIF89a".to_vec(),
            lossy[..25].to_vec(),
            Vec::new(),
        ] {
            assert_eq!(animated(&bad), None);
        }
    }

    #[test]
    fn stickers_are_kept_once_and_sent_as_such() {
        let path = dir("stickers");
        let core = open(&path);
        let (one, two) = (webp(512, 512, false, 9_000), webp(300, 300, true, 99_000));
        core.save_sticker(one.clone(), false, true, 1).unwrap();
        core.save_sticker(two.clone(), true, false, 2).unwrap();
        core.save_sticker(one.clone(), false, false, 3).unwrap();
        let kept = core.stickers().unwrap();
        assert_eq!(
            kept.iter().map(|s| (s.gif, s.custom)).collect::<Vec<_>>(),
            [(true, false), (false, true)]
        );
        assert_eq!(core.sticker_content(kept[1].id.clone()).unwrap(), one);
        for file in std::fs::read_dir(&path).unwrap() {
            let bytes = std::fs::read(file.unwrap().path()).unwrap();
            assert!(!bytes.windows(40).any(|w| w == &one[..40]), "not sealed");
        }
        assert_eq!(
            core.kept_sticker(two.clone()).unwrap().as_ref(),
            Some(&kept[0])
        );
        core.remove_sticker(kept[1].id.clone()).unwrap();
        assert_eq!(core.kept_sticker(one.clone()).unwrap(), None);
        assert_eq!(core.stickers().unwrap().len(), 1);

        let bob = open(&dir("stickers-b"));
        let chat = core
            .add_contact(bob.contact_code(), "Bob".into(), 0)
            .unwrap();
        assert!(matches!(
            core.send_sticker(chat.clone(), vec![1; 50], false, 1),
            Err(CoreError::InvalidSticker)
        ));
        core.send_sticker(chat, two.clone(), true, 1).unwrap();
        let sent = only_message(&core, 1);
        let file = sent.file.unwrap();
        assert_eq!(
            (file.media, file.state),
            (Some(Media::Gif), FileState::Sending)
        );
        // Ours stays visible here.
        assert_eq!(core.file_content(sent.id).unwrap(), two);
    }
}
