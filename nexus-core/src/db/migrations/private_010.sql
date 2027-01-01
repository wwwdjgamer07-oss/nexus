-- 'invited' = added by a link from outside the app, and not confirmed by the user yet. Like the others,
-- these have a row in peers with trusted = 0.
CREATE TABLE friend_requests_new (
    peer_id BLOB PRIMARY KEY NOT NULL CHECK (length(peer_id) = 32),
    state   TEXT NOT NULL CHECK (state IN ('sent', 'received', 'declined', 'invited'))
) STRICT;
INSERT INTO friend_requests_new SELECT peer_id, state FROM friend_requests;
DROP TABLE friend_requests;
ALTER TABLE friend_requests_new RENAME TO friend_requests;
