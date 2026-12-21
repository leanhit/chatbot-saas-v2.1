-- Customer feedback table (tenant-scoped, soft-delete qua BaseTenantEntity)

CREATE SEQUENCE IF NOT EXISTS feedback_id_seq;

CREATE TABLE IF NOT EXISTS feedback (
    id                      BIGINT PRIMARY KEY DEFAULT nextval('feedback_id_seq'),
    tenant_id               BIGINT NOT NULL,
    tenant_key              VARCHAR(64),
    customer_profile_id     BIGINT,
    conversation_id         BIGINT,
    type                    VARCHAR(50) NOT NULL,
    source                  VARCHAR(50) NOT NULL,
    rating                  INTEGER NOT NULL,
    comment                 TEXT,
    category                TEXT,
    is_anonymous            BOOLEAN,
    submitted_at            TIMESTAMP,
    read_at                 TIMESTAMP,
    reviewed_by             VARCHAR(255),
    status                  VARCHAR(50),
    admin_response          TEXT,
    response_at             TIMESTAMP,
    created_at              TIMESTAMP NOT NULL DEFAULT now(),
    updated_at              TIMESTAMP NOT NULL DEFAULT now(),
    created_by              VARCHAR(255),
    updated_by              VARCHAR(255),
    is_deleted              BOOLEAN NOT NULL DEFAULT false
);

CREATE INDEX IF NOT EXISTS idx_feedback_tenant
    ON feedback (tenant_id, is_deleted);
CREATE INDEX IF NOT EXISTS idx_feedback_customer
    ON feedback (customer_profile_id);
CREATE INDEX IF NOT EXISTS idx_feedback_status
    ON feedback (tenant_id, status) WHERE is_deleted = false;
