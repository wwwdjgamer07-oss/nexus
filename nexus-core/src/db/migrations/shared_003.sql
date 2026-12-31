-- 1 = carried for somebody else. Those get a bounded part of the outbox and give way first.
ALTER TABLE lkq_outbox ADD COLUMN relayed INTEGER NOT NULL DEFAULT 0 CHECK (relayed IN (0, 1));
CREATE INDEX lkq_outbox_relayed ON lkq_outbox(id, size_bytes) WHERE relayed = 1;
CREATE INDEX lkq_outbox_dest ON lkq_outbox(dest_id);
DROP INDEX lkq_outbox_evict;
CREATE INDEX lkq_outbox_evict ON lkq_outbox(relayed, priority, id DESC)
    WHERE kind <> 'user_message' OR relayed = 1;
