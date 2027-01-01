//! What friends learn about the user: whether a message was read, and who is there or typing.
//! Presence travels only inside direct links, is never relayed, and strangers get none of it.

use super::*;
use crate::db::Privacy;

/// In place of the online state if the user does not share it.
const HIDDEN: u8 = 0;
const ONLINE: u8 = 1;
const AWAY: u8 = 2;

/// What this phone's user is doing.
#[derive(Debug, Clone, Copy, Default)]
pub(super) struct Here {
    on_screen: bool,
    typing_to: Option<PeerId>,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Record)]
pub struct Presence {
    /// Has Nexus open.
    pub online: bool,
    pub typing: bool,
}

#[uniffi::export]
impl Core {
    /// Marks everything in the chat as read and tells the friend, if the user allows it.
    /// False if there was nothing new.
    pub fn mark_read(&self, chat_id: String, now: i64) -> Result<bool> {
        let chat = from_hex(&chat_id).ok_or(CoreError::UnknownChat)?;
        let private = lock(&self.private);
        let unread = private.unread(&chat)?;
        if unread.is_empty() {
            return Ok(false);
        }
        let tell = private.privacy()?.read_receipts && recipient(&private, &chat_id).is_ok();
        private.atomic(|| {
            private.mark_read(&chat)?;
            if tell {
                chat::insert_receipts(&private, &chat, &unread, now)?;
            }
            Ok::<_, CoreError>(())
        })?;
        flush(&private, &lock(&self.shared), &self.identity, now)?;
        Ok(true)
    }

    pub fn privacy(&self) -> Result<Privacy> {
        Ok(lock(&self.private).privacy()?)
    }

    /// What is turned off is neither told to friends nor shown about them.
    pub fn set_privacy(&self, privacy: Privacy) -> Result<()> {
        lock(&self.private).set_privacy(&privacy)?;
        self.presence_version.fetch_add(1, Ordering::Relaxed);
        Ok(())
    }

    pub fn set_on_screen(&self, on: bool) {
        lock(&self.here).on_screen = on;
        self.presence_version.fetch_add(1, Ordering::Relaxed);
    }

    /// The chat in which the user is typing right now.
    pub fn set_typing(&self, chat_id: Option<String>) -> Result<()> {
        let peer = match chat_id {
            Some(id) => Some(recipient(&lock(&self.private), &id)?.1.id),
            None => None,
        };
        lock(&self.here).typing_to = peer;
        self.presence_version.fetch_add(1, Ordering::Relaxed);
        Ok(())
    }
}

/// Not exported: only links call these.
impl Core {
    /// `None` for anybody but friends.
    pub(super) fn presence_for(&self, peer: &PeerId) -> Result<Option<[u8; 2]>> {
        let private = lock(&self.private);
        if !private.is_trusted(peer)? {
            return Ok(None);
        }
        let allowed = private.privacy()?;
        let here = *lock(&self.here);
        let online = match (allowed.presence, here.on_screen) {
            (false, _) => HIDDEN,
            (true, true) => ONLINE,
            (true, false) => AWAY,
        };
        let typing = allowed.typing && here.on_screen && here.typing_to == Some(*peer);
        Ok(Some([online, typing.into()]))
    }

    /// Also whether the time when they were last seen changed. `None` for strangers.
    pub(super) fn take_presence(
        &self,
        peer: &PeerId,
        [online, typing]: [u8; 2],
        was_online: bool,
        now: i64,
    ) -> Result<Option<(Presence, bool)>> {
        let private = lock(&self.private);
        if !private.is_trusted(peer)? {
            return Ok(None);
        }
        let online_now = online == ONLINE;
        let changed = if online == HIDDEN {
            private.forget_last_seen(peer)?
        } else if online_now != was_online {
            private.set_last_seen(peer, now)?;
            true
        } else {
            false
        };
        let presence = Presence {
            online: online_now,
            typing: typing == 1,
        };
        Ok(Some((presence, changed)))
    }

