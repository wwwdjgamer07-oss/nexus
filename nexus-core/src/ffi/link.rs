//! One connection to a nearby device, without the radio: Kotlin moves the packets, everything
//! else happens here, so session keys never leave Rust.
//!
//! Packet: one byte (1 = last part), then a part of a Noise message. Radios must deliver packets
//! in order; a lost or altered one breaks decryption and with it the link.
//! Noise messages after the handshake each hold one [`Frame`].

use std::collections::{HashMap, HashSet, VecDeque};
use std::sync::atomic::Ordering;
use std::sync::{Arc, Mutex};

use super::{Core, CoreError, MESSAGE_TTL_MS, Result, lock, to_hex};
use crate::crypto::{Envelope, Handshake, PeerId, Session};
use crate::db::{DbError, Delivery, GatewayBeacon};
use crate::routing::PeerStatus;

const VERSION: u8 = 1;
/// Bluetooth guarantees 20 bytes per packet; one is ours.
const MIN_PACKET: u32 = 20;
const MAX_HANDSHAKE: usize = 512;
const MAX_NOISE: usize = 65_535;
/// Best routes only: 7 kB, about a second over Bluetooth.
const MAX_HELLO_ROUTES: usize = 200;
const MAX_HELLO_BEACONS: usize = 16;
const MAX_HOPS: u32 = 32;
const HELLO_INTERVAL_MS: i64 = 5 * 60_000;
/// More frequent hellos are ignored; each one rewrites the stored routes.
const MIN_HELLO_INTERVAL_MS: i64 = 60_000;
const ACK_TIMEOUT_MS: i64 = 120_000;
/// Our own messages use 100.
const RELAY_PRIORITY: u8 = 50;
/// Wi-Fi reports no signal strength per peer.
const DEFAULT_RSSI: i16 = -70;

const HELLO: u8 = 1;
const BEACON: u8 = 2;
const MESSAGE: u8 = 3;
const ACK: u8 = 4;
/// Call frames: type, call ID, then the content.
const CALL_OFFER: u8 = 5;
const CALL_ANSWER: u8 = 6;
const CALL_CANDIDATE: u8 = 7;
const CALL_HANGUP: u8 = 8;
const CALL_CAMERA: u8 = 9;
/// An offer with audio and video is about 5 kB.
const MAX_SDP: usize = 16 * 1024;
/// Type, outbox ID, remaining lifetime, recipient.
const MESSAGE_HEADER: usize = 1 + 8 + 4 + 32;
const MAX_ENVELOPE: usize = Session::MAX_PLAINTEXT - MESSAGE_HEADER;
// Envelope overhead is 168 bytes: key 32, nonce 24, tag 16, sender 96.
const _: () = assert!(super::HEADER + super::MAX_TEXT + 168 <= MAX_ENVELOPE);

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
enum Outcome {
    /// The recipient itself has it.
    Delivered,
    /// The other side will carry it on.
    Relayed,
    Refused,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum HangupReason {
    HungUp = 0,
    Declined = 1,
    Busy = 2,
    /// Video is refused in Conservation mode; a voice call may still work.
    SavingBattery = 3,
    Failed = 4,
}

/// Sets up a call between two contacts. Only sent over a direct Wi-Fi link, never relayed.
/// The media keys are tied to the SDP, so the link's encryption vouches for them too.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Enum)]
pub enum CallSignal {
    Offer {
        call_id: i64,
        video: bool,
        sdp: String,
    },
    Answer {
        call_id: i64,
        sdp: String,
    },
    /// The sender's UDP port on this link. The address is the link's own, so it is never sent.
    IceCandidate {
        call_id: i64,
        port: u16,
    },
    Hangup {
        call_id: i64,
        reason: HangupReason,
    },
    Camera {
        call_id: i64,
        on: bool,
    },
}

impl CallSignal {
    fn to_frame(&self) -> Vec<u8> {
        let (kind, id, content) = match self {
            Self::Offer {
                call_id,
                video,
                sdp,
            } => (
                CALL_OFFER,
                call_id,
                [&[u8::from(*video)], sdp.as_bytes()].concat(),
            ),
            Self::Answer { call_id, sdp } => (CALL_ANSWER, call_id, sdp.clone().into_bytes()),
            Self::IceCandidate { call_id, port } => {
                (CALL_CANDIDATE, call_id, port.to_be_bytes().to_vec())
            }
            Self::Hangup { call_id, reason } => (CALL_HANGUP, call_id, vec![*reason as u8]),
            Self::Camera { call_id, on } => (CALL_CAMERA, call_id, vec![u8::from(*on)]),
        };
        [&[kind][..], &id.to_be_bytes(), &content].concat()
    }

