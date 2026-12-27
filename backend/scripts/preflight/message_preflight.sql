-- Read-only preflight for chatbot_message_db (migrations: message/V11).
-- Returns: check_name | migration | severity | issue_count | note

SELECT
    'usage_events_dup_tenant_idempotency' AS check_name,
    'message/V11__scope_usage_events_idempotency_per_tenant.sql' AS migration,
    'BLOCKER' AS severity,
    COUNT(*)::bigint AS issue_count,
    'Duplicate (tenant_id, idempotency_key) groups (no auto-dedupe in V11)' AS note
FROM (
    SELECT tenant_id, idempotency_key
    FROM usage_events
    GROUP BY tenant_id, idempotency_key
    HAVING COUNT(*) > 1
) d

UNION ALL

SELECT
    'usage_events_null_keys',
    'message/V11__scope_usage_events_idempotency_per_tenant.sql',
    'INFO',
    COUNT(*)::bigint,
    'Rows with NULL tenant_id or idempotency_key'
FROM usage_events
WHERE tenant_id IS NULL OR idempotency_key IS NULL;
