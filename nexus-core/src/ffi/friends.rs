//! Names, friend requests and who may use this phone's internet.
//! All of it travels inside the encrypted link, so nobody can read names off the air.

use std::sync::atomic::Ordering;

use super::{
    Core, CoreError, MAX_NAME_CHARS, MAX_OWN_NAME_CHARS, Result, from_hex, lock, parse_contact,
    to_hex,
};
use crate::crypto::PeerId;
use crate::db::{FriendRequest, Id, Peer, PrivateDb};

/// Strangers can make identities for free, so what they may leave here is limited.
// shortcut: once full, new requests are dropped until some are answered
const MAX_REQUESTS: u32 = 20;
/// A web page could open link after link.
const MAX_INVITED: u32 = 20;
const MAX_REQUEST_MESSAGES: u32 = 5;
const MAX_REQUEST_TEXT: usize = 2_000;
const MAX_MET: usize = 256;
pub(super) const UNNAMED: &str = "Nexus user";

#[derive(Debug, Clone, uniffi::Record)]
pub struct StrangerRecord {
    pub id: String,
    /// Chosen by them and not verified. May be empty.
    pub name: String,
    pub request: Option<FriendRequest>,
}

#[uniffi::export]
impl Core {
    /// What people nearby see. Empty if not set.
    pub fn own_name(&self) -> Result<String> {
        Ok(lock(&self.private).own_name()?)
    }

    /// Empty hides the name.
    pub fn set_own_name(&self, name: String) -> Result<()> {
        let name = clean_name(&name);
        if name.chars().count() > MAX_OWN_NAME_CHARS {
            return Err(CoreError::InvalidName);
        }
        lock(&self.private).set_own_name(&name)?;
        self.announce();
        Ok(())
    }

    /// Adds the friend from an invitation and returns the conversation ID. `name` is what the link
    /// says; what they say themselves once they meet replaces it. A friend stays as they are.
    /// Unless the user `confirmed` it in the app, they are not a friend yet: they get nothing from
    /// us before [`Self::request_friend`].
    pub fn add_invited(
        &self,
        code: String,
        name: String,
        confirmed: bool,
        now: i64,
    ) -> Result<String> {
        let (id, x25519_public) = parse_contact(&code).ok_or(CoreError::InvalidContact)?;
        if id == self.identity.peer_id() {
            return Err(CoreError::InvalidContact);
        }
        let private = lock(&self.private);
        let known = private.peer(&id)?;
        if known.as_ref().is_some_and(|p| p.trusted)
            && let Some(chat) = private.conversation_with(&id)?
        {
            return Ok(to_hex(&chat));
        }
        let name: String = clean_name(&name).chars().take(MAX_OWN_NAME_CHARS).collect();
        // Their request came from themselves; anyone could have changed the link.
        let shown = &match &known {
            Some(asked) if asked.display_name != UNNAMED => asked.display_name.clone(),
            _ if name.is_empty() => UNNAMED.into(),
            _ => name,
        };
        let state = private.friend_request(&id)?;
        // Who was asked by the user already is no surprise.
        let confirmed = confirmed || state == Some(FriendRequest::Sent);
        if !confirmed
            && state != Some(FriendRequest::Invited)
            && private.count_requests(FriendRequest::Invited)? >= MAX_INVITED
        {
            return Err(CoreError::TooManyInvited);
        }
        let chat = private.atomic(|| {
            let chat = if confirmed {
                self.befriend(&private, id, x25519_public, shown, now)?
            } else {
                private.put_peer(&Peer {
                    id,
                    x25519_public,
                    display_name: shown.clone(),
                    trusted: false,
                    last_seen_at: known.as_ref().and_then(|p| p.last_seen_at),
                })?;
                private.set_friend_request(&id, Some(FriendRequest::Invited))?;
                open_chat(&private, &id, shown, now)?
            };
            if shown != UNNAMED {
                private.set_friend_name(&id, shown)?;
            }
            Ok::<_, CoreError>(chat)
        })?;
        Ok(to_hex(&chat))
    }

