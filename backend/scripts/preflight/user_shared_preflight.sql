-- Read-only preflight for chatbot_user_db (migrations: user/V3, shared/V5, shared/V8).
-- Returns: check_name | migration | severity | issue_count | note
-- Severity:
--   BLOCKER : migration will fail if issue_count > 0
--   WARN    : migration will DELETE or rewrite existing rows / requires manual review
--   INFO    : informational count for rollout awareness

SELECT
    'users_legacy_system_admin' AS check_name,
    'user/V3__standardize_system_role.sql' AS migration,
    'INFO' AS severity,
    COUNT(*)::bigint AS issue_count,
    'Rows with system_role = SYSTEM_ADMIN will be migrated to ADMIN' AS note
FROM public.users
WHERE system_role = 'SYSTEM_ADMIN'

UNION ALL

SELECT
    'users_unexpected_system_role',
    'user/V3__standardize_system_role.sql',
    'BLOCKER',
    COUNT(*)::bigint,
    'Unexpected system_role values violate chk_users_system_role CHECK constraint'
FROM public.users
WHERE system_role IS NOT NULL
  AND system_role NOT IN ('USER', 'MANAGER', 'ADMIN', 'SYSTEM_ADMIN')

UNION ALL

SELECT
    'users_null_system_role',
    'user/V3__standardize_system_role.sql',
    'WARN',
    COUNT(*)::bigint,
    'NULL system_role passes SQL CHECK; review and backfill to USER if unintended'
FROM public.users
WHERE system_role IS NULL

UNION ALL

SELECT
    'simple_payments_dup_bank_tx_id',
    'shared/V5__simple_payment_bank_transaction_unique.sql',
    'BLOCKER',
    COUNT(*)::bigint,
    'Duplicate non-null bank_transaction_id groups (no auto-dedupe in V5)'
FROM (
    SELECT bank_transaction_id
    FROM simple_payments
    WHERE bank_transaction_id IS NOT NULL
    GROUP BY bank_transaction_id
    HAVING COUNT(*) > 1
) d

UNION ALL

SELECT
    'merchant_payment_sessions_dup_order',
    'shared/V8__payment_merchant_discount_constraints.sql',
    'WARN',
    COUNT(*)::bigint,
    'Duplicate (merchant_id, merchant_order_id) groups; V8 DELETES rows except MIN(id) — back up first'
FROM (
    SELECT merchant_id, merchant_order_id
    FROM merchant_payment_sessions
    GROUP BY merchant_id, merchant_order_id
    HAVING COUNT(*) > 1
) d;
