//! Failover to the internet: which friends are out of range, and the mailboxes used for them.

use std::collections::HashMap;
use std::sync::{Arc, Mutex};

use mainline::{Dht, MutableItem};

use super::{Core, CoreError, Result, lock};
use crate::crypto::{Envelope, PeerId, sha256};
use crate::db::Delivery;
use crate::mail::{
    DAY_MS, Entry, Index, MAX_CHUNKS, MAX_ITEM, Request, SignedItem, Target, target,
};

/// The DHT forgets items after about 2 hours.
const RENEW_MS: i64 = 45 * 60_000;
/// A friend who went offline before midnight (UTC) left the last index under yesterday's key.
const YESTERDAY_MS: i64 = 3 * 60 * 60_000;

/// How messages reach a friend right now.
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
#[expect(clippy::enum_variant_names, reason = "says exactly this")]
pub enum Reach {
    LocalMesh,
    /// The link was lost a moment ago and often comes back by itself.
    MeshOutOfReach,
    InternetSync,
    Queued,
}

/// Takes one request to the DHT, directly or through a friend's phone. Blocks.
#[uniffi::export(with_foreign)]
pub trait MailCarrier: Send + Sync {
    /// Empty if there is no such item. `None` if the DHT cannot be reached.
    fn perform(&self, request: Vec<u8>) -> Option<Vec<u8>>;
}

#[derive(Debug, Clone, Default, PartialEq, Eq, uniffi::Record)]
pub struct MailReport {
    /// Something arrived or was confirmed.
    pub changed: bool,
    /// Messages of ours still wait to be fetched.
    pub pending: bool,
    /// A friend just went out of range, so ask again soon.
    pub grace: bool,
    /// The DHT could not be reached.
    pub failed: bool,
}

#[derive(Default)]
pub(super) struct Links {
    open: HashMap<PeerId, u32>,
    lost_at: HashMap<PeerId, i64>,
    started_at: i64,
}

impl Links {
    pub(super) fn new(started_at: i64) -> Self {
        Self {
            started_at,
            ..Self::default()
        }
    }
}

#[derive(Default)]
pub(super) struct Mail {
    ready: bool,
    grace_ms: i64,
    /// Items that the DHT should still have, and since when.
    stored: HashMap<[u8; 32], i64>,
    /// Where the last round stopped, if there are too many friends for one.
    turn: usize,
}

enum Stop {
    Unreachable,
    Failed(CoreError),
}

impl<E: Into<CoreError>> From<E> for Stop {
    fn from(e: E) -> Self {
        Self::Failed(e.into())
    }
}

/// One round: what it may still do, and what came of it.
struct Round<'a> {
    carrier: &'a dyn MailCarrier,
    left: u32,
    report: MailReport,
}

impl Round<'_> {
    fn ask(&mut self, request: &Request) -> std::result::Result<Vec<u8>, Stop> {
        self.left = self.left.saturating_sub(1);
        self.carrier
            .perform(request.to_bytes())
            .ok_or(Stop::Unreachable)
    }

    /// `None` if a chunk is missing or damaged, or the round is used up.
    fn fetch(&mut self, chunks: &[Target]) -> std::result::Result<Option<Vec<u8>>, Stop> {
        let mut whole = Vec::new();
        for chunk in chunks {
            if self.left == 0 {
                return Ok(None);
            }
            let part = self.ask(&Request::GetChunk(*chunk))?;
            if target(&part) != *chunk {
                return Ok(None);
            }
            whole.extend(part);
        }
        Ok(Some(whole))
    }
}

#[uniffi::export]
impl Core {
    /// Whether the user allows the DHT and there is a way to it. A friend counts as gone
    /// `grace_ms` after the last link closed, so a short gap changes nothing.
    pub fn set_mail(&self, ready: bool, grace_ms: u32) {
        let mut mail = lock(&self.mail);
        mail.ready = ready;
        mail.grace_ms = grace_ms.into();
    }