    fn from_frame(kind: u8, mut r: Reader) -> Result<Self> {
        let call_id = i64::from_be_bytes(r.take()?);
        let signal = match kind {
            CALL_OFFER => Self::Offer {
                call_id,
                video: r.u8()? == 1,
                sdp: r.sdp()?,
            },
            CALL_ANSWER => Self::Answer {
                call_id,
                sdp: r.sdp()?,
            },
            CALL_CANDIDATE => Self::IceCandidate {
                call_id,
                port: match u16::from_be_bytes(r.take()?) {
                    0 => return Err(CoreError::Protocol),
                    port => port,
                },
            },
            CALL_HANGUP => Self::Hangup {
                call_id,
                reason: match r.u8()? {
                    1 => HangupReason::Declined,
                    2 => HangupReason::Busy,
                    3 => HangupReason::SavingBattery,
                    4 => HangupReason::Failed,
                    _ => HangupReason::HungUp,
                },
            },
            CALL_CAMERA => Self::Camera {
                call_id,
                on: r.u8()? == 1,
            },
            _ => return Err(CoreError::Protocol),
        };
        r.end()?;
        Ok(signal)
    }
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct LinkUpdate {
    /// Proven identity of the other side, once the handshake is done.
    pub peer_id: Option<String>,
    /// Chats, queues or routes changed.
    pub changed: bool,
    /// From a contact, over direct Wi-Fi.
    pub call: Option<CallSignal>,
}

enum Phase {
    Handshake(Box<Handshake>),
    Open(Box<Session>),
    Broken,
}

struct State {
    phase: Phase,
    max_part: usize,
    /// Parts of the Noise message being received.
    incoming: Vec<u8>,
    packets: VecDeque<Vec<u8>>,
    frames: VecDeque<Vec<u8>>,
    rssi_dbm: i16,
    /// From the last hello. Nothing is handed over before the first.
    status: Option<(u8, u64)>,
    peer_routes: HashMap<PeerId, f64>,
    hello_sent_at: Option<i64>,
    hello_received_at: Option<i64>,
    carries_messages: bool,
    offered: HashSet<i64>,
    /// Outbox ID, recipient and time of the message waiting for its ACK.
    in_flight: Option<(i64, PeerId, i64)>,
    /// Received with the current packet.
    call: Option<CallSignal>,
}

#[derive(uniffi::Object)]
pub struct Link {
    core: Arc<Core>,
    direct_wifi: bool,
    state: Mutex<State>,
}

#[uniffi::export]
impl Link {
    /// Feeds one received packet. After an error the link is dead; close the connection.
    pub fn receive(&self, packet: Vec<u8>, now: i64) -> Result<LinkUpdate> {
        let mut state = lock(&self.state);
        let result = self.handle_packet(&mut state, &packet, now);
        if result.is_err() {
            state.phase = Phase::Broken;
        }
        let changed = result?;
        let peer_id = match &state.phase {
            Phase::Open(session) => Some(to_hex(&session.remote())),
            _ => None,
        };
        Ok(LinkUpdate {
            peer_id,
            changed,
            call: state.call.take(),
        })
    }

    /// Next packet to send, or `None` for now. Ask again after sending one, after
    /// [`Self::receive`], after queueing a message, and every so often for retries.
    pub fn next_packet(&self, now: i64) -> Result<Option<Vec<u8>>> {
        let mut state = lock(&self.state);
        let result = self.next(&mut state, now);
        if result.is_err() {
            state.phase = Phase::Broken;
        }
        result
    }

    /// Who this device would carry messages to right now, better than we could ourselves.
    pub fn relays_for(&self, now: i64) -> Vec<String> {
        let state = lock(&self.state);
        let (Phase::Open(session), Some(status)) = (&state.phase, state.peer_status()) else {
            return Vec::new();
        };
        let peer = session.remote();
        let mut routes = lock(&self.core.routes);
        routes.age(now);
        state
            .peer_routes
            .iter()
            .filter(|&(dest, p)| routes.should_forward(dest, &peer, *p, &status, 1_024))
            .map(|(dest, _)| to_hex(dest))
            .collect()
    }

    /// Queues a call signal; [`Self::next_packet`] sends it ahead of messages.
    pub fn send_call(&self, signal: CallSignal) -> Result<()> {
        let mut state = lock(&self.state);
        if !self.direct_wifi || !matches!(state.phase, Phase::Open(_)) {
            return Err(CoreError::NoCallLink);
        }
        if let CallSignal::Offer { sdp, .. } | CallSignal::Answer { sdp, .. } = &signal
            && (sdp.is_empty() || sdp.len() > MAX_SDP)
        {
            return Err(CoreError::InvalidMessage);
        }
        state.frames.push_back(signal.to_frame());
        Ok(())
    }

