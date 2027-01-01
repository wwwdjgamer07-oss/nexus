use std::{collections::BTreeSet, fs, path::PathBuf, process::Command, time::Duration};

use nexus_core::crypto::Envelope;
use nexus_core::db::LkqKind::{EmbeddingSync, IntelDoc, UserMessage};
use nexus_core::db::{DbError, Delivery, Message, PrivateDb, ShardManifest, SharedDb};
use nexus_core::device::{DeviceProfile, DeviceTier, PowerMode};
use rusqlite::Connection;

const MB: usize = 1024 * 1024;
const CONVERSATION: [u8; 16] = [1; 16];
const PEER: [u8; 32] = [7; 32];

fn low(mode: PowerMode) -> DeviceProfile {
    DeviceProfile::new(4_000, 100_000, 8, false, false, mode)
}

fn fresh_dir(name: &str) -> PathBuf {
    let dir = PathBuf::from(env!("CARGO_TARGET_TMPDIR")).join(name);
    let _ = fs::remove_dir_all(&dir);
    fs::create_dir_all(&dir).unwrap();
    dir
}

fn open_both(dir: &std::path::Path, mode: PowerMode) -> (PrivateDb, SharedDb) {
    (
        PrivateDb::open(dir.join("private.db"), low(mode), &[9; 32]).unwrap(),
        SharedDb::open(dir.join("shared.db"), low(mode)).unwrap(),
    )
}

/// Right size, meaningless content: storage does not look inside.
fn envelope(fill: u8, len: usize) -> Envelope {
    Envelope::from_bytes(vec![fill; len]).unwrap()
}

fn message(id: u8) -> Message {
    Message {
        id: [id; 16],
        conversation_id: CONVERSATION,
        sender_id: None,
        body: "hello 👋".into(),
        sent_at: 1_000,
        delivery: Delivery::Queued,
    }
}

fn shard(index: u8, mb: usize, holder_id: Option<[u8; 32]>) -> ShardManifest {
    ShardManifest {
        object_id: [3; 32],
        shard_index: index,
        object_bytes: (4 * mb * MB) as i64,
        shard_bytes: (mb * MB) as i64,
        shard_hash: [4; 32],
        holder_id,
    }
}

#[test]
fn wal_is_active_on_both() {
    let dir = fresh_dir("wal");
    let _dbs = open_both(&dir, PowerMode::Balanced);
    for file in ["private.db", "shared.db"] {
        let mode: String = Connection::open(dir.join(file))
            .unwrap()
            .query_row("PRAGMA journal_mode", [], |r| r.get(0))
            .unwrap();
        assert_eq!(mode, "wal", "{file}");
    }
}

#[test]
fn databases_are_isolated() {
    let dir = fresh_dir("isolation");
    let (private, shared) = open_both(&dir, PowerMode::Balanced);
    private
        .insert_conversation(&CONVERSATION, None, "c", 0)
        .unwrap();

    let raw = |file: &str| {
        let conn = Connection::open(dir.join(file)).unwrap();
        conn.busy_timeout(Duration::ZERO).unwrap();
        conn
    };
    let tables = |file: &str| -> BTreeSet<String> {
        raw(file)
            .prepare(
                "SELECT name FROM sqlite_schema WHERE type = 'table' AND name NOT LIKE 'sqlite_%'",
            )
            .unwrap()
            .query_map([], |r| r.get(0))
            .unwrap()
            .map(Result::unwrap)
            .collect()
    };
    let expect = |names: &[&str]| names.iter().map(|n| n.to_string()).collect::<BTreeSet<_>>();
    assert_eq!(
        tables("private.db"),
        expect(&[
            "device_config",
            "identity",
            "peers",
            "conversations",
            "messages",
            "own_profile",
            "private_embeddings",
            "routes",
            "key_check",
            "files",
            "friend_requests",
            "gateway_use",
            "mail_received",
            "mail_state",
            "stickers",
            "friend_profiles",
            "privacy",
            "reactions",
            "replies",
            "signals",
            "gone_messages",
            "last_message",
            "file_parts"
        ])
    );
    assert_eq!(
        tables("shared.db"),
        expect(&[
            "community_docs",
            "shared_embeddings",
            "gateway_beacons",
            "shard_manifests",
            "lkq_outbox",
            "quarantine_inbox",
            "storage_usage"
        ])
    );

    // Hold the write lock on one file; the other must still accept writes.
    let lock = raw("private.db");
    lock.execute_batch("BEGIN IMMEDIATE").unwrap();
    assert!(
        raw("private.db").execute_batch("BEGIN IMMEDIATE").is_err(),
        "lock not held"
    );
    shared.enqueue_lkq(IntelDoc, None, 0, b"x", 0, 1).unwrap();
    lock.execute_batch("ROLLBACK").unwrap();

    let lock = raw("shared.db");
    lock.execute_batch("BEGIN IMMEDIATE").unwrap();
    assert!(
        raw("shared.db").execute_batch("BEGIN IMMEDIATE").is_err(),
        "lock not held"
    );
    private.insert_message(&message(1)).unwrap();
}

