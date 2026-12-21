-- Epic Facebook F2: persisted inbound webhook deduplication

CREATE TABLE IF NOT EXISTS facebook_inbound_dedup (
    id uuid PRIMARY KEY,
    tenant_id bigint NOT NULL,
    page_id varchar(100) NOT NULL,
    mid varchar(255) NOT NULL,
    status varchar(20) NOT NULL DEFAULT 'PROCESSING',
    attempts integer NOT NULL DEFAULT 1,
    processed_at timestamp,
    failed_at timestamp,
    error_message text,
    created_at timestamp NOT NULL DEFAULT now(),
    updated_at timestamp NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_facebook_inbound_dedup_tenant_page_mid
    ON facebook_inbound_dedup (tenant_id, page_id, mid);
CREATE INDEX IF NOT EXISTS idx_facebook_inbound_dedup_status
    ON facebook_inbound_dedup (status);
