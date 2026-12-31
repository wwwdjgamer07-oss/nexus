-- Author-chosen half of the document ID; needed to rebuild the signed bytes.
ALTER TABLE community_docs ADD COLUMN doc_key BLOB NOT NULL
    DEFAULT x'00000000000000000000000000000000' CHECK (length(doc_key) = 16);
-- Whether the author was a trusted peer. Decides which allowance applies.
ALTER TABLE community_docs ADD COLUMN trusted INTEGER NOT NULL DEFAULT 0 CHECK (trusted IN (0, 1));
ALTER TABLE community_docs ADD COLUMN size_bytes INTEGER NOT NULL
    GENERATED ALWAYS AS (octet_length(title) + octet_length(body) + 512) VIRTUAL;
CREATE INDEX community_docs_author ON community_docs(author_id, size_bytes);
CREATE INDEX community_docs_trusted ON community_docs(trusted); -- rowid order = arrival order

ALTER TABLE gateway_beacons ADD COLUMN trusted INTEGER NOT NULL DEFAULT 0 CHECK (trusted IN (0, 1));

-- Rebuilt because SQLite cannot change a CHECK in place. New kinds, new next_attempt_at.
-- AUTOINCREMENT: without it a new row can take the ID of a deleted one, and a late
-- acknowledgement for the old item would delete somebody's new message.
CREATE TABLE lkq_outbox_new (
    id              INTEGER PRIMARY KEY AUTOINCREMENT,
    kind            TEXT    NOT NULL CHECK (kind IN ('user_message', 'intel_doc', 'embedding_sync')),
    dest_id         BLOB    CHECK (length(dest_id) = 32), -- NULL = broadcast
    priority        INTEGER NOT NULL CHECK (priority BETWEEN 0 AND 255), -- higher goes first
    payload         BLOB    NOT NULL,
    created_at      INTEGER NOT NULL,
    expires_at      INTEGER NOT NULL CHECK (expires_at > created_at),
    retry_count     INTEGER NOT NULL DEFAULT 0 CHECK (retry_count >= 0),
    next_attempt_at INTEGER NOT NULL DEFAULT 0,
    size_bytes      INTEGER NOT NULL GENERATED ALWAYS AS (length(payload) + 256) STORED
) STRICT;
INSERT INTO lkq_outbox_new (id, kind, dest_id, priority, payload, created_at, expires_at, retry_count)
    SELECT id, CASE kind WHEN 'background' THEN 'intel_doc' ELSE kind END,
           dest_id, priority, payload, created_at, expires_at, retry_count
    FROM lkq_outbox;
DROP TABLE lkq_outbox;
ALTER TABLE lkq_outbox_new RENAME TO lkq_outbox;
CREATE INDEX lkq_outbox_order ON lkq_outbox(priority DESC, id);
CREATE INDEX lkq_outbox_expiry ON lkq_outbox(expires_at);
-- Eviction order: lowest priority first, newest first within a priority.
CREATE INDEX lkq_outbox_evict ON lkq_outbox(priority, id DESC) WHERE kind <> 'user_message';

-- Rebuilt for AUTOINCREMENT too, so a review result cannot land on a newer entry.
CREATE TABLE quarantine_inbox_new (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    sender_id   BLOB    NOT NULL CHECK (length(sender_id) = 32),
    signature   BLOB    NOT NULL CHECK (length(signature) = 64),
    payload     BLOB    NOT NULL,
    status      TEXT    NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'verified', 'rejected')),
    received_at INTEGER NOT NULL,
    size_bytes  INTEGER NOT NULL GENERATED ALWAYS AS (length(payload) + 256) STORED
) STRICT;
INSERT INTO quarantine_inbox_new (id, sender_id, signature, payload, status, received_at)
    SELECT id, sender_id, signature, payload, status, received_at FROM quarantine_inbox;
DROP TABLE quarantine_inbox;
ALTER TABLE quarantine_inbox_new RENAME TO quarantine_inbox;
CREATE INDEX quarantine_inbox_status ON quarantine_inbox(status, id);

