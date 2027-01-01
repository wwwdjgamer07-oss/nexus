//! Mailboxes in the public BitTorrent DHT (BEP 44), for friends who are out of range.
//!
//! Each direction between two friends has one signed item, the index, under a key that only
//! those two can derive and that changes every day. It names the chunks of sealed envelopes, which
//! are stored under their own hash, and confirms what has arrived. Nobody else can tell whose
//! it is or read it. A gateway that passes requests on sees only what the DHT sees.

use ed25519_dalek::{Signature, Signer, SigningKey, VerifyingKey};
use zeroize::Zeroizing;

use crate::crypto::{MailKeys, seal, unseal};

/// BEP 44 allows 1000 bytes with the length in front.
pub const MAX_ITEM: usize = 990;
pub const MAX_CHUNKS: usize = 8;
const MAX_ACKS: usize = 32;
/// Nonce and tag.
const SEALED: usize = 24 + 16;
pub const DAY_MS: i64 = 24 * 60 * 60 * 1_000;

pub type Target = [u8; 20];

/// One message in an index. `cursor` is the sender's own number for it.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Entry {
    pub cursor: i64,
    pub chunks: Vec<Target>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct Index {
    /// Cursors out of the other side's index that have arrived.
    pub acks: Vec<i64>,
    pub entries: Vec<Entry>,
}

impl Index {
    /// False if it is full.
    pub fn push(&mut self, entry: Entry) -> bool {
        self.entries.push(entry);
        let fits = self.encode().len() <= MAX_ITEM - SEALED;
        if !fits {
            self.entries.pop();
        }
        fits
    }

    pub fn encode(&self) -> Vec<u8> {
        let acks = &self.acks[..self.acks.len().min(MAX_ACKS)];
        let mut out = vec![acks.len() as u8];
        out.extend(acks.iter().flat_map(|a| a.to_be_bytes()));
        for entry in &self.entries {
            out.extend(entry.cursor.to_be_bytes());
            out.push(entry.chunks.len() as u8);
            out.extend(entry.chunks.iter().flatten());
        }
        out
    }

    fn decode(mut bytes: &[u8]) -> Option<Self> {
        let mut index = Self::default();
        let (&count, rest) = bytes.split_first()?;
        bytes = rest;
        for _ in 0..count {
            let (ack, rest) = bytes.split_first_chunk()?;
            index.acks.push(i64::from_be_bytes(*ack));
            bytes = rest;
        }
        while !bytes.is_empty() {
            let (cursor, rest) = bytes.split_first_chunk()?;
            let (&count, rest) = rest.split_first()?;
            let (chunks, rest) = rest.split_at_checked(usize::from(count) * 20)?;
            if !(1..=MAX_CHUNKS).contains(&count.into()) {
                return None;
            }
            index.entries.push(Entry {
                cursor: i64::from_be_bytes(*cursor),
                chunks: chunks.as_chunks().0.to_vec(),
            });
            bytes = rest;
        }
        Some(index)
    }
}

/// What BEP 44 signs, without a salt.
fn signable(seq: i64, value: &[u8]) -> Vec<u8> {
    [format!("3:seqi{seq}e1:v{}:", value.len()).as_bytes(), value].concat()
}

/// Address of an item that is not signed.
pub fn target(value: &[u8]) -> Target {
    let mut hash = sha1_smol::Sha1::new();
    hash.update(format!("{}:", value.len()).as_bytes());
    hash.update(value);
    hash.digest().bytes()
}

/// One request to the DHT. The bytes may come from a friend's phone, so they are checked.
#[derive(Debug, Clone, PartialEq, Eq)]
pub enum Request {
    GetIndex([u8; 32]),
    GetChunk(Target),
    PutIndex { key: [u8; 32], item: SignedItem },
    PutChunk(Vec<u8>),
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct SignedItem {
    pub seq: i64,
    pub signature: [u8; 64],
    pub value: Vec<u8>,
}

impl SignedItem {
    pub fn to_bytes(&self) -> Vec<u8> {
        [&self.seq.to_be_bytes()[..], &self.signature, &self.value].concat()
    }

    /// `None` unless `key` signed it.
    pub fn from_bytes(key: &[u8; 32], bytes: &[u8]) -> Option<Self> {
        let (seq, rest) = bytes.split_first_chunk()?;
        let (signature, value) = rest.split_first_chunk()?;
        let seq = i64::from_be_bytes(*seq);
        if value.is_empty() || value.len() > MAX_ITEM {
            return None;
        }
        VerifyingKey::from_bytes(key)
            .ok()?
            .verify_strict(&signable(seq, value), &Signature::from_bytes(signature))
            .ok()?;
        Some(Self {
            seq,
            signature: *signature,
            value: value.to_vec(),
        })
    }
}

impl Request {
    pub fn to_bytes(&self) -> Vec<u8> {
        match self {
            Self::GetIndex(key) => [&[0][..], key].concat(),
            Self::GetChunk(target) => [&[1][..], target].concat(),
            Self::PutIndex { key, item } => [&[2][..], key, &item.to_bytes()].concat(),
            Self::PutChunk(value) => [&[3][..], value].concat(),
        }
    }

