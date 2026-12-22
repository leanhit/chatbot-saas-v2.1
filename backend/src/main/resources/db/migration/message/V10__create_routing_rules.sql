-- Routing rules table (attribute-based routing, Phase 1.3)
-- Tenant-scoped, soft-delete qua BaseTenantEntity (is_deleted).

CREATE SEQUENCE IF NOT EXISTS routing_rules_id_seq;

CREATE TABLE IF NOT EXISTS routing_rules (
    id              BIGINT PRIMARY KEY DEFAULT nextval('routing_rules_id_seq'),
    tenant_id       BIGINT NOT NULL,
    tenant_key      VARCHAR(64),
    name            VARCHAR(255) NOT NULL,
    description     TEXT,
    priority        INTEGER NOT NULL DEFAULT 0,
    conditions      JSONB,
    action          JSONB,
    active          BOOLEAN NOT NULL DEFAULT true,
    rule_type       VARCHAR(50) NOT NULL,
    created_at      TIMESTAMP NOT NULL DEFAULT now(),
    updated_at      TIMESTAMP NOT NULL DEFAULT now(),
    created_by      VARCHAR(255),
    updated_by      VARCHAR(255),
    is_deleted      BOOLEAN NOT NULL DEFAULT false
);

CREATE INDEX IF NOT EXISTS idx_routing_rule_tenant
    ON routing_rules (tenant_id);
CREATE INDEX IF NOT EXISTS idx_routing_rule_priority
    ON routing_rules (priority);
CREATE INDEX IF NOT EXISTS idx_routing_rule_active
    ON routing_rules (active);
