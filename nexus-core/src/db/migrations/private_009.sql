-- Of our own messages: the friend said that they read it.
ALTER TABLE messages ADD COLUMN read INTEGER NOT NULL DEFAULT 0 CHECK (read IN (0, 1));

-- When the friend last had Nexus open near us. NULL = never, or they do not share it.
ALTER TABLE friend_profiles ADD COLUMN last_seen INTEGER;

CREATE TABLE privacy (
    id            INTEGER PRIMARY KEY CHECK (id = 1),
    read_receipts INTEGER NOT NULL DEFAULT 1 CHECK (read_receipts IN (0, 1)),
    typing        INTEGER NOT NULL DEFAULT 1 CHECK (typing IN (0, 1)),
    presence      INTEGER NOT NULL DEFAULT 1 CHECK (presence IN (0, 1)),
    media_always  INTEGER NOT NULL DEFAULT 1 CHECK (media_always IN (0, 1)) -- 0 = not over Bluetooth
) STRICT;
INSERT INTO privacy (id) VALUES (1);
