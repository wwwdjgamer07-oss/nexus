-- File parts make rows of 60 kB. Without these, choosing the next item would read every payload.
DROP INDEX lkq_outbox_order;
CREATE INDEX lkq_outbox_order ON lkq_outbox
    (priority DESC, id, kind, dest_id, expires_at, next_attempt_at, relayed, size_bytes);

-- Relayed items give way in this order: files before messages, then the oldest.
DROP INDEX lkq_outbox_relayed;
CREATE INDEX lkq_outbox_relayed ON lkq_outbox(priority, id, size_bytes) WHERE relayed = 1;

-- An envelope starts with a random 32-byte key, so repeats are found without comparing payloads.
DROP INDEX lkq_outbox_dest;
CREATE INDEX lkq_outbox_dest ON lkq_outbox(dest_id, substr(payload, 1, 32));
