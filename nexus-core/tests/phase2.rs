use std::{fs, path::PathBuf};

use nexus_core::crypto::{Envelope, Handshake, Identity};
use nexus_core::db::LkqKind::{IntelDoc, UserMessage};
use nexus_core::db::{CommunityDoc, DbError, GatewayBeacon, Peer, PrivateDb, SharedDb};
use nexus_core::device::{DeviceProfile, PowerMode};
use nexus_core::routing::{ReviewReport, RoutingTable, review_quarantine};
use nexus_core::shard;

const MB: usize = 1024 * 1024;
const HOUR: i64 = 60 * 60 * 1_000;

fn low(mode: PowerMode) -> DeviceProfile {
    DeviceProfile::new(4_000, 100_000, 8, true, false, mode)
}

fn db_path(test: &str) -> PathBuf {
    let dir = PathBuf::from(env!("CARGO_TARGET_TMPDIR")).join(format!("phase2-{test}"));
    let _ = fs::remove_dir_all(&dir);
    fs::create_dir_all(&dir).unwrap();
    dir.join("test.db")
}

fn shared(test: &str) -> SharedDb {
    SharedDb::open(db_path(test), low(PowerMode::Balanced)).unwrap()
}

fn private(test: &str) -> PrivateDb {
    let path = db_path(&format!("{test}-private"));
    PrivateDb::open(path, low(PowerMode::Balanced), &[9; 32]).unwrap()
}

fn doc(author: &Identity, version: u32, body: &str) -> CommunityDoc {
    CommunityDoc::sign(author, [1; 16], version, 5, "Wells".into(), body.into())
}

fn quarantine(db: &SharedDb, d: &CommunityDoc) -> i64 {
    db.quarantine(&d.author_id, &d.signature, &d.encode(), 0)
        .unwrap()
}

#[test]
fn identity_config_peers_and_routes_survive_reopening() {
    let path = db_path("private");
    let (me, friend) = (Identity::generate().unwrap(), Identity::generate().unwrap());
    let wrapping_key = [9; 32];
    let config = low(PowerMode::HighPerf);
    let peer = Peer {
        id: friend.peer_id(),
        x25519_public: friend.x25519_public(),
        display_name: "Friend".into(),
        trusted: true,
        last_seen_at: Some(3),
    };
    {
        let db = PrivateDb::open(&path, config, &wrapping_key).unwrap();
        assert!(db.identity().unwrap().is_none() && db.device_config().unwrap().is_none());
        db.save_identity(&me.seal(&wrapping_key).unwrap(), 0)
            .unwrap();
        assert!(
            db.save_identity(&friend.seal(&wrapping_key).unwrap(), 0)
                .is_err(),
            "identity overwritten"
        );
        db.save_device_config(&low(PowerMode::Balanced), 0).unwrap();
        db.save_device_config(&config, 1).unwrap();
        db.put_peer(&Peer {
            trusted: false,
            ..peer.clone()
        })
        .unwrap();
        db.put_peer(&peer).unwrap();
        let mut routes = RoutingTable::load(&db, me.peer_id(), 0).unwrap();
        routes.encounter(friend.peer_id(), 0);
        routes.save(&db).unwrap();
        routes.save(&db).unwrap();
    }
    let db = PrivateDb::open(&path, config, &wrapping_key).unwrap();
    assert_eq!(db.device_config().unwrap(), Some(config));
    assert_eq!(db.peer(&peer.id).unwrap(), Some(peer));

    // Time spent closed still ages the routes.
    let routes = RoutingTable::load(&db, me.peer_id(), HOUR).unwrap();
    let p = routes.predictability(&friend.peer_id());
    assert!((p - 0.5 * 0.999f64.powi(60)).abs() < 1e-9, "{p}");

    // The reopened identity can still authenticate.
    let me_again = db.identity().unwrap().unwrap().open(&wrapping_key).unwrap();
    let mut i = Handshake::initiator(&me_again).unwrap();
    let mut r = Handshake::responder(&friend).unwrap();
    r.read(&i.write().unwrap()).unwrap();
    i.read(&r.write().unwrap()).unwrap();
    r.read(&i.write().unwrap()).unwrap();
    assert_eq!(r.finish().unwrap().remote(), me.peer_id());
}

