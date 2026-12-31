-- Database B (shared.db): community and mesh data. Timestamps are Unix ms.

CREATE TABLE community_docs (
    id         BLOB    PRIMARY KEY NOT NULL CHECK (length(id) = 32),
    author_id  BLOB    NOT NULL CHECK (length(author_id) = 32),
    signature  BLOB    NOT NULL CHECK (length(signature) = 64),
    title      TEXT    NOT NULL,
    body       TEXT    NOT NULL,
    version    INTEGER NOT NULL DEFAULT 1 CHECK (version > 0),
    updated_at INTEGER NOT NULL
) STRICT;

CREATE TABLE shared_embeddings (
    doc_id BLOB NOT NULL REFERENCES community_docs(id) ON DELETE CASCADE,
    model  TEXT NOT NULL,
    vector BLOB NOT NULL CHECK (length(vector) > 0 AND length(vector) % 4 = 0), -- f32 LE
    PRIMARY KEY (doc_id, model)
) STRICT;

CREATE TABLE gateway_beacons (
    gateway_id   BLOB    PRIMARY KEY NOT NULL CHECK (length(gateway_id) = 32),
    signature    BLOB    NOT NULL CHECK (length(signature) = 64),
    hops         INTEGER NOT NULL CHECK (hops >= 0),
    last_seen_at INTEGER NOT NULL,
    expires_at   INTEGER NOT NULL
) STRICT;

-- One row per Reed-Solomon shard: indexes 0-3 are data, 4-5 are parity.
CREATE TABLE shard_manifests (
    object_id     BLOB    NOT NULL CHECK (length(object_id) = 32),
    shard_index   INTEGER NOT NULL CHECK (shard_index BETWEEN 0 AND 5),
    data_shards   INTEGER NOT NULL DEFAULT 4 CHECK (data_shards = 4),
    parity_shards INTEGER NOT NULL DEFAULT 2 CHECK (parity_shards = 2),
    object_bytes  INTEGER NOT NULL CHECK (object_bytes > 0),
    shard_bytes   INTEGER NOT NULL CHECK (shard_bytes > 0 AND shard_bytes * 4 >= object_bytes),
    shard_hash    BLOB    NOT NULL CHECK (length(shard_hash) = 32),
    holder_id     BLOB    CHECK (length(holder_id) = 32), -- NULL = stored on this device
    PRIMARY KEY (object_id, shard_index)
) STRICT;
CREATE INDEX shard_manifests_local ON shard_manifests(shard_bytes) WHERE holder_id IS NULL;

-- size_bytes adds 256 per row so a flood of tiny rows still hits the cap.
CREATE TABLE lkq_outbox (
    id          INTEGER PRIMARY KEY,
    kind        TEXT    NOT NULL CHECK (kind IN ('user_message', 'background')),
    dest_id     BLOB    CHECK (length(dest_id) = 32), -- NULL = broadcast
    priority    INTEGER NOT NULL CHECK (priority BETWEEN 0 AND 255), -- higher goes first
    payload     BLOB    NOT NULL,
    created_at  INTEGER NOT NULL,
    expires_at  INTEGER NOT NULL CHECK (expires_at > created_at),
    retry_count INTEGER NOT NULL DEFAULT 0 CHECK (retry_count >= 0),
    size_bytes  INTEGER NOT NULL GENERATED ALWAYS AS (length(payload) + 256) STORED
) STRICT;
CREATE INDEX lkq_outbox_order ON lkq_outbox(priority DESC, id);
CREATE INDEX lkq_outbox_expiry ON lkq_outbox(expires_at);
CREATE INDEX lkq_outbox_size ON lkq_outbox(size_bytes);

-- Untrusted input. Nothing here may reach community_docs before its signature is checked.
CREATE TABLE quarantine_inbox (
    id          INTEGER PRIMARY KEY,
    sender_id   BLOB    NOT NULL CHECK (length(sender_id) = 32),
    signature   BLOB    NOT NULL CHECK (length(signature) = 64),
    payload     BLOB    NOT NULL,
    status      TEXT    NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'verified', 'rejected')),
    received_at INTEGER NOT NULL,
    size_bytes  INTEGER NOT NULL GENERATED ALWAYS AS (length(payload) + 256) STORED
) STRICT;
CREATE INDEX quarantine_inbox_status ON quarantine_inbox(status, id);
CREATE INDEX quarantine_inbox_size ON quarantine_inbox(size_bytes);
