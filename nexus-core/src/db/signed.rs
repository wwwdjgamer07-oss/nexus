//! Records that carry an Ed25519 signature and are checked again on every write.

use crate::crypto::{Hash, Identity, PeerId, Purpose, Result, Signature, sha256, verify};

use super::Id;

/// A community document. `author_id` and `key` together identify it across versions.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct CommunityDoc {
    pub author_id: PeerId,
    pub key: Id,
    pub version: u32,
    pub updated_at: i64,
    pub title: String,
    pub body: String,
    pub signature: Signature,
}

impl CommunityDoc {
    pub fn sign(
        author: &Identity,
        key: Id,
        version: u32,
        updated_at: i64,
        title: String,
        body: String,
    ) -> Self {
        let mut doc = Self {
            author_id: author.peer_id(),
            key,
            version,
            updated_at,
            title,
            body,
            signature: [0; 64],
        };
        doc.signature = author.sign(Purpose::Document, &doc.encode());
        doc
    }

    /// Derived from the author, so nobody can claim or overwrite another author's ID.
    pub fn id(&self) -> Hash {
        sha256(&[&self.author_id, &self.key])
    }

    pub fn verify(&self) -> Result<()> {
        verify(
            &self.author_id,
            Purpose::Document,
            &self.encode(),
            &self.signature,
        )
    }

    /// The signed bytes, also used as the quarantine payload:
    /// key, version, updated_at, title length, title, body. Integers are big-endian.
    pub fn encode(&self) -> Vec<u8> {
        [
            &self.key[..],
            &self.version.to_be_bytes(),
            &self.updated_at.to_be_bytes(),
            &(self.title.len() as u32).to_be_bytes(),
            self.title.as_bytes(),
            self.body.as_bytes(),
        ]
        .concat()
    }

    /// `None` if malformed. The signature is not checked here.
    pub fn decode(author_id: PeerId, signature: Signature, payload: &[u8]) -> Option<Self> {
        let (key, rest) = payload.split_first_chunk()?;
        let (version, rest) = rest.split_first_chunk()?;
        let (updated_at, rest) = rest.split_first_chunk()?;
        let (title_len, rest) = rest.split_first_chunk()?;
        let (title, body) = rest.split_at_checked(u32::from_be_bytes(*title_len) as usize)?;
        Some(Self {
            author_id,
            key: *key,
            version: u32::from_be_bytes(*version),
            updated_at: i64::from_be_bytes(*updated_at),
            title: String::from_utf8(title.to_vec()).ok()?,
            body: String::from_utf8(body.to_vec()).ok()?,
            signature,
        })
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct GatewayBeacon {
    pub gateway_id: PeerId,
    pub signature: Signature,
    /// Not signed, because each relay raises it. Treat it as a hint.
    pub hops: u32,
    pub last_seen_at: i64,
    pub expires_at: i64,
}

impl GatewayBeacon {
    pub fn sign(gateway: &Identity, now: i64, expires_at: i64) -> Self {
        Self {
            gateway_id: gateway.peer_id(),
            signature: gateway.sign(Purpose::Beacon, &expires_at.to_be_bytes()),
            hops: 0,
            last_seen_at: now,
            expires_at,
        }
    }

    pub fn verify(&self) -> Result<()> {
        verify(
            &self.gateway_id,
            Purpose::Beacon,
            &self.expires_at.to_be_bytes(),
            &self.signature,
        )
    }
}
