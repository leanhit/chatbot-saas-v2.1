-- Consolidate tenant professional profile data from legacy rows.
CREATE TABLE public.tenant_professional_profiles (
    tenant_id bigint NOT NULL PRIMARY KEY,
    job_title character varying(255),
    department character varying(255),
    company character varying(200),
    linkedin_url character varying(255),
    website character varying(255),
    location character varying(255),
    skills text,
    experience text,
    education text,
    certifications text,
    languages character varying(255),
    availability character varying(255),
    hourly_rate character varying(100),
    portfolio_url character varying(255),
    created_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT fk_tenant_professional_profiles_tenant
        FOREIGN KEY (tenant_id) REFERENCES public.tenants(id) ON DELETE CASCADE
);

INSERT INTO public.tenant_professional_profiles (
    tenant_id,
    job_title,
    department,
    company,
    linkedin_url,
    website,
    location,
    skills,
    experience,
    education,
    certifications,
    languages,
    availability,
    hourly_rate,
    portfolio_url,
    created_at,
    updated_at
)
SELECT
    tenant_id,
    (array_agg(job_title ORDER BY updated_at DESC, id DESC) FILTER (WHERE job_title IS NOT NULL))[1],
    (array_agg(department ORDER BY updated_at DESC, id DESC) FILTER (WHERE department IS NOT NULL))[1],
    (array_agg(company ORDER BY updated_at DESC, id DESC) FILTER (WHERE company IS NOT NULL))[1],
    (array_agg(linkedin_url ORDER BY updated_at DESC, id DESC) FILTER (WHERE linkedin_url IS NOT NULL))[1],
    (array_agg(website ORDER BY updated_at DESC, id DESC) FILTER (WHERE website IS NOT NULL))[1],
    (array_agg(location ORDER BY updated_at DESC, id DESC) FILTER (WHERE location IS NOT NULL))[1],
    (array_agg(skills ORDER BY updated_at DESC, id DESC) FILTER (WHERE skills IS NOT NULL))[1],
    (array_agg(experience ORDER BY updated_at DESC, id DESC) FILTER (WHERE experience IS NOT NULL))[1],
    (array_agg(education ORDER BY updated_at DESC, id DESC) FILTER (WHERE education IS NOT NULL))[1],
    (array_agg(certifications ORDER BY updated_at DESC, id DESC) FILTER (WHERE certifications IS NOT NULL))[1],
    (array_agg(languages ORDER BY updated_at DESC, id DESC) FILTER (WHERE languages IS NOT NULL))[1],
    (array_agg(availability ORDER BY updated_at DESC, id DESC) FILTER (WHERE availability IS NOT NULL))[1],
    (array_agg(hourly_rate ORDER BY updated_at DESC, id DESC) FILTER (WHERE hourly_rate IS NOT NULL))[1],
    (array_agg(portfolio_url ORDER BY updated_at DESC, id DESC) FILTER (WHERE portfolio_url IS NOT NULL))[1],
    MIN(created_at),
    MAX(updated_at)
FROM public.tenant_professionals
GROUP BY tenant_id
HAVING COUNT(job_title)
    + COUNT(department)
    + COUNT(company)
    + COUNT(linkedin_url)
    + COUNT(website)
    + COUNT(location)
    + COUNT(skills)
    + COUNT(experience)
    + COUNT(education)
    + COUNT(certifications)
    + COUNT(languages)
    + COUNT(availability)
    + COUNT(hourly_rate)
    + COUNT(portfolio_url) > 0
ON CONFLICT (tenant_id) DO NOTHING;
