ALTER TABLE public.tenants
    ADD COLUMN IF NOT EXISTS purged_at timestamp without time zone;

CREATE INDEX IF NOT EXISTS idx_tenants_deleted_purge
    ON public.tenants (updated_at)
    WHERE status = 'DELETED' AND purged_at IS NULL;
