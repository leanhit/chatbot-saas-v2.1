-- runtime_configs may be global, tenant-scoped, or user-scoped.
ALTER TABLE runtime_configs
    ALTER COLUMN tenant_id DROP NOT NULL;

ALTER TABLE runtime_configs
    DROP CONSTRAINT IF EXISTS runtime_configs_config_key_key;

CREATE UNIQUE INDEX uk_runtime_config_global
    ON runtime_configs(config_key)
    WHERE config_scope = 'GLOBAL' AND is_deleted = false;

CREATE UNIQUE INDEX uk_runtime_config_application
    ON runtime_configs(config_key)
    WHERE config_scope = 'APPLICATION' AND is_deleted = false;

CREATE UNIQUE INDEX uk_runtime_config_tenant
    ON runtime_configs(config_key, tenant_id)
    WHERE config_scope = 'TENANT' AND tenant_id IS NOT NULL AND is_deleted = false;

CREATE UNIQUE INDEX uk_runtime_config_user
    ON runtime_configs(config_key, user_id)
    WHERE config_scope = 'USER' AND user_id IS NOT NULL AND is_deleted = false;