    pub fn set_rssi(&self, dbm: i16) {
        lock(&self.state).rssi_dbm = dbm;
    }

    /// With two connections to one device, only the faster one should carry messages.
    pub fn set_carries_messages(&self, on: bool) {
        lock(&self.state).carries_messages = on;
    }
}

impl Link {
    pub(super) fn open(
        core: Arc<Core>,
        initiator: bool,
        max_packet: u32,
        direct_wifi: bool,
    ) -> Result<Arc<Self>> {
        let mut state = State {
            phase: Phase::Broken,
            max_part: max_packet.clamp(MIN_PACKET, MAX_NOISE as u32) as usize - 1,
            incoming: Vec::new(),
            packets: VecDeque::new(),
            frames: VecDeque::new(),
            rssi_dbm: DEFAULT_RSSI,
            status: None,
            peer_routes: HashMap::new(),
            hello_sent_at: None,
            hello_received_at: None,
            carries_messages: true,
            offered: HashSet::new(),
            in_flight: None,
            call: None,
        };
        let handshake = if initiator {
            let mut handshake = Handshake::initiator(&core.identity)?;
            state.split(&handshake.write()?);
            handshake
        } else {
            Handshake::responder(&core.identity)?
        };
        state.phase = Phase::Handshake(Box::new(handshake));
        Ok(Arc::new(Self {
            core,
            direct_wifi,
            state: Mutex::new(state),
        }))
    }

    /// True if stored data changed.
    fn handle_packet(&self, state: &mut State, packet: &[u8], now: i64) -> Result<bool> {
        let (&last, part) = packet.split_first().ok_or(CoreError::Protocol)?;
        let limit = match state.phase {
            Phase::Handshake(_) => MAX_HANDSHAKE,
            Phase::Open(_) => MAX_NOISE,
            Phase::Broken => return Err(CoreError::Protocol),
        };
        if state.incoming.len() + part.len() > limit {
            return Err(CoreError::Protocol);
        }
        state.incoming.extend_from_slice(part);
        if last != 1 {
            return Ok(false);
        }
        let message = std::mem::take(&mut state.incoming);
        match std::mem::replace(&mut state.phase, Phase::Broken) {
            Phase::Handshake(mut handshake) => {
                handshake.read(&message)?;
                if !handshake.is_finished() {
                    state.split(&handshake.write()?);
                }
                if !handshake.is_finished() {
                    state.phase = Phase::Handshake(handshake);
                    return Ok(false);
                }
                let session = handshake.finish()?;
                if session.remote() == self.core.identity.peer_id() {
                    return Err(CoreError::Protocol);
                }
                state.phase = Phase::Open(Box::new(session));
                Ok(false)
            }
            Phase::Open(mut session) => {
                let frame = session.decrypt(&message)?;
                let peer = session.remote();
                state.phase = Phase::Open(session);
                self.handle_frame(state, &peer, &frame, now)
            }
            Phase::Broken => Err(CoreError::Protocol),
        }
    }

