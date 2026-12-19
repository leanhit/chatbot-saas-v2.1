-- Epic 3.5 foundation for Instagram/Zalo until provider credentials are supplied

CREATE TABLE IF NOT EXISTS social_channel_accounts (
    id uuid PRIMARY KEY,
    tenant_id bigint NOT NULL,
    channel varchar(20) NOT NULL,
    external_account_id varchar(200) NOT NULL,
    bot_id uuid,
    access_token_encrypted text,
    refresh_token_encrypted text,
    webhook_secret_encrypted text,
    token_expires_at timestamp,
    active boolean NOT NULL DEFAULT true,
    revoked_at timestamp,
    created_at timestamp NOT NULL DEFAULT now(),
    updated_at timestamp NOT NULL DEFAULT now(),
    CONSTRAINT ck_social_channel_type CHECK (channel IN ('INSTAGRAM', 'ZALO'))
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_social_channel_tenant_channel_account
    ON social_channel_accounts (tenant_id, channel, external_account_id);
CREATE INDEX IF NOT EXISTS idx_social_channel_tenant
    ON social_channel_accounts (tenant_id);