/// Run only as a child of `writes_survive_a_crash`.
#[test]
#[ignore = "helper: aborts the process on purpose"]
fn crash_child() {
    let Some(dir) = std::env::var_os("NEXUS_CRASH_DIR").map(PathBuf::from) else {
        return;
    };
    let (private, shared) = open_both(&dir, PowerMode::Balanced);
    private
        .insert_conversation(&CONVERSATION, None, "c", 0)
        .unwrap();
    private.insert_message(&message(1)).unwrap();
    shared
        .enqueue_message(&PEER, &envelope(b'q', 300), 5, 100, 1_000)
        .unwrap();
    shared
        .quarantine(&PEER, &[8; 64], b"untrusted", 200)
        .unwrap();
    fs::write(dir.join("written"), "").unwrap();
    std::process::abort();
}

#[test]
fn writes_survive_a_crash() {
    let dir = fresh_dir("crash");
    let status = Command::new(std::env::current_exe().unwrap())
        .args(["--exact", "crash_child", "--ignored"])
        .env("NEXUS_CRASH_DIR", &dir)
        .status()
        .unwrap();
    assert!(!status.success());
    assert!(
        dir.join("written").exists(),
        "child died before finishing its writes"
    );
    // Never checkpointed, so the data below really comes from WAL recovery.
    for wal in ["private.db-wal", "shared.db-wal"] {
        assert!(fs::metadata(dir.join(wal)).unwrap().len() > 0, "{wal}");
    }

    let (private, shared) = open_both(&dir, PowerMode::Balanced);
    assert_eq!(private.message(&[1; 16]).unwrap(), Some(message(1)));

    let item = shared.next_lkq(500).unwrap().unwrap();
    assert_eq!(
        (item.kind, item.dest_id, item.priority, item.retry_count),
        (UserMessage, Some(PEER), 5, 0)
    );
    assert_eq!(
        (item.payload.as_slice(), item.created_at, item.expires_at),
        (&[b'q'; 300][..], 100, 1_100)
    );

    let held = shared.quarantined(1).unwrap().unwrap();
    assert_eq!(
        (held.sender_id, held.signature, held.received_at),
        (PEER, [8; 64], 200)
    );
    assert_eq!(
        (held.payload.as_slice(), held.status.as_str()),
        (&b"untrusted"[..], "pending")
    );
}

#[test]
fn foreign_keys_are_enforced() {
    let (private, _) = open_both(&fresh_dir("fk"), PowerMode::Balanced);
    assert!(matches!(
        private.insert_message(&message(1)),
        Err(DbError::Sqlite(_))
    ));
}

#[test]
fn lkq_orders_by_priority_and_expires() {
    let (_, shared) = open_both(&fresh_dir("lkq"), PowerMode::Balanced);
    shared
        .enqueue_lkq(IntelDoc, None, 1, b"low", 0, 1_000)
        .unwrap();
    shared
        .enqueue_lkq(IntelDoc, None, 9, b"high", 0, 10)
        .unwrap();
    assert_eq!(shared.next_lkq(5).unwrap().unwrap().payload, b"high");
    assert_eq!(shared.next_lkq(10).unwrap().unwrap().payload, b"low");
    assert_eq!(shared.next_lkq(1_000).unwrap(), None);
}

#[test]
fn byte_caps_are_enforced() {
    let (_, shared) = open_both(&fresh_dir("caps"), PowerMode::Balanced);
    let big = vec![0; 30 * MB];

    shared.enqueue_lkq(IntelDoc, None, 0, &big, 0, 10).unwrap();
    assert!(matches!(
        shared.enqueue_lkq(IntelDoc, None, 0, &big, 5, 10),
        Err(DbError::CapExceeded { .. })
    ));
    shared
        .enqueue_lkq(IntelDoc, None, 0, &big, 10, 10)
        .expect("expired item should free its space");

    // Quarantine has its own budget, so the full outbox does not block it.
    shared.quarantine(&PEER, &[0; 64], &big, 0).unwrap();
    assert!(matches!(
        shared.quarantine(&PEER, &[0; 64], &big, 0),
        Err(DbError::CapExceeded { .. })
    ));

    shared.insert_shard(&shard(0, 100, None)).unwrap();
    assert!(matches!(
        shared.insert_shard(&shard(1, 1, None)),
        Err(DbError::CapExceeded { .. })
    ));
    shared
        .insert_shard(&shard(1, 100, Some(PEER)))
        .expect("remote shards use no local space");
    assert!(
        matches!(
            shared.insert_shard(&shard(6, 1, Some(PEER))),
            Err(DbError::Sqlite(_))
        ),
        "4+2 has no index 6"
    );
}