#[test]
fn lkq_drains_through_ack_and_backoff() {
    let db = shared("lkq");
    let envelope = Envelope::from_bytes(vec![0; 200]).unwrap();
    let raw = db.enqueue_lkq(UserMessage, Some(&[5; 32]), 9, b"plain text", 0, 100_000);
    assert!(matches!(raw, Err(DbError::UnsealedMessage)));
    let urgent = db
        .enqueue_message(&[5; 32], &envelope, 9, 0, 100_000)
        .unwrap();
    let normal = db
        .enqueue_lkq(IntelDoc, None, 1, b"normal", 0, 100_000)
        .unwrap();

    // A failing item steps aside instead of blocking the queue.
    assert!(db.retry_lkq(urgent, 0).unwrap());
    assert_eq!(db.next_lkq(4_999).unwrap().unwrap().id, normal);
    let again = db.next_lkq(5_000).unwrap().unwrap();
    assert_eq!((again.id, again.retry_count), (urgent, 1));
    db.retry_lkq(urgent, 5_000).unwrap();
    assert_eq!(
        db.next_lkq(14_999).unwrap().unwrap().id,
        normal,
        "second wait is 10 s"
    );

    assert!(db.ack_lkq(urgent).unwrap() && db.ack_lkq(normal).unwrap());
    assert!(!db.ack_lkq(normal).unwrap() && !db.retry_lkq(normal, 0).unwrap());
    assert_eq!(db.next_lkq(50_000).unwrap(), None);
}

#[test]
fn coordinator_promotes_only_validly_signed_docs() {
    let db = shared("coordinator");
    let (author, mallory) = (Identity::generate().unwrap(), Identity::generate().unwrap());
    let good = doc(&author, 2, "clean");
    quarantine(&db, &good);
    let forged = quarantine(
        &db,
        &CommunityDoc {
            body: "poisoned".into(),
            version: 3,
            ..good.clone()
        },
    );
    // Mallory's own signature is valid, but only for a document under Mallory's ID.
    let posing = CommunityDoc {
        author_id: author.peer_id(),
        ..doc(&mallory, 9, "x")
    };
    quarantine(&db, &posing);
    db.quarantine(&author.peer_id(), &[0; 64], b"junk", 0)
        .unwrap();
    quarantine(&db, &doc(&author, 1, "older"));

    let report = review_quarantine(&private("coordinator"), &db, 100).unwrap();
    assert_eq!(
        report,
        ReviewReport {
            promoted: 1,
            already_known: 1,
            rejected: 3,
            over_quota: 0
        }
    );
    assert_eq!(db.community_doc(&good.id()).unwrap(), Some(good.clone()));
    assert_eq!(db.quarantined(forged).unwrap().unwrap().status, "rejected");
    assert!(db.pending_quarantine(100).unwrap().is_empty());
    assert!(matches!(
        db.approve_quarantine(forged, true),
        Err(DbError::NotPending(_))
    ));

    // The direct route is checked as well.
    let direct = CommunityDoc {
        title: "edited".into(),
        version: 4,
        ..good
    };
    assert!(matches!(
        db.put_community_doc(&direct, true),
        Err(DbError::InvalidSignature)
    ));

    assert!(db.delete_quarantine(forged).unwrap() && !db.delete_quarantine(forged).unwrap());
}

#[test]
fn conservation_leaves_docs_pending() {
    let mut db = shared("conservation");
    let private = private("conservation");
    let good = doc(&Identity::generate().unwrap(), 1, "b");
    quarantine(&db, &good);
    db.set_profile(low(PowerMode::Conservation)).unwrap();
    assert!(matches!(
        review_quarantine(&private, &db, 10),
        Err(DbError::IntelligencePaused)
    ));
    assert!(matches!(
        db.put_community_doc(&good, true),
        Err(DbError::IntelligencePaused)
    ));
    db.set_profile(low(PowerMode::Balanced)).unwrap();
    assert_eq!(review_quarantine(&private, &db, 10).unwrap().promoted, 1);
}

#[test]
fn full_quarantine_recycles_reviewed_entries_only() {
    let db = shared("recycle");
    let big = vec![0; 20 * MB];
    let add = || db.quarantine(&[1; 32], &[0; 64], &big, 0);
    let (first, second) = (add().unwrap(), add().unwrap());
    assert!(matches!(add(), Err(DbError::CapExceeded { .. })));
    db.reject_quarantine(first).unwrap();
    add().unwrap();
    assert!(db.quarantined(first).unwrap().is_none());
    assert!(db.quarantined(second).unwrap().is_some());
}

