//! Reed-Solomon (4+2): any 4 of the 6 shards rebuild the object.

use reed_solomon_erasure::galois_8::ReedSolomon;

use crate::crypto::{Hash, PeerId, sha256};
use crate::db::ShardManifest;

pub const DATA_SHARDS: usize = 4;
pub const PARITY_SHARDS: usize = 2;
pub const TOTAL_SHARDS: usize = DATA_SHARDS + PARITY_SHARDS;

#[derive(Debug, thiserror::Error)]
pub enum ShardError {
    #[error("cannot shard an empty payload")]
    Empty,
    #[error("manifest is missing or inconsistent")]
    BadManifest,
    #[error("only {0} intact shards, {DATA_SHARDS} needed")]
    NotEnoughShards(usize),
    #[error("rebuilt object does not match its hash")]
    Corrupt,
    #[error("erasure coding failed: {0}")]
    Coding(#[from] reed_solomon_erasure::Error),
}

pub type Result<T> = std::result::Result<T, ShardError>;

#[derive(Debug, Clone)]
pub struct ShardedObject {
    /// SHA-256 of the payload.
    pub object_id: Hash,
    pub object_bytes: usize,
    /// Indexes 0-3 are data (zero-padded), 4-5 are parity.
    pub shards: Vec<Vec<u8>>,
}

// shortcut: the whole object is held in memory, split files into chunks before they pass ~64 MB
pub fn split(payload: &[u8]) -> Result<ShardedObject> {
    if payload.is_empty() {
        return Err(ShardError::Empty);
    }
    let shard_len = payload.len().div_ceil(DATA_SHARDS);
    let mut shards = vec![vec![0; shard_len]; TOTAL_SHARDS];
    for (shard, chunk) in shards.iter_mut().zip(payload.chunks(shard_len)) {
        shard[..chunk.len()].copy_from_slice(chunk);
    }
    ReedSolomon::new(DATA_SHARDS, PARITY_SHARDS)?.encode(&mut shards)?;
    Ok(ShardedObject {
        object_id: sha256(&[payload]),
        object_bytes: payload.len(),
        shards,
    })
}

impl ShardedObject {
    /// Rows for `SharedDb::insert_shards`. `None` = this device keeps that shard.
    pub fn manifests(&self, holders: [Option<PeerId>; TOTAL_SHARDS]) -> Vec<ShardManifest> {
        self.shards
            .iter()
            .zip(holders)
            .zip(0u8..)
            .map(|((shard, holder_id), shard_index)| ShardManifest {
                object_id: self.object_id,
                shard_index,
                object_bytes: self.object_bytes as i64,
                shard_bytes: shard.len() as i64,
                shard_hash: sha256(&[shard]),
                holder_id,
            })
            .collect()
    }
}

/// Rebuilds the payload. Shards that fail their manifest hash count as missing.
pub fn reconstruct(
    manifests: &[ShardManifest],
    mut shards: [Option<Vec<u8>>; TOTAL_SHARDS],
) -> Result<Vec<u8>> {
    let first = manifests.first().ok_or(ShardError::BadManifest)?;
    let object_bytes = usize::try_from(first.object_bytes).map_err(|_| ShardError::BadManifest)?;
    if object_bytes == 0
        || manifests
            .iter()
            .any(|m| m.object_id != first.object_id || m.object_bytes != first.object_bytes)
    {
        return Err(ShardError::BadManifest);
    }
    let shard_len = object_bytes.div_ceil(DATA_SHARDS);
    for (index, slot) in shards.iter_mut().enumerate() {
        let manifest = manifests
            .iter()
            .find(|m| usize::from(m.shard_index) == index);
        let intact = slot
            .as_ref()
            .zip(manifest)
            .is_some_and(|(shard, m)| shard.len() == shard_len && sha256(&[shard]) == m.shard_hash);
        if !intact {
            *slot = None;
        }
    }
    let intact = shards.iter().flatten().count();
    if intact < DATA_SHARDS {
        return Err(ShardError::NotEnoughShards(intact));
    }
    ReedSolomon::new(DATA_SHARDS, PARITY_SHARDS)?.reconstruct_data(&mut shards)?;
    let mut payload: Vec<u8> = shards
        .into_iter()
        .take(DATA_SHARDS)
        .flatten()
        .flatten()
        .collect();
    payload.truncate(object_bytes);
    if sha256(&[&payload]) != first.object_id {
        return Err(ShardError::Corrupt);
    }
    Ok(payload)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn slots(object: &ShardedObject) -> [Option<Vec<u8>>; TOTAL_SHARDS] {
        std::array::from_fn(|i| Some(object.shards[i].clone()))
    }

    #[test]
    fn any_two_shards_can_be_lost() {
        // Lengths around the 4-way split, including ones that leave empty data shards.
        for len in [1, 2, 3, 4, 5, 1_000, 4_097] {
            let payload: Vec<u8> = (0..len).map(|i| (i % 251) as u8 + 1).collect();
            let object = split(&payload).unwrap();
            let manifests = object.manifests([None; TOTAL_SHARDS]);
            for a in 0..TOTAL_SHARDS {
                for b in 0..TOTAL_SHARDS {
                    let mut left = slots(&object);
                    left[a] = None;
                    left[b] = None;
                    assert_eq!(
                        reconstruct(&manifests, left).unwrap(),
                        payload,
                        "len {len}, lost {a},{b}"
                    );
                }
            }
        }
    }

    #[test]
    fn corrupt_shards_count_as_missing() {
        let object = split(b"some shared document").unwrap();
        let manifests = object.manifests([None; TOTAL_SHARDS]);
        let mut left = slots(&object);
        left[0].as_mut().unwrap()[0] ^= 1;
        left[5] = Some(vec![]);
        assert_eq!(
            reconstruct(&manifests, left.clone()).unwrap(),
            b"some shared document"
        );
        left[1] = None;
        assert!(matches!(
            reconstruct(&manifests, left),
            Err(ShardError::NotEnoughShards(3))
        ));
    }

    #[test]
    fn empty_payload_and_mixed_manifests_are_refused() {
        assert!(matches!(split(b""), Err(ShardError::Empty)));
        let object = split(b"abc").unwrap();
        let mut manifests = object.manifests([None; TOTAL_SHARDS]);
        manifests[3].object_id = [0; 32];
        assert!(matches!(
            reconstruct(&manifests, slots(&object)),
            Err(ShardError::BadManifest)
        ));
    }
}