    pub fn from_bytes(bytes: &[u8]) -> Option<Self> {
        let (kind, rest) = bytes.split_first()?;
        Some(match kind {
            0 => Self::GetIndex(rest.try_into().ok()?),
            1 => Self::GetChunk(rest.try_into().ok()?),
            2 => {
                let (key, item) = rest.split_first_chunk()?;
                let item = SignedItem::from_bytes(key, item)?;
                Self::PutIndex { key: *key, item }
            }
            3 if (1..=MAX_ITEM).contains(&rest.len()) => Self::PutChunk(rest.to_vec()),
            _ => return None,
        })
    }
}

impl MailKeys {
    fn signer(&self) -> SigningKey {
        SigningKey::from_bytes(&self.signing)
    }

    /// Where the DHT keeps the index.
    pub fn address(&self) -> [u8; 32] {
        self.signer().verifying_key().to_bytes()
    }

    pub fn write(&self, index: &Index, seq: i64) -> crate::crypto::Result<Request> {
        let value = seal(&self.sealing, b"mail-index", &index.encode())?;
        let signature = self.signer().sign(&signable(seq, &value)).to_bytes();
        Ok(Request::PutIndex {
            key: self.address(),
            item: SignedItem {
                seq,
                signature,
                value,
            },
        })
    }

    /// `None` if it is not theirs or is damaged.
    pub fn read(&self, answer: &[u8]) -> Option<Index> {
        let item = SignedItem::from_bytes(&self.address(), answer)?;
        let plain: Zeroizing<Vec<u8>> = unseal(&self.sealing, b"mail-index", &item.value).ok()?;
        Index::decode(&plain)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::crypto::Identity;

    #[test]
    fn only_the_two_friends_share_an_address_that_changes_daily() {
        let [a, b, c] = [(); 3].map(|()| Identity::generate().unwrap());
        let keys = |me: &Identity, other: &Identity, sending, day| {
            me.mail_keys(&other.peer_id(), &other.x25519_public(), sending, day)
                .unwrap()
        };
        let sent = keys(&a, &b, true, 9);
        assert_eq!(sent.address(), keys(&b, &a, false, 9).address());
        for other in [
            keys(&a, &b, true, 10),
            keys(&a, &b, false, 9),
            keys(&a, &c, true, 9),
            keys(&c, &b, true, 9),
        ] {
            assert_ne!(sent.address(), other.address());
        }

        let mut index = Index {
            acks: vec![3, 4],
            entries: Vec::new(),
        };
        while index.push(Entry {
            cursor: 7,
            chunks: vec![[1; 20]; 2],
        }) {}
        assert!(index.entries.len() > 10);
        let request = sent.write(&index, 5).unwrap();
        let Some(Request::PutIndex { item, .. }) = Request::from_bytes(&request.to_bytes()) else {
            panic!("refused our own request");
        };
        assert!(item.value.len() <= MAX_ITEM);
        let stored = item.to_bytes();
        assert_eq!(keys(&b, &a, false, 9).read(&stored), Some(index));
        assert_eq!(keys(&c, &a, false, 9).read(&stored), None);
        for at in [0, 20, 90] {
            let mut bad = request.to_bytes();
            bad[33 + at] ^= 1;
            assert_eq!(Request::from_bytes(&bad), None, "byte {at}");
        }
    }

    #[test]
    fn hostile_requests_and_indexes_are_refused() {
        for bad in [
            &[][..],
            &[0, 1],
            &[1; 20],
            &[2; 50],
            &[3],
            &[3; 1_000],
            &[9, 1],
        ] {
            assert_eq!(Request::from_bytes(bad), None);
        }
        for bad in [&[][..], &[1], &[0, 1], &[0, 0, 0, 0, 0, 0, 0, 0, 1, 0]] {
            assert_eq!(Index::decode(bad), None);
        }
        // From the BEP 44 test vectors.
        let expected = "e5f96f6f38320f0f33959cb4d3d656452117aadb";
        let hex: String = target(b"Hello World!")
            .iter()
            .map(|b| format!("{b:02x}"))
            .collect();
        assert_eq!(hex, expected);
    }
}
