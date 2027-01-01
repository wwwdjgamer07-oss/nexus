//! The Kotlin boundary. IDs cross as hex, private keys never do: the only secret passed in is
//! the 32-byte storage key, and nothing secret is ever returned.

mod chat;
mod files;
mod friends;
mod link;
mod mail;
mod privacy;
mod stickers;

use std::collections::HashMap;
use std::path::Path;
use std::sync::atomic::{AtomicBool, AtomicU8, AtomicU32, Ordering};
use std::sync::{Arc, Mutex, MutexGuard, PoisonError};

use zeroize::Zeroizing;

use crate::crypto::{CryptoError, Envelope, Identity, PROOF, PeerId, verify_key_proof};
use crate::db::{
    DbError, Delivery, FriendRequest, Id, Message, Peer, PrivateDb, SharedCounts, SharedDb,
};
use crate::device::{DeviceLimits, DeviceProfile, PowerMode};
use crate::routing::RoutingTable;
use crate::shard::{ShardError, ShardedObject};
use files::{FileRecord, Part};
use friends::StrangerRecord;
use link::Link;
use mail::{Links, Mail, Reach};

const MESSAGE_TTL_MS: u32 = 7 * 24 * 60 * 60 * 1_000;
const MESSAGE_PRIORITY: u8 = 100;
/// Envelope content: message ID, sent time, text. The ID lets the recipient drop repeats.
const HEADER: usize = 16 + 8;
/// With its envelope this still fits one Noise message; checked in `link.rs`.
const MAX_TEXT: usize = 65_000;
const MAX_NAME_CHARS: usize = 64;
/// Shorter than what is accepted, because earlier versions allowed more.
const MAX_OWN_NAME_CHARS: usize = 32;
// shortcut: chats() returns this many messages each, add paging before histories get longer
const MESSAGES_PER_CHAT: u32 = 200;
const CONTACT_PREFIX: &str = "nexus:";

