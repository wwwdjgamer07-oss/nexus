-- Mailboxes in the public DHT, one per friend. Private because it shows who this device writes to.
CREATE TABLE mail_state (
    peer_id BLOB    PRIMARY KEY NOT NULL CHECK (length(peer_id) = 32),
    seq     INTEGER NOT NULL, -- of the last index we stored; the DHT refuses lower ones
    listed  INTEGER NOT NULL CHECK (listed IN (0, 1)) -- it was not empty
) STRICT;

-- What arrived out of the friend's current index, by the friend's own message numbers.
CREATE TABLE mail_received (
    peer_id BLOB    NOT NULL CHECK (length(peer_id) = 32),
    cursor  INTEGER NOT NULL,
    PRIMARY KEY (peer_id, cursor)
) STRICT, WITHOUT ROWID;