    /// One round for all friends who are out of range: fetches what is new, confirms it, and
    /// leaves our waiting texts. Blocks for seconds to minutes. Files wait for the mesh.
    pub fn sync_mail(&self, carrier: Arc<dyn MailCarrier>, now: i64) -> Result<MailReport> {
        let (friends, limits) = {
            let private = lock(&self.private);
            let friends: Vec<_> = private.peers()?.into_iter().filter(|p| p.trusted).collect();
            (friends, lock(&self.shared).limits())
        };
        let mut round = Round {
            carrier: &*carrier,
            left: limits.max_concurrent_transfers * 32,
            report: MailReport::default(),
        };
        let reach = |peer: &PeerId| self.reach(peer, now);
        round.report.grace = friends
            .iter()
            .any(|p| reach(&p.id) == Reach::MeshOutOfReach);
        let away: Vec<_> = friends
            .iter()
            .filter(|p| reach(&p.id) == Reach::InternetSync)
            .collect();
        let start = {
            let mut mail = lock(&self.mail);
            mail.stored
                .retain(|_, at| (0..RENEW_MS).contains(&now.saturating_sub(*at)));
            mail.turn % away.len().max(1)
        };
        for (done, peer) in away.iter().cycle().skip(start).take(away.len()).enumerate() {
            if round.left == 0 {
                lock(&self.mail).turn = start + done;
                break;
            }
            // They may have come back while the others were served.
            if reach(&peer.id) != Reach::InternetSync {
                continue;
            }
            match self.sync_friend(&mut round, &peer.id, &peer.x25519_public, now) {
                Ok(()) => {}
                Err(Stop::Unreachable) => {
                    round.report.failed = true;
                    break;
                }
                Err(Stop::Failed(e)) => return Err(e),
            }
        }
        Ok(round.report)
    }
}

impl Core {
    pub(super) fn link_opened(&self, peer: PeerId) {
        *lock(&self.links).open.entry(peer).or_default() += 1;
    }

    pub(super) fn link_closed(&self, peer: PeerId, now: i64) {
        let mut links = lock(&self.links);
        let left = links.open.entry(peer).or_default();
        *left = left.saturating_sub(1);
        if *left == 0 {
            links.open.remove(&peer);
            links.lost_at.insert(peer, now);
        }
    }

    pub(super) fn reach(&self, peer: &PeerId, now: i64) -> Reach {
        let lost_at = {
            let links = lock(&self.links);
            if links.open.contains_key(peer) {
                return Reach::LocalMesh;
            }
            *links.lost_at.get(peer).unwrap_or(&links.started_at)
        };
        let paused = lock(&self.shared).files_paused();
        let mail = lock(&self.mail);
        if now.saturating_sub(lost_at) < mail.grace_ms {
            Reach::MeshOutOfReach
        } else if mail.ready && !paused {
            Reach::InternetSync
        } else {
            Reach::Queued
        }
    }

    /// Reads first, so that one index both confirms and sends. No lock is held while waiting.
    fn sync_friend(
        &self,
        round: &mut Round,
        peer: &PeerId,
        x25519: &[u8; 32],
        now: i64,
    ) -> std::result::Result<(), Stop> {
        let day = now.div_euclid(DAY_MS);
        let theirs = {
            let mut found = None;
            for day in [day, day - 1] {
                if found.is_some()
                    || day < now.div_euclid(DAY_MS) && now.rem_euclid(DAY_MS) > YESTERDAY_MS
                {
                    break;
                }
                let keys = self.identity.mail_keys(peer, x25519, false, day)?;
                found = keys.read(&round.ask(&Request::GetIndex(keys.address()))?);
            }
            found.unwrap_or_default()
        };
        self.settle_mail(peer, &theirs.acks, round)?;

        let known = lock(&self.private).mail_received(peer)?;
        let mut received = Vec::new();
        let mut fetched = Vec::new();
        for entry in &theirs.entries {
            if !known.contains(&entry.cursor) {
                let Some(bytes) = round.fetch(&entry.chunks)? else {
                    continue;
                };
                fetched.push((entry.cursor, bytes));
            } else {
                received.push(entry.cursor);
            }
        }
        {
            let private = lock(&self.private);
            private.atomic(|| {
                for (cursor, bytes) in fetched {
                    // The mesh may have brought it already; then this changes nothing.
                    let taken = Envelope::from_bytes(bytes)
                        .is_ok_and(|e| self.receive_into(&private, &e, now).is_ok());
                    if taken {
                        received.push(cursor);
                        round.report.changed = true;
                    }
                }
                received.sort_unstable();
                if received != known {
                    private.set_mail_received(peer, &received)?;
                }
                Ok::<_, CoreError>(())
            })?;
        }

        let mut ours = Index {
            acks: received,
            entries: Vec::new(),
        };
        let mut listed = Vec::new();
        let waiting = lock(&self.private).mail_outgoing(peer)?;
        for (cursor, outbox_id) in waiting {
            // Expired, or delivered over the mesh just now.
            let Some(item) = lock(&self.shared).lkq_item(outbox_id)? else {
                continue;
            };
            if item.expires_at <= now || item.payload.len() > MAX_CHUNKS * MAX_ITEM {
                continue;
            }
            let chunks: Vec<_> = item.payload.chunks(MAX_ITEM).collect();
            let entry = Entry {
                cursor,
                chunks: chunks.iter().map(|c| target(c)).collect(),
            };
            if round.left <= chunks.len() as u32 || !ours.push(entry) {
                break;
            }
            for chunk in chunks {
                self.store(
                    round,
                    sha256(&[chunk]),
                    &Request::PutChunk(chunk.to_vec()),
                    now,
                )?;
            }
            listed.push(outbox_id);
        }
        round.report.pending |= !listed.is_empty();

        let (seq, was_listed) = lock(&self.private).mail_state(peer)?;
        let empty = ours.acks.is_empty() && ours.entries.is_empty();
        if empty && !was_listed {
            return Ok(());
        }
        let keys = self.identity.mail_keys(peer, x25519, true, day)?;
        let seq = (seq + 1).max(now / 1_000);
        let content = sha256(&[&keys.address(), &ours.encode()]);
        if self.store(round, content, &keys.write(&ours, seq)?, now)? {
            lock(&self.private).set_mail_state(peer, seq, !empty)?;
        }
        let private = lock(&self.private);
        private.atomic(|| {
            for outbox_id in listed {
                private.set_delivery_by_outbox(outbox_id, Delivery::Sent)?;
            }
            Ok(())
        })
    }