-- Running totals behind the byte caps. Triggers keep them exact inside the same transaction.
DROP INDEX shard_manifests_local;
CREATE TABLE storage_usage (
    store TEXT    PRIMARY KEY NOT NULL,
    bytes INTEGER NOT NULL
) STRICT, WITHOUT ROWID;
INSERT INTO storage_usage VALUES
    ('community_docs', (SELECT COALESCE(SUM(size_bytes), 0) FROM community_docs)),
    ('community_unknown', (SELECT COALESCE(SUM(size_bytes), 0) FROM community_docs WHERE trusted = 0)),
    ('lkq_outbox', (SELECT COALESCE(SUM(size_bytes), 0) FROM lkq_outbox)),
    ('quarantine_inbox', (SELECT COALESCE(SUM(size_bytes), 0) FROM quarantine_inbox)),
    ('shard_manifests', (SELECT COALESCE(SUM(shard_bytes), 0) FROM shard_manifests WHERE holder_id IS NULL));

CREATE TRIGGER lkq_outbox_added AFTER INSERT ON lkq_outbox BEGIN
    UPDATE storage_usage SET bytes = bytes + new.size_bytes WHERE store = 'lkq_outbox';
END;
CREATE TRIGGER lkq_outbox_removed AFTER DELETE ON lkq_outbox BEGIN
    UPDATE storage_usage SET bytes = bytes - old.size_bytes WHERE store = 'lkq_outbox';
END;
CREATE TRIGGER lkq_outbox_resized AFTER UPDATE OF payload ON lkq_outbox BEGIN
    UPDATE storage_usage SET bytes = bytes - old.size_bytes + new.size_bytes WHERE store = 'lkq_outbox';
END;

CREATE TRIGGER quarantine_inbox_added AFTER INSERT ON quarantine_inbox BEGIN
    UPDATE storage_usage SET bytes = bytes + new.size_bytes WHERE store = 'quarantine_inbox';
END;
CREATE TRIGGER quarantine_inbox_removed AFTER DELETE ON quarantine_inbox BEGIN
    UPDATE storage_usage SET bytes = bytes - old.size_bytes WHERE store = 'quarantine_inbox';
END;
CREATE TRIGGER quarantine_inbox_resized AFTER UPDATE OF payload ON quarantine_inbox BEGIN
    UPDATE storage_usage SET bytes = bytes - old.size_bytes + new.size_bytes WHERE store = 'quarantine_inbox';
END;

-- Only shards held on this device (holder_id IS NULL) count.
CREATE TRIGGER shard_manifests_added AFTER INSERT ON shard_manifests WHEN new.holder_id IS NULL BEGIN
    UPDATE storage_usage SET bytes = bytes + new.shard_bytes WHERE store = 'shard_manifests';
END;
CREATE TRIGGER shard_manifests_removed AFTER DELETE ON shard_manifests WHEN old.holder_id IS NULL BEGIN
    UPDATE storage_usage SET bytes = bytes - old.shard_bytes WHERE store = 'shard_manifests';
END;
CREATE TRIGGER shard_manifests_changed AFTER UPDATE OF holder_id, shard_bytes ON shard_manifests BEGIN
    UPDATE storage_usage SET bytes = bytes
        - iif(old.holder_id IS NULL, old.shard_bytes, 0)
        + iif(new.holder_id IS NULL, new.shard_bytes, 0)
    WHERE store = 'shard_manifests';
END;

-- 'community_unknown' is the part of 'community_docs' written by authors who are not trusted.
CREATE TRIGGER community_docs_added AFTER INSERT ON community_docs BEGIN
    UPDATE storage_usage SET bytes = bytes + new.size_bytes
    WHERE store = 'community_docs' OR (store = 'community_unknown' AND new.trusted = 0);
END;
CREATE TRIGGER community_docs_removed AFTER DELETE ON community_docs BEGIN
    UPDATE storage_usage SET bytes = bytes - old.size_bytes
    WHERE store = 'community_docs' OR (store = 'community_unknown' AND old.trusted = 0);
END;
CREATE TRIGGER community_docs_changed AFTER UPDATE OF title, body, trusted ON community_docs BEGIN
    UPDATE storage_usage SET bytes = bytes - old.size_bytes
    WHERE store = 'community_docs' OR (store = 'community_unknown' AND old.trusted = 0);
    UPDATE storage_usage SET bytes = bytes + new.size_bytes
    WHERE store = 'community_docs' OR (store = 'community_unknown' AND new.trusted = 0);
END;
