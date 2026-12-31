-- 'queued' with no outbox_id: saved, but not yet handed to lkq_outbox in the other database.
ALTER TABLE messages ADD COLUMN delivery TEXT NOT NULL DEFAULT 'delivered'
    CHECK (delivery IN ('queued', 'sent', 'delivered', 'failed'));
ALTER TABLE messages ADD COLUMN outbox_id INTEGER;
CREATE INDEX messages_queued ON messages(outbox_id) WHERE delivery = 'queued';

-- Row ID of the newest message the user has seen.
ALTER TABLE conversations ADD COLUMN read_up_to INTEGER NOT NULL DEFAULT 0;
