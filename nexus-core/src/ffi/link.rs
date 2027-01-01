//! One connection to a nearby device, without the radio: Kotlin moves the packets, everything
//! else happens here, so session keys never leave Rust.
//!
//! Packet: one byte (1 = last part), then a part of a Noise message. Radios must deliver packets
//! in order; a lost or altered one breaks decryption and with it the link.
//! Noise messages after the handshake each hold one [`Frame`].

use std::collections::{HashMap, HashSet, VecDeque};
use std::sync::atomic::Ordering;
use std::sync::{Arc, Mutex};

use super::privacy::Presence;
use super::{Core, CoreError, MESSAGE_TTL_MS, Received, Result, lock, to_hex};
use crate::crypto::{Envelope, Handshake, PeerId, Session};
use crate::db::{DbError, Delivery, FILE_PRIORITY, GatewayBeacon};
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
/// Hellos go out when this changes, so that all links use the radio at the same moment. Two are 2.5 to
/// 7.5 minutes apart.
fn slot(at: i64) -> i64 {
    at.div_euclid(HELLO_INTERVAL_MS)
}
/// More frequent hellos are ignored; each one rewrites the stored routes.
const MIN_HELLO_INTERVAL_MS: i64 = 60_000;
const ACK_TIMEOUT_MS: i64 = 120_000;
/// Our own messages use 100.
const RELAY_PRIORITY: u8 = 50;
/// How long to wait after the other side paused files. Each try costs one part.
const FILE_PAUSE_MS: i64 = 5 * 60_000;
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
/// Like `MESSAGE`, but part of a file: relays give it less space, and it can be paused.
const FILE_PART: u8 = 10;
/// The pause that we answered with is over.
const FILES_RESUMED: u8 = 11;
/// Whether the sender wants us as a friend, then its name.
const PROFILE: u8 = 12;
/// The sender no longer shares its internet.
const GATEWAY_OFF: u8 = 13;
/// Direction and kind, stream, content. Goes last, so it never holds up a message.
const TUNNEL: u8 = 14;
/// The phone rings. Then the radios that could carry the call.
const CALL_RINGING: u8 = 15;
/// Which radio to use, and the key of a Wi-Fi Direct group made for this call.
const CALL_DIRECT: u8 = 16;
/// Name and password of the Wi-Fi that the sender opened for its friends. Empty once it is gone.
const MESH_WIFI: u8 = 17;
/// To friends only: hash of the sender's avatar, or zeros, then the text about them.
const DETAILS: u8 = 18;
/// The avatar named in `DETAILS` is missing.
const AVATAR_WANTED: u8 = 19;
const AVATAR: u8 = 20;
/// To friends only: whether the sender is there, or hides it, then whether they type to us.
const PRESENCE: u8 = 21;
/// Asks for a sign of life, since a dead Wi-Fi link looks like a quiet one.
const PING: u8 = 22;
const PONG: u8 = 23;
pub(super) const MAX_TUNNEL: usize = 16 * 1024;
/// Renewed with every hello, so it ends soon after the gateway is gone.
const GATEWAY_LIFETIME_MS: i64 = 11 * 60_000;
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
    /// Belongs to a file that the recipient has completely; the rest is not needed.
    FileDone,
    /// No files for now: saving power, or out of space.
    FilesPaused,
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

/// Sets up a call between two contacts. Sent over any direct link, never relayed.
/// The call itself needs Wi-Fi.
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
    Ringing {
        call_id: i64,
        aware: bool,
        direct: bool,
    },
    Direct {
        call_id: i64,
        aware: bool,
        key: Vec<u8>,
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
            Self::Ringing {
                call_id,
                aware,
                direct,
            } => (
                CALL_RINGING,
                call_id,
                vec![u8::from(*aware), u8::from(*direct)],
            ),
            Self::Direct {
                call_id,
                aware,
                key,
            } => (
                CALL_DIRECT,
                call_id,
                [&[u8::from(*aware)], key.as_slice()].concat(),
            ),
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
            CALL_RINGING => Self::Ringing {
                call_id,
                aware: r.u8()? == 1,
                direct: r.u8()? == 1,
            },
            CALL_DIRECT => Self::Direct {
                call_id,
                aware: r.u8()? == 1,
                key: r.take::<16>()?.to_vec(),
            },
            _ => return Err(CoreError::Protocol),
        };
        r.end()?;
        Ok(signal)
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum TunnelKind {
    /// The content is the target, like `example.org:443`.
    Open = 0,
    /// At most one is on its way per stream and direction; the next one waits for the ACK.
    Data = 1,
    /// The stream is open, or the data has been passed on.
    Ack = 2,
    Close = 3,
}

/// One piece of a TCP connection that a friend makes through a gateway.
/// What is inside is end-to-end TLS; the gateway only passes it on.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct TunnelFrame {
    /// Chosen by the side without internet.
    pub stream: u32,
    pub to_gateway: bool,
    pub kind: TunnelKind,
    pub data: Vec<u8>,
}

impl TunnelFrame {
    fn to_frame(&self) -> Vec<u8> {
        let kind = self.kind as u8 | u8::from(self.to_gateway) << 7;
        [&[TUNNEL, kind][..], &self.stream.to_be_bytes(), &self.data].concat()
    }

    fn from_frame(mut r: Reader) -> Result<Self> {
        let kind = r.u8()?;
        let stream = u32::from_be_bytes(r.take()?);
        if r.0.len() > MAX_TUNNEL {
            return Err(CoreError::Protocol);
        }
        Ok(Self {
            stream,
            to_gateway: kind & 0x80 != 0,
            kind: match kind & 0x7f {
                0 => TunnelKind::Open,
                1 => TunnelKind::Data,
                2 => TunnelKind::Ack,
                3 => TunnelKind::Close,
                _ => return Err(CoreError::Protocol),
            },
            data: r.0.to_vec(),
        })
    }
}

/// A hotspot without internet that a friend opened. Travels only inside the encrypted link.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct WifiOffer {
    /// Empty once the hotspot is gone.
    pub ssid: String,
    pub password: String,
}

