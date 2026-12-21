ALTER TABLE facebook_outbound_messages
    ADD COLUMN IF NOT EXISTS processing_started_at timestamp;

CREATE INDEX IF NOT EXISTS idx_facebook_outbound_processing
    ON facebook_outbound_messages (status, processing_started_at);