    fn handle_frame(
        &self,
        state: &mut State,
        peer: &PeerId,
        frame: &[u8],
        now: i64,
    ) -> Result<bool> {
        let mut r = Reader(frame);
        match r.u8()? {
            HELLO => {
                if r.u8()? != VERSION {
                    return Err(CoreError::Protocol);
                }
                let (battery_pct, free_bytes) = (r.u8()?, u64::from_be_bytes(r.take()?));
                let mut received = Vec::new();
                while !r.0.is_empty() {
                    received.push((r.take()?, f64::from(f32::from_be_bytes(r.take()?))));
                }
                let recent = state
                    .hello_received_at
                    .is_some_and(|at| now.saturating_sub(at) < MIN_HELLO_INTERVAL_MS);
                if recent || received.len() > MAX_HELLO_ROUTES {
                    return Ok(false);
                }
                state.hello_received_at = Some(now);
                state.status = Some((battery_pct, free_bytes));
                let private = lock(&self.core.private);
                let mut routes = lock(&self.core.routes);
                // Also on later hellos: staying together keeps the route fresh.
                routes.encounter(*peer, now);
                routes.merge(peer, &received);
                routes.save(&private)?;
                state.peer_routes = received.into_iter().collect();
                Ok(true)
            }
            BEACON => {
                let beacon = GatewayBeacon {
                    gateway_id: r.take()?,
                    signature: r.take()?,
                    expires_at: i64::from_be_bytes(r.take()?),
                    hops: u32::from_be_bytes(r.take()?).saturating_add(1),
                    last_seen_at: now,
                };
                r.end()?;
                if beacon.hops > MAX_HOPS || beacon.gateway_id == self.core.identity.peer_id() {
                    return Ok(false);
                }
                let trusted = lock(&self.core.private).is_trusted(&beacon.gateway_id)?;
                match lock(&self.core.shared).put_beacon(&beacon, trusted, now) {
                    Ok(stored) => Ok(stored),
                    // Clocks differ and stores fill up; only a forgery is the sender's fault.
                    Err(DbError::BadBeaconExpiry | DbError::GatewaysFull) => Ok(false),
                    Err(DbError::InvalidSignature) => Err(CoreError::Protocol),
                    Err(other) => Err(other.into()),
                }
            }
            MESSAGE => {
                let id = i64::from_be_bytes(r.take()?);
                let ttl_ms = u32::from_be_bytes(r.take()?);
                let dest: PeerId = r.take()?;
                let outcome = self.accept_message(&dest, r.0, ttl_ms, now);
                state
                    .frames
                    .push_back([&[ACK][..], &id.to_be_bytes(), &[outcome as u8]].concat());
                Ok(outcome != Outcome::Refused)
            }
            ACK => {
                let id = i64::from_be_bytes(r.take()?);
                let outcome = r.u8()?;
                r.end()?;
                let Some((expected, dest, _)) = state.in_flight.take() else {
                    return Err(CoreError::Protocol);
                };
                if id != expected {
                    return Err(CoreError::Protocol);
                }
                self.settle(id, outcome, dest == *peer, now)?;
                Ok(true)
            }
            kind @ CALL_OFFER..=CALL_CAMERA => {
                // Strangers may relay for us, but must not make the phone ring.
                if self.direct_wifi && lock(&self.core.private).is_trusted(peer)? {
                    state.call = Some(CallSignal::from_frame(kind, r)?);
                }
                Ok(false)
            }
            // A newer version may add frames; old ones ignore them.
            _ => Ok(false),
        }
    }

    /// A failure here is an answer to the sender, not a reason to drop the link.
    fn accept_message(&self, dest: &PeerId, envelope: &[u8], ttl_ms: u32, now: i64) -> Outcome {
        let Ok(envelope) = Envelope::from_bytes(envelope.to_vec()) else {
            return Outcome::Refused;
        };
        if *dest == self.core.identity.peer_id() {
            return match self.core.receive_envelope(&envelope, now) {
                Ok(()) => Outcome::Delivered,
                Err(_) => Outcome::Refused,
            };
        }
        let ttl_ms = ttl_ms.min(MESSAGE_TTL_MS);
        let stored = ttl_ms > 0
            && lock(&self.core.shared)
                .enqueue_relayed(dest, &envelope, RELAY_PRIORITY, now, ttl_ms)
                .is_ok();
        if stored {
            Outcome::Relayed
        } else {
            Outcome::Refused
        }
    }

    fn settle(&self, id: i64, outcome: u8, from_recipient: bool, now: i64) -> Result<()> {
        let private = lock(&self.core.private);
        let shared = lock(&self.core.shared);
        if outcome == Outcome::Delivered as u8 && from_recipient {
            // Status first: after a crash in between, it is sent twice rather than shown as lost.
            private.set_delivery_by_outbox(id, Delivery::Delivered)?;
            shared.ack_lkq(id)?;
        } else if outcome != Outcome::Refused as u8
            && !private.set_delivery_by_outbox(id, Delivery::Sent)?
        {
            // Carried for somebody else: the next device is responsible now.
            shared.ack_lkq(id)?;
        } else {
            // Refused, or our own message and the relay might never get there. Try again later.
            shared.retry_lkq(id, now)?;
        }
        Ok(())
    }

    fn next(&self, state: &mut State, now: i64) -> Result<Option<Vec<u8>>> {
        if let Some(packet) = state.packets.pop_front() {
            return Ok(Some(packet));
        }
        let peer = match &state.phase {
            Phase::Handshake(_) => return Ok(None),
            Phase::Open(session) => session.remote(),
            Phase::Broken => return Err(CoreError::Protocol),
        };
        if state
            .hello_sent_at
            .is_none_or(|at| now.saturating_sub(at) >= HELLO_INTERVAL_MS)
        {
            state.hello_sent_at = Some(now);
            self.queue_hello(state, &peer, now)?;
        }
        let frame = match state.frames.pop_front() {
            Some(frame) => frame,
            None => match self.next_message(state, &peer, now)? {
                Some(frame) => frame,
                None => return Ok(None),
            },
        };
        let Phase::Open(session) = &mut state.phase else {
            return Err(CoreError::Protocol);
        };
        let message = session.encrypt(&frame)?;
        state.split(&message);
        Ok(state.packets.pop_front())
    }

