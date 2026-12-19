-- Epic 2.1: Customer tags (CRM-lite)
-- customer_tags: định nghĩa tag tenant-scoped
-- customer_profile_tags: quan hệ N-N customer <-> tag

CREATE TABLE IF NOT EXISTS public.customer_tags (
    id bigint NOT NULL,
    tenant_id bigint,
    tenant_key character varying(255),
    name character varying(100) NOT NULL,
    color character varying(20),
    description character varying(500),
    is_active boolean DEFAULT true NOT NULL,
    created_at timestamp without time zone DEFAULT now() NOT NULL,
    updated_at timestamp without time zone DEFAULT now() NOT NULL,
    created_by character varying(255),
    updated_by character varying(255),
    is_deleted boolean DEFAULT false NOT NULL
);

CREATE SEQUENCE IF NOT EXISTS public.customer_tags_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

ALTER SEQUENCE public.customer_tags_id_seq OWNED BY public.customer_tags.id;

ALTER TABLE ONLY public.customer_tags ALTER COLUMN id SET DEFAULT nextval('public.customer_tags_id_seq'::regclass);

ALTER TABLE ONLY public.customer_tags
    ADD CONSTRAINT customer_tags_pkey PRIMARY KEY (id);

CREATE UNIQUE INDEX IF NOT EXISTS uq_customer_tags_tenant_name
    ON public.customer_tags (tenant_id, lower(name))
    WHERE is_deleted = false;

CREATE INDEX IF NOT EXISTS idx_customer_tags_tenant ON public.customer_tags(tenant_id);

CREATE TABLE IF NOT EXISTS public.customer_profile_tags (
    customer_profile_id bigint NOT NULL,
    customer_tag_id bigint NOT NULL,
    created_at timestamp without time zone DEFAULT now() NOT NULL
);

ALTER TABLE ONLY public.customer_profile_tags
    ADD CONSTRAINT customer_profile_tags_pkey PRIMARY KEY (customer_profile_id, customer_tag_id);

CREATE INDEX IF NOT EXISTS idx_customer_profile_tags_tag ON public.customer_profile_tags(customer_tag_id);

ALTER TABLE ONLY public.customer_profile_tags
    ADD CONSTRAINT fk_customer_profile_tags_profile
    FOREIGN KEY (customer_profile_id) REFERENCES public.customer_profiles(id) ON DELETE CASCADE;

ALTER TABLE ONLY public.customer_profile_tags
    ADD CONSTRAINT fk_customer_profile_tags_tag
    FOREIGN KEY (customer_tag_id) REFERENCES public.customer_tags(id) ON DELETE CASCADE;