    /// The link to somebody who was online ended.
    pub(super) fn presence_lost(&self, peer: &PeerId, now: i64) {
        // Nobody waits for the answer, and the time is a detail.
        let _ = lock(&self.private).set_last_seen(peer, now);
    }

    pub(super) fn media_over_bluetooth(&self) -> Result<bool> {
        Ok(lock(&self.private).privacy()?.media_always)
    }
}

#[cfg(test)]
mod tests {
    use super::super::chat::tests::{chat, friends, meet, run};
    use super::super::stickers::tests::webp;
    use super::super::tests::{dir, open};
    use super::*;

    const ALL: Privacy = Privacy {
        read_receipts: true,
        typing: true,
        presence: true,
        media_always: true,
    };

    /// What `to` learns from `from` until nothing more is sent.
    fn told(from: &Link, to: &Link, now: i64) -> Option<Presence> {
        let mut last = None;
        while let Some(packet) = from.next_packet(now).unwrap() {
            last = to.receive(packet, now).unwrap().presence.or(last);
        }
        last
    }

    fn here(online: bool, typing: bool) -> Option<Presence> {
        Some(Presence { online, typing })
    }

    #[test]
    fn read_receipts_arrive_and_can_be_turned_off_on_either_side() {
        let (a, b, to_b, to_a) = friends("read");
        let (la, lb) = meet(&a, &b, 0);
        let send = |text: &str| {
            a.send_message(to_b.clone(), text.into(), 1).unwrap();
            run(&la, &lb, 1);
        };
        let read = |now| -> Vec<bool> {
            run(&la, &lb, now);
            chat(&a, now).messages.iter().map(|m| m.read).collect()
        };
        send("one");
        send("two");
        assert_eq!(read(1), [false, false]);
        assert!(b.mark_read(to_a.clone(), 2).unwrap());
        assert!(!b.mark_read(to_a.clone(), 2).unwrap());
        assert_eq!(read(2), [true, true]);
        // Only the sender sees it, and nothing is left behind.
        assert!(chat(&b, 2).messages.iter().all(|m| !m.read));
        assert_eq!(lock(&b.private).queued_signals().unwrap(), 0);

        let off = Privacy {
            read_receipts: false,
            ..ALL
        };
        // The reader does not tell, not even later.
        b.set_privacy(off).unwrap();
        send("three");
        assert!(b.mark_read(to_a.clone(), 3).unwrap());
        b.set_privacy(ALL).unwrap();
        b.mark_read(to_a.clone(), 3).unwrap();
        assert_eq!(read(3), [true, true, false]);
        // Who does not tell does not see either, not even later.
        a.set_privacy(off).unwrap();
        send("four");
        b.mark_read(to_a, 4).unwrap();
        assert_eq!(read(4), [false; 4]);
        a.set_privacy(ALL).unwrap();
        assert_eq!(read(4), [true, true, false, false]);
    }

    #[test]
    fn a_receipt_proves_delivery_and_covers_only_the_senders_messages() {
        let (a, b, to_b, to_a) = friends("read-relay");
        a.send_message(to_b, "over the hill".into(), 1).unwrap();
        let r = open(&dir("read-r"));
        drop(meet(&r, &b, 2));
        drop(meet(&a, &r, 2));
        let day = 24 * 3_600_000;
        meet(&r, &b, day);
        b.mark_read(to_a.clone(), day).unwrap();
        drop(meet(&b, &r, day + 1));
        assert_eq!(chat(&a, day).messages[0].delivery, Delivery::Sent);
        meet(&r, &a, day + 2);
        let got = chat(&a, day + 2).messages.remove(0);
        assert_eq!((got.delivery, got.read), (Delivery::Delivered, true));

        // B cannot mark its own message as read by A, nor one that does not exist.
        b.send_message(to_a, "mine".into(), day + 3).unwrap();
        meet(&a, &b, day + 4);
        let private = lock(&a.private);
        let chat = private.conversations().unwrap()[0].id;
        let theirs = private.unread(&chat).unwrap();
        for id in [theirs[0], [9; 16]] {
            private.set_read(&chat, &id).unwrap();
        }
        assert_eq!(private.read_ids(&chat).unwrap().len(), 1);
    }

