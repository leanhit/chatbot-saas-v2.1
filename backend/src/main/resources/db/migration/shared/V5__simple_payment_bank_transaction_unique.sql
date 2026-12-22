CREATE UNIQUE INDEX IF NOT EXISTS uq_simple_payments_bank_transaction_id
    ON simple_payments (bank_transaction_id)
    WHERE bank_transaction_id IS NOT NULL;
