-- Add tenant scope + audit columns to training tables (BaseTenantEntity)

ALTER TABLE training_categories
    ADD COLUMN IF NOT EXISTS tenant_id    BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS tenant_key   VARCHAR(64),
    ADD COLUMN IF NOT EXISTS created_at   TIMESTAMP NOT NULL DEFAULT now(),
    ADD COLUMN IF NOT EXISTS updated_at   TIMESTAMP NOT NULL DEFAULT now(),
    ADD COLUMN IF NOT EXISTS created_by   VARCHAR(255),
    ADD COLUMN IF NOT EXISTS updated_by   VARCHAR(255),
    ADD COLUMN IF NOT EXISTS is_deleted   BOOLEAN NOT NULL DEFAULT false;

ALTER TABLE training_materials
    ADD COLUMN IF NOT EXISTS tenant_id    BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS tenant_key   VARCHAR(64),
    ADD COLUMN IF NOT EXISTS created_at   TIMESTAMP NOT NULL DEFAULT now(),
    ADD COLUMN IF NOT EXISTS updated_at   TIMESTAMP NOT NULL DEFAULT now(),
    ADD COLUMN IF NOT EXISTS created_by   VARCHAR(255),
    ADD COLUMN IF NOT EXISTS updated_by   VARCHAR(255),
    ADD COLUMN IF NOT EXISTS is_deleted   BOOLEAN NOT NULL DEFAULT false;

CREATE INDEX IF NOT EXISTS idx_training_categories_tenant
    ON training_categories (tenant_id, is_deleted);
CREATE INDEX IF NOT EXISTS idx_training_materials_tenant
    ON training_materials (tenant_id, is_deleted);
