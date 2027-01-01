-- The name that people nearby see. Empty until the user sets one.
CREATE TABLE own_profile (
    id   INTEGER PRIMARY KEY CHECK (id = 1),
    name BLOB    NOT NULL CHECK (length(name) >= 40) -- sealed
) STRICT;

-- Somebody who sent a request also has a row in peers, with trusted = 0, and a conversation.
CREATE TABLE friend_requests (
    peer_id BLOB PRIMARY KEY NOT NULL CHECK (length(peer_id) = 32),
    state   TEXT NOT NULL CHECK (state IN ('sent', 'received', 'declined'))
) STRICT;

-- What each friend used of this phone's internet today, so that a restart does not reset the limit.
CREATE TABLE gateway_use (
    peer_id BLOB    PRIMARY KEY NOT NULL CHECK (length(peer_id) = 32),
    day     INTEGER NOT NULL, -- local days since 1970
    bytes   INTEGER NOT NULL CHECK (bytes >= 0)
) STRICT;