    /// Stores an item unless the DHT should still have it. True if it was stored now.
    fn store(
        &self,
        round: &mut Round,
        content: [u8; 32],
        request: &Request,
        now: i64,
    ) -> std::result::Result<bool, Stop> {
        if lock(&self.mail).stored.contains_key(&content) {
            return Ok(false);
        }
        round.ask(request)?;
        lock(&self.mail).stored.insert(content, now);
        Ok(true)
    }

    /// They have these, so they leave the queue.
    fn settle_mail(&self, peer: &PeerId, acks: &[i64], round: &mut Round) -> Result<()> {
        let private = lock(&self.private);
        let shared = lock(&self.shared);
        let mut arrived = private.mail_outgoing(peer)?;
        arrived.retain(|(cursor, _)| acks.contains(cursor));
        if arrived.is_empty() {
            return Ok(());
        }
        let arrived: Vec<_> = arrived
            .into_iter()
            .map(|(_, outbox_id)| outbox_id)
            .collect();
        private.atomic(|| {
            for &outbox_id in &arrived {
                private.set_delivery_by_outbox(outbox_id, Delivery::Delivered)?;
                private.end_signal(outbox_id)?;
            }
            Ok::<_, CoreError>(())
        })?;
        round.report.changed = true;
        Ok(shared.ack_lkq_all(&arrived)?)
    }
}

/// This phone's own way into the DHT. It only asks and never answers others. Drop it when a
/// round is over: it keeps a socket and a thread.
#[derive(uniffi::Object)]
pub struct DhtNode(Mutex<Dht>);

#[uniffi::export]
impl DhtNode {
    /// `None` if there is no network.
    #[uniffi::constructor]
    pub fn open() -> Result<Arc<Self>> {
        let dht = Dht::client().map_err(|_| CoreError::NoDht)?;
        Ok(Arc::new(Self(Mutex::new(dht))))
    }

    /// See [`MailCarrier::perform`]. The request may come from a friend, so it is checked.
    #[expect(
        deprecated,
        reason = "the calls block on purpose; the async ones need a runtime"
    )]
    pub fn perform(&self, request: Vec<u8>) -> Option<Vec<u8>> {
        let request = Request::from_bytes(&request)?;
        let dht = lock(&self.0).clone();
        match request {
            Request::GetIndex(key) => match dht.get_mutable_most_recent(&key, None) {
                Some(found) => Some(
                    [
                        &found.seq().to_be_bytes()[..],
                        found.signature(),
                        found.value(),
                    ]
                    .concat(),
                ),
                None => dht.bootstrapped().then(Vec::new),
            },
            Request::GetChunk(target) => match dht.get_immutable(target.into()) {
                Some(found) => Some(found.into_vec()),
                None => dht.bootstrapped().then(Vec::new),
            },
            Request::PutIndex { key, item } => {
                let SignedItem {
                    seq,
                    signature,
                    value,
                } = item;
                let item = MutableItem::new_signed_unchecked(key, signature, &value, seq, None);
                dht.put_mutable(item, None).ok().map(|_| Vec::new())
            }
            Request::PutChunk(value) => dht.put_immutable(&value).ok().map(|_| Vec::new()),
        }
    }
}

