-- Epic 3.5 foundation: provider-neutral marketplace channel accounts

CREATE TABLE IF NOT EXISTS marketplace_channel_accounts (
    id uuid PRIMARY KEY,
    tenant_id bigint NOT NULL,
    provider varchar(30) NOT NULL,
    shop_id varchar(200) NOT NULL,
    channel_account_id varchar(200) NOT NULL,
    access_token_encrypted text,
    refresh_token_encrypted text,
    webhook_secret_encrypted text,
    token_expires_at timestamp,
    active boolean NOT NULL DEFAULT true,
    revoked_at timestamp,
    created_at timestamp NOT NULL DEFAULT now(),
    updated_at timestamp NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_marketplace_account_tenant_provider_shop_channel
    ON marketplace_channel_accounts (tenant_id, provider, shop_id, channel_account_id);
CREATE INDEX IF NOT EXISTS idx_marketplace_account_tenant
    ON marketplace_channel_accounts (tenant_id);