#[test]
fn beacons_are_verified_and_expire() {
    let db = shared("beacons");
    let (near, far) = (Identity::generate().unwrap(), Identity::generate().unwrap());
    let b = GatewayBeacon::sign(&near, 0, HOUR);
    assert!(
        db.put_beacon(
            &GatewayBeacon {
                hops: 3,
                ..b.clone()
            },
            false,
            0
        )
        .unwrap()
    );
    assert!(
        db.put_beacon(
            &GatewayBeacon {
                hops: 1,
                ..b.clone()
            },
            false,
            0
        )
        .unwrap()
    );
    assert!(
        !db.put_beacon(
            &GatewayBeacon {
                hops: 2,
                ..b.clone()
            },
            false,
            0
        )
        .unwrap()
    );
    db.put_beacon(
        &GatewayBeacon {
            hops: 2,
            ..GatewayBeacon::sign(&far, 0, 2 * HOUR)
        },
        false,
        0,
    )
    .unwrap();

    let hops = |now| {
        db.gateways(now)
            .unwrap()
            .iter()
            .map(|g| g.hops)
            .collect::<Vec<_>>()
    };
    assert_eq!(hops(0), [1, 2]);
    assert_eq!(hops(HOUR), [2]);

    let stretched = GatewayBeacon {
        expires_at: 3 * HOUR,
        ..b.clone()
    };
    assert!(matches!(
        db.put_beacon(&stretched, false, 0),
        Err(DbError::InvalidSignature)
    ));
    assert!(matches!(
        db.put_beacon(&b, false, HOUR),
        Err(DbError::BadBeaconExpiry)
    ));
    let eternal = GatewayBeacon::sign(&near, 0, i64::MAX);
    assert!(matches!(
        db.put_beacon(&eternal, false, 0),
        Err(DbError::BadBeaconExpiry)
    ));
}

#[test]
fn object_is_rebuilt_from_stored_manifests_after_losing_two_shards() {
    let db = shared("shards");
    let payload: Vec<u8> = (0..100_003u32).map(|i| (i * 7) as u8).collect();
    let object = shard::split(&payload).unwrap();
    let remote = Some([5; 32]);
    let rows = object.manifests([None, remote, None, remote, None, remote]);
    db.insert_shards(&rows).unwrap();
    assert_eq!(db.shards(&object.object_id).unwrap(), rows);

    let mut shards: [Option<Vec<u8>>; 6] = std::array::from_fn(|i| Some(object.shards[i].clone()));
    shards[0] = None;
    shards[3] = None;
    let stored = db.shards(&object.object_id).unwrap();
    assert_eq!(shard::reconstruct(&stored, shards).unwrap(), payload);

    // Six local shards of 20 MB pass the 100 MB cap: nothing is kept.
    let big = shard::split(&vec![1; 80 * MB]).unwrap();
    let result = db.insert_shards(&big.manifests([None; 6]));
    assert!(matches!(result, Err(DbError::CapExceeded { .. })));
    assert!(db.shards(&big.object_id).unwrap().is_empty());
}

#[test]
fn offline_message_travels_sealed_through_a_relay() {
    let (alice, bob) = (Identity::generate().unwrap(), Identity::generate().unwrap());
    let path = db_path("relay");
    let relay = SharedDb::open(&path, low(PowerMode::Conservation)).unwrap();
    let text = b"MEET-AT-THE-WELL";
    let envelope = alice.seal_for(&bob.x25519_public(), text).unwrap();
    relay
        .enqueue_message(&bob.peer_id(), &envelope, 5, 0, 1_000)
        .unwrap();

    for file in [path.clone(), path.with_extension("db-wal")] {
        let bytes = fs::read(file).unwrap();
        assert!(!bytes.windows(text.len()).any(|w| w == text));
    }
    let item = relay.next_lkq(0).unwrap().unwrap();
    let received = Envelope::from_bytes(item.payload).unwrap();
    assert_eq!(
        bob.open_envelope(&received).unwrap(),
        (alice.peer_id(), text.to_vec())
    );
}

fn doc_of(author: &Identity, key: u8, bytes: usize) -> CommunityDoc {
    CommunityDoc::sign(author, [key; 16], 1, 0, "t".into(), "x".repeat(bytes))
}