    fn queue_hello(&self, state: &mut State, peer: &PeerId, now: i64) -> Result<()> {
        let shared = lock(&self.core.shared);
        let mut routes = lock(&self.core.routes);
        routes.age(now);
        let mut summary = routes.summary();
        summary.retain(|(id, _)| id != peer);
        summary.sort_by(|a, b| b.1.total_cmp(&a.1));
        let mut hello = vec![
            HELLO,
            VERSION,
            self.core.battery_pct.load(Ordering::Relaxed),
        ];
        hello.extend(shared.relay_pool_bytes().to_be_bytes());
        for (id, p) in summary.into_iter().take(MAX_HELLO_ROUTES) {
            hello.extend(id);
            hello.extend((p as f32).to_be_bytes());
        }
        state.frames.push_back(hello);
        for b in shared.gateways(now)?.into_iter().take(MAX_HELLO_BEACONS) {
            state.frames.push_back(
                [
                    &[BEACON][..],
                    &b.gateway_id,
                    &b.signature,
                    &b.expires_at.to_be_bytes(),
                    &b.hops.to_be_bytes(),
                ]
                .concat(),
            );
        }
        Ok(())
    }

    /// One message at a time; the ACK of one lets the next one go.
    fn next_message(&self, state: &mut State, peer: &PeerId, now: i64) -> Result<Option<Vec<u8>>> {
        if let Some((_, _, sent_at)) = state.in_flight {
            return if now.saturating_sub(sent_at) > ACK_TIMEOUT_MS {
                Err(CoreError::Stalled)
            } else {
                Ok(None)
            };
        }
        let Some(status) = state.peer_status() else {
            return Ok(None);
        };
        if !state.carries_messages {
            return Ok(None);
        }
        let shared = lock(&self.core.shared);
        let mut routes = lock(&self.core.routes);
        routes.age(now);
        let chosen = shared
            .candidates(peer, MAX_ENVELOPE as u64, now)?
            .into_iter()
            .find(|c| {
                if c.dest_id == *peer {
                    // Meeting the recipient beats any retry delay, once per connection.
                    return c.due || !state.offered.contains(&c.id);
                }
                let peer_p = state.peer_routes.get(&c.dest_id).copied().unwrap_or(0.0);
                routes.should_forward(&c.dest_id, peer, peer_p, &status, c.payload_bytes)
            });
        let Some(chosen) = chosen else {
            return Ok(None);
        };
        let Some(item) = shared.lkq_item(chosen.id)? else {
            return Ok(None);
        };
        state.offered.insert(item.id);
        state.in_flight = Some((item.id, chosen.dest_id, now));
        let ttl_ms = item
            .expires_at
            .saturating_sub(now)
            .clamp(0, i64::from(u32::MAX)) as u32;
        Ok(Some(
            [
                &[MESSAGE][..],
                &item.id.to_be_bytes(),
                &ttl_ms.to_be_bytes(),
                &chosen.dest_id,
                &item.payload,
            ]
            .concat(),
        ))
    }
}

impl State {
    fn peer_status(&self) -> Option<PeerStatus> {
        let (battery_pct, free_buffer_bytes) = self.status?;
        Some(PeerStatus {
            battery_pct,
            rssi_dbm: self.rssi_dbm,
            free_buffer_bytes,
        })
    }

    fn split(&mut self, message: &[u8]) {
        let mut parts = message.chunks(self.max_part).peekable();
        while let Some(part) = parts.next() {
            let last = u8::from(parts.peek().is_none());
            self.packets.push_back([&[last][..], part].concat());
        }
    }
}

struct Reader<'a>(&'a [u8]);

impl Reader<'_> {
    fn take<const N: usize>(&mut self) -> Result<[u8; N]> {
        let (head, rest) = self.0.split_first_chunk().ok_or(CoreError::Protocol)?;
        self.0 = rest;
        Ok(*head)
    }

    fn u8(&mut self) -> Result<u8> {
        Ok(self.take::<1>()?[0])
    }

    /// The rest of the frame.
    fn sdp(&mut self) -> Result<String> {
        let sdp = std::mem::take(&mut self.0);
        if sdp.is_empty() || sdp.len() > MAX_SDP {
            return Err(CoreError::Protocol);
        }
        String::from_utf8(sdp.to_vec()).map_err(|_| CoreError::Protocol)
    }

    fn end(&self) -> Result<()> {
        if self.0.is_empty() {
            Ok(())
        } else {
            Err(CoreError::Protocol)
        }
    }
}

#[cfg(test)]
mod tests {
    use super::super::tests::{dir, only_message, open, profile};
    use super::*;
    use crate::crypto::Identity;
    use crate::device::PowerMode;

