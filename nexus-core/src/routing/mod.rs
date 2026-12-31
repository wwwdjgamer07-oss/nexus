//! PRoPHETv2 routing (RFC 6693) and the Data Coordinator.

use std::collections::HashMap;

use crate::crypto::PeerId;
use crate::db::{DbError, PrivateDb, Result, Route, SharedDb};

// RFC 6693 figure 3 defaults.
const P_ENCOUNTER_MAX: f64 = 0.7;
const P_ENCOUNTER_FIRST: f64 = 0.5;
const P_FIRST_THRESHOLD: f64 = 0.1;
const BETA: f64 = 0.9;
const GAMMA: f64 = 0.999;
const P_MAX: f64 = 1.0 - 0.01;
// Not set by the RFC; tune with field data. A single meeting is forgotten after about 27 hours.
const TYPICAL_INTERVAL_MS: f64 = 30.0 * 60_000.0;
const AGING_UNIT_MS: f64 = 60_000.0;

/// Peers can invent destinations, so the table is bounded.
const MAX_ROUTES: usize = 4_096;
/// Same threshold as Conservation mode.
const MIN_RELAY_BATTERY_PCT: u8 = 15;

/// What a connected peer reports about itself, plus the signal measured here.
#[derive(Debug, Clone, Copy)]
pub struct PeerStatus {
    pub battery_pct: u8,
    pub rssi_dbm: i16,
    pub free_buffer_bytes: u64,
}

impl PeerStatus {
    /// 0.5 (poor) to 1.0 (ideal): a weak relay is discounted, never ruled out here.
    fn quality(&self, payload_bytes: u64) -> f64 {
        let battery = f64::from(self.battery_pct.min(100)) / 100.0;
        // -90 dBm is barely usable, -50 dBm is excellent.
        let signal = ((f64::from(self.rssi_dbm) + 90.0) / 40.0).clamp(0.0, 1.0);
        let buffer = 1.0 - (payload_bytes as f64 / self.free_buffer_bytes.max(1) as f64).min(1.0);
        0.5 + (battery + signal + buffer) / 6.0
    }
}

/// Delivery predictabilities as seen from this device.
pub struct RoutingTable {
    own_id: PeerId,
    routes: HashMap<PeerId, Route>,
    aged_at: i64,
}

impl RoutingTable {
    pub fn load(db: &PrivateDb, own_id: PeerId, now: i64) -> Result<Self> {
        let (routes, aged_at) = db.routes()?;
        let mut table = Self {
            own_id,
            routes: routes.into_iter().map(|r| (r.peer_id, r)).collect(),
            aged_at: aged_at.unwrap_or(now),
        };
        table.age(now);
        Ok(table)
    }

    pub fn save(&self, db: &PrivateDb) -> Result<()> {
        db.save_routes(self.routes.values(), self.aged_at)
    }

    /// Chance of delivering to `dest`, 0 if unknown. Call [`Self::age`] first.
    pub fn predictability(&self, dest: &PeerId) -> f64 {
        self.routes.get(dest).map_or(0.0, |r| r.predictability)
    }

    /// Equation 2. Routes that fall below the threshold are dropped.
    pub fn age(&mut self, now: i64) {
        let units = now.saturating_sub(self.aged_at).max(0) as f64 / AGING_UNIT_MS;
        let factor = GAMMA.powf(units);
        self.routes.retain(|_, r| {
            r.predictability *= factor;
            r.predictability >= P_FIRST_THRESHOLD
        });
        self.aged_at = now;
    }

    /// Equation 1. Call once when a contact with `peer` starts.
    pub fn encounter(&mut self, peer: PeerId, now: i64) {
        self.age(now);
        if peer == self.own_id {
            return;
        }
        self.routes
            .entry(peer)
            .and_modify(|r| {
                // Quick reconnects are radio noise, so they add proportionally less.
                let elapsed = r
                    .last_encounter_at
                    .map_or(f64::INFINITY, |last| now.saturating_sub(last).max(0) as f64);
                let gain = P_ENCOUNTER_MAX * (elapsed / TYPICAL_INTERVAL_MS).min(1.0);
                r.predictability += (P_MAX - r.predictability).max(0.0) * gain;
                r.last_encounter_at = Some(now);
            })
            .or_insert(Route {
                peer_id: peer,
                predictability: P_ENCOUNTER_FIRST,
                last_encounter_at: Some(now),
            });
        self.trim();
    }

