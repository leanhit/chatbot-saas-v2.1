-- Fix global idempotency index to match tenant-scoped UsageBillingService logic
DROP INDEX IF EXISTS uk_usage_events_idempotency;

CREATE UNIQUE INDEX IF NOT EXISTS uk_usage_events_tenant_idempotency
    ON usage_events (tenant_id, idempotency_key);