    const MINUTE: i64 = 60_000;

    fn connect(a: &Arc<Core>, b: &Arc<Core>, max_packet: u32) -> (Arc<Link>, Arc<Link>) {
        (
            a.clone().open_link(true, max_packet, true).unwrap(),
            b.clone().open_link(false, max_packet, true).unwrap(),
        )
    }

    /// Passes packets both ways until neither side has any.
    fn run(a: &Link, b: &Link, now: i64) {
        loop {
            let mut idle = true;
            for (from, to) in [(a, b), (b, a)] {
                while let Some(packet) = from.next_packet(now).unwrap() {
                    to.receive(packet, now).unwrap();
                    idle = false;
                }
            }
            if idle {
                return;
            }
        }
    }

    fn befriend(a: &Arc<Core>, b: &Arc<Core>) -> String {
        b.add_contact(a.contact_code(), "A".into(), 0).unwrap();
        a.add_contact(b.contact_code(), "B".into(), 0).unwrap()
    }

    #[test]
    fn message_crosses_the_smallest_and_largest_packets() {
        for max_packet in [20, 60_000] {
            let (a, b) = (open(&dir("link-a")), open(&dir("link-b")));
            let chat = befriend(&a, &b);
            let text = "नमस्ते 👋 ".repeat(1_500);
            a.send_message(chat, text.clone(), 0).unwrap();
            let (la, lb) = connect(&a, &b, max_packet);
            let first = la.next_packet(0).unwrap().unwrap();
            assert!(first.len() <= max_packet as usize);
            assert_eq!(lb.receive(first, 0).unwrap().peer_id, None);
            run(&la, &lb, 0);
            assert_eq!(only_message(&a, 0).delivery, Delivery::Delivered);
            assert_eq!(only_message(&b, 0).text, text);
            assert_eq!(a.status(0).unwrap().counts.queued_messages, 0);

            // Queued while connected, and in the other direction.
            let reply = b.chats(0).unwrap().remove(0).id;
            b.send_message(reply, "ok".into(), 1).unwrap();
            run(&la, &lb, 1);
            assert_eq!(a.chats(1).unwrap()[0].messages.len(), 2);
        }
    }

    #[test]
    fn relay_carries_a_message_it_cannot_read() {
        let (a, r, b) = (open(&dir("r-a")), open(&dir("r-r")), open(&dir("r-b")));
        let chat = befriend(&a, &b);
        // The relay has met B before.
        let (lr, lb) = connect(&r, &b, 500);
        run(&lr, &lb, 0);

        a.send_message(chat, "via relay".into(), 0).unwrap();
        let (la, lr) = connect(&a, &r, 500);
        run(&la, &lr, 0);
        assert_eq!(only_message(&a, 0).delivery, Delivery::Sent);
        assert_eq!(la.relays_for(0), [to_hex(&b.identity.peer_id())]);
        assert!(lr.relays_for(0).is_empty());
        assert_eq!(r.status(0).unwrap().counts.relaying, 1);
        assert!(r.chats(0).unwrap().is_empty());
        assert!(a.status(0).unwrap().peers[0].predictability > 0.1);

        let (lr, lb) = connect(&r, &b, 500);
        run(&lr, &lb, MINUTE);
        assert_eq!(only_message(&b, MINUTE).text, "via relay");
        assert_eq!(r.status(MINUTE).unwrap().counts.relaying, 0);

        // A kept its copy, because relays can fail. Meeting B settles it, without a repeat.
        let (la, lb) = connect(&a, &b, 500);
        run(&la, &lb, MINUTE);
        assert_eq!(only_message(&a, MINUTE).delivery, Delivery::Delivered);
        only_message(&b, MINUTE);
    }

