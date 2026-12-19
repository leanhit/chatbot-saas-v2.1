-- Rename tenants audit columns to match BaseEntity convention (created_at/updated_at)
ALTER TABLE public.tenants RENAME COLUMN createdat TO created_at;
ALTER TABLE public.tenants RENAME COLUMN updatedat TO updated_at;
