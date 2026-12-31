ALTER TABLE facebook_connection
    ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMP,
    ADD COLUMN IF NOT EXISTS deleted_by VARCHAR(255);

CREATE INDEX IF NOT EXISTS idx_facebook_connection_deleted_at
    ON facebook_connection (deleted_at);