    #[test]
    fn call_signals_cross_between_contacts_on_wifi_only() {
        fn calls(from: &Link, to: &Link) -> Vec<CallSignal> {
            let mut got = Vec::new();
            while let Some(packet) = from.next_packet(0).unwrap() {
                got.extend(to.receive(packet, 0).unwrap().call);
            }
            got
        }
        let (a, b) = (open(&dir("k-a")), open(&dir("k-b")));
        let call_id = i64::MIN + 7;
        let signals = [
            CallSignal::Offer {
                call_id,
                video: true,
                sdp: "v=0\r\n".repeat(900),
            },
            CallSignal::Answer {
                call_id,
                sdp: "v=0".into(),
            },
            CallSignal::IceCandidate {
                call_id,
                port: 65_535,
            },
            CallSignal::Hangup {
                call_id,
                reason: HangupReason::SavingBattery,
            },
            CallSignal::Camera { call_id, on: true },
        ];
        let (la, lb) = connect(&a, &b, 500);
        let early = la.send_call(signals[1].clone());
        assert!(matches!(early, Err(CoreError::NoCallLink)));
        run(&la, &lb, 0);

        // B has not added A yet.
        la.send_call(signals[0].clone()).unwrap();
        assert!(calls(&la, &lb).is_empty());
        befriend(&a, &b);
        for signal in &signals {
            la.send_call(signal.clone()).unwrap();
        }
        assert_eq!(calls(&la, &lb), signals);
        let long = CallSignal::Answer {
            call_id,
            sdp: "x".repeat(MAX_SDP + 1),
        };
        assert!(la.send_call(long).is_err());

        // Over Bluetooth neither side takes part, even if the other tries.
        let la = a.clone().open_link(true, 500, true).unwrap();
        let lb = b.clone().open_link(false, 500, false).unwrap();
        run(&la, &lb, 0);
        assert!(lb.send_call(signals[1].clone()).is_err());
        la.send_call(signals[0].clone()).unwrap();
        assert!(calls(&la, &lb).is_empty());
    }

    #[test]
    fn malformed_call_frames_are_refused() {
        let id = [0; 8];
        for (kind, content) in [
            (CALL_OFFER, vec![]),
            (CALL_OFFER, vec![1]),
            (CALL_OFFER, vec![1, 0xff]),
            (CALL_ANSWER, vec![b'x'; MAX_SDP + 1]),
            (CALL_CANDIDATE, vec![0, 0]),
            (CALL_CANDIDATE, vec![1]),
            (CALL_HANGUP, vec![]),
            (CALL_CAMERA, vec![1, 1]),
        ] {
            let frame = [&id[..], &content].concat();
            assert!(CallSignal::from_frame(kind, Reader(&frame)).is_err());
        }
    }

    #[test]
    fn nothing_goes_to_a_device_that_never_met_the_recipient() {
        let (a, r, b) = (open(&dir("n-a")), open(&dir("n-r")), open(&dir("n-b")));
        let chat = befriend(&a, &b);
        a.send_message(chat, "hi".into(), 0).unwrap();
        let (la, lr) = connect(&a, &r, 500);
        run(&la, &lr, 0);
        assert_eq!(only_message(&a, 0).delivery, Delivery::Queued);
        assert_eq!(r.status(0).unwrap().counts.relaying, 0);
    }

    #[test]
    fn stranger_is_refused_and_retried_with_a_delay() {
        let (a, b) = (open(&dir("s-a")), open(&dir("s-b")));
        let chat = a.add_contact(b.contact_code(), "B".into(), 0).unwrap();
        a.send_message(chat, "hi".into(), 0).unwrap();
        let (la, lb) = connect(&a, &b, 500);
        run(&la, &lb, 0);
        assert!(b.chats(0).unwrap().is_empty());
        assert_eq!(only_message(&a, 0).delivery, Delivery::Queued);

        b.add_contact(a.contact_code(), "A".into(), 0).unwrap();
        run(&la, &lb, 4_999);
        assert_eq!(only_message(&a, 0).delivery, Delivery::Queued);
        run(&la, &lb, 5_000);
        assert_eq!(only_message(&a, 0).delivery, Delivery::Delivered);
    }

    #[test]
    fn conservation_still_sends_and_relays() {
        let (a, r, b) = (open(&dir("c-a")), open(&dir("c-r")), open(&dir("c-b")));
        let chat = befriend(&a, &b);
        for core in [&a, &r] {
            let saving = crate::device::DeviceProfile {
                power_mode: PowerMode::Conservation,
                ..profile()
            };
            core.set_profile(saving, 0).unwrap();
        }
        let (lr, lb) = connect(&r, &b, 500);
        run(&lr, &lb, 0);
        a.send_message(chat, "hi".into(), 0).unwrap();
        let (la, lr) = connect(&a, &r, 500);
        run(&la, &lr, 0);
        assert_eq!(r.status(0).unwrap().counts.relaying, 1);

        // Below 15% battery others stop using it as a relay.
        let chat = a.chats(0).unwrap().remove(0).id;
        a.send_message(chat, "again".into(), 0).unwrap();
        r.set_battery(14);
        let (la, lr) = connect(&a, &r, 500);
        run(&la, &lr, 0);
        assert_eq!(r.status(0).unwrap().counts.relaying, 1);
    }

