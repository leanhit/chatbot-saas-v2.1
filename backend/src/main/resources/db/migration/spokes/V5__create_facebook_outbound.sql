-- Epic Facebook F3: outbound reconciliation and DLQ

CREATE TABLE IF NOT EXISTS facebook_outbound_messages (
    id uuid PRIMARY KEY,
    tenant_id bigint NOT NULL,
    connection_id uuid NOT NULL,
    page_id varchar(100) NOT NULL,
    recipient_psid varchar(255) NOT NULL,
    idempotency_key varchar(255) NOT NULL,
    provider_message_id varchar(255),
    message_type varchar(30) NOT NULL DEFAULT 'TEXT',
    payload text,
    status varchar(20) NOT NULL DEFAULT 'PENDING',
    attempts integer NOT NULL DEFAULT 0,
    next_retry_at timestamp,
    sent_at timestamp,
    delivered_at timestamp,
    read_at timestamp,
    last_error text,
    created_at timestamp NOT NULL DEFAULT now(),
    updated_at timestamp NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_facebook_outbound_tenant_idempotency
    ON facebook_outbound_messages (tenant_id, idempotency_key);
CREATE INDEX IF NOT EXISTS idx_facebook_outbound_status_retry
    ON facebook_outbound_messages (status, next_retry_at);
