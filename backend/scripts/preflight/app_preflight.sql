-- Read-only preflight for chatbot_app_db (migrations: app/V7, app/V8, app/V9).
-- Returns: check_name | migration | severity | issue_count | note

SELECT
    'licenses_dup_active_per_user' AS check_name,
    'app/V7__license_activation_unique_constraints.sql' AS migration,
    'WARN' AS severity,
    COUNT(*)::bigint AS issue_count,
    'Duplicate active non-expired license groups per user_id; V7 DELETES rows except MIN(id) — back up first' AS note
FROM (
    SELECT user_id
    FROM licenses
    WHERE is_active = true
      AND (expires_at IS NULL OR expires_at > CURRENT_TIMESTAMP)
    GROUP BY user_id
    HAVING COUNT(*) > 1
) d

UNION ALL

SELECT
    'device_bindings_dup_user_device',
    'app/V7__license_activation_unique_constraints.sql',
    'WARN',
    COUNT(*)::bigint,
    'Duplicate (user_id, device_id) groups; V7 DELETES rows except MIN(id) — back up first'
FROM (
    SELECT user_id, device_id
    FROM device_bindings
    GROUP BY user_id, device_id
    HAVING COUNT(*) > 1
) d

UNION ALL

SELECT
    'customer_profiles_dup_tenant_external',
    'app/V8__customer_profile_tenant_external_unique.sql',
    'WARN',
    COUNT(*)::bigint,
    'Duplicate (tenant_id, external_id) groups; V8 DELETES rows except MIN(id) — back up first'
FROM (
    SELECT tenant_id, external_id
    FROM customer_profiles
    GROUP BY tenant_id, external_id
    HAVING COUNT(*) > 1
) d

UNION ALL

SELECT
    'customer_profiles_null_keys',
    'app/V8__customer_profile_tenant_external_unique.sql',
    'INFO',
    COUNT(*)::bigint,
    'Rows with NULL tenant_id or external_id (unique index treats NULLs as distinct unless NULLS NOT DISTINCT)'
FROM customer_profiles
WHERE tenant_id IS NULL OR external_id IS NULL

UNION ALL

SELECT
    'conversation_transfers_dup_pending',
    'app/V9__routing_transfer_workload_constraints.sql',
    'BLOCKER',
    COUNT(*)::bigint,
    'Duplicate PENDING (tenant_id, conversation_id) groups (no auto-dedupe in V9)'
FROM (
    SELECT tenant_id, conversation_id
    FROM conversation_transfers
    WHERE status = 'PENDING'
    GROUP BY tenant_id, conversation_id
    HAVING COUNT(*) > 1
) d

UNION ALL

SELECT
    'agent_workload_dup_tenant_agent',
    'app/V9__routing_transfer_workload_constraints.sql',
    'BLOCKER',
    COUNT(*)::bigint,
    'Duplicate (tenant_id, agent_id) groups (no auto-dedupe in V9)'
FROM (
    SELECT tenant_id, agent_id
    FROM agent_workload
    GROUP BY tenant_id, agent_id
    HAVING COUNT(*) > 1
) d;
