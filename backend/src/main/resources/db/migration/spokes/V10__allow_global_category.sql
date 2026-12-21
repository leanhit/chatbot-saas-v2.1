-- Allow global (cross-tenant) file categories such as "avatar" and "tenant-logo"
-- used by the MinIO storage adapter. tenant_id = NULL marks a global category.
ALTER TABLE public.category ALTER COLUMN tenant_id DROP NOT NULL;