impl WifiOffer {
    fn valid(&self) -> bool {
        self.ssid.is_empty() && self.password.is_empty()
            || (1..=32).contains(&self.ssid.len()) && (8..=63).contains(&self.password.len())
    }

    fn to_frame(&self) -> Vec<u8> {
        let (ssid, password) = (self.ssid.as_bytes(), self.password.as_bytes());
        [&[MESH_WIFI, ssid.len() as u8][..], ssid, password].concat()
    }

    fn from_frame(mut r: Reader) -> Result<Self> {
        let length = r.u8()?.into();
        let (ssid, password) = r.0.split_at_checked(length).ok_or(CoreError::Protocol)?;
        let text = |bytes: &[u8]| String::from_utf8(bytes.to_vec());
        match (text(ssid), text(password)) {
            (Ok(ssid), Ok(password)) => Some(Self { ssid, password }).filter(Self::valid),
            _ => None,
        }
        .ok_or(CoreError::Protocol)
    }
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct LinkUpdate {
    /// Proven identity of the other side, once the handshake is done.
    pub peer_id: Option<String>,
    /// Chats, queues or routes changed.
    pub changed: bool,
    /// From a contact.
    pub call: Option<CallSignal>,
    /// To a gateway: only from a friend, and only while this phone shares its internet.
    pub tunnel: Option<TunnelFrame>,
    /// From a friend.
    pub wifi: Option<WifiOffer>,
    /// From a friend.
    pub presence: Option<Presence>,
}

enum Phase {
    Handshake(Box<Handshake>),
    Open(Box<Session>),
    Broken,
}

/// The message waiting for its ACK.
struct InFlight {
    id: i64,
    dest: PeerId,
    is_file: bool,
    sent_at: i64,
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
    in_flight: Option<InFlight>,
    /// The other side takes no files before this time.
    files_after: i64,
    /// We turned files away to save power, and the other side waits to hear when that ends.
    files_turned_away: bool,
    /// Received with the current packet.
    call: Option<CallSignal>,
    tunnel: Option<TunnelFrame>,
    wifi: Option<WifiOffer>,
    presence: Option<Presence>,
    /// Versions of what we told last, to notice changes cheaply, and what it was.
    presence_checked: Option<(u32, u32)>,
    presence_told: Option<[u8; 2]>,
    peer_online: bool,
    bluetooth: bool,
    tunnel_out: VecDeque<Vec<u8>>,
    /// The last [`Core::profile_version`] that the other side was told.
    introduced: u32,
    /// The other side thinks that we are a gateway.
    gateway_told: bool,
    /// Who is at the other end, once that is proven.
    linked: Option<PeerId>,
    last_used: i64,
    last_heard: i64,
    /// The other side knows `PING`.
    answers: bool,
    /// Since something came in last.
    unanswered: u32,
}

#[derive(uniffi::Object)]
pub struct Link {
    core: Arc<Core>,
    state: Mutex<State>,
}

#[uniffi::export]
impl Link {
    /// Feeds one received packet. After an error the link is dead; close the connection.
    pub fn receive(&self, packet: Vec<u8>, now: i64) -> Result<LinkUpdate> {
        let mut state = lock(&self.state);
        state.last_used = now;
        state.last_heard = now;
        state.unanswered = 0;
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
            tunnel: state.tunnel.take(),
            wifi: state.wifi.take(),
            presence: state.presence.take(),
        })
    }

    /// Next packet to send, or `None` for now. Ask again after sending one, after
    /// [`Self::receive`], after queueing a message, and every so often for retries.
    pub fn next_packet(&self, now: i64) -> Result<Option<Vec<u8>>> {
        let mut state = lock(&self.state);
        state.last_used = now;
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
        if !matches!(state.phase, Phase::Open(_)) {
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

    /// Tells a friend about this phone's hotspot. False for anybody else, who must not get the password.
    pub fn send_wifi(&self, offer: WifiOffer) -> Result<bool> {
        let mut state = lock(&self.state);
        let Phase::Open(session) = &state.phase else {
            return Ok(false);
        };
        if !offer.valid() {
            return Err(CoreError::InvalidMessage);
        }
        let friend = lock(&self.core.private).is_trusted(&session.remote())?;
        if friend {
            state.frames.push_back(offer.to_frame());
        }
        Ok(friend)
    }

    /// Queues a piece of a gateway connection; messages and calls go first.
    pub fn send_tunnel(&self, frame: TunnelFrame) -> Result<()> {
        let mut state = lock(&self.state);
        if !matches!(state.phase, Phase::Open(_)) || frame.data.len() > MAX_TUNNEL {
            return Err(CoreError::NoTunnel);
        }
        state.tunnel_out.push_back(frame.to_frame());
        Ok(())
    }

    /// Asks the other side for a sign of life, and returns how many times in a row that had no
    /// answer yet, with this one. Always 0 if the other side is too old to answer.
    pub fn ping(&self) -> u32 {
        let mut state = lock(&self.state);
        if !matches!(state.phase, Phase::Open(_)) {
            return 0;
        }
        if !state.frames.iter().any(|f| f[..] == [PING]) {
            state.frames.push_back(vec![PING]);
        }
        state.unanswered += 1;
        if state.answers { state.unanswered } else { 0 }
    }

    pub fn set_rssi(&self, dbm: i16) {
        lock(&self.state).rssi_dbm = dbm;
    }

    /// With two connections to one device, only the faster one should carry messages.
    pub fn set_carries_messages(&self, on: bool) {
        let mut state = lock(&self.state);
        if on && !state.carries_messages {
            // The other link may have told something newer meanwhile.
            state.presence_checked = None;
            state.presence_told = None;
        }
        state.carries_messages = on;
    }

    /// The user may want no files over this link.
    pub fn set_bluetooth(&self) {
        lock(&self.state).bluetooth = true;
    }
}

impl Drop for Link {
    fn drop(&mut self) {
        let state = lock(&self.state);
        if let Some(peer) = state.linked {
            if state.peer_online {
                self.core.presence_lost(&peer, state.last_heard);
            }
            self.core.link_closed(peer, state.last_used);
        }
    }
}

impl Link {
    pub(super) fn open(core: Arc<Core>, initiator: bool, max_packet: u32) -> Result<Arc<Self>> {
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
            files_after: 0,
            files_turned_away: false,
            call: None,
            tunnel: None,
            wifi: None,
            presence: None,
            presence_checked: None,
            presence_told: None,
            peer_online: false,
            bluetooth: false,
            tunnel_out: VecDeque::new(),
            introduced: 0,
            gateway_told: false,
            linked: None,
            last_used: 0,
            last_heard: 0,
            answers: false,
            unanswered: 0,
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
                self.core.link_opened(session.remote());
                state.linked = Some(session.remote());
                state.phase = Phase::Open(Box::new(session));
                Ok(true)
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
            kind @ (MESSAGE | FILE_PART) => {
                let id = i64::from_be_bytes(r.take()?);
                let ttl_ms = u32::from_be_bytes(r.take()?);
                let dest: PeerId = r.take()?;
                let is_file = kind == FILE_PART;
                let outcome = if is_file
                    && dest == self.core.identity.peer_id()
                    && self.waits_for_wifi(state)?
                {
                    Outcome::FilesPaused
                } else {
                    self.accept_message(&dest, r.0, ttl_ms, is_file, now)
                };
                state.files_turned_away |=
                    outcome == Outcome::FilesPaused && self.refuses_files(state)?;
                state
                    .frames
                    .push_back([&[ACK][..], &id.to_be_bytes(), &[outcome as u8]].concat());
                Ok(outcome != Outcome::Refused)
            }
            ACK => {
                let id = i64::from_be_bytes(r.take()?);
                let outcome = r.u8()?;
                r.end()?;
                let sent = state.in_flight.take().ok_or(CoreError::Protocol)?;
                if id != sent.id {
                    return Err(CoreError::Protocol);
                }
                if sent.is_file && outcome == Outcome::FilesPaused as u8 {
                    // Not a failed try: it goes again as soon as the pause is over.
                    state.files_after = now.saturating_add(FILE_PAUSE_MS);
                    return Ok(false);
                }
                self.settle(id, outcome, sent.dest == *peer, now)?;
                Ok(true)
            }
            FILES_RESUMED => {
                r.end()?;
                state.files_after = 0;
                Ok(false)
            }
            PROFILE => {
                let wants_us = r.u8()? == 1;
                let name = String::from_utf8(r.0.to_vec()).map_err(|_| CoreError::Protocol)?;
                if name.chars().count() > super::MAX_NAME_CHARS {
                    return Err(CoreError::Protocol);
                }
                let Phase::Open(session) = &state.phase else {
                    return Err(CoreError::Protocol);
                };
                let key = session.remote_x25519().ok_or(CoreError::Protocol)?;
                self.core.meet(*peer, key, wants_us, &name, now)
            }
            DETAILS => {
                let hash = r.take()?;
                let about = std::str::from_utf8(r.0).map_err(|_| CoreError::Protocol)?;
                let (changed, missing) = self.core.take_details(peer, hash, about)?;
                if missing {
                    state.frames.push_back(vec![AVATAR_WANTED]);
                }
                Ok(changed)
            }
            AVATAR_WANTED => {
                r.end()?;
                if let Some(avatar) = self.core.avatar_for(peer)? {
                    state.frames.push_back([&[AVATAR][..], &avatar].concat());
                }
                Ok(false)
            }
            AVATAR => self.core.take_avatar(peer, r.0),
            PRESENCE => {
                let told = r.take()?;
                let taken = self
                    .core
                    .take_presence(peer, told, state.peer_online, now)?;
                let Some((presence, changed)) = taken else {
                    return Ok(false);
                };
                state.peer_online = presence.online;
                state.presence = Some(presence);
                Ok(changed)
            }
            PING => {
                r.end()?;
                state.frames.push_back(vec![PONG]);
                Ok(false)
            }
            PONG => {
                r.end()?;
                state.answers = true;
                Ok(false)
            }
            GATEWAY_OFF => {
                r.end()?;
                // shortcut: a third phone may repeat the old beacon until it expires, in 11 minutes
                Ok(lock(&self.core.shared).remove_beacon(peer)?)
            }
            TUNNEL => {
                let frame = TunnelFrame::from_frame(r)?;
                let allowed = !frame.to_gateway
                    || (lock(&self.core.private).is_trusted(peer)? && self.core.gateway_on());
                if allowed {
                    state.tunnel = Some(frame);
                } else if frame.kind != TunnelKind::Close {
                    let refusal = TunnelFrame {
                        stream: frame.stream,
                        to_gateway: false,
                        kind: TunnelKind::Close,
                        data: Vec::new(),
                    };
                    state.tunnel_out.push_back(refusal.to_frame());
                }
                Ok(false)
            }
            MESH_WIFI => {
                if lock(&self.core.private).is_trusted(peer)? {
                    state.wifi = Some(WifiOffer::from_frame(r)?);
                }
                Ok(false)
            }
            kind @ (CALL_OFFER..=CALL_CAMERA | CALL_RINGING | CALL_DIRECT) => {
                // Strangers may relay for us, but must not make the phone ring.
                if lock(&self.core.private).is_trusted(peer)? {
                    state.call = Some(CallSignal::from_frame(kind, r)?);
                }
                Ok(false)
            }
            // A newer version may add frames; old ones ignore them.
            _ => Ok(false),
        }
    }

    fn waits_for_wifi(&self, state: &State) -> Result<bool> {
        Ok(state.bluetooth && !self.core.media_over_bluetooth()?)
    }

    fn refuses_files(&self, state: &State) -> Result<bool> {
        Ok(self.waits_for_wifi(state)? || lock(&self.core.shared).files_paused())
    }

    /// A failure here is an answer to the sender, not a reason to drop the link.
    fn accept_message(
        &self,
        dest: &PeerId,
        envelope: &[u8],
        ttl_ms: u32,
        is_file: bool,
        now: i64,
    ) -> Outcome {
        if is_file && lock(&self.core.shared).files_paused() {
            return Outcome::FilesPaused;
        }
        let Ok(envelope) = Envelope::from_bytes(envelope.to_vec()) else {
            return Outcome::Refused;
        };
        if *dest == self.core.identity.peer_id() {
            return match self.core.receive_envelope(&envelope, now) {
                Ok(Received::Saved) => Outcome::Delivered,
                Ok(Received::File) => Outcome::FileDone,
                Ok(Received::NoRoom) => Outcome::FilesPaused,
                Err(_) => Outcome::Refused,
            };
        }
        let ttl_ms = ttl_ms.min(MESSAGE_TTL_MS);
        let priority = if is_file {
            FILE_PRIORITY
        } else {
            RELAY_PRIORITY
        };
        let stored = ttl_ms > 0
            && lock(&self.core.shared)
                .enqueue_relayed(dest, &envelope, priority, now, ttl_ms)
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
        let arrived = from_recipient
            && (outcome == Outcome::Delivered as u8 || outcome == Outcome::FileDone as u8);
        let relayed =
            !arrived && (outcome == Outcome::Delivered as u8 || outcome == Outcome::Relayed as u8);
        if let Some(file) = private.file_of_outbox(id)? {
            if arrived && outcome == Outcome::FileDone as u8 {
                shared.ack_lkq_all(&private.end_sending(&file, Delivery::Delivered)?)?;
            } else if arrived {
                private.hand_part(&file, id, 2)?;
                shared.ack_lkq(id)?;
            } else {
                if relayed {
                    private.hand_part(&file, id, 1)?;
                }
                shared.retry_lkq(id, now)?;
            }
        } else if arrived {
            // Status first: after a crash in between, it is sent twice rather than shown as lost.
            private.set_delivery_by_outbox(id, Delivery::Delivered)?;
            private.end_signal(id)?;
            shared.ack_lkq(id)?;
        } else if relayed
            && !private.set_delivery_by_outbox(id, Delivery::Sent)?
            && !private.is_signal(id)?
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
        let gateway = self.core.gateway_on();
        if state
            .hello_sent_at
            .is_none_or(|at| slot(at + HELLO_INTERVAL_MS / 2) < slot(now))
        {
            state.hello_sent_at = Some(now);
            self.queue_hello(state, &peer, now)?;
            // Renews the name and the beacon below.
            state.introduced = 0;
            state.gateway_told &= !gateway;
        }
        if state.files_turned_away && !self.refuses_files(state)? {
            state.files_turned_away = false;
            state.frames.push_back(vec![FILES_RESUMED]);
        }
        let version = self.core.profile_version.load(Ordering::Relaxed);
        if state.introduced != version {
            state.introduced = version;
            let (wanted, name) = self.core.introduction(&peer)?;
            let frame = [&[PROFILE, u8::from(wanted)][..], name.as_bytes()].concat();
            state.frames.push_back(frame);
            if let Some(details) = self.core.details_for(&peer)? {
                state.frames.push_back([&[DETAILS][..], &details].concat());
            }
        }
        // Becoming friends changes the first version.
        let check = (version, self.core.presence_version.load(Ordering::Relaxed));
        if state.carries_messages && state.presence_checked != Some(check) {
            state.presence_checked = Some(check);
            let told = self.core.presence_for(&peer)?;
            if let Some(told) = told
                && state.presence_told != Some(told)
            {
                state.presence_told = Some(told);
                state.frames.push_back([&[PRESENCE][..], &told].concat());
            }
        }
        if state.gateway_told != gateway {
            state.gateway_told = gateway;
            state.frames.push_back(if gateway {
                self.own_beacon(now)
            } else {
                vec![GATEWAY_OFF]
            });
        }
        let frame = match state.frames.pop_front() {
            Some(frame) => frame,
            None => match self.next_message(state, &peer, now)? {
                Some(frame) => frame,
                None => match state.tunnel_out.pop_front() {
                    Some(frame) => frame,
                    None => return Ok(None),
                },
            },
        };
        let Phase::Open(session) = &mut state.phase else {
            return Err(CoreError::Protocol);
        };
        let message = session.encrypt(&frame)?;
        state.split(&message);
        Ok(state.packets.pop_front())
    }

    fn own_beacon(&self, now: i64) -> Vec<u8> {
        let expires_at = now.saturating_add(GATEWAY_LIFETIME_MS);
        beacon_frame(&GatewayBeacon::sign(&self.core.identity, now, expires_at))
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
            state.frames.push_back(beacon_frame(&b));
        }
        Ok(())
    }

    /// One message at a time; the ACK of one lets the next one go.
    fn next_message(&self, state: &mut State, peer: &PeerId, now: i64) -> Result<Option<Vec<u8>>> {
        if let Some(sent) = &state.in_flight {
            return if now.saturating_sub(sent.sent_at) > ACK_TIMEOUT_MS {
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
        let no_files = shared.files_paused() || now < state.files_after;
        let chosen = shared
            .candidates(peer, MAX_ENVELOPE as u64, now)?
            .into_iter()
            .find(|c| {
                if c.is_file && no_files {
                    return false;
                }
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
        state.in_flight = Some(InFlight {
            id: item.id,
            dest: chosen.dest_id,
            is_file: chosen.is_file,
            sent_at: now,
        });
        let kind = if chosen.is_file { FILE_PART } else { MESSAGE };
        let ttl_ms = item
            .expires_at
            .saturating_sub(now)
            .clamp(0, i64::from(u32::MAX)) as u32;
        Ok(Some(
            [
                &[kind][..],
                &item.id.to_be_bytes(),
                &ttl_ms.to_be_bytes(),
                &chosen.dest_id,
                &item.payload,
            ]
            .concat(),
        ))
    }
}

fn beacon_frame(b: &GatewayBeacon) -> Vec<u8> {
    [
        &[BEACON][..],
        &b.gateway_id,
        &b.signature,
        &b.expires_at.to_be_bytes(),
        &b.hops.to_be_bytes(),
    ]
    .concat()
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
    use crate::db::{FileState, FriendRequest};
    use crate::device::{DeviceProfile, PowerMode};

    const MINUTE: i64 = 60_000;

    fn connect(a: &Arc<Core>, b: &Arc<Core>, max_packet: u32) -> (Arc<Link>, Arc<Link>) {
        (
            a.clone().open_link(true, max_packet).unwrap(),
            b.clone().open_link(false, max_packet).unwrap(),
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
    fn all_links_say_hello_at_the_same_moment() {
        for opened in [0, 70_000, 149_999, 150_000, 299_999] {
            let due = |now| slot(opened + HELLO_INTERVAL_MS / 2) < slot(now);
            let next = (opened..).step_by(1).find(|&now| due(now)).unwrap();
            assert_eq!(next % HELLO_INTERVAL_MS, 0);
            assert!((HELLO_INTERVAL_MS / 2..=HELLO_INTERVAL_MS * 3 / 2).contains(&(next - opened)));
        }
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
    fn call_signals_cross_between_contacts_only() {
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
            CallSignal::Ringing {
                call_id,
                aware: false,
                direct: true,
            },
            CallSignal::Direct {
                call_id,
                aware: false,
                key: vec![7; 16],
            },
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
    }

    #[test]
    fn only_friends_learn_about_the_hotspot() {
        let (a, b) = (open(&dir("w-a")), open(&dir("w-b")));
        let (la, lb) = connect(&a, &b, 500);
        run(&la, &lb, 0);
        let offer = WifiOffer {
            ssid: "AndroidShare_1234".into(),
            password: "k3y-for-friends".into(),
        };
        let receive = || {
            let mut got = Vec::new();
            while let Some(packet) = la.next_packet(0).unwrap() {
                got.extend(lb.receive(packet, 0).unwrap().wifi);
            }
            got
        };
        assert!(!la.send_wifi(offer.clone()).unwrap());
        assert!(receive().is_empty());
        // A added B, but B does not know A: it is told, and ignores it.
        a.add_contact(b.contact_code(), "B".into(), 0).unwrap();
        assert!(la.send_wifi(offer.clone()).unwrap());
        assert!(receive().is_empty());
        b.add_contact(a.contact_code(), "A".into(), 0).unwrap();
        let gone = WifiOffer {
            ssid: String::new(),
            password: String::new(),
        };
        for sent in [&offer, &gone] {
            assert!(la.send_wifi(sent.clone()).unwrap());
            assert_eq!(receive(), std::slice::from_ref(sent));
        }
        let short = WifiOffer {
            password: "short".into(),
            ..offer
        };
        assert!(la.send_wifi(short).is_err());
        for bad in [&[][..], &[5, b'a'], &[1, b'a', b'b'], &[1, 0xff]] {
            assert!(WifiOffer::from_frame(Reader(bad)).is_err());
        }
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
            (CALL_RINGING, vec![1]),
            (CALL_DIRECT, vec![0; 16]),
            (CALL_DIRECT, vec![0; 18]),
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

    fn strangers(core: &Arc<Core>) -> Vec<(String, Option<FriendRequest>)> {
        let found = core.status(0).unwrap().strangers;
        found.into_iter().map(|s| (s.name, s.request)).collect()
    }

    #[test]
    fn strangers_become_friends_only_if_both_want_it() {
        let (a, b) = (open(&dir("s-a")), open(&dir("s-b")));
        a.set_own_name(" Al\u{202e}ice ".into()).unwrap();
        assert!(a.set_own_name("x".repeat(65)).is_err());
        let (la, lb) = connect(&a, &b, 500);
        run(&la, &lb, 0);
        assert_eq!(strangers(&b), [("Alice".into(), None)]);
        assert!(a.chats(0).unwrap().is_empty() && b.chats(0).unwrap().is_empty());

        let (id_a, id_b) = (a.identity.peer_id(), b.identity.peer_id());
        a.request_friend(to_hex(&id_b), 0).unwrap();
        run(&la, &lb, 0);
        assert_eq!(strangers(&a), [("".into(), Some(FriendRequest::Sent))]);
        assert!(a.chats(0).unwrap().is_empty());
        let asked = b.chats(0).unwrap().remove(0);
        assert!(asked.request && asked.name == "Alice");
        // Not a friend yet: no answer, no place among the contacts.
        assert!(b.send_message(asked.id, "hi".into(), 0).is_err());
        assert!(b.status(0).unwrap().peers.is_empty());

        // Declined: everything is gone, and asking again changes nothing.
        b.decline_friend(to_hex(&id_a)).unwrap();
        let (la, lb) = connect(&a, &b, 500);
        run(&la, &lb, 0);
        assert!(b.chats(0).unwrap().is_empty());

        // B changes its mind.
        b.request_friend(to_hex(&id_a), 0).unwrap();
        run(&la, &lb, 0);
        for core in [&a, &b] {
            let chats = core.chats(0).unwrap();
            assert!(chats.len() == 1 && !chats[0].request);
            assert!(strangers(core).is_empty());
        }
        b.decline_friend(to_hex(&id_a)).unwrap();
        assert_eq!(b.chats(0).unwrap().len(), 1, "a friend was deleted");

        // A name chosen later replaces the placeholder and is followed, but not once the user gave one.
        assert_eq!(a.chats(0).unwrap()[0].name, "Nexus user");
        for name in ["Bob", "Bobby"] {
            b.set_own_name(name.into()).unwrap();
            run(&la, &lb, 0);
            assert_eq!(a.chats(0).unwrap()[0].name, name);
        }
        a.add_contact(b.contact_code(), "My Bob".into(), 0).unwrap();
        b.set_own_name("Eve".into()).unwrap();
        run(&la, &lb, 0);
        assert_eq!(a.chats(0).unwrap()[0].name, "My Bob");
    }

    #[test]
    fn one_scan_is_enough_and_messages_wait_as_a_request() {
        let (a, b) = (open(&dir("q-a")), open(&dir("q-b")));
        let chat = a.add_contact(b.contact_code(), "B".into(), 0).unwrap();
        for i in 0..7 {
            a.send_message(chat.clone(), format!("hi {i}"), 0).unwrap();
        }
        a.send_file(chat, "x.txt".into(), vec![1; 10], 0).unwrap();
        let (la, lb) = connect(&a, &b, 500);
        run(&la, &lb, 0);
        let held = b.chats(0).unwrap().remove(0);
        assert!(held.request);
        assert_eq!(held.messages.len(), 5, "a stranger can fill the phone");

        b.request_friend(to_hex(&a.identity.peer_id()), 0).unwrap();
        run(&la, &lb, 0);
        run(&la, &lb, 5_000);
        let chat = b.chats(0).unwrap().remove(0);
        assert!(!chat.request);
        assert_eq!(chat.messages.len(), 8);
        b.send_message(chat.id, "hello".into(), 5_000).unwrap();
        run(&la, &lb, 5_000);
        assert_eq!(a.chats(0).unwrap()[0].messages.len(), 9);
    }

    #[test]
    fn requests_from_many_strangers_are_limited() {
        let b = open(&dir("many"));
        for i in 0..30 {
            b.meet([i; 32], [i; 32], true, "x", 0).unwrap();
        }
        assert_eq!(b.chats(0).unwrap().len(), 20);
    }

    fn tunnel(to_gateway: bool, kind: TunnelKind) -> TunnelFrame {
        TunnelFrame {
            stream: 7,
            to_gateway,
            kind,
            data: b"example.org:443".to_vec(),
        }
    }

    /// Like [`run`], and returns what arrived on both sides.
    fn tunnels(a: &Link, b: &Link, now: i64) -> Vec<TunnelFrame> {
        let mut seen = Vec::new();
        for (from, to) in [(a, b), (b, a), (a, b)] {
            while let Some(packet) = from.next_packet(now).unwrap() {
                seen.extend(to.receive(packet, now).unwrap().tunnel);
            }
        }
        seen
    }

    #[test]
    fn a_gateway_serves_friends_and_only_while_it_is_on() {
        let (a, g) = (open(&dir("g-a")), open(&dir("g-g")));
        let (la, lg) = connect(&a, &g, 500);
        run(&la, &lg, 0);
        let gateways = || a.status(0).unwrap().gateways;
        assert!(gateways().is_empty());
        g.set_gateway(true);
        run(&la, &lg, 0);
        assert_eq!((gateways().len(), gateways()[0].hops), (1, 1));

        let refused = TunnelFrame {
            data: Vec::new(),
            ..tunnel(false, TunnelKind::Close)
        };
        let open = tunnel(true, TunnelKind::Open);
        la.send_tunnel(open.clone()).unwrap();
        assert_eq!(
            tunnels(&la, &lg, 0),
            std::slice::from_ref(&refused),
            "stranger"
        );
        befriend(&a, &g);
        la.send_tunnel(open.clone()).unwrap();
        assert_eq!(tunnels(&la, &lg, 0), std::slice::from_ref(&open));

        // Saving power.
        let set = |mode| {
            let saving = DeviceProfile {
                power_mode: mode,
                ..profile()
            };
            g.set_profile(saving, 0).unwrap();
        };
        set(PowerMode::Conservation);
        run(&la, &lg, 0);
        assert!(gateways().is_empty());
        la.send_tunnel(open.clone()).unwrap();
        assert_eq!(tunnels(&la, &lg, 0), [refused]);
        set(PowerMode::Balanced);
        run(&la, &lg, 0);
        assert_eq!(gateways().len(), 1);

        // The beacon is renewed while they stay together, and ends soon after they part.
        for now in [5 * MINUTE, 10 * MINUTE] {
            run(&la, &lg, now);
        }
        assert_eq!(a.status(20 * MINUTE).unwrap().gateways.len(), 1);
        assert!(a.status(22 * MINUTE).unwrap().gateways.is_empty());
        let long = TunnelFrame {
            data: vec![0; MAX_TUNNEL + 1],
            ..open
        };
        assert!(la.send_tunnel(long).is_err());
    }

    #[test]
    fn messages_go_before_gateway_traffic() {
        let (a, g) = (open(&dir("p-a")), open(&dir("p-g")));
        let chat = befriend(&a, &g);
        g.set_gateway(true);
        let (la, lg) = connect(&a, &g, 60_000);
        run(&la, &lg, 0);
        la.send_tunnel(tunnel(true, TunnelKind::Open)).unwrap();
        a.send_message(chat, "hi".into(), 0).unwrap();
        let first = la.next_packet(0).unwrap().unwrap();
        assert_eq!(lg.receive(first, 0).unwrap().tunnel, None);
        assert_eq!(only_message(&g, 0).text, "hi");
    }

    #[test]
    fn gateway_use_is_counted_per_day() {
        let path = dir("use");
        let core = open(&path);
        let (x, y) = ("01".repeat(32), "02".repeat(32));
        assert_eq!(core.add_gateway_use(x.clone(), 10, 5).unwrap(), 5);
        assert_eq!(core.add_gateway_use(x.clone(), 10, 5).unwrap(), 10);
        assert_eq!(core.add_gateway_use(y, 10, 1).unwrap(), 1);
        drop(core);
        let core = open(&path);
        assert_eq!(core.gateway_use(10).unwrap(), 11);
        assert_eq!(core.add_gateway_use(x, 11, 3).unwrap(), 3);
        assert_eq!(core.gateway_use(11).unwrap(), 3);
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
            let link = a.clone().open_link(false, 500).unwrap();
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
        let link = a.clone().open_link(true, 500).unwrap();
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
        let link = a.clone().open_link(true, 500).unwrap();
        for n in 0..200_u32 {
            let mut junk = vec![0; 60_000];
            junk[..4].copy_from_slice(&n.to_be_bytes());
            let outcome = link.accept_message(&[9; 32], &junk, 1_000, false, 0);
            assert_eq!(outcome, Outcome::Relayed);
            // The same one again takes no space.
            link.accept_message(&[9; 32], &junk, 1_000, false, 0);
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

    fn file(core: &Core, now: i64) -> super::super::files::FileRecord {
        only_message(core, now).file.unwrap()
    }

    fn saving(on: bool) -> crate::device::DeviceProfile {
        crate::device::DeviceProfile {
            power_mode: if on {
                PowerMode::Conservation
            } else {
                PowerMode::Balanced
            },
            ..profile()
        }
    }

    fn bytes(len: usize) -> Vec<u8> {
        (0..len).map(|i| (i * 7 + i / 251) as u8).collect()
    }

    #[test]
    fn file_crosses_a_link_and_leaves_nothing_behind() {
        for len in [1, 700_001] {
            let (a, b) = (open(&dir("file-a")), open(&dir("file-b")));
            let chat = befriend(&a, &b);
            a.send_file(chat, "../plan.pdf".into(), bytes(len), 0)
                .unwrap();
            assert_eq!(only_message(&a, 0).delivery, Delivery::Queued);
            let (la, lb) = connect(&a, &b, 60_000);
            run(&la, &lb, 0);
            assert_eq!(only_message(&a, 0).delivery, Delivery::Delivered);
            let got = only_message(&b, 0);
            let record = file(&b, 0);
            assert_eq!(
                (record.name.as_str(), record.state),
                ("_plan.pdf", FileState::Ready)
            );
            assert!(b.file_content(got.id.clone()).unwrap() == bytes(len));
            // The two parity shards were not needed any more.
            assert!(
                lock(&a.shared)
                    .candidates(&[0; 32], u64::MAX >> 1, 0)
                    .unwrap()
                    .is_empty()
            );
            b.remove_file(got.id.clone()).unwrap();
            assert!(matches!(
                b.file_content(got.id),
                Err(CoreError::UnknownFile)
            ));
        }
    }

    #[test]
    fn file_survives_the_loss_of_any_two_shards_on_the_way() {
        for lost in [[0, 1], [2, 5], [3, 4]] {
            let (a, r, b) = (open(&dir("fr-a")), open(&dir("fr-r")), open(&dir("fr-b")));
            let chat = befriend(&a, &b);
            let (lr, lb) = connect(&r, &b, 60_000);
            run(&lr, &lb, 0);
            a.send_file(chat, "x.bin".into(), bytes(1_000), 0).unwrap();
            let (la, lr) = connect(&a, &r, 60_000);
            run(&la, &lr, 0);
            assert_eq!(only_message(&a, 0).delivery, Delivery::Sent);
            let parts = lock(&r.shared).candidates(&[0; 32], 100_000, 0).unwrap();
            assert_eq!(parts.len(), 6);
            for shard in lost {
                lock(&r.shared).ack_lkq(parts[shard].id).unwrap();
            }
            let (lr, lb) = connect(&r, &b, 60_000);
            run(&lr, &lb, MINUTE);
            assert_eq!(file(&b, 0).state, FileState::Ready, "lost {lost:?}");
            assert!(b.file_content(only_message(&b, 0).id).unwrap() == bytes(1_000));
            // Meeting B later settles it on A's side.
            let (la, lb) = connect(&a, &b, 60_000);
            run(&la, &lb, MINUTE);
            assert_eq!(only_message(&a, MINUTE).delivery, Delivery::Delivered);
        }
    }

    #[test]
    fn conservation_pauses_files_but_not_messages() {
        for sender_saves in [true, false] {
            let (a, b) = (open(&dir("fp-a")), open(&dir("fp-b")));
            let chat = befriend(&a, &b);
            let weak = if sender_saves { &a } else { &b };
            weak.set_profile(saving(true), 0).unwrap();
            a.send_file(chat.clone(), "x.bin".into(), bytes(300_000), 0)
                .unwrap();
            a.send_message(chat, "hi".into(), 0).unwrap();
            let (la, lb) = connect(&a, &b, 60_000);
            run(&la, &lb, 0);
            assert_eq!(only_message(&b, 0).text, "hi");
            weak.set_profile(saving(false), 0).unwrap();
            // At once, not at the next try.
            run(&la, &lb, 1);
            let chats = b.chats(1).unwrap();
            let files: Vec<_> = chats[0]
                .messages
                .iter()
                .filter_map(|m| m.file.as_ref())
                .collect();
            assert_eq!(files[0].state, FileState::Ready);
        }
    }

    #[test]
    fn voice_notes_travel_while_both_phones_save_power() {
        let (a, r, b) = (open(&dir("vo-a")), open(&dir("vo-r")), open(&dir("vo-b")));
        let chat = befriend(&a, &b);
        for core in [&a, &r, &b] {
            core.set_profile(saving(true), 0).unwrap();
        }
        let (lr, lb) = connect(&r, &b, 244);
        run(&lr, &lb, 0);
        a.send_voice(chat.clone(), 12_300, bytes(40_000), 0)
            .unwrap();
        let id = only_message(&a, 0).id;
        // Ours can be played before it has left.
        assert!(a.file_content(id.clone()).unwrap() == bytes(40_000));
        let (la, lr) = connect(&a, &r, 244);
        run(&la, &lr, 0);
        let (lr, lb) = connect(&r, &b, 244);
        run(&lr, &lb, MINUTE);
        let got = file(&b, 0);
        assert_eq!((got.state, got.voice_ms), (FileState::Ready, Some(12_300)));
        let (la, lb) = connect(&a, &b, 244);
        run(&la, &lb, MINUTE);
        assert_eq!(only_message(&a, MINUTE).delivery, Delivery::Delivered);
        // Deleting ours later does not take the delivery back.
        a.remove_file(id.clone()).unwrap();
        assert_eq!(only_message(&a, MINUTE).delivery, Delivery::Delivered);
        assert!(a.file_content(id).is_err());
        assert!(a.send_voice(chat, 1, bytes(1024 * 1024 + 1), 0).is_err());
    }

    #[test]
    fn announced_limit_really_fits() {
        for (free_mb, mode) in [
            (40, PowerMode::Balanced),
            (40, PowerMode::Conservation),
            (4_000, PowerMode::Balanced),
        ] {
            let (a, b) = (open(&dir("li-a")), open(&dir("li-b")));
            let chat = befriend(&a, &b);
            let p = crate::device::DeviceProfile::new(3_000, free_mb, 8, false, false, mode);
            a.set_profile(p, 0).unwrap();
            let max = super::super::files::max_file_bytes(p.limits()) as usize;
            a.send_file(chat, "x".into(), bytes(max), 0).unwrap();
        }
    }

    #[test]
    fn paused_files_do_not_block_messages() {
        let (a, b) = (open(&dir("pf-a")), open(&dir("pf-b")));
        let chat = befriend(&a, &b);
        // 40 MB free storage: a 10 MB outbox, half of it while saving power.
        let small = |mode| crate::device::DeviceProfile::new(8_000, 40, 8, false, false, mode);
        a.set_profile(small(PowerMode::Balanced), 0).unwrap();
        for len in [3_400_000, 30_000, 4_000] {
            while a.send_file(chat.clone(), "x".into(), bytes(len), 0).is_ok() {}
        }
        a.set_profile(small(PowerMode::Conservation), 0).unwrap();
        for _ in 0..20 {
            a.send_message(chat.clone(), "help ".repeat(1_000), 0)
                .unwrap();
        }
        assert_eq!(a.status(0).unwrap().counts.queued_messages, 20);
    }

    #[test]
    fn file_crosses_bluetooth_sized_packets() {
        for max_packet in [20, 244, 512] {
            let (a, b) = (open(&dir("fb-a")), open(&dir("fb-b")));
            let chat = befriend(&a, &b);
            a.send_file(chat, "x.bin".into(), bytes(200_000), 0)
                .unwrap();
            let (la, lb) = connect(&a, &b, max_packet);
            run(&la, &lb, 0);
            assert!(b.file_content(only_message(&b, 0).id).unwrap() == bytes(200_000));
        }
    }

    #[test]
    fn full_phone_takes_the_file_once_there_is_room() {
        let (a, b) = (open(&dir("full-a")), open(&dir("full-b")));
        let chat = befriend(&a, &b);
        // 8 MB free storage: 2 MB for files.
        let small =
            crate::device::DeviceProfile::new(8_000, 8, 8, false, false, PowerMode::Balanced);
        b.set_profile(small, 0).unwrap();
        a.send_file(chat, "big.bin".into(), bytes(2_000_000), 0)
            .unwrap();
        let (la, lb) = connect(&a, &b, 60_000);
        run(&la, &lb, 0);
        assert_eq!(file(&b, 0).state, FileState::NoRoom);
        b.set_profile(profile(), 0).unwrap();
        run(&la, &lb, 6 * MINUTE);
        assert_eq!(file(&b, 0).state, FileState::Ready);
    }

    #[test]
    fn files_leave_room_for_messages_and_can_be_cancelled() {
        let (a, b) = (open(&dir("cap-a")), open(&dir("cap-b")));
        let chat = befriend(&a, &b);
        // 40 MB free storage: a 10 MB outbox, 5 MB of it for files.
        let small =
            crate::device::DeviceProfile::new(8_000, 40, 8, false, false, PowerMode::Balanced);
        a.set_profile(small, 0).unwrap();
        let send = |len| a.send_file(chat.clone(), "x".into(), bytes(len), 0);
        assert!(matches!(send(0), Err(CoreError::InvalidFile)));
        assert!(matches!(
            send(16 * 1024 * 1024 + 1),
            Err(CoreError::InvalidFile)
        ));
        send(3_000_000).unwrap();
        assert!(matches!(send(3_000_000), Err(CoreError::NoRoomForFile)));
        // The refused one left no trace.
        let id = only_message(&a, 0).id;
        assert_eq!(a.status(0).unwrap().counts.queued_messages, 0);
        a.remove_file(id).unwrap();
        assert_eq!(only_message(&a, 0).delivery, Delivery::Failed);
        send(3_000_000).unwrap();
    }

    #[test]
    fn relayed_files_never_push_out_messages() {
        let a = open(&dir("ff-a"));
        let small =
            crate::device::DeviceProfile::new(8_000, 40, 8, false, false, PowerMode::Balanced);
        a.set_profile(small, 0).unwrap();
        let link = a.clone().open_link(true, 500).unwrap();
        let junk = |n: u8| [&[n; 32][..], &[0; 60_000]].concat();
        link.accept_message(&[9; 32], &junk(255), 1_000, false, 0);
        for n in 0..200 {
            let outcome = link.accept_message(&[9; 32], &junk(n), 1_000, true, 0);
            assert_eq!(outcome, Outcome::Relayed);
        }
        assert_eq!(a.status(0).unwrap().counts.relaying, 1);
    }

    #[test]
    fn unfinished_file_expires_and_a_crash_shows_as_failed() {
        let (a, b) = (open(&dir("fe-a")), open(&dir("fe-b")));
        let chat = befriend(&a, &b);
        a.send_file(chat, "x".into(), bytes(300_000), 0).unwrap();
        let (la, lb) = connect(&a, &b, 60_000);
        for _ in 0..12 {
            for (from, to) in [(&la, &lb), (&lb, &la)] {
                if let Some(packet) = from.next_packet(0).unwrap() {
                    to.receive(packet, 0).unwrap();
                }
            }
        }
        assert_eq!(file(&b, 0).state, FileState::Receiving);
        assert!((1..100).contains(&file(&b, 0).percent));
        let week = 7 * 24 * 60 * MINUTE;
        assert_eq!(only_message(&a, week).delivery, Delivery::Failed);
        lock(&b.private).expire_files(2 * week).unwrap();
        assert_eq!(
            (file(&b, 0).state, file(&b, 0).shards),
            (FileState::Expired, 0)
        );
    }
}
