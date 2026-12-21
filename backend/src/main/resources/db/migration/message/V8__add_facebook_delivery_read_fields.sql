-- Epic Facebook F2: provider delivery/read timestamps

ALTER TABLE messages
    ADD COLUMN IF NOT EXISTS delivered_at timestamp,
    ADD COLUMN IF NOT EXISTS read_at timestamp;