#[test]
fn one_author_cannot_exceed_their_allowance() {
    // Low tier: 50 MB in total, 800 kB per unknown author, 12.5 MB per trusted one.
    let db = shared("allowance");
    let author = Identity::generate().unwrap();
    db.put_community_doc(&doc_of(&author, 1, 700_000), false)
        .unwrap();
    let second = doc_of(&author, 2, 200_000);
    assert!(matches!(
        db.put_community_doc(&second, false),
        Err(DbError::AuthorOverAllowance(819_200))
    ));
    // Replacing a document counts only the difference.
    let edited = CommunityDoc::sign(&author, [1; 16], 2, 0, "t".into(), "y".repeat(800_000));
    assert!(db.put_community_doc(&edited, false).unwrap());

    db.set_author_trusted(&author.peer_id(), true).unwrap();
    assert!(db.put_community_doc(&second, true).unwrap());
    let too_much = doc_of(&author, 3, 12 * MB);
    assert!(matches!(
        db.put_community_doc(&too_much, true),
        Err(DbError::AuthorOverAllowance(_))
    ));
}

#[test]
fn many_fake_authors_cannot_displace_trusted_docs_or_block_new_ones() {
    let db = shared("sybil");
    let friend = Identity::generate().unwrap();
    let trusted = doc_of(&friend, 1, 10 * MB);
    db.put_community_doc(&trusted, true).unwrap();

    // 40 throwaway keys at 700 kB each: 28 MB against the 25 MB pool for unknown authors.
    let flood: Vec<_> = (0..40)
        .map(|_| doc_of(&Identity::generate().unwrap(), 1, 700_000))
        .collect();
    for d in &flood {
        assert!(db.put_community_doc(d, false).unwrap());
    }
    assert!(db.community_doc(&trusted.id()).unwrap().is_some());
    let kept: Vec<bool> = flood
        .iter()
        .map(|d| db.community_doc(&d.id()).unwrap().is_some())
        .collect();
    assert_eq!(kept.iter().filter(|k| **k).count(), 25 * MB / 700_513);
    assert!(!kept[0] && kept[39], "the oldest should go first");

    // A genuine newcomer still gets in, and trusted peers can use the rest of the space.
    let newcomer = doc_of(&Identity::generate().unwrap(), 1, 10_000);
    assert!(db.put_community_doc(&newcomer, false).unwrap());
    for _ in 0..3 {
        let peer = Identity::generate().unwrap();
        assert!(
            db.put_community_doc(&doc_of(&peer, 1, 12 * MB), true)
                .unwrap()
        );
    }
    assert!(db.community_doc(&trusted.id()).unwrap().is_some());
    let one_more = doc_of(&Identity::generate().unwrap(), 1, 12 * MB);
    assert!(matches!(
        db.put_community_doc(&one_more, true),
        Err(DbError::CapExceeded { .. })
    ));
}

#[test]
fn coordinator_gives_trusted_peers_the_larger_allowance() {
    let (db, private) = (shared("trust"), private("trust"));
    let (friend, stranger) = (Identity::generate().unwrap(), Identity::generate().unwrap());
    private
        .put_peer(&Peer {
            id: friend.peer_id(),
            x25519_public: friend.x25519_public(),
            display_name: "Friend".into(),
            trusted: true,
            last_seen_at: None,
        })
        .unwrap();
    quarantine(&db, &doc_of(&friend, 1, 2 * MB));
    quarantine(&db, &doc_of(&stranger, 1, 2 * MB));
    quarantine(&db, &doc_of(&stranger, 2, 1_000));
    let report = review_quarantine(&private, &db, 10).unwrap();
    assert_eq!(
        (report.promoted, report.over_quota, report.rejected),
        (2, 1, 0)
    );
    assert!(
        db.pending_quarantine(10).unwrap().is_empty(),
        "over-quota entry blocks the queue"
    );
}

#[test]
fn fake_gateways_cannot_crowd_out_trusted_ones() {
    // Low tier: 64 slots, half of them for unknown gateways.
    let db = shared("gateway-flood");
    let real = Identity::generate().unwrap();
    let beacon = GatewayBeacon {
        hops: 4,
        ..GatewayBeacon::sign(&real, 0, HOUR)
    };
    db.put_beacon(&beacon, true, 0).unwrap();
    let mut last = [0; 32];
    for i in 0..100 {
        let fake = Identity::generate().unwrap();
        db.put_beacon(&GatewayBeacon::sign(&fake, i, HOUR), false, i)
            .unwrap();
        last = fake.peer_id();
    }
    let listed = db.gateways(100).unwrap();
    assert_eq!(listed.len(), 33);
    assert_eq!(
        listed[0].gateway_id,
        real.peer_id(),
        "trusted first despite more hops"
    );
    assert_eq!(listed[1].gateway_id, last);
}
