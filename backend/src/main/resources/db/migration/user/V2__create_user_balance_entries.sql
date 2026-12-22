CREATE TABLE public.user_balance_entries (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES public.users(id),
    payment_reference VARCHAR(64),
    operation VARCHAR(32) NOT NULL,
    amount NUMERIC(15, 2) NOT NULL CHECK (amount > 0),
    balance_after NUMERIC(15, 2) NOT NULL CHECK (balance_after >= 0),
    description VARCHAR(255),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_user_balance_entries_user_created
    ON public.user_balance_entries (user_id, created_at DESC);

CREATE UNIQUE INDEX uq_user_balance_entries_payment_operation
    ON public.user_balance_entries (payment_reference, operation)
    WHERE payment_reference IS NOT NULL;