#[cfg(test)]
mod tests {
    use super::super::tests::{dir, open, profile};
    use super::*;
    use crate::crypto::Envelope;
    use crate::device::PowerMode;
    use crate::ffi::link::Link;

    const MINUTE: i64 = 60_000;
    const GRACE: u32 = 60_000;

    /// Stands in for the DHT and for the gateways in front of it. Keeps everything it sees.
    #[derive(Default)]
    struct FakeDht {
        items: Mutex<HashMap<Vec<u8>, Vec<u8>>>,
        seen: Mutex<Vec<Vec<u8>>>,
        down: Mutex<bool>,
    }

    impl MailCarrier for FakeDht {
        fn perform(&self, request: Vec<u8>) -> Option<Vec<u8>> {
            if *lock(&self.down) {
                return None;
            }
            lock(&self.seen).push(request.clone());
            let mut items = lock(&self.items);
            let found = |key: &[u8]| items.get(key).cloned().unwrap_or_default();
            match Request::from_bytes(&request).expect("a valid request") {
                Request::GetIndex(key) => return Some(found(&key)),
                Request::GetChunk(target) => return Some(found(&target)),
                Request::PutIndex { key, item } => {
                    let old = found(&key);
                    let newer = old.is_empty() || old[..8] < item.seq.to_be_bytes()[..];
                    assert!(newer, "the DHT refuses old sequence numbers");
                    items.insert(key.to_vec(), item.to_bytes());
                }
                Request::PutChunk(value) => {
                    items.insert(target(&value).to_vec(), value);
                }
            }
            Some(Vec::new())
        }
    }

    impl FakeDht {
        fn requests(&self) -> usize {
            std::mem::take(&mut *lock(&self.seen)).len()
        }
    }

    fn friends(name: &str) -> (Arc<Core>, Arc<Core>, String, String) {
        let (a, b) = (
            open(&dir(&format!("{name}-a"))),
            open(&dir(&format!("{name}-b"))),
        );
        let to_b = a.add_contact(b.contact_code(), "Bob".into(), 0).unwrap();
        let to_a = b.add_contact(a.contact_code(), "Alice".into(), 0).unwrap();
        for phone in [&a, &b] {
            phone.set_mail(true, GRACE);
        }
        (a, b, to_b, to_a)
    }

    fn link(a: &Arc<Core>, b: &Arc<Core>) -> (Arc<Link>, Arc<Link>) {
        (
            a.clone().open_link(true, 500).unwrap(),
            b.clone().open_link(false, 500).unwrap(),
        )
    }

    fn run(a: &Link, b: &Link, now: i64) {
        loop {
            let mut quiet = true;
            for (from, to) in [(a, b), (b, a)] {
                while let Some(packet) = from.next_packet(now).unwrap() {
                    to.receive(packet, now).unwrap();
                    quiet = false;
                }
            }
            if quiet {
                return;
            }
        }
    }

    fn texts(core: &Core, now: i64) -> Vec<(String, Delivery)> {
        let chat = core.chats(now).unwrap().remove(0);
        chat.messages
            .into_iter()
            .map(|m| (m.text, m.delivery))
            .collect()
    }

    fn reach(core: &Core, now: i64) -> Reach {
        core.status(now).unwrap().peers[0].reach
    }

    fn strs(texts: &[(String, Delivery)]) -> Vec<&str> {
        texts.iter().map(|(t, _)| t.as_str()).collect()
    }

