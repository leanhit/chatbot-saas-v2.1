-- Epic 3.4: reconciliation retry/DLQ for usage daily aggregation

CREATE TABLE IF NOT EXISTS usage_reconciliation_dead_letters (
    id uuid PRIMARY KEY,
    tenant_id bigint,
    period_start date NOT NULL,
    event_type varchar(50),
    attempts integer NOT NULL DEFAULT 0,
    next_retry_at timestamp,
    status varchar(20) NOT NULL DEFAULT 'PENDING',
    last_error text,
    created_at timestamp NOT NULL DEFAULT now(),
    updated_at timestamp NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_usage_reconciliation_status_retry
    ON usage_reconciliation_dead_letters (status, next_retry_at);
