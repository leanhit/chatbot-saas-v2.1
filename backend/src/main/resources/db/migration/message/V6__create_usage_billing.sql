-- Epic 3.4: usage events, idempotency and daily/monthly aggregation

CREATE TABLE IF NOT EXISTS usage_events (
    id uuid PRIMARY KEY,
    tenant_id bigint NOT NULL,
    conversation_id bigint,
    event_type varchar(50) NOT NULL,
    units bigint NOT NULL,
    idempotency_key varchar(255) NOT NULL,
    occurred_at timestamp NOT NULL DEFAULT now(),
    metadata text
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_usage_events_idempotency
    ON usage_events (idempotency_key);
CREATE INDEX IF NOT EXISTS idx_usage_events_tenant_time
    ON usage_events (tenant_id, occurred_at);
CREATE INDEX IF NOT EXISTS idx_usage_events_tenant_type_time
    ON usage_events (tenant_id, event_type, occurred_at);

CREATE TABLE IF NOT EXISTS usage_daily_aggregates (
    tenant_id bigint NOT NULL,
    period_start date NOT NULL,
    event_type varchar(50) NOT NULL,
    units bigint NOT NULL DEFAULT 0,
    event_count bigint NOT NULL DEFAULT 0,
    updated_at timestamp NOT NULL DEFAULT now(),
    PRIMARY KEY (tenant_id, period_start, event_type)
);
