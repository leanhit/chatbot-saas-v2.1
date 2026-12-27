-- Read-only preflight for chatbot_tenant_db (migrations: tenant/V5).
-- Returns: check_name | migration | severity | issue_count | note

SELECT
    'tenant_join_requests_dup_pair' AS check_name,
    'tenant/V5__membership_unique_constraints.sql' AS migration,
    'WARN' AS severity,
    COUNT(*)::bigint AS issue_count,
    'Duplicate (tenant_id, user_id) groups; V5 DELETES rows except MIN(id) — back up first' AS note
FROM (
    SELECT tenant_id, user_id
    FROM tenant_join_requests
    GROUP BY tenant_id, user_id
    HAVING COUNT(*) > 1
) d

UNION ALL

SELECT
    'tenant_invitations_dup_token',
    'tenant/V5__membership_unique_constraints.sql',
    'WARN',
    COUNT(*)::bigint,
    'Duplicate token groups; V5 DELETES rows except MIN(id) — back up first'
FROM (
    SELECT token
    FROM tenant_invitations
    GROUP BY token
    HAVING COUNT(*) > 1
) d;
