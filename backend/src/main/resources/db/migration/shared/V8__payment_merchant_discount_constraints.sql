-- Merchant order IDs are unique per merchant.
DELETE FROM merchant_payment_sessions
WHERE id NOT IN (
    SELECT MIN(id)
    FROM merchant_payment_sessions
    GROUP BY merchant_id, merchant_order_id
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_merchant_payment_order
    ON merchant_payment_sessions(merchant_id, merchant_order_id);