    #[test]
    fn messages_fail_over_to_the_internet_and_back_without_duplicates() {
        let (a, b, to_b, to_a) = friends("mail");
        let dht = Arc::new(FakeDht::default());
        let (la, lb) = link(&a, &b);
        run(&la, &lb, 0);
        a.send_message(to_b.clone(), "over the mesh".into(), 0)
            .unwrap();
        run(&la, &lb, 0);
        assert_eq!(
            (reach(&a, 0), reach(&b, 0)),
            (Reach::LocalMesh, Reach::LocalMesh)
        );
        // Nobody uses the internet for a friend who is here.
        assert_eq!(a.sync_mail(dht.clone(), 0).unwrap(), MailReport::default());
        assert_eq!(dht.requests(), 0);

        // B leaves. A short gap changes nothing.
        drop((la, lb));
        for n in 1..=3 {
            a.send_message(to_b.clone(), format!("far {n}"), n).unwrap();
        }
        assert_eq!(reach(&a, 10), Reach::MeshOutOfReach);
        assert!(a.sync_mail(dht.clone(), 10).unwrap().grace);
        assert_eq!(dht.requests(), 0);
        let now = 2 * MINUTE;
        assert_eq!(reach(&a, now), Reach::InternetSync);
        assert!(a.sync_mail(dht.clone(), now).unwrap().pending);
        assert!(
            texts(&a, now)[1..]
                .iter()
                .all(|(_, d)| *d == Delivery::Sent)
        );
        // All three in one go: one look, three chunks, one index. Then nothing to repeat.
        assert!(dht.requests() <= 6);
        a.sync_mail(dht.clone(), now + 1).unwrap();
        assert!(dht.requests() <= 2);

        // One of them also arrives over the restored mesh, before B looks in the mailbox.
        let second = {
            let outbox_id = lock(&a.private)
                .mail_outgoing(&b.identity.peer_id())
                .unwrap()[1]
                .1;
            lock(&a.shared)
                .lkq_item(outbox_id)
                .unwrap()
                .unwrap()
                .payload
        };
        let envelope = Envelope::from_bytes(second).unwrap();
        b.receive_envelope(&envelope, now).unwrap();
        let report = b.sync_mail(dht.clone(), now + 2).unwrap();
        assert!(report.changed && !report.pending);
        let mut got = texts(&b, now + 2);
        got.sort_by(|a, b| a.0.cmp(&b.0));
        assert_eq!(strs(&got), ["far 1", "far 2", "far 3", "over the mesh"]);

        // B's answer and its confirmation travel together.
        b.send_message(to_a, "back".into(), now + 3).unwrap();
        b.sync_mail(dht.clone(), now + 3).unwrap();
        assert!(a.sync_mail(dht.clone(), now + 4).unwrap().changed);
        assert!(
            texts(&a, now + 4)
                .iter()
                .all(|(_, d)| *d == Delivery::Delivered)
        );
        assert_eq!(a.status(now + 4).unwrap().counts.queued_messages, 0);
        // Old news stays old.
        for phone in [&b, &a, &b] {
            phone.sync_mail(dht.clone(), now + 5).unwrap();
        }

        // Both are back: the mesh takes over at once and has nothing left to send.
        let (la, lb) = link(&a, &b);
        run(&la, &lb, now + 6);
        assert_eq!(reach(&a, now + 6), Reach::LocalMesh);
        dht.requests();
        a.sync_mail(dht.clone(), now + 6).unwrap();
        assert_eq!(dht.requests(), 0);
        assert_eq!((texts(&a, now + 6).len(), texts(&b, now + 6).len()), (5, 5));
    }

    #[test]
    fn reactions_and_replies_go_through_the_mailbox_after_texts() {
        let (a, b, to_b, to_a) = friends("mail-signals");
        let dht = Arc::new(FakeDht::default());
        a.send_message(to_b.clone(), "first".into(), 1).unwrap();
        let (la, lb) = link(&a, &b);
        run(&la, &lb, 1);
        drop((la, lb));
        let now = 2 * MINUTE;
        let first = b.chats(now).unwrap()[0].messages[0].id.clone();
        b.react(first.clone(), "👍".into(), now).unwrap();
        b.send_reply(to_a, "answer".into(), Some(first.clone()), now)
            .unwrap();
        let waiting = lock(&b.private)
            .mail_outgoing(&a.identity.peer_id())
            .unwrap();
        let order: Vec<_> = waiting.iter().map(|(cursor, _)| cursor.signum()).collect();
        assert_eq!(order, [1, -1, -1]);
        b.sync_mail(dht.clone(), now).unwrap();
        a.sync_mail(dht.clone(), now + 1).unwrap();
        let got = a.chats(now + 1).unwrap().remove(0).messages;
        assert_eq!(got[0].their_reaction.as_deref(), Some("👍"));
        assert_eq!(got[1].reply_to, Some(first));
        b.sync_mail(dht, now + 2).unwrap();
        assert_eq!(lock(&b.private).queued_signals().unwrap(), 0);
    }