    /// Equation 3: learns destinations reachable through `via`. Call after
    /// [`Self::encounter`]. `received` is untrusted; invalid values are skipped.
    pub fn merge(&mut self, via: &PeerId, received: &[(PeerId, f64)]) {
        let p_via = self.predictability(via);
        for &(dest, p) in received.iter().take(MAX_ROUTES) {
            if dest == self.own_id || dest == *via || !(0.0..=1.0).contains(&p) {
                continue;
            }
            let transitive = p_via * p.min(P_MAX) * BETA;
            if transitive < P_FIRST_THRESHOLD {
                continue;
            }
            let route = self.routes.entry(dest).or_insert(Route {
                peer_id: dest,
                predictability: 0.0,
                last_encounter_at: None,
            });
            route.predictability = route.predictability.max(transitive);
        }
        self.trim();
    }

    /// The vector to send to a peer. Call [`Self::age`] first.
    pub fn summary(&self) -> Vec<(PeerId, f64)> {
        self.routes
            .values()
            .map(|r| (r.peer_id, r.predictability))
            .collect()
    }

    /// Whether to hand a payload for `dest` to the connected `peer`, whose own
    /// predictability for `dest` is `peer_p`.
    pub fn should_forward(
        &self,
        dest: &PeerId,
        peer: &PeerId,
        peer_p: f64,
        status: &PeerStatus,
        payload_bytes: u64,
    ) -> bool {
        if payload_bytes > status.free_buffer_bytes {
            return false;
        }
        if peer == dest {
            return true;
        }
        status.battery_pct >= MIN_RELAY_BATTERY_PCT
            && (P_FIRST_THRESHOLD..=1.0).contains(&peer_p)
            && peer_p * status.quality(payload_bytes) > self.predictability(dest)
    }

    /// Over the limit, keeps peers met in person first, then the best routes.
    fn trim(&mut self) {
        if self.routes.len() <= MAX_ROUTES {
            return;
        }
        let mut all: Vec<Route> = self.routes.drain().map(|(_, r)| r).collect();
        all.sort_by(|a, b| {
            (b.last_encounter_at
                .is_some()
                .cmp(&a.last_encounter_at.is_some()))
            .then(b.predictability.total_cmp(&a.predictability))
        });
        all.truncate(MAX_ROUTES);
        self.routes = all.into_iter().map(|r| (r.peer_id, r)).collect();
    }
}

#[derive(Debug, Default, Clone, Copy, PartialEq, Eq)]
pub struct ReviewReport {
    pub promoted: usize,
    /// Validly signed, but this version or a newer one is already stored.
    pub already_known: usize,
    pub rejected: usize,
    /// Validly signed, but the author or the store is out of space. Also marked rejected; the
    /// author can publish again later.
    pub over_quota: usize,
}

/// Data Coordinator: checks up to `limit` pending quarantine entries, oldest first.
/// Only documents with a valid author signature reach `community_docs`, and trusted peers get a
/// larger allowance. In Conservation mode this returns `IntelligencePaused` and entries stay
/// pending.
pub fn review_quarantine(
    private: &PrivateDb,
    shared: &SharedDb,
    limit: u32,
) -> Result<ReviewReport> {
    let mut report = ReviewReport::default();
    for (id, sender) in shared.pending_quarantine(limit)? {
        // The sender is only a claim here; approval fails unless its signature matches.
        match shared.approve_quarantine(id, private.is_trusted(&sender)?) {
            Ok(true) => report.promoted += 1,
            Ok(false) => report.already_known += 1,
            Err(DbError::InvalidSignature | DbError::MalformedDoc) => {
                shared.reject_quarantine(id)?;
                report.rejected += 1;
            }
            Err(DbError::AuthorOverAllowance(_) | DbError::CapExceeded { .. }) => {
                shared.reject_quarantine(id)?;
                report.over_quota += 1;
            }
            Err(other) => return Err(other),
        }
    }
    Ok(report)
}

#[cfg(test)]
mod tests {
    use super::*;

    const ME: PeerId = [0; 32];
    const B: PeerId = [1; 32];
    const C: PeerId = [2; 32];
    const MINUTE: i64 = 60_000;
    const GOOD: PeerStatus = PeerStatus {
        battery_pct: 100,
        rssi_dbm: -50,
        free_buffer_bytes: 1_000_000,
    };

