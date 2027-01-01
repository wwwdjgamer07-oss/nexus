ALTER TABLE own_profile ADD COLUMN about BLOB;  -- sealed
ALTER TABLE own_profile ADD COLUMN avatar BLOB; -- sealed WebP

-- What friends told about themselves. peers.display_name is what the user calls them.
CREATE TABLE friend_profiles (
    peer_id   BLOB PRIMARY KEY NOT NULL REFERENCES peers(id) ON DELETE CASCADE,
    name      BLOB, -- sealed
    about     BLOB, -- sealed
    avatar_id BLOB, -- keyed hash of the avatar
    avatar    BLOB  -- sealed WebP
) STRICT;

ALTER TABLE messages ADD COLUMN starred INTEGER NOT NULL DEFAULT 0 CHECK (starred IN (0, 1));
ALTER TABLE messages ADD COLUMN added_at INTEGER; -- when it arrived here; NULL = sent_at
CREATE INDEX messages_starred ON messages(sent_at) WHERE starred = 1;

ALTER TABLE conversations ADD COLUMN pinned BLOB; -- message ID
ALTER TABLE conversations ADD COLUMN wallpaper INTEGER NOT NULL DEFAULT 0; -- 0 = drawn from the friend's key
-- Messages that came after keep_from are deleted keep_ms later. NULL = kept.
ALTER TABLE conversations ADD COLUMN keep_ms INTEGER;
ALTER TABLE conversations ADD COLUMN keep_from INTEGER;

-- These can arrive before the message they belong to, so there is no foreign key to it.
CREATE TABLE reactions (
    message_id      BLOB    NOT NULL CHECK (length(message_id) = 16),
    conversation_id BLOB    NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
    mine            INTEGER NOT NULL CHECK (mine IN (0, 1)),
    emoji           BLOB    NOT NULL, -- sealed; empty = taken back
    changed_at      INTEGER NOT NULL,
    PRIMARY KEY (message_id, conversation_id, mine)
) STRICT;
CREATE INDEX reactions_conversation ON reactions(conversation_id);

CREATE TABLE replies (
    message_id      BLOB NOT NULL CHECK (length(message_id) = 16),
    conversation_id BLOB NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
    target_id       BLOB NOT NULL CHECK (length(target_id) = 16),
    PRIMARY KEY (message_id, conversation_id)
) STRICT;
CREATE INDEX replies_conversation ON replies(conversation_id);

-- Reactions and the like on their way to a friend, until they arrive. The number is never used again.
CREATE TABLE signals (
    number          INTEGER PRIMARY KEY AUTOINCREMENT,
    id              BLOB    NOT NULL UNIQUE CHECK (length(id) = 16),
    conversation_id BLOB    NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
    body            BLOB    NOT NULL, -- sealed
    created_at      INTEGER NOT NULL,
    outbox_id       INTEGER
) STRICT;
CREATE INDEX signals_conversation ON signals(conversation_id);
CREATE INDEX signals_outbox ON signals(outbox_id);

-- Messages that disappeared. A phone that still carries a copy must not bring them back.
CREATE TABLE gone_messages (
    id      BLOB    PRIMARY KEY NOT NULL CHECK (length(id) = 16),
    gone_at INTEGER NOT NULL
) STRICT;

-- The highest row ID of a deleted message. Mailboxes count with row IDs, so none may be used twice.
CREATE TABLE last_message (
    id     INTEGER PRIMARY KEY CHECK (id = 1),
    number INTEGER NOT NULL
) STRICT;
INSERT INTO last_message VALUES (1, 0);

CREATE TRIGGER message_deleted AFTER DELETE ON messages BEGIN
    UPDATE last_message SET number = MAX(number, OLD.rowid);
    DELETE FROM reactions WHERE message_id = OLD.id;
    DELETE FROM replies WHERE message_id = OLD.id;
    UPDATE conversations SET pinned = NULL WHERE pinned = OLD.id;
END;