    #[test]
    fn carriers_learn_nothing_and_their_failures_lose_nothing() {
        let (a, b, to_b, _) = friends("carrier");
        let dht = Arc::new(FakeDht::default());
        let now = 2 * MINUTE;
        let long = "a secret plan ".repeat(200);
        a.send_message(to_b.clone(), long.clone(), now).unwrap();
        // Too big for a mailbox: waits for the mesh and holds nobody up.
        a.send_message(to_b.clone(), "x".repeat(20_000), now)
            .unwrap();
        a.send_message(to_b, "short".into(), now).unwrap();
        *lock(&dht.down) = true;
        assert!(a.sync_mail(dht.clone(), now).unwrap().failed);
        assert!(texts(&a, now).iter().all(|(_, d)| *d == Delivery::Queued));
        *lock(&dht.down) = false;
        a.sync_mail(dht.clone(), now).unwrap();

        let ids = [&a, &b].map(|p| (p.identity.peer_id(), p.identity.x25519_public()));
        for request in lock(&dht.seen).iter() {
            let has = |needle: &[u8]| request.windows(needle.len()).any(|w| w == needle);
            assert!(!has(b"secret plan") && !has(b"short"));
            assert!(ids.iter().all(|(id, key)| !has(id) && !has(key)));
        }
        // The DHT lost a chunk: that message is not confirmed and comes once it is back.
        let lost = {
            let mut items = lock(&dht.items);
            let key = items
                .iter()
                .find(|(k, v)| k.len() == 20 && v.len() == MAX_ITEM);
            let key = key.unwrap().0.clone();
            (key.clone(), items.remove(&key).unwrap())
        };
        b.sync_mail(dht.clone(), now).unwrap();
        assert_eq!(strs(&texts(&b, now)), ["short"]);
        lock(&dht.items).insert(lost.0, lost.1);
        b.sync_mail(dht.clone(), now + 1).unwrap();
        assert!(
            strs(&texts(&b, now)).contains(&long.trim())
                || strs(&texts(&b, now)).contains(&long.as_str())
        );
        a.sync_mail(dht, now + 2).unwrap();
        let states: Vec<_> = texts(&a, now + 2).into_iter().map(|(_, d)| d).collect();
        assert_eq!(
            states,
            [Delivery::Delivered, Delivery::Queued, Delivery::Delivered]
        );
    }

    #[test]
    fn off_or_saving_power_means_no_requests() {
        let (a, b, to_b, _) = friends("quiet");
        let dht = Arc::new(FakeDht::default());
        let now = 2 * MINUTE;
        a.send_message(to_b, "hi".into(), now).unwrap();
        a.set_mail(false, GRACE);
        assert_eq!(reach(&a, now), Reach::Queued);
        a.sync_mail(dht.clone(), now).unwrap();
        a.set_mail(true, GRACE);
        let mut saving = profile();
        saving.power_mode = PowerMode::Conservation;
        a.set_profile(saving, now).unwrap();
        assert_eq!(reach(&a, now), Reach::Queued);
        a.sync_mail(dht.clone(), now).unwrap();
        assert_eq!(dht.requests(), 0);

        // Written before midnight, read after it.
        a.set_profile(profile(), now).unwrap();
        a.sync_mail(dht.clone(), DAY_MS - MINUTE).unwrap();
        b.sync_mail(dht.clone(), DAY_MS + MINUTE).unwrap();
        assert_eq!(strs(&texts(&b, DAY_MS + MINUTE)), ["hi"]);
        // Kept alive for a friend who stays away.
        dht.requests();
        a.sync_mail(dht.clone(), DAY_MS + RENEW_MS).unwrap();
        assert!(dht.requests() >= 2);
    }

    /// Talks to the real DHT with random data. Run it by name.
    #[test]
    #[ignore = "needs the internet"]
    fn the_real_dht_keeps_items() {
        let (a, b, to_b, _) = friends("live");
        struct Live(Arc<DhtNode>);
        impl MailCarrier for Live {
            fn perform(&self, request: Vec<u8>) -> Option<Vec<u8>> {
                self.0.perform(request)
            }
        }
        let now = 2 * MINUTE;
        a.send_message(to_b, "over the real DHT".into(), now)
            .unwrap();
        let sent = a
            .sync_mail(Arc::new(Live(DhtNode::open().unwrap())), now)
            .unwrap();
        assert!(sent.pending && !sent.failed);
        let got = b
            .sync_mail(Arc::new(Live(DhtNode::open().unwrap())), now)
            .unwrap();
        assert!(got.changed);
        assert_eq!(strs(&texts(&b, now)), ["over the real DHT"]);
    }
}
