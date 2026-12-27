-- Read-only preflight for chatbot_app_db (migrations: app/V7, app/V8, app/V9).
-- Returns: check_name | migration | severity | issue_count | note

SELECT
    'licenses_dup_active_per_user' AS check_name,
    'app/V7__license_activation_unique_constraints.sql' AS migration,
    'WARN' AS severity,
    COUNT(*)::bigint AS issue_count,
    'Duplicate active (is_active = true) license groups per user_id; V7 DELETES rows except MIN(id) — back up first' AS note
FROM (
    SELECT user_id
    FROM licenses
    WHERE is_active = true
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
WHERE tenant_id IS NULL OR external_id IS NULL;

-- app/V9 creates conversation_transfers and agent_workload IF NOT EXISTS in chatbot_app_db.
-- Only scan for duplicates when the tables already exist in chatbot_app_db.
SELECT (to_regclass('public.conversation_transfers') IS NOT NULL) AS has_transfers \gset
\if :has_transfers
SELECT
    'conversation_transfers_dup_pending' AS check_name,
    'app/V9__routing_transfer_workload_constraints.sql' AS migration,
    'BLOCKER' AS severity,
    COUNT(*)::bigint AS issue_count,
    'Duplicate PENDING (tenant_id, conversation_id) groups (no auto-dedupe in V9)' AS note
FROM (
    SELECT tenant_id, conversation_id
    FROM conversation_transfers
    WHERE status = 'PENDING'
    GROUP BY tenant_id, conversation_id
    HAVING COUNT(*) > 1
) d;
\else
SELECT
    'conversation_transfers_table_pending' AS check_name,
    'app/V9__routing_transfer_workload_constraints.sql' AS migration,
    'INFO' AS severity,
    0::bigint AS issue_count,
    'Table does not exist yet in chatbot_app_db; app/V9 will create it before indexing' AS note;
\endif

SELECT (to_regclass('public.agent_workload') IS NOT NULL) AS has_workload \gset
\if :has_workload
SELECT
    'agent_workload_dup_tenant_agent' AS check_name,
    'app/V9__routing_transfer_workload_constraints.sql' AS migration,
    'BLOCKER' AS severity,
    COUNT(*)::bigint AS issue_count,
    'Duplicate (tenant_id, agent_id) groups (no auto-dedupe in V9)' AS note
FROM (
    SELECT tenant_id, agent_id
    FROM agent_workload
    GROUP BY tenant_id, agent_id
    HAVING COUNT(*) > 1
) d;
\else
SELECT
    'agent_workload_table_pending' AS check_name,
    'app/V9__routing_transfer_workload_constraints.sql' AS migration,
    'INFO' AS severity,
    0::bigint AS issue_count,
    'Table does not exist yet in chatbot_app_db; app/V9 will create it before indexing' AS note;
\endif
