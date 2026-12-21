-- Create import_export_changelog table for tracking import/export operations
CREATE TABLE IF NOT EXISTS public.import_export_changelog (
    id               uuid                        NOT NULL DEFAULT gen_random_uuid(),
    bot_id           uuid                        NOT NULL,
    operation_type   character varying(50)       NOT NULL,
    source_type      character varying(50)       NOT NULL,
    file_name        character varying(255),
    file_size        bigint,
    item_count       integer,
    strategy         character varying(100),
    status           character varying(50)       NOT NULL,
    imported_count   integer,
    updated_count    integer,
    skipped_count    integer,
    error_count      integer,
    error_message    text,
    metadata         text,
    performed_by     character varying(255),
    performed_at     timestamp with time zone   NOT NULL DEFAULT now(),
    tenant_id        bigint,
    created_at       timestamp with time zone   NOT NULL DEFAULT now(),
    updated_at       timestamp with time zone   NOT NULL DEFAULT now(),
    CONSTRAINT import_export_changelog_pkey PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_import_export_changelog_bot_id
    ON public.import_export_changelog (bot_id);
CREATE INDEX IF NOT EXISTS idx_import_export_changelog_tenant_id
    ON public.import_export_changelog (tenant_id);
CREATE INDEX IF NOT EXISTS idx_import_export_changelog_performed_at
    ON public.import_export_changelog (performed_at DESC);
