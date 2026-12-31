-- Database A (private.db): personal data, never shared. Timestamps are Unix ms.

CREATE TABLE device_config (
    id              INTEGER PRIMARY KEY CHECK (id = 1),
    ram_mb          INTEGER NOT NULL,
    free_storage_mb INTEGER NOT NULL,
    cpu_cores       INTEGER NOT NULL,
    has_wifi_aware  INTEGER NOT NULL CHECK (has_wifi_aware IN (0, 1)),
    has_strongbox   INTEGER NOT NULL CHECK (has_strongbox IN (0, 1)),
    device_tier     TEXT    NOT NULL CHECK (device_tier IN ('Low', 'Mid', 'High')),
    power_mode      TEXT    NOT NULL CHECK (power_mode IN ('Conservation', 'Balanced', 'HighPerf')),
    updated_at      INTEGER NOT NULL
) STRICT;

CREATE TABLE identity (
    id             INTEGER PRIMARY KEY CHECK (id = 1),
    ed25519_public BLOB    NOT NULL CHECK (length(ed25519_public) = 32),
    x25519_public  BLOB    NOT NULL CHECK (length(x25519_public) = 32),
    -- Encrypted by the platform keystore. Never store a plaintext secret here.
    wrapped_secret BLOB    NOT NULL,
    created_at     INTEGER NOT NULL
) STRICT;

CREATE TABLE peers (
    id            BLOB    PRIMARY KEY NOT NULL CHECK (length(id) = 32), -- Ed25519 public key
    x25519_public BLOB    NOT NULL CHECK (length(x25519_public) = 32),
    display_name  TEXT    NOT NULL DEFAULT '',
    trusted       INTEGER NOT NULL DEFAULT 0 CHECK (trusted IN (0, 1)),
    last_seen_at  INTEGER
) STRICT;

CREATE TABLE conversations (
    id         BLOB    PRIMARY KEY NOT NULL CHECK (length(id) = 16),
    peer_id    BLOB    REFERENCES peers(id), -- NULL = group
    title      TEXT    NOT NULL,
    created_at INTEGER NOT NULL
) STRICT;
CREATE INDEX conversations_peer ON conversations(peer_id);

CREATE TABLE messages (
    id              BLOB    PRIMARY KEY NOT NULL CHECK (length(id) = 16),
    conversation_id BLOB    NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
    sender_id       BLOB    REFERENCES peers(id), -- NULL = this device
    body            TEXT    NOT NULL,
    sent_at         INTEGER NOT NULL
) STRICT;
CREATE INDEX messages_conversation ON messages(conversation_id, sent_at);
CREATE INDEX messages_sender ON messages(sender_id);

CREATE TABLE private_embeddings (
    message_id BLOB NOT NULL REFERENCES messages(id) ON DELETE CASCADE,
    model      TEXT NOT NULL,
    vector     BLOB NOT NULL CHECK (length(vector) > 0 AND length(vector) % 4 = 0), -- f32 LE
    PRIMARY KEY (message_id, model)
) STRICT;