    /// What the user calls a friend. Empty goes back to what they call themselves.
    pub fn rename_friend(&self, peer_id: String, name: String, now: i64) -> Result<()> {
        let id = from_hex(&peer_id).ok_or(CoreError::UnknownSender)?;
        let name = clean_name(&name);
        if name.chars().count() > MAX_NAME_CHARS {
            return Err(CoreError::InvalidName);
        }
        let private = lock(&self.private);
        let peer = private
            .peer(&id)?
            .filter(|p| p.trusted)
            .ok_or(CoreError::UnknownSender)?;
        let name = match private.friend_name(&id)? {
            _ if !name.is_empty() => name,
            Some(own) => own,
            None => UNNAMED.into(),
        };
        self.befriend(&private, id, peer.x25519_public, &name, now)?;
        Ok(())
    }

    /// Asks somebody who is or was nearby, or accepts if they asked first or came from a link.
    pub fn request_friend(&self, peer_id: String, now: i64) -> Result<()> {
        let id = from_hex(&peer_id).ok_or(CoreError::NotNearby)?;
        let private = lock(&self.private);
        if let Some(FriendRequest::Received | FriendRequest::Invited) =
            private.friend_request(&id)?
        {
            return self.accept(&private, id, now);
        }
        if !lock(&self.met).contains_key(&id) {
            return Err(CoreError::NotNearby);
        }
        if !private.is_trusted(&id)? {
            private.set_friend_request(&id, Some(FriendRequest::Sent))?;
            self.announce();
        }
        Ok(())
    }

    pub fn decline_friend(&self, peer_id: String) -> Result<()> {
        let id = from_hex(&peer_id).ok_or(CoreError::UnknownChat)?;
        Ok(lock(&self.private).decline_request(&id)?)
    }

    /// Whether friends next to this phone may use its internet. Conservation mode pauses it.
    pub fn set_gateway(&self, on: bool) {
        self.gateway.store(on, Ordering::Relaxed);
    }

    /// Counts what a friend used on `day`, in local days since 1970, and returns their total.
    pub fn add_gateway_use(&self, peer_id: String, day: i64, bytes: u32) -> Result<u64> {
        let id = from_hex(&peer_id).ok_or(CoreError::UnknownSender)?;
        Ok(lock(&self.private).add_gateway_use(&id, day, bytes)?)
    }

    /// Bytes passed on for all friends on `day`.
    pub fn gateway_use(&self, day: i64) -> Result<u64> {
        Ok(lock(&self.private).gateway_use(day)?)
    }
}

impl Core {
    pub(super) fn gateway_on(&self) -> bool {
        self.gateway.load(Ordering::Relaxed) && !lock(&self.shared).files_paused()
    }

    pub(super) fn announce(&self) {
        self.profile_version.fetch_add(1, Ordering::Relaxed);
    }

    /// Makes somebody a trusted contact, or renames one, and returns the conversation.
    pub(super) fn befriend(
        &self,
        private: &PrivateDb,
        id: PeerId,
        x25519_public: [u8; 32],
        name: &str,
        now: i64,
    ) -> Result<Id> {
        let last_seen_at = private.peer(&id)?.and_then(|p| p.last_seen_at);
        private.put_peer(&Peer {
            id,
            x25519_public,
            display_name: name.into(),
            trusted: true,
            last_seen_at,
        })?;
        private.set_friend_request(&id, None)?;
        lock(&self.shared).set_author_trusted(&id, true)?;
        let chat = open_chat(private, &id, name, now)?;
        self.announce();
        Ok(chat)
    }

    fn accept(&self, private: &PrivateDb, id: PeerId, now: i64) -> Result<()> {
        let peer = private.peer(&id)?.ok_or(CoreError::NotNearby)?;
        self.befriend(private, id, peer.x25519_public, &peer.display_name, now)?;
        Ok(())
    }

