-- Add tenant scope + audit columns to remaining training tables (BaseTenantEntity)
-- V6 only covered training_categories and training_materials; these 6 tables were missed.

ALTER TABLE agent_certifications
    ADD COLUMN IF NOT EXISTS tenant_id    BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS tenant_key   VARCHAR(64),
    ADD COLUMN IF NOT EXISTS created_at   TIMESTAMP NOT NULL DEFAULT now(),
    ADD COLUMN IF NOT EXISTS updated_at   TIMESTAMP NOT NULL DEFAULT now(),
    ADD COLUMN IF NOT EXISTS created_by   VARCHAR(255),
    ADD COLUMN IF NOT EXISTS updated_by   VARCHAR(255),
    ADD COLUMN IF NOT EXISTS is_deleted   BOOLEAN NOT NULL DEFAULT false;

ALTER TABLE agent_skills
    ADD COLUMN IF NOT EXISTS tenant_id    BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS tenant_key   VARCHAR(64),
    ADD COLUMN IF NOT EXISTS created_at   TIMESTAMP NOT NULL DEFAULT now(),
    ADD COLUMN IF NOT EXISTS updated_at   TIMESTAMP NOT NULL DEFAULT now(),
    ADD COLUMN IF NOT EXISTS created_by   VARCHAR(255),
    ADD COLUMN IF NOT EXISTS updated_by   VARCHAR(255),
    ADD COLUMN IF NOT EXISTS is_deleted   BOOLEAN NOT NULL DEFAULT false;

ALTER TABLE agent_training_progress
    ADD COLUMN IF NOT EXISTS tenant_id    BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS tenant_key   VARCHAR(64),
    ADD COLUMN IF NOT EXISTS created_at   TIMESTAMP NOT NULL DEFAULT now(),
    ADD COLUMN IF NOT EXISTS updated_at   TIMESTAMP NOT NULL DEFAULT now(),
    ADD COLUMN IF NOT EXISTS created_by   VARCHAR(255),
    ADD COLUMN IF NOT EXISTS updated_by   VARCHAR(255),
    ADD COLUMN IF NOT EXISTS is_deleted   BOOLEAN NOT NULL DEFAULT false;

ALTER TABLE agent_onboarding_tasks
    ADD COLUMN IF NOT EXISTS tenant_id    BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS tenant_key   VARCHAR(64),
    ADD COLUMN IF NOT EXISTS created_at   TIMESTAMP NOT NULL DEFAULT now(),
    ADD COLUMN IF NOT EXISTS updated_at   TIMESTAMP NOT NULL DEFAULT now(),
    ADD COLUMN IF NOT EXISTS created_by   VARCHAR(255),
    ADD COLUMN IF NOT EXISTS updated_by   VARCHAR(255),
    ADD COLUMN IF NOT EXISTS is_deleted   BOOLEAN NOT NULL DEFAULT false;

ALTER TABLE agent_onboarding_progress
    ADD COLUMN IF NOT EXISTS tenant_id    BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS tenant_key   VARCHAR(64),
    ADD COLUMN IF NOT EXISTS created_at   TIMESTAMP NOT NULL DEFAULT now(),
    ADD COLUMN IF NOT EXISTS updated_at   TIMESTAMP NOT NULL DEFAULT now(),
    ADD COLUMN IF NOT EXISTS created_by   VARCHAR(255),
    ADD COLUMN IF NOT EXISTS updated_by   VARCHAR(255),
    ADD COLUMN IF NOT EXISTS is_deleted   BOOLEAN NOT NULL DEFAULT false;

ALTER TABLE certification_levels
    ADD COLUMN IF NOT EXISTS tenant_id    BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS tenant_key   VARCHAR(64),
    ADD COLUMN IF NOT EXISTS created_at   TIMESTAMP NOT NULL DEFAULT now(),
    ADD COLUMN IF NOT EXISTS updated_at   TIMESTAMP NOT NULL DEFAULT now(),
    ADD COLUMN IF NOT EXISTS created_by   VARCHAR(255),
    ADD COLUMN IF NOT EXISTS updated_by   VARCHAR(255),
    ADD COLUMN IF NOT EXISTS is_deleted   BOOLEAN NOT NULL DEFAULT false;

CREATE INDEX IF NOT EXISTS idx_agent_certifications_tenant
    ON agent_certifications (tenant_id, is_deleted);
CREATE INDEX IF NOT EXISTS idx_agent_skills_tenant
    ON agent_skills (tenant_id, is_deleted);
CREATE INDEX IF NOT EXISTS idx_agent_training_progress_tenant
    ON agent_training_progress (tenant_id, is_deleted);
CREATE INDEX IF NOT EXISTS idx_agent_onboarding_tasks_tenant
    ON agent_onboarding_tasks (tenant_id, is_deleted);
CREATE INDEX IF NOT EXISTS idx_agent_onboarding_progress_tenant
    ON agent_onboarding_progress (tenant_id, is_deleted);
CREATE INDEX IF NOT EXISTS idx_certification_levels_tenant
    ON certification_levels (tenant_id, is_deleted);