    #[test]
    fn friends_see_who_is_there_and_strangers_do_not() {
        let (a, b, to_b, _) = friends("presence");
        let s = open(&dir("presence-s"));
        a.set_on_screen(true);
        let la = a.clone().open_link(true, 500).unwrap();
        let lb = b.clone().open_link(false, 500).unwrap();
        for _ in 0..2 {
            told(&lb, &la, 10);
            if let Some(first) = told(&la, &lb, 10) {
                assert_eq!(Some(first), here(true, false));
            }
        }
        let (sa, ls) = meet(&a, &s, 10);
        assert_eq!(chat(&b, 10).last_seen, Some(10));

        a.set_typing(Some(to_b.clone())).unwrap();
        assert_eq!(told(&la, &lb, 20), here(true, true));
        assert_eq!(told(&sa, &ls, 20), None);
        assert_eq!(a.presence_for(&s.identity.peer_id()).unwrap(), None);
        // Said once.
        assert_eq!(told(&la, &lb, 21), None);
        a.set_typing(None).unwrap();
        assert_eq!(told(&la, &lb, 22), here(true, false));
        a.set_on_screen(false);
        assert_eq!(told(&la, &lb, 30), here(false, false));
        assert_eq!(chat(&b, 30).last_seen, Some(30));

        // Each switch on its own.
        a.set_on_screen(true);
        a.set_typing(Some(to_b)).unwrap();
        a.set_privacy(Privacy {
            typing: false,
            ..ALL
        })
        .unwrap();
        assert_eq!(told(&la, &lb, 40), here(true, false));
        a.set_privacy(Privacy {
            presence: false,
            ..ALL
        })
        .unwrap();
        assert_eq!(told(&la, &lb, 50), here(false, true));
        assert_eq!(chat(&b, 50).last_seen, None);

        // Gone without a word. Who hides does not see others either.
        a.set_privacy(ALL).unwrap();
        told(&la, &lb, 60);
        drop(lb);
        assert_eq!(chat(&b, 90).last_seen, Some(60));
        b.set_privacy(Privacy {
            presence: false,
            ..ALL
        })
        .unwrap();
        assert_eq!(chat(&b, 90).last_seen, None);
    }

    #[test]
    fn media_can_wait_for_wifi() {
        let (a, b, to_b, _) = friends("media");
        let wifi_only = Privacy {
            media_always: false,
            ..ALL
        };
        b.set_privacy(wifi_only).unwrap();
        assert_eq!(b.privacy().unwrap(), wifi_only);
        let (la, lb) = meet(&a, &b, 0);
        la.set_bluetooth();
        lb.set_bluetooth();
        a.send_file(to_b.clone(), "a.pdf".into(), vec![1; 9_000], 1)
            .unwrap();
        // Small ones count as messages.
        a.send_sticker(to_b.clone(), webp(64, 64, false, 900), false, 1)
            .unwrap();
        a.send_message(to_b, "texts still come".into(), 1).unwrap();
        run(&la, &lb, 1);
        assert_eq!(chat(&b, 1).messages.len(), 2);
        // At once after the switch, without waiting for the end of the pause.
        b.set_privacy(ALL).unwrap();
        run(&la, &lb, 2);
        assert_eq!(chat(&b, 2).messages.len(), 3);

        b.set_privacy(wifi_only).unwrap();
        a.send_file(chat(&a, 2).id, "b.pdf".into(), vec![2; 9_000], 3)
            .unwrap();
        run(&la, &lb, 3);
        assert_eq!(chat(&b, 3).messages.len(), 3);
        meet(&a, &b, 4); // Wi-Fi
        assert_eq!(chat(&b, 4).messages.len(), 4);
    }
}