    #[test]
    fn beacons_spread_and_count_hops() {
        let (a, b, c) = (open(&dir("b-a")), open(&dir("b-b")), open(&dir("b-c")));
        let gateway = Identity::generate().unwrap();
        let beacon = GatewayBeacon::sign(&gateway, 0, 60 * MINUTE);
        lock(&a.shared).put_beacon(&beacon, false, 0).unwrap();
        for (from, to) in [(&a, &b), (&b, &c)] {
            let (x, y) = connect(from, to, 500);
            run(&x, &y, 0);
        }
        let seen = c.status(0).unwrap().gateways;
        assert_eq!((seen.len(), seen[0].hops, seen[0].trusted), (1, 2, false));
    }

    #[test]
    fn only_one_of_two_links_carries_messages() {
        let (a, b) = (open(&dir("t-a")), open(&dir("t-b")));
        let chat = befriend(&a, &b);
        let (la, lb) = connect(&a, &b, 500);
        la.set_carries_messages(false);
        a.send_message(chat, "hi".into(), 0).unwrap();
        run(&la, &lb, 0);
        assert_eq!(only_message(&a, 0).delivery, Delivery::Queued);
        la.set_carries_messages(true);
        run(&la, &lb, 0);
        assert_eq!(only_message(&a, 0).delivery, Delivery::Delivered);
    }

    #[test]
    fn broken_or_hostile_links_die() {
        let (a, b) = (open(&dir("h-a")), open(&dir("h-b")));
        for bad in [vec![], vec![1], vec![1; 40], vec![0; 600]] {
            let link = a.clone().open_link(false, 500, true).unwrap();
            assert!(link.receive(bad, 0).is_err());
            assert!(link.next_packet(0).is_err());
        }

        // An altered packet after the handshake.
        let (la, lb) = connect(&a, &b, 500);
        run(&la, &lb, 0);
        let mut packet = loop {
            // The next hello is due after five minutes.
            if let Some(p) = la.next_packet(6 * MINUTE).unwrap() {
                break p;
            }
        };
        packet[5] ^= 1;
        assert!(lb.receive(packet, 6 * MINUTE).is_err());

        // Connecting to ourselves.
        let (x, y) = connect(&a, &a, 500);
        y.receive(x.next_packet(0).unwrap().unwrap(), 0).unwrap();
        x.receive(y.next_packet(0).unwrap().unwrap(), 0)
            .unwrap_err();

        // No answer to a message.
        let chat = befriend(&a, &b);
        let (la, lb) = connect(&a, &b, 500);
        run(&la, &lb, 0);
        a.send_message(chat, "hi".into(), 0).unwrap();
        while la.next_packet(0).unwrap().is_some() {}
        assert!(la.next_packet(ACK_TIMEOUT_MS).unwrap().is_none());
        assert!(matches!(
            la.next_packet(ACK_TIMEOUT_MS + 1),
            Err(CoreError::Stalled)
        ));
    }

    #[test]
    fn relay_cannot_claim_delivery() {
        let (a, b) = (open(&dir("l-a")), open(&dir("l-b")));
        let chat = befriend(&a, &b);
        a.send_message(chat, "hi".into(), 0).unwrap();
        let id = lock(&a.shared)
            .candidates(&[0; 32], u64::from(u32::MAX), 0)
            .unwrap()[0]
            .id;
        let link = a.clone().open_link(true, 500, true).unwrap();
        link.settle(id, Outcome::Delivered as u8, false, 0).unwrap();
        assert_eq!(only_message(&a, 0).delivery, Delivery::Sent);
        assert_eq!(a.status(0).unwrap().counts.queued_messages, 1);
    }

    #[test]
    fn flood_of_relayed_messages_never_blocks_ours() {
        let (a, b) = (open(&dir("f-a")), open(&dir("f-b")));
        let chat = befriend(&a, &b);
        // 40 MB free storage: a 10 MB outbox, 5 MB of it for relaying.
        let small =
            crate::device::DeviceProfile::new(8_000, 40, 8, false, false, PowerMode::Balanced);
        a.set_profile(small, 0).unwrap();
        let link = a.clone().open_link(true, 500, true).unwrap();
        for n in 0..200_u32 {
            let mut junk = vec![0; 60_000];
            junk[..4].copy_from_slice(&n.to_be_bytes());
            let outcome = link.accept_message(&[9; 32], &junk, 1_000, 0);
            assert_eq!(outcome, Outcome::Relayed);
            // The same one again takes no space.
            link.accept_message(&[9; 32], &junk, 1_000, 0);
        }
        let relaying = a.status(0).unwrap().counts.relaying;
        assert!((80..=87).contains(&relaying), "{relaying}");
        for _ in 0..100 {
            a.send_message(chat.clone(), "x".repeat(60_000), 0).unwrap();
        }
        let counts = a.status(0).unwrap().counts;
        assert_eq!(counts.queued_messages, 100);
        assert!(counts.relaying < relaying, "ours take the space back");
    }
}
