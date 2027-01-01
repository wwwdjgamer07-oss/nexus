-- Files in conversations. A file belongs to a message with an empty body.
CREATE TABLE files (
    message_id BLOB    PRIMARY KEY NOT NULL REFERENCES messages(id) ON DELETE CASCADE,
    meta       BLOB    NOT NULL CHECK (length(meta) > 72), -- sealed: SHA-256 of the file, then its name
    size       INTEGER NOT NULL CHECK (size > 0),
    started_at INTEGER NOT NULL,
    state      TEXT    NOT NULL
        CHECK (state IN ('sending', 'no_room', 'receiving', 'ready', 'removed', 'expired')),
    content    BLOB -- sealed; only when 'ready'
) STRICT;

-- Pieces of the 6 shards, until the file is complete.
CREATE TABLE file_parts (
    message_id BLOB    NOT NULL REFERENCES files(message_id) ON DELETE CASCADE,
    shard      INTEGER NOT NULL CHECK (shard BETWEEN 0 AND 5),
    part       INTEGER NOT NULL CHECK (part >= 0),
    outbox_id  INTEGER, -- outgoing only
    handed     INTEGER NOT NULL DEFAULT 0 CHECK (handed IN (0, 1, 2)), -- 1 = to a relay, 2 = to the recipient
    data       BLOB, -- incoming only, sealed
    PRIMARY KEY (message_id, shard, part)
) STRICT;
CREATE INDEX file_parts_outbox ON file_parts(outbox_id) WHERE outbox_id IS NOT NULL;