    fn table() -> RoutingTable {
        RoutingTable {
            own_id: ME,
            routes: HashMap::new(),
            aged_at: 0,
        }
    }

    fn close(a: f64, b: f64) {
        assert!((a - b).abs() < 1e-9, "{a} != {b}");
    }

    #[test]
    fn encounters_follow_equation_1() {
        let mut t = table();
        t.encounter(B, 0);
        close(t.predictability(&B), 0.5);
        t.encounter(B, 0);
        close(t.predictability(&B), 0.5); // instant reconnect adds nothing
        t.encounter(B, 30 * MINUTE);
        let aged = 0.5 * 0.999f64.powi(30);
        close(t.predictability(&B), aged + (0.99 - aged) * 0.7);
        for i in 2..200 {
            t.encounter(B, i * 30 * MINUTE);
        }
        assert!(t.predictability(&B) <= P_MAX);
    }

    #[test]
    fn routes_age_out_and_survive_clock_rollback() {
        let mut t = table();
        t.encounter(B, 0);
        t.age(60 * MINUTE);
        close(t.predictability(&B), 0.5 * 0.999f64.powi(60));
        let before = t.predictability(&B);
        t.age(0);
        close(t.predictability(&B), before);
        t.age(48 * 60 * MINUTE);
        assert_eq!(t.predictability(&B), 0.0);
        assert!(t.summary().is_empty());
    }

    #[test]
    fn transitive_routes_follow_equation_3_and_ignore_bad_input() {
        let mut t = table();
        t.encounter(B, 0);
        t.merge(
            &B,
            &[
                (C, 0.8),
                (ME, 0.9),
                (B, 0.99),
                ([3; 32], f64::NAN),
                ([4; 32], 7.0),
                ([5; 32], -1.0),
            ],
        );
        close(t.predictability(&C), 0.5 * 0.8 * 0.9);
        close(t.predictability(&B), 0.5);
        assert_eq!(t.summary().len(), 2);
        t.merge(&B, &[(C, 0.3)]);
        close(t.predictability(&C), 0.36); // a worse route never lowers it
    }

    #[test]
    fn invented_destinations_cannot_push_out_met_peers() {
        let mut t = table();
        t.encounter(B, 0);
        for round in 0..3u8 {
            let fake: Vec<_> = (0..MAX_ROUTES as u32)
                .map(|i| {
                    let mut id = [round + 10; 32];
                    id[..4].copy_from_slice(&i.to_be_bytes());
                    (id, 1.0)
                })
                .collect();
            t.merge(&B, &fake);
        }
        assert_eq!(t.routes.len(), MAX_ROUTES);
        close(t.predictability(&B), 0.5);
    }

    #[test]
    fn forwarding_weighs_battery_signal_and_buffer() {
        let mut t = table();
        t.encounter(B, 0);
        t.merge(&B, &[(C, 0.8)]); // own chance of reaching C: 0.36
        let forward = |p, status: PeerStatus, bytes| t.should_forward(&C, &B, p, &status, bytes);

        assert!(forward(0.5, GOOD, 1_000));
        assert!(!forward(0.3, GOOD, 1_000), "peer is a worse carrier");
        assert!(!forward(f64::NAN, GOOD, 1_000));
        // Each factor alone is enough to tip a close decision.
        assert!(forward(0.4, GOOD, 1_000));
        assert!(!forward(
            0.4,
            PeerStatus {
                battery_pct: 20,
                ..GOOD
            },
            1_000
        ));
        assert!(!forward(
            0.4,
            PeerStatus {
                rssi_dbm: -88,
                ..GOOD
            },
            1_000
        ));
        assert!(!forward(
            0.4,
            PeerStatus {
                free_buffer_bytes: 1_100,
                ..GOOD
            },
            1_000
        ));

        let dying = PeerStatus {
            battery_pct: 14,
            ..GOOD
        };
        assert!(
            !forward(0.99, dying, 1_000),
            "no relaying through a low battery"
        );
        assert!(
            t.should_forward(&B, &B, 0.0, &dying, 1_000),
            "but still deliver to it"
        );
        assert!(!t.should_forward(&B, &B, 0.0, &GOOD, 2_000_000), "no room");
    }
}
