-- Web Widget Connections — kênh WEB cho unified inbox
-- Entity: com.chatbot.core.webchat.model.WebWidgetConnection (extends BaseTenantEntity)

CREATE TABLE IF NOT EXISTS web_widget_connections (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_key        VARCHAR(255),
    tenant_id         BIGINT       NOT NULL,
    name              VARCHAR(200) NOT NULL,
    public_key        VARCHAR(64)  NOT NULL,
    bot_id            VARCHAR(255),
    owner_id          VARCHAR(255),
    allowed_domains   TEXT,
    welcome_message   VARCHAR(1000),
    is_active         BOOLEAN      NOT NULL DEFAULT TRUE,
    is_enabled        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at        TIMESTAMP    NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMP    NOT NULL DEFAULT NOW(),
    created_by        VARCHAR(255),
    updated_by        VARCHAR(255),
    is_deleted        BOOLEAN      NOT NULL DEFAULT FALSE,
    CONSTRAINT uk_web_widget_public_key UNIQUE (public_key)
);

CREATE INDEX IF NOT EXISTS idx_web_widget_tenant ON web_widget_connections (tenant_id);
CREATE INDEX IF NOT EXISTS idx_web_widget_public_key ON web_widget_connections (public_key);
