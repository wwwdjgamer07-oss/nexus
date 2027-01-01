//! Reactions, replies, stars, looks of a chat, and the profiles that friends see.

use super::stickers::picture;
use super::*;
use crate::crypto::sha256;
use crate::db::Details;

/// In place of the sent time, like for parts of files.
const SIGNAL_MARK: [u8; 8] = [0xff, 0xff, 0xff, 0xff, 0xff, 0xff, 0xff, 0xfe];
/// Never valid UTF-8, so versions before 0.3 refuse a signal instead of showing it as a message.
const NOT_TEXT: u8 = 0xff;
/// Message, time, emoji.
const REACTION: u8 = 1;
/// Message, and the one that it answers.
const REPLY: u8 = 2;
/// Messages that the sender read.
const READ: u8 = 3;
/// About 1 kB, like a longer text.
const MAX_READ: usize = 64;
const SIGNAL_PRIORITY: u8 = 95;
const MAX_EMOJI: usize = 32;
const MAX_ABOUT_CHARS: usize = 140;
const AVATAR_EDGE: u32 = 256;
const MAX_AVATAR: usize = 25_000;
const MAX_KEEP_HOURS: u32 = 365 * 24;

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct ProfileRecord {
    pub name: String,
    pub about: String,
    pub avatar: Option<Vec<u8>>,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct StarredRecord {
    pub chat_id: String,
    pub chat_name: String,
    pub message: MessageRecord,
}

fn is_avatar(content: &[u8]) -> bool {
    content.len() <= MAX_AVATAR && picture(content, AVATAR_EDGE) == Some(false)
}

#[uniffi::export]
impl Core {
    /// Like [`Self::send_message`]. `reply_to` is a message of the same chat.
    pub fn send_reply(
        &self,
        chat_id: String,
        text: String,
        reply_to: Option<String>,
        now: i64,
    ) -> Result<()> {
        if text.trim().is_empty() || text.len() > MAX_TEXT {
            return Err(CoreError::InvalidMessage);
        }
        let private = lock(&self.private);
        let (chat, _) = recipient(&private, &chat_id)?;
        let target = match reply_to {
            Some(id) => {
                let id: Id = from_hex(&id).ok_or(CoreError::UnknownMessage)?;
                private
                    .message(&id)?
                    .filter(|m| m.conversation_id == chat)
                    .ok_or(CoreError::UnknownMessage)?;
                Some(id)
            }
            None => None,
        };
        let id = private.new_id()?;
        private.atomic(|| {
            private.insert_message(&Message {
                id,
                conversation_id: chat,
                sender_id: None,
                body: text,
                sent_at: now,
                delivery: Delivery::Queued,
            })?;
            if let Some(target) = target {
                private.set_reply(&chat, &id, &target)?;
                private.insert_signal(&chat, &[&[REPLY][..], &id, &target].concat(), now)?;
            }
            Ok::<_, CoreError>(())
        })?;
        flush(&private, &lock(&self.shared), &self.identity, now)
    }

    /// One per person and message. Empty takes it back.
    pub fn react(&self, message_id: String, emoji: String, now: i64) -> Result<()> {
        if emoji.len() > MAX_EMOJI || emoji.chars().any(char::is_control) {
            return Err(CoreError::InvalidMessage);
        }
        let id: Id = from_hex(&message_id).ok_or(CoreError::UnknownMessage)?;
        let private = lock(&self.private);
        let chat = private
            .message(&id)?
            .ok_or(CoreError::UnknownMessage)?
            .conversation_id;
        recipient(&private, &to_hex(&chat))?;
        private.atomic(|| {
            // The last change must win there too, even if the clock went back.
            let at = match private.reacted_at(&chat, &id)? {
                Some(last) => now.max(last.saturating_add(1)),
                None => now,
            };
            private.set_reaction(&chat, &id, true, &emoji, at)?;
            let body = [&[REACTION][..], &id, &at.to_be_bytes(), emoji.as_bytes()].concat();
            private.insert_signal(&chat, &body, now)?;
            Ok::<_, CoreError>(())
        })?;
        flush(&private, &lock(&self.shared), &self.identity, now)
    }

    pub fn set_starred(&self, message_id: String, on: bool) -> Result<()> {
        let id = from_hex(&message_id).ok_or(CoreError::UnknownMessage)?;
        Ok(lock(&self.private).set_starred(&id, on)?)
    }

    /// Newest first, from all chats.
    pub fn starred(&self, now: i64) -> Result<Vec<StarredRecord>> {
        let private = lock(&self.private);
        let shared = lock(&self.shared);
        let chats = private.conversations()?;
        let mut found = Vec::new();
        for (m, outbox_id) in private.starred()? {
            let Some(chat) = chats.iter().find(|c| c.id == m.conversation_id) else {
                continue;
            };
            found.push(StarredRecord {
                chat_id: to_hex(&chat.id),
                chat_name: chat.title.clone(),
                message: self.message_record(&private, &shared, m, outbox_id, now)?,
            });
        }
        Ok(found)
    }

    /// At most one per chat, and only on this phone.
    pub fn pin_message(&self, chat_id: String, message_id: Option<String>) -> Result<()> {
        let chat = from_hex(&chat_id).ok_or(CoreError::UnknownChat)?;
        let message = match message_id {
            Some(id) => Some(from_hex(&id).ok_or(CoreError::UnknownMessage)?),
            None => None,
        };
        Ok(lock(&self.private).pin(&chat, message.as_ref())?)
    }

    /// 0 is drawn from the friend's key; the rest is up to the app.
    pub fn set_wallpaper(&self, chat_id: String, wallpaper: u32) -> Result<()> {
        let chat = from_hex(&chat_id).ok_or(CoreError::UnknownChat)?;
        Ok(lock(&self.private).set_wallpaper(&chat, wallpaper)?)
    }

    /// Deletes messages from now on this many hours after they came, on this phone only.
    /// 0 keeps them.
    pub fn set_keep_hours(&self, chat_id: String, hours: u32, now: i64) -> Result<()> {
        let chat = from_hex(&chat_id).ok_or(CoreError::UnknownChat)?;
        let keep = (hours > 0).then(|| i64::from(hours.min(MAX_KEEP_HOURS)) * 3_600_000);
        Ok(lock(&self.private).set_keep(&chat, keep, now)?)
    }

    pub fn own_profile(&self) -> Result<ProfileRecord> {
        let private = lock(&self.private);
        let details = private.own_details()?;
        Ok(ProfileRecord {
            name: private.own_name()?,
            about: details.about,
            avatar: details.avatar,
        })
    }

    /// Only friends get these two, and only over a direct link. The avatar is a still WebP of at
    /// most 256 pixels and 25 kB.
    pub fn set_own_details(&self, about: String, avatar: Option<Vec<u8>>) -> Result<()> {
        let about = friends::clean_name(&about);
        if about.chars().count() > MAX_ABOUT_CHARS {
            return Err(CoreError::InvalidAbout);
        }
        if avatar.as_ref().is_some_and(|a| !is_avatar(a)) {
            return Err(CoreError::InvalidAvatar);
        }
        lock(&self.private).set_own_details(&Details { about, avatar })?;
        self.announce();
        Ok(())
    }

    pub fn avatar(&self, peer_id: String) -> Result<Option<Vec<u8>>> {
        let id = from_hex(&peer_id).ok_or(CoreError::UnknownSender)?;
        Ok(lock(&self.private).friend_details(&id)?.avatar)
    }
}

/// Not exported: only links and other parts of the bridge call these.
impl Core {
    /// What only friends are told: the hash of our avatar, or zeros, and the text about us.
    pub(super) fn details_for(&self, peer: &PeerId) -> Result<Option<Vec<u8>>> {
        let private = lock(&self.private);
        if !private.is_trusted(peer)? {
            return Ok(None);
        }
        let details = private.own_details()?;
        let hash = details.avatar.map_or([0; 32], |a| sha256(&[&a]));
        Ok(Some([&hash[..], details.about.as_bytes()].concat()))
    }

    pub(super) fn avatar_for(&self, peer: &PeerId) -> Result<Option<Vec<u8>>> {
        let private = lock(&self.private);
        if !private.is_trusted(peer)? {
            return Ok(None);
        }
        Ok(private.own_details()?.avatar)
    }

    /// Whether something changed, and whether their avatar is missing here.
    pub(super) fn take_details(
        &self,
        peer: &PeerId,
        hash: [u8; 32],
        about: &str,
    ) -> Result<(bool, bool)> {
        let about = friends::clean_name(about);
        if about.chars().count() > MAX_ABOUT_CHARS {
            return Err(CoreError::Protocol);
        }
        let private = lock(&self.private);
        if !private.is_trusted(peer)? {
            return Ok((false, false));
        }
        let (known, avatar) = private.friend_summary(peer)?;
        let mut changed = known != about;
        if changed {
            private.set_friend_about(peer, &about)?;
        }
        if hash == [0; 32] {
            if avatar.is_some() {
                private.set_friend_avatar(peer, None)?;
                changed = true;
            }
            return Ok((changed, false));
        }
        Ok((changed, avatar != Some(private.avatar_id(&hash))))
    }

    pub(super) fn take_avatar(&self, peer: &PeerId, content: &[u8]) -> Result<bool> {
        let private = lock(&self.private);
        if !private.is_trusted(peer)? || !is_avatar(content) {
            return Ok(false);
        }
        private.set_friend_avatar(peer, Some(content))?;
        Ok(true)
    }

    /// A reaction or the like from a friend. `None` if `content` is something else.
    pub(super) fn receive_signal(
        private: &PrivateDb,
        chat: &Id,
        friend: bool,
        content: &[u8],
    ) -> Option<Result<Received>> {
        let body = content.get(16..)?.strip_prefix(&SIGNAL_MARK)?;
        let body = body.strip_prefix(&[NOT_TEXT])?;
        if !friend {
            return Some(Err(CoreError::UnknownSender));
        }
        Some(take_signal(private, chat, body).map(|()| Received::Saved))
    }
}

fn take_signal(private: &PrivateDb, chat: &Id, body: &[u8]) -> Result<()> {
    let (&kind, rest) = body.split_first().ok_or(CoreError::InvalidEnvelope)?;
    if kind == READ {
        let (messages, rest) = rest.as_chunks::<16>();
        if messages.is_empty() || messages.len() > MAX_READ || !rest.is_empty() {
            return Err(CoreError::InvalidEnvelope);
        }
        // Who does not tell others does not learn it from them, not even later.
        if private.privacy()?.read_receipts {
            for message in messages {
                private.set_read(chat, message)?;
            }
        }
        return Ok(());
    }
    let (message, rest) = rest
        .split_first_chunk::<16>()
        .ok_or(CoreError::InvalidEnvelope)?;
    if private.is_gone(message)? {
        return Ok(());
    }
    match kind {
        REACTION => {
            let (at, emoji) = rest.split_first_chunk().ok_or(CoreError::InvalidEnvelope)?;
            let emoji = std::str::from_utf8(emoji).map_err(|_| CoreError::InvalidEnvelope)?;
            if emoji.len() > MAX_EMOJI || emoji.chars().any(char::is_control) {
                return Err(CoreError::InvalidEnvelope);
            }
            private.set_reaction(chat, message, false, emoji, i64::from_be_bytes(*at))?;
        }
        REPLY => {
            let target = rest.try_into().map_err(|_| CoreError::InvalidEnvelope)?;
            // Only the sender of a message says what it answers.
            if private
                .message(message)?
                .is_none_or(|m| m.conversation_id == *chat && m.sender_id.is_some())
            {
                private.set_reply(chat, message, target)?;
            }
        }
        // From a newer version. Refusing it would only make it come again.
        _ => {}
    }
    Ok(())
}

pub(super) fn insert_receipts(
    private: &PrivateDb,
    chat: &Id,
    messages: &[Id],
    now: i64,
) -> Result<()> {
    for part in messages.chunks(MAX_READ) {
        private.insert_signal(chat, &[&[READ][..], &part.concat()].concat(), now)?;
    }
    Ok(())
}

/// Hands waiting signals to the outbox, like `flush` does for messages.
pub(super) fn flush_signals(
    private: &PrivateDb,
    shared: &SharedDb,
    identity: &Identity,
    now: i64,
) -> Result<()> {
    let waiting = private.unqueued_signals()?;
    if waiting.is_empty() {
        return Ok(());
    }
    let chats = private.conversations()?;
    for signal in waiting {
        let peer = chats
            .iter()
            .find(|c| c.id == signal.conversation_id)
            .and_then(|c| c.peer_id);
        let Some(peer) = peer.map(|p| private.peer(&p)).transpose()?.flatten() else {
            continue;
        };
        let content =
            Zeroizing::new([&signal.id[..], &SIGNAL_MARK, &[NOT_TEXT], &signal.body].concat());
        let envelope = identity.seal_for(&peer.x25519_public, &content)?;
        match shared.enqueue_message(&peer.id, &envelope, SIGNAL_PRIORITY, now, MESSAGE_TTL_MS) {
            Ok(outbox_id) => private.link_signal(&signal.id, outbox_id)?,
            Err(DbError::CapExceeded { .. }) => break,
            Err(other) => return Err(other.into()),
        }
    }
    Ok(())
}

#[cfg(test)]
pub(super) mod tests {
    use super::super::stickers::tests::webp;
    use super::super::tests::{dir, open};
    use super::*;

    const HOUR: i64 = 3_600_000;

    pub(in crate::ffi) fn run(a: &Link, b: &Link, now: i64) {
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

    pub(in crate::ffi) fn meet(a: &Arc<Core>, b: &Arc<Core>, now: i64) -> (Arc<Link>, Arc<Link>) {
        let links = (
            a.clone().open_link(true, 500).unwrap(),
            b.clone().open_link(false, 500).unwrap(),
        );
        run(&links.0, &links.1, now);
        links
    }

    pub(in crate::ffi) fn friends(name: &str) -> (Arc<Core>, Arc<Core>, String, String) {
        let (a, b) = (
            open(&dir(&format!("{name}-a"))),
            open(&dir(&format!("{name}-b"))),
        );
        let to_b = a.add_contact(b.contact_code(), "B".into(), 0).unwrap();
        let to_a = b.add_contact(a.contact_code(), "A".into(), 0).unwrap();
        (a, b, to_b, to_a)
    }

    pub(in crate::ffi) fn chat(core: &Core, now: i64) -> ChatRecord {
        core.chats(now).unwrap().remove(0)
    }

    #[test]
    fn reactions_and_replies_reach_the_friend_even_through_a_relay() {
        let (a, b, to_b, to_a) = friends("react");
        a.send_message(to_b, "first".into(), 1).unwrap();
        meet(&a, &b, 1);
        let first = chat(&b, 1).messages[0].id.clone();
        for emoji in ["👍", "❤️", ""] {
            b.react(first.clone(), emoji.into(), 2).unwrap();
        }
        b.react(first.clone(), "😂".into(), 1).unwrap(); // the clock went back
        b.send_reply(to_a.clone(), "answer".into(), Some(first.clone()), 3)
            .unwrap();
        assert_eq!(b.status(3).unwrap().counts.queued_messages, 1);

        // Everything goes through R, which cannot tell what it carries.
        let r = open(&dir("react-r"));
        let day = 24 * HOUR;
        drop(meet(&r, &a, day));
        meet(&b, &r, day);
        assert!(r.chats(day).unwrap().is_empty());
        meet(&r, &a, day + 5);
        let got = chat(&a, day + 5).messages;
        assert_eq!(got.len(), 2);
        assert_eq!(got[0].their_reaction.as_deref(), Some("😂"));
        assert_eq!((&got[0].my_reaction, &got[0].reply_to), (&None, &None));
        assert_eq!(got[1].reply_to, Some(first.clone()));
        assert_eq!(
            chat(&b, day + 5).messages[0].my_reaction.as_deref(),
            Some("😂")
        );

        // B kept its copies until A confirms them itself.
        assert!(lock(&b.private).queued_signals().unwrap() > 0);
        meet(&a, &b, day + 6);
        assert_eq!(lock(&b.private).queued_signals().unwrap(), 0);
        assert_eq!(chat(&a, day + 6).messages.len(), 2);

        assert!(b.react(first.clone(), "x".repeat(33), 7).is_err());
        assert!(b.react("00".repeat(16), "👍".into(), 7).is_err());
        assert!(
            b.send_reply(to_a, "x".into(), Some("00".repeat(16)), 7)
                .is_err()
        );
    }

    #[test]
    fn older_versions_and_strangers_see_no_signals_as_messages() {
        let (a, b, to_b, _) = friends("signal");
        a.send_message(to_b, "hi".into(), 1).unwrap();
        let id = chat(&a, 1).messages[0].id.clone();
        a.react(id, "👍".into(), 2).unwrap();
        let signal = [&[0; 16][..], &SIGNAL_MARK, &[NOT_TEXT, REACTION]].concat();
        assert!(!Part::is_part(&signal) && parse_content(&signal).is_none());

        let private = lock(&b.private);
        let chat = private.conversations().unwrap()[0].id;
        let refused = Core::receive_signal(&private, &chat, false, &signal).unwrap();
        assert!(matches!(refused, Err(CoreError::UnknownSender)));
        // Cut short, and one that only a newer version knows.
        assert!(
            Core::receive_signal(&private, &chat, true, &signal)
                .unwrap()
                .is_err()
        );
        let newer = [&signal[..25], &[99], &[7; 16]].concat();
        assert!(
            Core::receive_signal(&private, &chat, true, &newer)
                .unwrap()
                .is_ok()
        );
    }

    #[test]
    fn profiles_reach_friends_only_and_follow_changes() {
        let (a, b, ..) = friends("profile");
        let s = open(&dir("profile-s"));
        let avatar = webp(256, 256, false, 24_000);
        a.set_own_name("Ann".into()).unwrap();
        a.set_own_details("Hello there".into(), Some(avatar.clone()))
            .unwrap();
        let id = to_hex(&a.identity.peer_id());
        let (la, lb) = meet(&a, &b, 0);
        let (sa, ls) = meet(&a, &s, 0);
        let got = chat(&b, 0);
        assert_eq!(
            (got.about.as_str(), got.name.as_str()),
            ("Hello there", "A")
        );
        assert_eq!(b.avatar(id.clone()).unwrap(), Some(avatar));
        // A stranger learns the name inside the link, and nothing else. Asking does not help.
        assert_eq!(s.avatar(id.clone()).unwrap(), None);
        assert_eq!(s.status(0).unwrap().strangers[0].name, "Ann");
        assert_eq!(a.details_for(&s.identity.peer_id()).unwrap(), None);
        assert_eq!(a.avatar_for(&s.identity.peer_id()).unwrap(), None);
        assert!(
            !a.take_avatar(&s.identity.peer_id(), &webp(9, 9, false, 99))
                .unwrap()
        );

        // While connected. A name that B chose stays.
        let other = webp(200, 200, false, 900);
        a.set_own_details(String::new(), Some(other.clone()))
            .unwrap();
        a.set_own_name("Anna".into()).unwrap();
        run(&la, &lb, 1);
        run(&sa, &ls, 1);
        let changed = chat(&b, 1);
        assert_eq!((changed.about.as_str(), changed.name.as_str()), ("", "A"));
        assert_ne!(changed.avatar_id, got.avatar_id);
        assert_eq!(b.avatar(id.clone()).unwrap(), Some(other));
        a.set_own_details(String::new(), None).unwrap();
        run(&la, &lb, 2);
        assert_eq!(chat(&b, 2).avatar_id, None);
        assert_eq!(b.avatar(id).unwrap(), None);

        // A name that came from the friend follows them.
        b.add_contact(a.contact_code(), "Anna".into(), 3).unwrap();
        a.set_own_name("Annabel".into()).unwrap();
        run(&la, &lb, 3);
        assert_eq!(chat(&b, 3).name, "Annabel");

        for bad in [
            webp(257, 10, false, 99),
            webp(10, 10, true, 99),
            webp(10, 10, false, 25_001),
        ] {
            let result = a.set_own_details(String::new(), Some(bad));
            assert!(matches!(result, Err(CoreError::InvalidAvatar)));
        }
        assert!(a.set_own_details("x".repeat(141), None).is_err());
        assert_eq!(a.own_profile().unwrap().name, "Annabel");
    }

    #[test]
    fn disappearing_messages_stay_gone_and_their_numbers_are_not_reused() {
        let (a, b, to_b, to_a) = friends("keep");
        a.send_message(to_b.clone(), "old".into(), 0).unwrap();
        drop(meet(&a, &b, 0));
        b.set_keep_hours(to_a.clone(), 24, 1).unwrap();
        a.send_message(to_b.clone(), "short".into(), 2).unwrap();
        let envelope = {
            let peer = b.identity.peer_id();
            let outbox = lock(&a.private).mail_outgoing(&peer).unwrap()[0].1;
            let payload = lock(&a.shared).lkq_item(outbox).unwrap().unwrap().payload;
            Envelope::from_bytes(payload).unwrap()
        };
        // It travelled for two days. Its time starts when it arrives.
        let arrived = 48 * HOUR;
        drop(meet(&a, &b, arrived));
        let got = chat(&b, arrived + 24 * HOUR - 1);
        assert_eq!((got.keep_hours, got.messages.len()), (24, 2));
        let short = got.messages[1].id.clone();
        b.pin_message(to_a.clone(), Some(short.clone())).unwrap();
        b.set_starred(short.clone(), true).unwrap();
        b.react(short.clone(), "👍".into(), arrived).unwrap();
        assert!(chat(&b, arrived).pinned.is_some());

        let over = arrived + 24 * HOUR;
        let left = chat(&b, over);
        assert_eq!(left.messages.len(), 1, "older messages stay");
        assert_eq!(
            (left.messages[0].text.as_str(), left.pinned.is_none()),
            ("old", true)
        );
        assert!(b.starred(over).unwrap().is_empty());
        {
            let private = lock(&b.private);
            let chat = from_hex(&to_a).unwrap();
            assert!(private.reactions(&chat).unwrap().is_empty());
        }
        // A late copy, for example from a relay.
        assert!(b.receive_envelope(&envelope, over).is_ok());
        assert_eq!(chat(&b, over).messages.len(), 1);

        // One of ours waits until it has arrived, and the next one gets a new number.
        b.send_message(to_a.clone(), "mine".into(), over).unwrap();
        let later = over + 25 * HOUR;
        assert_eq!(chat(&b, later).messages.len(), 2);
        let peer = a.identity.peer_id();
        let number = lock(&b.private).mail_outgoing(&peer).unwrap()[0].0;
        drop(meet(&a, &b, later));
        assert_eq!(chat(&b, later).messages.len(), 1);
        b.send_message(to_a, "next".into(), later).unwrap();
        let waiting = lock(&b.private).mail_outgoing(&peer).unwrap();
        assert!(waiting[0].0 > number);
        assert_eq!(chat(&a, later).messages.len(), 3, "only on this phone");
    }

    #[test]
    fn stars_pins_and_looks_are_kept_per_chat() {
        let (a, b, to_b, _) = friends("star");
        let c = open(&dir("star-c"));
        let to_c = a.add_contact(c.contact_code(), "C".into(), 0).unwrap();
        a.send_message(to_b.clone(), "one".into(), 1).unwrap();
        a.send_message(to_c.clone(), "two".into(), 2).unwrap();
        let of = |id: &str| {
            let chats = a.chats(2).unwrap();
            chats.into_iter().find(|c| c.id == id).unwrap()
        };
        let (one, two) = (
            of(&to_b).messages[0].id.clone(),
            of(&to_c).messages[0].id.clone(),
        );
        for id in [&one, &two] {
            a.set_starred(id.clone(), true).unwrap();
        }
        let names: Vec<_> = a
            .starred(2)
            .unwrap()
            .into_iter()
            .map(|s| s.chat_name)
            .collect();
        assert_eq!(names, ["C", "B"]);
        a.set_starred(two.clone(), false).unwrap();
        assert!(of(&to_b).messages[0].starred && !of(&to_c).messages[0].starred);
        a.pin_message(to_b.clone(), Some(one.clone())).unwrap();
        a.pin_message(to_c.clone(), Some(one)).unwrap();
        assert!(of(&to_b).pinned.is_some() && of(&to_c).pinned.is_none());
        a.pin_message(to_b.clone(), None).unwrap();
        a.set_wallpaper(to_b.clone(), 3).unwrap();
        a.set_keep_hours(to_b.clone(), 168, 2).unwrap();
        a.set_keep_hours(to_b.clone(), 0, 2).unwrap();
        let b_chat = of(&to_b);
        assert!(b_chat.pinned.is_none());
        assert_eq!((b_chat.wallpaper, b_chat.keep_hours), (3, 0));
        drop(b);
    }

    #[test]
    fn an_invitation_names_the_friend_until_they_speak_for_themselves() {
        let (a, b) = (open(&dir("invite-a")), open(&dir("invite-b")));
        b.set_own_name("Deepthan".into()).unwrap();
        assert!(b.set_own_name("x".repeat(33)).is_err());
        let to_b = a
            .add_invited(b.contact_code(), " Deep\u{202e}than ".into(), true, 0)
            .unwrap();
        assert_eq!(chat(&a, 0).name, "Deepthan");
        // Opening the link again, or another one, changes nothing.
        let again = a
            .add_invited(b.contact_code(), "Eve".into(), true, 0)
            .unwrap();
        assert_eq!((again, chat(&a, 0).name.as_str()), (to_b, "Deepthan"));
        for own in [a.contact_code(), "nexus:00".into()] {
            assert!(a.add_invited(own, String::new(), true, 0).is_err());
        }

        // The other side sees a request with a name, at once.
        a.set_own_name("Ann".into()).unwrap();
        let (la, lb) = meet(&a, &b, 1);
        assert_eq!(
            (chat(&b, 1).name.as_str(), chat(&b, 1).request),
            ("Ann", true)
        );
        // Names follow until the user gives one, and again after taking that back.
        let rename = |name: &str, at| {
            b.set_own_name(name.into()).unwrap();
            run(&la, &lb, at);
            chat(&a, at).name
        };
        assert_eq!(rename("Deep", 2), "Deep");
        let id = to_hex(&b.identity.peer_id());
        a.rename_friend(id.clone(), "Neighbour".into(), 3).unwrap();
        assert_eq!(rename("Deepthan", 3), "Neighbour");
        a.rename_friend(id, String::new(), 4).unwrap();
        assert_eq!(chat(&a, 4).name, "Deepthan");
        assert_eq!(rename("Dee", 5), "Dee");
        assert!(a.rename_friend("00".repeat(32), "X".into(), 5).is_err());

        // Without a name, and for somebody who already asked: their own words win.
        let c = open(&dir("invite-c"));
        c.add_invited(a.contact_code(), String::new(), true, 6)
            .unwrap();
        assert_eq!(chat(&c, 6).name, "Nexus user");
        b.add_invited(a.contact_code(), "Mallory".into(), true, 6)
            .unwrap();
        assert_eq!(
            (chat(&b, 6).name.as_str(), chat(&b, 6).request),
            ("Ann", false)
        );
    }

    #[test]
    fn a_dead_link_is_noticed_but_an_old_version_is_not_taken_for_dead() {
        let (a, b, ..) = friends("ping");
        let (la, lb) = meet(&a, &b, 0);
        // Nothing is known about the other side before its first answer.
        assert_eq!((la.ping(), la.ping()), (0, 0));
        run(&la, &lb, 1);
        assert_eq!((la.ping(), la.ping(), la.ping()), (1, 2, 3));
        run(&la, &lb, 2);
        assert_eq!(la.ping(), 1);
    }

    #[test]
    fn a_link_from_outside_gives_nothing_away_until_the_user_confirms() {
        let (a, b) = (open(&dir("pending-a")), open(&dir("pending-b")));
        for core in [&a, &b] {
            core.set_gateway(true);
        }
        b.set_own_name("Bob".into()).unwrap();
        a.set_own_details("secret about".into(), None).unwrap();
        b.add_contact(a.contact_code(), "Ann".into(), 0).unwrap();
        let to_b = a
            .add_invited(b.contact_code(), "Bobby".into(), false, 0)
            .unwrap();
        let state = |now| {
            let c = chat(&a, now);
            (c.name, c.pending, c.request)
        };
        assert_eq!(state(0), ("Bobby".into(), true, false));

        // Even while connected, with everything allowed, and although they have us as a friend.
        a.set_on_screen(true);
        let (la, lb) = meet(&a, &b, 1);
        run(&la, &lb, 2);
        let (ida, idb) = (a.identity.peer_id(), b.identity.peer_id());
        assert_eq!(state(2), ("Bob".into(), true, false));
        assert_eq!(a.details_for(&idb).unwrap(), None);
        assert_eq!(a.avatar_for(&idb).unwrap(), None);
        assert_eq!(a.presence_for(&idb).unwrap(), None);
        assert_eq!(
            (chat(&b, 2).about.as_str(), chat(&b, 2).last_seen),
            ("", None)
        );
        assert!(!a.introduction(&idb).unwrap().0);
        assert!(a.send_message(to_b.clone(), "no".into(), 2).is_err());
        // Opening the link again does not help, whatever it says.
        let again = a
            .add_invited(b.contact_code(), "X".into(), false, 2)
            .unwrap();
        assert_eq!(
            (again, state(2)),
            (to_b.clone(), ("Bob".into(), true, false))
        );

        a.request_friend(to_hex(&idb), 3).unwrap();
        run(&la, &lb, 3);
        assert_eq!(state(3), ("Bob".into(), false, false));
        assert_eq!(chat(&b, 3).about, "secret about");
        assert!(a.presence_for(&idb).unwrap().is_some());
        a.send_message(to_b.clone(), "yes".into(), 3).unwrap();
        // A friend stays one.
        a.add_invited(b.contact_code(), "X".into(), false, 3)
            .unwrap();
        assert_eq!(state(3), ("Bob".into(), false, false));
        b.decline_friend(to_hex(&ida)).unwrap();
        assert_eq!(b.chats(3).unwrap().len(), 1);
    }

    #[test]
    fn links_cannot_flood_the_chats_and_can_be_removed() {
        let a = open(&dir("flood"));
        let others: Vec<_> = (0..21).map(|i| open(&dir(&format!("flood-{i}")))).collect();
        let add = |i: usize, sure| a.add_invited(others[i].contact_code(), String::new(), sure, 0);
        for i in 0..20 {
            add(i, false).unwrap();
        }
        assert!(matches!(add(20, false), Err(CoreError::TooManyInvited)));
        add(0, false).unwrap();
        a.decline_friend(to_hex(&others[0].identity.peer_id()))
            .unwrap();
        assert_eq!(a.chats(0).unwrap().len(), 19);
        add(20, false).unwrap();
        // Nothing is held against somebody who was removed.
        add(0, true).unwrap();
        assert_eq!(a.chats(0).unwrap().iter().filter(|c| c.pending).count(), 20);
    }
}
