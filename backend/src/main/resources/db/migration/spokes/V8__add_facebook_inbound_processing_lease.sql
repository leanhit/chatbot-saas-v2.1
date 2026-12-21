ALTER TABLE facebook_inbound_dedup
    ADD COLUMN IF NOT EXISTS processing_token uuid,
    ADD COLUMN IF NOT EXISTS lease_expires_at timestamp;

CREATE INDEX IF NOT EXISTS idx_facebook_inbound_dedup_expired_lease
    ON facebook_inbound_dedup (lease_expires_at)
    WHERE status = 'PROCESSING';