    /// The other side of a link told its name, and whether it wants us as a friend or has us
    /// as one: between friends both sides say so. True if something changed.
    pub(super) fn meet(
        &self,
        id: PeerId,
        x25519_public: [u8; 32],
        wants_us: bool,
        name: &str,
        now: i64,
    ) -> Result<bool> {
        let name = clean_name(name);
        let private = lock(&self.private);
        {
            let mut met = lock(&self.met);
            if met.len() >= MAX_MET && !met.contains_key(&id) {
                met.clear(); // those still here come back with their next hello
            }
            met.insert(id, name.clone());
        }
        if let Some(friend) = private.peer(&id)?.filter(|p| p.trusted) {
            if name.is_empty() {
                return Ok(true);
            }
            // Names that the user gave stay. Others follow what the friend calls themselves.
            let known = private.friend_name(&id)?;
            let follows =
                friend.display_name == UNNAMED || known.as_ref() == Some(&friend.display_name);
            if known.as_ref() != Some(&name) {
                private.set_friend_name(&id, &name)?;
            }
            if follows && friend.display_name != name {
                self.befriend(&private, id, x25519_public, &name, now)?;
            }
            return Ok(true);
        }
        if !wants_us {
            return Ok(true);
        }
        let shown = if name.is_empty() { UNNAMED } else { &name };
        match private.friend_request(&id)? {
            Some(FriendRequest::Sent) => {
                self.befriend(&private, id, x25519_public, shown, now)?;
            }
            Some(FriendRequest::Declined) => {}
            // Still waits for the user, but now they said their name themselves.
            Some(FriendRequest::Invited) => {
                if !name.is_empty() {
                    private.set_friend_name(&id, &name)?;
                    private.put_peer(&Peer {
                        id,
                        x25519_public,
                        display_name: name.clone(),
                        trusted: false,
                        last_seen_at: Some(now),
                    })?;
                    open_chat(&private, &id, &name, now)?;
                }
            }
            None if private.count_requests(FriendRequest::Received)? >= MAX_REQUESTS => {}
            None | Some(FriendRequest::Received) => {
                private.put_peer(&Peer {
                    id,
                    x25519_public,
                    display_name: shown.into(),
                    trusted: false,
                    last_seen_at: Some(now),
                })?;
                private.set_friend_request(&id, Some(FriendRequest::Received))?;
                open_chat(&private, &id, shown, now)?;
            }
        }
        Ok(true)
    }

    /// Our side of [`Self::meet`]: whether we want `peer` as a friend, and our name.
    pub(super) fn introduction(&self, peer: &PeerId) -> Result<(bool, String)> {
        let private = lock(&self.private);
        let wanted =
            private.is_trusted(peer)? || private.friend_request(peer)? == Some(FriendRequest::Sent);
        Ok((wanted, private.own_name()?))
    }

    pub(super) fn strangers(&self, private: &PrivateDb) -> Result<Vec<StrangerRecord>> {
        let mut found = Vec::new();
        for (id, name) in lock(&self.met).iter() {
            if !private.is_trusted(id)? {
                found.push(StrangerRecord {
                    id: to_hex(id),
                    name: name.clone(),
                    request: private.friend_request(id)?,
                });
            }
        }
        Ok(found)
    }
}

/// The conversation with this person, created or renamed.
fn open_chat(private: &PrivateDb, id: &PeerId, name: &str, now: i64) -> Result<Id> {
    if let Some(chat) = private.conversation_with(id)? {
        private.rename_conversation(&chat, name)?;
        return Ok(chat);
    }
    let chat = private.new_id()?;
    private.insert_conversation(&chat, Some(id), name, now)?;
    Ok(chat)
}

/// Whether a stranger may leave one more message.
pub(super) fn fits_request(private: &PrivateDb, chat: &Id, text: &str) -> Result<bool> {
    let held = private.messages(chat, MAX_REQUEST_MESSAGES)?.len();
    Ok(held < MAX_REQUEST_MESSAGES as usize && text.len() <= MAX_REQUEST_TEXT)
}

/// Without characters that could hide or reorder the text around a name.
pub(super) fn clean_name(name: &str) -> String {
    let hidden = |c: char| {
        c.is_control()
            || matches!(c, '\u{200B}'..='\u{200F}' | '\u{2028}'..='\u{202E}' | '\u{2060}'..='\u{2069}' | '\u{FEFF}')
    };
    name.replace(hidden, "").trim().into()
}
