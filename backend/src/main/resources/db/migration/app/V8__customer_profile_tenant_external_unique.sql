-- Dedupe only inside the same tenant; external IDs may legitimately repeat across tenants.
DELETE FROM customer_profiles
WHERE id NOT IN (
    SELECT MIN(id)
    FROM customer_profiles
    GROUP BY tenant_id, external_id
);

ALTER TABLE customer_profiles
    DROP CONSTRAINT IF EXISTS customer_profiles_external_id_key;

CREATE UNIQUE INDEX IF NOT EXISTS uk_customer_profile_tenant_external
    ON customer_profiles(tenant_id, external_id);
