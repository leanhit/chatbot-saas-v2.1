-- Optional retention cleanup only deletes PROCESSED/FAILED rows; PROCESSING leases stay intact.
CREATE INDEX IF NOT EXISTS idx_facebook_inbound_dedup_status_created_at
    ON facebook_inbound_dedup (status, created_at);