#[derive(Debug, thiserror::Error, uniffi::Error)]
#[uniffi(flat_error)]
pub enum CoreError {
    #[error("the storage key must be 32 bytes")]
    BadKeyLength,
    #[error("the storage key does not match this database")]
    WrongKey,
    #[error("this contact code is not valid")]
    InvalidContact,
    #[error("this name is too long")]
    InvalidName,
    #[error("a message needs 1 to {MAX_TEXT} bytes")]
    InvalidMessage,
    #[error("the text about you can have up to 140 characters")]
    InvalidAbout,
    #[error("an avatar is a still WebP of at most 256 pixels and 25 kB")]
    InvalidAvatar,
    #[error("this message is not here")]
    UnknownMessage,
    #[error("conversation not found")]
    UnknownChat,
    #[error("too many new contacts from links; accept or remove some first")]
    TooManyInvited,
    #[error("the sender is not a contact")]
    UnknownSender,
    #[error("the envelope cannot be opened")]
    InvalidEnvelope,
    #[error("the other device broke the protocol")]
    Protocol,
    #[error("the other device stopped answering")]
    Stalled,
    #[error("calls need a direct Wi-Fi link")]
    NoCallLink,
    #[error("this person is no longer nearby")]
    NotNearby,
    #[error("the link to the gateway is gone")]
    NoTunnel,
    #[error("the DHT cannot be reached")]
    NoDht,
    #[error("a file needs 1 byte to 16 MB")]
    InvalidFile,
    #[error(
        "no room to queue this file now: wait until others are sent, send a smaller one, or charge the phone if it is saving power"
    )]
    NoRoomForFile,
    #[error("this is not a sticker that Nexus can send")]
    InvalidSticker,
    #[error("there is room for 300 stickers and GIFs: remove some first")]
    TooManyStickers,
    #[error("this file is not here")]
    UnknownFile,
    #[error("the file cannot be split or rebuilt: {0}")]
    Shard(#[from] ShardError),
    #[error("storage error: {0}")]
    Storage(DbError),
    #[error("crypto error: {0}")]
    Crypto(#[from] CryptoError),
}

impl From<DbError> for CoreError {
    fn from(e: DbError) -> Self {
        match e {
            DbError::WrongKey => Self::WrongKey,
            other => Self::Storage(other),
        }
    }
}

type Result<T> = std::result::Result<T, CoreError>;

#[derive(Debug, Clone, uniffi::Record)]
pub struct ChatRecord {
    pub id: String,
    /// `None` = group.
    pub peer_id: Option<String>,
    pub name: String,
    pub unread: u32,
    /// From somebody who is not a friend yet. Accept or decline before answering.
    pub request: bool,
    /// Added by a link, and not confirmed yet. They get nothing from us until then.
    pub pending: bool,
    /// The friend's own words.
    pub about: String,
    /// Changes with the friend's picture; see [`Core::avatar`].
    pub avatar_id: Option<String>,
    pub pinned: Option<MessageRecord>,
    /// See [`Core::set_wallpaper`].
    pub wallpaper: u32,
    /// New messages disappear after this time. 0 = never.
    pub keep_hours: u32,
    /// When the friend last had Nexus open near us, if both sides share that.
    pub last_seen: Option<i64>,
    /// Oldest first.
    pub messages: Vec<MessageRecord>,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct MessageRecord {
    pub id: String,
    pub mine: bool,
    pub text: String,
    pub sent_at: i64,
    pub delivery: Delivery,
    /// Set for a file; the text is empty then.
    pub file: Option<FileRecord>,
    pub my_reaction: Option<String>,
    pub their_reaction: Option<String>,
    /// The message that this one answers. It may not be here.
    pub reply_to: Option<String>,
    pub starred: bool,
    /// Ours, and the friend said that they read it.
    pub read: bool,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct PeerRecord {
    pub id: String,
    pub name: String,
    /// Chance from 0 to 1 that a message handed to the mesh gets there.
    pub predictability: f64,
    pub reach: Reach,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct GatewayRecord {
    pub id: String,
    /// Set if the gateway is a contact.
    pub name: Option<String>,
    pub hops: u32,
    pub trusted: bool,
    pub expires_at: i64,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct StatusRecord {
    pub counts: SharedCounts,
    /// Every friend, near or not.
    pub peers: Vec<PeerRecord>,
    /// People met since the start who are not friends, near or not.
    pub strangers: Vec<StrangerRecord>,
    /// Best first.
    pub gateways: Vec<GatewayRecord>,
}

#[uniffi::export]
pub fn power_mode(battery_pct: u8, throttled: bool) -> PowerMode {
    PowerMode::from_readings(battery_pct, throttled)
}

#[uniffi::export]
pub fn device_profile(
    ram_mb: u32,
    free_storage_mb: u64,
    cpu_cores: u32,
    has_wifi_aware: bool,
    has_strongbox: bool,
    power_mode: PowerMode,
) -> DeviceProfile {
    DeviceProfile::new(
        ram_mb,
        free_storage_mb,
        cpu_cores,
        has_wifi_aware,
        has_strongbox,
        power_mode,
    )
}

#[uniffi::export]
pub fn device_limits(profile: DeviceProfile) -> DeviceLimits {
    profile.limits()
}

/// Both databases and this device's identity. Calls block, so keep them off the main thread.
/// Locks are always taken in this order: a link's own state, `private`, `shared`, `routes`,
/// `met` or `here`. `links` and `mail` come last, and never together.
#[derive(uniffi::Object)]
pub struct Core {
    private: Mutex<PrivateDb>,
    shared: Mutex<SharedDb>,
    routes: Mutex<RoutingTable>,
    identity: Identity,
    battery_pct: AtomicU8,
    /// The user shares this phone's internet, and there is some.
    gateway: AtomicBool,
    /// Names of everyone who connected since the start, as they gave them.
    met: Mutex<HashMap<PeerId, String>>,
    /// Goes up when links should tell the other side our name and who our friends are again.
    profile_version: AtomicU32,
    here: Mutex<privacy::Here>,
    /// Goes up when links should check what to tell friends about us being here.
    presence_version: AtomicU32,
    /// The file sent last, split already.
    encoded: Mutex<Option<Arc<ShardedObject>>>,
    links: Mutex<Links>,
    mail: Mutex<Mail>,
}

/// A panic elsewhere must not lock the user out; SQLite has already rolled back.
fn lock<T>(mutex: &Mutex<T>) -> MutexGuard<'_, T> {
    mutex.lock().unwrap_or_else(PoisonError::into_inner)
}

#[uniffi::export]
impl Core {
    /// Opens or creates `private.db` and `shared.db` in `dir`, and creates this device's
    /// identity on first use.
    #[uniffi::constructor]
    pub fn open(dir: String, key: Vec<u8>, profile: DeviceProfile, now: i64) -> Result<Arc<Self>> {
        let key = Zeroizing::new(key);
        let key: &[u8; 32] = key
            .as_slice()
            .try_into()
            .map_err(|_| CoreError::BadKeyLength)?;
        let dir = Path::new(&dir);
        let private = PrivateDb::open(dir.join("private.db"), profile, key)?;
        let shared = SharedDb::open(dir.join("shared.db"), profile)?;
        let identity = match private.identity()? {
            Some(sealed) => sealed.open(key)?,
            None => {
                let identity = Identity::generate()?;
                private.save_identity(&identity.seal(key)?, now)?;
                identity
            }
        };
        private.save_device_config(&profile, now)?;
        // Picks up messages saved just before a crash.
        flush(&private, &shared, &identity, now)?;
        private.expire_files(now)?;
        private.expire_travellers(now)?;
        Ok(Arc::new(Self {
            routes: Mutex::new(RoutingTable::load(&private, identity.peer_id(), now)?),
            battery_pct: AtomicU8::new(100),
            gateway: AtomicBool::new(false),
            met: Mutex::default(),
            profile_version: AtomicU32::new(1),
            here: Mutex::default(),
            presence_version: AtomicU32::new(1),
            encoded: Mutex::default(),
            links: Mutex::new(Links::new(now)),
            mail: Mutex::default(),
            private: Mutex::new(private),
            shared: Mutex::new(shared),
            identity,
        }))
    }

    /// Call when battery, thermal state or free storage changes.
    pub fn set_profile(&self, profile: DeviceProfile, now: i64) -> Result<()> {
        let mut private = lock(&self.private);
        let mut shared = lock(&self.shared);
        private.set_profile(profile)?;
        shared.set_profile(profile)?;
        private.save_device_config(&profile, now)?;
        // Larger limits may have made room for waiting messages.
        flush(&private, &shared, &self.identity, now)
    }

    /// Told to connected peers, so that they do not hand messages to a phone about to die.
    pub fn set_battery(&self, battery_pct: u8) {
        self.battery_pct.store(battery_pct, Ordering::Relaxed);
    }

    /// Starts a connection to a nearby device. `initiator` is the side that connected;
    /// `max_packet` is the largest packet the radio can carry, at least 20 bytes.
    pub fn open_link(self: Arc<Self>, initiator: bool, max_packet: u32) -> Result<Arc<Link>> {
        Link::open(self, initiator, max_packet)
    }

    /// Public keys to give to a friend. Safe to share; it proves the keys belong together.
    pub fn contact_code(&self) -> String {
        let keys = [
            &self.identity.key_proof()[..],
            &self.identity.x25519_public(),
        ]
        .concat();
        format!("{CONTACT_PREFIX}{}", to_hex(&keys))
    }

    /// Adds a trusted contact, or renames one, and returns the conversation ID.
    /// Without a name, it stays as it is, or is filled in once they meet.
    pub fn add_contact(&self, code: String, name: String, now: i64) -> Result<String> {
        let name = name.trim();
        if name.chars().count() > MAX_NAME_CHARS {
            return Err(CoreError::InvalidName);
        }
        let (id, x25519_public) = parse_contact(&code).ok_or(CoreError::InvalidContact)?;
        if id == self.identity.peer_id() {
            return Err(CoreError::InvalidContact);
        }
        let private = lock(&self.private);
        let known = private.peer(&id)?.map(|p| p.display_name);
        let name = match &known {
            Some(known) if name.is_empty() => known,
            None if name.is_empty() => friends::UNNAMED,
            _ => name,
        };
        let chat = self.befriend(&private, id, x25519_public, name, now)?;
        Ok(to_hex(&chat))
    }

    pub fn chats(&self, now: i64) -> Result<Vec<ChatRecord>> {
        let private = lock(&self.private);
        private.prune_messages(now)?;
        let shared = lock(&self.shared);
        let allowed = private.privacy()?;
        let mut chats = Vec::new();
        for c in private.conversations()? {
            let (request, pending) = match &c.peer_id {
                Some(peer) if !private.is_trusted(peer)? => {
                    let pending = private.friend_request(peer)? == Some(FriendRequest::Invited);
                    (!pending, pending)
                }
                _ => (false, false),
            };
            let mut reactions = private.reactions(&c.id)?;
            let replies = private.replies(&c.id)?;
            let starred = private.starred_ids(&c.id)?;
            let read = if allowed.read_receipts {
                private.read_ids(&c.id)?
            } else {
                Default::default()
            };
            let mut messages = Vec::new();
            for (m, outbox_id) in private.messages(&c.id, MESSAGES_PER_CHAT)? {
                let id = m.id;
                let (my_reaction, their_reaction) = reactions.remove(&id).unwrap_or_default();
                let record = self.message_record(&private, &shared, m, outbox_id, now)?;
                let read = read.contains(&id);
                messages.push(MessageRecord {
                    // It went through a relay, whose word comes later or never.
                    delivery: if read {
                        Delivery::Delivered
                    } else {
                        record.delivery
                    },
                    read,
                    my_reaction,
                    their_reaction,
                    reply_to: replies.get(&id).map(|t| to_hex(t)),
                    starred: starred.contains(&id),
                    ..record
                });
            }
            let settings = private.chat_settings(&c.id)?;
            let pinned = match settings.pinned {
                Some(id) => private.message_with_outbox(&id)?,
                None => None,
            };
            let (about, avatar) = match &c.peer_id {
                Some(peer) => private.friend_summary(peer)?,
                None => Default::default(),
            };
            chats.push(ChatRecord {
                id: to_hex(&c.id),
                peer_id: c.peer_id.map(|p| to_hex(&p)),
                name: c.title,
                unread: c.unread,
                request,
                pending,
                about,
                avatar_id: avatar.map(|id| to_hex(&id)),
                pinned: pinned
                    .map(|(m, outbox)| self.message_record(&private, &shared, m, outbox, now))
                    .transpose()?,
                wallpaper: settings.wallpaper,
                keep_hours: settings.keep_ms.map_or(0, |ms| (ms / 3_600_000) as u32),
                last_seen: match &c.peer_id {
                    Some(peer) if allowed.presence => private.last_seen(peer)?,
                    _ => None,
                },
                messages,
            });
        }
        Ok(chats)
    }

    /// Saves the message, then seals and queues it. Once this returns, the message is safe:
    /// if the queue is full it stays saved and is queued later.
    pub fn send_message(&self, chat_id: String, text: String, now: i64) -> Result<()> {
        self.send_reply(chat_id, text, None, now)
    }

    pub fn status(&self, now: i64) -> Result<StatusRecord> {
        let private = lock(&self.private);
        let trusted: Vec<_> = private.peers()?;
        let reach: HashMap<_, _> = trusted
            .iter()
            .map(|p| (p.id, self.reach(&p.id, now)))
            .collect();
        let shared = lock(&self.shared);
        let mut routes = lock(&self.routes);
        routes.age(now);
        let peers = trusted
            .into_iter()
            .filter(|p| p.trusted)
            .map(|p| PeerRecord {
                id: to_hex(&p.id),
                name: p.display_name,
                predictability: routes.predictability(&p.id),
                reach: reach[&p.id],
            })
            .collect();
        let mut gateways = Vec::new();
        for g in shared.gateways(now)? {
            let peer = private.peer(&g.gateway_id)?;
            gateways.push(GatewayRecord {
                id: to_hex(&g.gateway_id),
                trusted: peer.as_ref().is_some_and(|p| p.trusted),
                name: peer.map(|p| p.display_name),
                hops: g.hops,
                expires_at: g.expires_at,
            });
        }
        let mut counts = shared.counts(now)?;
        // Reactions and the like are no messages to the user.
        counts.queued_messages = counts
            .queued_messages
            .saturating_sub(private.queued_signals()?);
        Ok(StatusRecord {
            counts,
            strangers: self.strangers(&private)?,
            peers,
            gateways,
        })
    }
}

/// Not exported: only links call these.
impl Core {
    /// Without what [`Self::chats`] adds: reactions, the reply, the star, and whether it was read.
    fn message_record(
        &self,
        private: &PrivateDb,
        shared: &SharedDb,
        m: Message,
        outbox_id: Option<i64>,
        now: i64,
    ) -> Result<MessageRecord> {
        // The outbox drops expired items, so a missing one was never delivered.
        let expired = m.delivery == Delivery::Queued
            && match outbox_id {
                Some(id) => !shared.is_queued(id, now)?,
                None => false,
            };
        Ok(MessageRecord {
            // Files have no text. Looking for one in every message takes most of the time.
            file: if m.body.is_empty() {
                self.file_record(private, &m.id)?
            } else {
                None
            },
            id: to_hex(&m.id),
            mine: m.sender_id.is_none(),
            text: m.body,
            sent_at: m.sent_at,
            delivery: if expired {
                Delivery::Failed
            } else {
                m.delivery
            },
            my_reaction: None,
            their_reaction: None,
            reply_to: None,
            starred: false,
            read: false,
        })
    }

    /// Opens an envelope addressed to this device and saves the message or part of a file.
    /// Repeats are ignored.
    fn receive_envelope(&self, envelope: &Envelope, now: i64) -> Result<Received> {
        let private = lock(&self.private);
        private.atomic(|| self.receive_into(&private, envelope, now))
    }

    fn receive_into(&self, private: &PrivateDb, envelope: &Envelope, now: i64) -> Result<Received> {
        let (sender, content) = self
            .identity
            .open_envelope(envelope)
            .map_err(|_| CoreError::InvalidEnvelope)?;
        let conversation_id = private
            .conversation_with(&sender)?
            .ok_or(CoreError::UnknownSender)?;
        let friend = private.is_trusted(&sender)?;
        if Part::is_part(&content) {
            if !friend {
                return Err(CoreError::UnknownSender);
            }
            let part = Part::parse(&content).ok_or(CoreError::InvalidEnvelope)?;
            return self.receive_part(private, sender, conversation_id, &part, now);
        }
        if let Some(done) = Self::receive_signal(private, &conversation_id, friend, &content) {
            return done;
        }
        let (id, sent_at, body) = parse_content(&content).ok_or(CoreError::InvalidEnvelope)?;
        if private.message(&id)?.is_some() || private.is_gone(&id)? {
            return Ok(Received::Saved);
        }
        if !friend && !friends::fits_request(private, &conversation_id, &body)? {
            return Err(CoreError::UnknownSender);
        }
        private.insert_message(&Message {
            id,
            conversation_id,
            sender_id: Some(sender),
            body,
            // A clock running ahead must not pin a message to the bottom of the chat.
            sent_at: sent_at.min(now),
            delivery: Delivery::Delivered,
        })?;
        private.message_arrived(&id, now)?;
        Ok(Received::Saved)
    }
}

/// What became of an envelope addressed to this device.
enum Received {
    Saved,
    /// It belongs to a file that is complete.
    File,
    NoRoom,
}

/// The conversation with this ID and the other person in it.
fn recipient(private: &PrivateDb, chat_id: &str) -> Result<(Id, Peer)> {
    let chat: Id = from_hex(chat_id).ok_or(CoreError::UnknownChat)?;
    let peer = private
        .conversations()?
        .into_iter()
        .find(|c| c.id == chat)
        .and_then(|c| c.peer_id)
        .ok_or(CoreError::UnknownChat)?;
    let peer = private
        .peer(&peer)?
        .filter(|p| p.trusted)
        .ok_or(CoreError::UnknownChat)?;
    Ok((chat, peer))
}

/// Hands every saved but unqueued message to the outbox. The two databases cannot share a
/// transaction, so a crash can queue one twice; the recipient drops the repeat by its ID.
fn flush(private: &PrivateDb, shared: &SharedDb, identity: &Identity, now: i64) -> Result<()> {
    flush_messages(private, shared, identity, now)?;
    chat::flush_signals(private, shared, identity, now)
}

fn flush_messages(
    private: &PrivateDb,
    shared: &SharedDb,
    identity: &Identity,
    now: i64,
) -> Result<()> {
    let waiting = private.unqueued_messages()?;
    if waiting.is_empty() {
        return Ok(());
    }
    let chats = private.conversations()?;
    for m in waiting {
        if private.file(&m.id)?.is_some() {
            // A crash hit before its parts were queued, and they are gone.
            private.set_delivery(&m.id, Delivery::Failed)?;
            continue;
        }
        let peer = match chats
            .iter()
            .find(|c| c.id == m.conversation_id)
            .and_then(|c| c.peer_id)
        {
            Some(peer) => private.peer(&peer)?,
            None => None,
        };
        let content =
            Zeroizing::new([&m.id[..], &m.sent_at.to_be_bytes(), m.body.as_bytes()].concat());
        let sealed = peer.map(|p| (p.id, identity.seal_for(&p.x25519_public, &content)));
        let Some((dest, Ok(envelope))) = sealed else {
            // One impossible message must not hold up the rest.
            private.set_delivery(&m.id, Delivery::Failed)?;
            continue;
        };
        match shared.enqueue_message(&dest, &envelope, MESSAGE_PRIORITY, now, MESSAGE_TTL_MS) {
            Ok(outbox_id) => private.link_outbox(&m.id, outbox_id)?,
            Err(DbError::CapExceeded { .. }) => break,
            Err(other) => return Err(other.into()),
        }
    }
    Ok(())
}

fn parse_content(content: &[u8]) -> Option<(Id, i64, String)> {
    let (id, rest) = content.split_first_chunk()?;
    let (sent_at, body) = rest.split_first_chunk()?;
    let body = String::from_utf8(body.to_vec()).ok()?;
    Some((*id, i64::from_be_bytes(*sent_at), body))
}

/// Checks a scanned code before the user is asked for a name.
#[uniffi::export]
pub fn is_contact_code(code: String) -> bool {
    parse_contact(&code).is_some()
}

fn parse_contact(code: &str) -> Option<(PeerId, [u8; 32])> {
    let keys: [u8; PROOF + 32] = from_hex(code.trim().strip_prefix(CONTACT_PREFIX)?)?;
    let (proof, x25519_public) = keys.split_first_chunk::<PROOF>()?;
    let id = verify_key_proof(proof, x25519_public).ok()?;
    Some((id, x25519_public.try_into().ok()?))
}

fn to_hex(bytes: &[u8]) -> String {
    bytes.iter().map(|b| format!("{b:02x}")).collect()
}

fn from_hex<const N: usize>(text: &str) -> Option<[u8; N]> {
    let digits = text.as_bytes();
    if digits.len() != 2 * N {
        return None;
    }
    let mut out = [0; N];
    for (byte, pair) in out.iter_mut().zip(digits.as_chunks::<2>().0) {
        let digit = |c: u8| (c as char).to_digit(16);
        *byte = (digit(pair[0])? * 16 + digit(pair[1])?) as u8;
    }
    Some(out)
}

#[cfg(test)]
mod tests {
    use super::*;

    const DAY: i64 = 24 * 60 * 60 * 1_000;

    pub(super) fn profile() -> DeviceProfile {
        DeviceProfile::new(8_000, 100_000, 8, false, false, PowerMode::Balanced)
    }

    pub(super) fn dir(name: &str) -> String {
        let dir = std::env::temp_dir().join(format!("nexus-ffi-{name}-{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&dir);
        std::fs::create_dir_all(&dir).unwrap();
        dir.display().to_string()
    }

    pub(super) fn open(dir: &str) -> Arc<Core> {
        Core::open(dir.into(), vec![7; 32], profile(), 0).unwrap()
    }

    pub(super) fn only_message(core: &Core, now: i64) -> MessageRecord {
        let chats = core.chats(now).unwrap();
        assert_eq!((chats.len(), chats[0].messages.len()), (1, 1));
        chats[0].messages[0].clone()
    }

    #[test]
    fn bad_input_is_refused() {
        let (alice, bob) = (open(&dir("stranger-a")), open(&dir("stranger-b")));
        let chat = alice
            .add_contact(bob.contact_code(), "Bob".into(), 0)
            .unwrap();
        let code = bob.contact_code();
        let swapped = format!("{}{}", &code[..code.len() - 64], "11".repeat(32));
        for bad in [
            "",
            "nexus:",
            "nexus:zz",
            &swapped,
            &alice.contact_code(),
            &code[6..],
        ] {
            let result = alice.add_contact(bad.into(), "X".into(), 0);
            assert!(matches!(result, Err(CoreError::InvalidContact)), "{bad}");
        }
        assert!(is_contact_code(code.clone()) && !is_contact_code(swapped));
        assert!(matches!(
            alice.add_contact(code.clone(), "x".repeat(65), 0),
            Err(CoreError::InvalidName)
        ));
        // No name keeps the one there is.
        alice.add_contact(code, " ".into(), 0).unwrap();
        assert_eq!(alice.chats(0).unwrap()[0].name, "Bob");
        bob.add_contact(alice.contact_code(), "".into(), 0).unwrap();
        assert_eq!(bob.chats(0).unwrap()[0].name, "Nexus user");
        for bad in [" ".to_string(), "x".repeat(MAX_TEXT + 1)] {
            let result = alice.send_message(chat.clone(), bad, 0);
            assert!(matches!(result, Err(CoreError::InvalidMessage)));
        }
        alice.send_message(chat, "x".repeat(MAX_TEXT), 0).unwrap();
        assert!(matches!(
            alice.send_message("00".into(), "x".into(), 0),
            Err(CoreError::UnknownChat)
        ));
    }

    #[test]
    fn data_survives_reopening_and_needs_the_right_key() {
        let path = dir("reopen");
        let bob = open(&dir("reopen-b"));
        let code = {
            let core = open(&path);
            let chat = core
                .add_contact(bob.contact_code(), "Bob".into(), 0)
                .unwrap();
            core.send_message(chat, "hi".into(), 0).unwrap();
            core.contact_code()
        };
        let wrong = Core::open(path.clone(), vec![8; 32], profile(), 0);
        assert!(matches!(wrong.err(), Some(CoreError::WrongKey)));
        let short = Core::open(path.clone(), vec![7; 31], profile(), 0);
        assert!(matches!(short.err(), Some(CoreError::BadKeyLength)));
        let core = open(&path);
        assert_eq!(core.contact_code(), code, "identity changed");
        assert_eq!(only_message(&core, 0).text, "hi");
    }

    #[test]
    fn message_saved_before_a_crash_is_queued_on_the_next_start() {
        let path = dir("crash");
        let bob = open(&dir("crash-b"));
        {
            let core = open(&path);
            let chat = core
                .add_contact(bob.contact_code(), "Bob".into(), 0)
                .unwrap();
            let private = lock(&core.private);
            private
                .insert_message(&Message {
                    id: [1; 16],
                    conversation_id: from_hex(&chat).unwrap(),
                    sender_id: None,
                    body: "almost lost".into(),
                    sent_at: 0,
                    delivery: Delivery::Queued,
                })
                .unwrap();
        }
        let core = open(&path);
        assert_eq!(core.status(0).unwrap().counts.queued_messages, 1);
        drop(core);
        assert_eq!(
            open(&path).status(0).unwrap().counts.queued_messages,
            1,
            "queued twice"
        );
    }

    #[test]
    fn expired_message_is_shown_as_failed() {
        let (alice, bob) = (open(&dir("expire-a")), open(&dir("expire-b")));
        let chat = alice
            .add_contact(bob.contact_code(), "Bob".into(), 0)
            .unwrap();
        alice.send_message(chat, "hi".into(), 0).unwrap();
        assert_eq!(only_message(&alice, 7 * DAY - 1).delivery, Delivery::Queued);
        assert_eq!(only_message(&alice, 7 * DAY).delivery, Delivery::Failed);
    }
}
