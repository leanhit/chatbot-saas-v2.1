CREATE TABLE payment_refund_outbox (
    id uuid PRIMARY KEY,
    payment_reference_code varchar(100) NOT NULL UNIQUE,
    user_id bigint NOT NULL,
    tenant_id bigint NOT NULL,
    amount numeric(15, 2) NOT NULL,
    reason text NOT NULL,
    requested_by bigint NOT NULL,
    status varchar(20) NOT NULL DEFAULT 'PENDING',
    attempts integer NOT NULL DEFAULT 0,
    next_attempt_at timestamp without time zone DEFAULT now(),
    last_error text,
    created_at timestamp without time zone NOT NULL DEFAULT now(),
    processed_at timestamp without time zone
);

CREATE INDEX idx_payment_refund_outbox_due
    ON payment_refund_outbox (status, next_attempt_at);
