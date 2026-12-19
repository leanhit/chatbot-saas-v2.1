-- Epic 2.2: Customer pipeline stage and optimistic concurrency control
ALTER TABLE public.customer_profiles
    ADD COLUMN IF NOT EXISTS pipeline_stage character varying(32) NOT NULL DEFAULT 'NEW';

ALTER TABLE public.customer_profiles
    ADD COLUMN IF NOT EXISTS version bigint NOT NULL DEFAULT 0;

CREATE INDEX IF NOT EXISTS idx_customer_profiles_tenant_pipeline_updated
    ON public.customer_profiles (tenant_id, pipeline_stage, updated_at);