#[test]
fn low_tier_conservation_tightens_caps_and_pauses_intelligence() {
    let (balanced, saving) = (low(PowerMode::Balanced), low(PowerMode::Conservation));
    assert_eq!(saving.device_tier, DeviceTier::Low);
    let (b, s) = (balanced.limits(), saving.limits());
    assert_eq!(
        (b.max_lkq_bytes, s.max_lkq_bytes),
        (50 * MB as u64, 25 * MB as u64)
    );
    assert_eq!(
        (b.max_shard_bytes, s.max_shard_bytes),
        (100 * MB as u64, 50 * MB as u64)
    );
    assert!(!s.allow_local_llm);

    let (mut private, mut shared) = open_both(&fresh_dir("conservation"), PowerMode::Conservation);
    let paused =
        |r: Result<(), DbError>| assert!(matches!(r, Err(DbError::IntelligencePaused)), "{r:?}");

    // User Plane keeps working.
    private
        .insert_conversation(&CONVERSATION, None, "c", 0)
        .unwrap();
    private.insert_message(&message(1)).unwrap();

    let queued = shared
        .enqueue_message(&PEER, &envelope(0, 200), 0, 0, 10)
        .unwrap();
    assert_eq!(shared.next_lkq(0).unwrap().unwrap().id, queued);

    // User messages are allowed only up to the halved cap (25 MB).
    let big = envelope(0, 64 * 1024);
    let mut sent = 1;
    let full = loop {
        match shared.enqueue_message(&PEER, &big, 0, 0, 10) {
            Ok(_) => sent += 1,
            Err(e) => break e,
        }
    };
    assert!(matches!(full, DbError::CapExceeded { cap_bytes, .. } if cap_bytes == 25 * MB as u64));
    assert_eq!(sent, 1 + (25 * MB - 456) / (64 * 1024 + 256));

    // Intelligence Plane does not.
    paused(private.put_embedding(&[1; 16], "m", &[1.0]));
    paused(shared.put_embedding(&[1; 32], "m", &[1.0]));
    paused(shared.enqueue_lkq(IntelDoc, None, 0, b"x", 0, 10).map(drop));
    paused(
        shared
            .enqueue_lkq(EmbeddingSync, None, 0, b"x", 0, 10)
            .map(drop),
    );

    // The tighter caps apply to what is still writable.
    let mid_size = vec![0; 30 * MB];
    assert!(matches!(
        shared.insert_shard(&shard(0, 60, None)),
        Err(DbError::CapExceeded { .. })
    ));
    assert!(matches!(
        shared.quarantine(&PEER, &[0; 64], &mid_size, 0),
        Err(DbError::CapExceeded { .. })
    ));

    // Leaving Conservation resumes everything on the same connections.
    private.set_profile(balanced).unwrap();
    shared.set_profile(balanced).unwrap();
    private.put_embedding(&[1; 16], "m", &[1.0]).unwrap();
    shared.enqueue_lkq(IntelDoc, None, 0, b"x", 0, 10).unwrap();
    shared.insert_shard(&shard(0, 60, None)).unwrap();
}

#[test]
fn user_messages_displace_intelligence_items_but_never_each_other() {
    let (_, mut shared) = open_both(&fresh_dir("displace"), PowerMode::Balanced);
    let intel = |priority, bytes| {
        shared
            .enqueue_lkq(IntelDoc, None, priority, &vec![0; bytes], 0, 100)
            .unwrap()
    };
    intel(1, 25 * MB);
    let high_priority = intel(9, 25 * MB - 1_000);

    // Full: only the low-priority item has to go.
    let first = shared
        .enqueue_message(&PEER, &envelope(0, 1_000), 0, 0, 100)
        .unwrap();
    let next = shared.next_lkq(0).unwrap().unwrap();
    assert_eq!(next.id, high_priority);
    shared.ack_lkq(high_priority).unwrap();
    assert_eq!(
        shared.next_lkq(0).unwrap().unwrap().id,
        first,
        "low priority item was evicted"
    );

    // Conservation halves the cap below what is queued; a user message still gets in,
    // and queued Intelligence Plane work is not offered for sending.
    let queued = shared
        .enqueue_lkq(IntelDoc, None, 9, &vec![0; 40 * MB], 0, 100)
        .unwrap();
    shared.set_profile(low(PowerMode::Conservation)).unwrap();
    assert_eq!(shared.next_lkq(0).unwrap().unwrap().id, first);
    shared
        .enqueue_message(&PEER, &envelope(0, 200), 0, 0, 100)
        .unwrap();
    shared.set_profile(low(PowerMode::Balanced)).unwrap();
    assert!(!shared.ack_lkq(queued).unwrap(), "intel item was displaced");
    assert!(
        shared.ack_lkq(first).unwrap(),
        "earlier user message was kept"
    );
}

#[test]
fn late_acknowledgement_cannot_delete_a_newer_item() {
    let (_, shared) = open_both(&fresh_dir("ids"), PowerMode::Balanced);
    let old = shared.enqueue_lkq(IntelDoc, None, 0, b"x", 0, 10).unwrap();
    shared.prune_lkq(10).unwrap();
    let new = shared
        .enqueue_message(&PEER, &envelope(0, 200), 0, 10, 10)
        .unwrap();
    assert!(!shared.ack_lkq(old).unwrap());
    assert_eq!(shared.next_lkq(10).unwrap().unwrap().id, new);

    let old = shared.quarantine(&PEER, &[0; 64], b"x", 0).unwrap();
    shared.delete_quarantine(old).unwrap();
    assert_ne!(shared.quarantine(&PEER, &[0; 64], b"y", 0).unwrap(), old);
}
