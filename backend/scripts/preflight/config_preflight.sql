-- Read-only preflight for chatbot_config_db (migrations: config/V2).
-- Returns: check_name | migration | severity | issue_count | note

SELECT
    'runtime_configs_dup_global' AS check_name,
    'config/V2__runtime_config_scope_constraints.sql' AS migration,
    'BLOCKER' AS severity,
    COUNT(*)::bigint AS issue_count,
    'Duplicate active GLOBAL config_key groups (no auto-dedupe in V2)' AS note
FROM (
    SELECT config_key
    FROM runtime_configs
    WHERE config_scope = 'GLOBAL' AND is_deleted = false
    GROUP BY config_key
    HAVING COUNT(*) > 1
) d

UNION ALL

SELECT
    'runtime_configs_dup_application',
    'config/V2__runtime_config_scope_constraints.sql',
    'BLOCKER',
    COUNT(*)::bigint,
    'Duplicate active APPLICATION config_key groups (no auto-dedupe in V2)'
FROM (
    SELECT config_key
    FROM runtime_configs
    WHERE config_scope = 'APPLICATION' AND is_deleted = false
    GROUP BY config_key
    HAVING COUNT(*) > 1
) d

UNION ALL

SELECT
    'runtime_configs_dup_tenant',
    'config/V2__runtime_config_scope_constraints.sql',
    'BLOCKER',
    COUNT(*)::bigint,
    'Duplicate active TENANT (config_key, tenant_id) groups (no auto-dedupe in V2)'
FROM (
    SELECT config_key, tenant_id
    FROM runtime_configs
    WHERE config_scope = 'TENANT' AND tenant_id IS NOT NULL AND is_deleted = false
    GROUP BY config_key, tenant_id
    HAVING COUNT(*) > 1
) d

UNION ALL

SELECT
    'runtime_configs_dup_user',
    'config/V2__runtime_config_scope_constraints.sql',
    'BLOCKER',
    COUNT(*)::bigint,
    'Duplicate active USER (config_key, user_id) groups (no auto-dedupe in V2)'
FROM (
    SELECT config_key, user_id
    FROM runtime_configs
    WHERE config_scope = 'USER' AND user_id IS NOT NULL AND is_deleted = false
    GROUP BY config_key, user_id
    HAVING COUNT(*) > 1
) d

UNION ALL

SELECT
    'runtime_configs_tenant_scope_null_id',
    'config/V2__runtime_config_scope_constraints.sql',
    'WARN',
    COUNT(*)::bigint,
    'Active TENANT rows with tenant_id IS NULL (excluded from partial unique index)'
FROM runtime_configs
WHERE config_scope = 'TENANT' AND tenant_id IS NULL AND is_deleted = false

UNION ALL

SELECT
    'runtime_configs_user_scope_null_id',
    'config/V2__runtime_config_scope_constraints.sql',
    'WARN',
    COUNT(*)::bigint,
    'Active USER rows with user_id IS NULL (excluded from partial unique index)'
FROM runtime_configs
WHERE config_scope = 'USER' AND user_id IS NULL AND is_deleted = false;
