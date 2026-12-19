-- Epic 2.3: Follow-up tasks (CRM-lite)
-- Tenant-scoped, soft-delete qua BaseTenantEntity (is_deleted).

CREATE SEQUENCE IF NOT EXISTS follow_ups_id_seq;

CREATE TABLE IF NOT EXISTS follow_ups (
    id                      BIGINT PRIMARY KEY DEFAULT nextval('follow_ups_id_seq'),
    tenant_id               BIGINT NOT NULL,
    tenant_key              VARCHAR(64),
    customer_profile_id     BIGINT NOT NULL,
    title                   VARCHAR(300) NOT NULL,
    note                    VARCHAR(2000),
    due_at                  TIMESTAMP NOT NULL,
    status                  VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    assigned_agent_id       BIGINT,
    completed_at            TIMESTAMP,
    completed_by            VARCHAR(255),
    reminder_sent_at        TIMESTAMP,
    created_at              TIMESTAMP NOT NULL DEFAULT now(),
    updated_at              TIMESTAMP NOT NULL DEFAULT now(),
    created_by              VARCHAR(255),
    updated_by              VARCHAR(255),
    is_deleted              BOOLEAN NOT NULL DEFAULT false,
    CONSTRAINT fk_follow_up_customer FOREIGN KEY (customer_profile_id)
        REFERENCES customer_profiles(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_follow_up_tenant_status_due
    ON follow_ups (tenant_id, status, due_at);
CREATE INDEX IF NOT EXISTS idx_follow_up_customer
    ON follow_ups (customer_profile_id);
CREATE INDEX IF NOT EXISTS idx_follow_up_reminder
    ON follow_ups (status, due_at) WHERE reminder_sent_at IS NULL;
