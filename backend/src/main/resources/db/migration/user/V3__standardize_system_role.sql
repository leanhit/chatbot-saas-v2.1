-- Standardize SystemRole values to USER, MANAGER, ADMIN (replacing legacy SYSTEM_ADMIN).
UPDATE public.users
SET system_role = 'ADMIN'
WHERE system_role = 'SYSTEM_ADMIN';

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conname = 'chk_users_system_role'
          AND conrelid = 'public.users'::regclass
    ) THEN
        ALTER TABLE public.users
            ADD CONSTRAINT chk_users_system_role
            CHECK (system_role IN ('USER', 'MANAGER', 'ADMIN'));
    END IF;
END $$;
