CREATE TABLE webhook_delivery_outbox (
    id uuid PRIMARY KEY,
    webhook_id bigint NOT NULL,
    webhook_name varchar(100) NOT NULL,
    webhook_url varchar(500) NOT NULL,
    event_type varchar(50) NOT NULL,
    payment_reference_code varchar(100) NOT NULL,
    payload text NOT NULL,
    attempts integer NOT NULL DEFAULT 0,
    max_attempts integer NOT NULL,
    timeout_seconds integer NOT NULL,
    retry_delay_ms bigint NOT NULL,
    next_attempt_at timestamp without time zone NOT NULL,
    status varchar(20) NOT NULL DEFAULT 'PENDING',
    last_error text,
    created_at timestamp without time zone NOT NULL DEFAULT now(),
    processed_at timestamp without time zone,
    CONSTRAINT uq_webhook_delivery_outbox_event
        UNIQUE (webhook_id, event_type, payment_reference_code)
);

CREATE INDEX idx_webhook_delivery_outbox_due
    ON webhook_delivery_outbox (status, next_attempt_at);

CREATE INDEX idx_webhook_delivery_outbox_reference
    ON webhook_delivery_outbox (payment_reference_code);
