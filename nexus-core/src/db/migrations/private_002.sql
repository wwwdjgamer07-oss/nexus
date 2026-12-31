-- Encrypts personal text at rest. Phase 1 stored it in the clear and SQL cannot encrypt it,
-- so a database that already holds such rows is refused, untouched, rather than converted wrongly.
CREATE TABLE phase1_plaintext_rows_present (n INTEGER CHECK (n = 0)) STRICT;
INSERT INTO phase1_plaintext_rows_present
    SELECT (SELECT COUNT(*) FROM peers) + (SELECT COUNT(*) FROM conversations);
DROP TABLE phase1_plaintext_rows_present;

DROP TABLE messages;
DROP TABLE conversations;
DROP TABLE peers;

-- "sealed" = 24-byte nonce, ciphertext, 16-byte tag (XChaCha20-Poly1305), bound to its row.
-- private_embeddings.vector is sealed too; its table is unchanged.
CREATE TABLE peers (
    id            BLOB    PRIMARY KEY NOT NULL CHECK (length(id) = 32), -- Ed25519 public key
    x25519_public BLOB    NOT NULL CHECK (length(x25519_public) = 32),
    display_name  BLOB    NOT NULL CHECK (length(display_name) >= 40), -- sealed
    trusted       INTEGER NOT NULL DEFAULT 0 CHECK (trusted IN (0, 1)),
    last_seen_at  INTEGER
) STRICT;

CREATE TABLE conversations (
    id         BLOB    PRIMARY KEY NOT NULL CHECK (length(id) = 16),
    peer_id    BLOB    REFERENCES peers(id), -- NULL = group
    title      BLOB    NOT NULL CHECK (length(title) >= 40), -- sealed
    created_at INTEGER NOT NULL
) STRICT;
CREATE INDEX conversations_peer ON conversations(peer_id);

CREATE TABLE messages (
    id              BLOB    PRIMARY KEY NOT NULL CHECK (length(id) = 16),
    conversation_id BLOB    NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
    sender_id       BLOB    REFERENCES peers(id), -- NULL = this device
    body            BLOB    NOT NULL CHECK (length(body) >= 40), -- sealed
    sent_at         INTEGER NOT NULL
) STRICT;
CREATE INDEX messages_conversation ON messages(conversation_id, sent_at);
CREATE INDEX messages_sender ON messages(sender_id);

-- One sealed empty value, so opening with the wrong key fails at once.
CREATE TABLE key_check (
    id     INTEGER PRIMARY KEY CHECK (id = 1),
    sealed BLOB    NOT NULL
) STRICT;

-- PRoPHETv2 state. Private because it records who this device meets.
-- No foreign key to peers: destinations are often learned from others.
CREATE TABLE routes (
    peer_id           BLOB    PRIMARY KEY NOT NULL CHECK (length(peer_id) = 32),
    predictability    REAL    NOT NULL CHECK (predictability BETWEEN 0 AND 1),
    last_encounter_at INTEGER, -- NULL = known only through other peers
    aged_at           INTEGER NOT NULL
) STRICT;
