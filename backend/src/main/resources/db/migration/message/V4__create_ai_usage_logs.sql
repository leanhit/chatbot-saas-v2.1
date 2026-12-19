-- Epic 3.1: AI usage log — tenant/bot/request type/token/cost cho mỗi LLM call

CREATE TABLE IF NOT EXISTS ai_usage_logs (
    id uuid PRIMARY KEY,
    tenant_id bigint NOT NULL,
    bot_id varchar(64),
    request_type varchar(50) NOT NULL,
    model varchar(100),
    prompt_tokens integer,
    completion_tokens integer,
    total_tokens integer,
    cost_usd numeric(12,6),
    status varchar(20) DEFAULT 'SUCCESS',
    error_message varchar(500),
    created_at timestamp NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_ai_usage_tenant ON ai_usage_logs (tenant_id);
CREATE INDEX IF NOT EXISTS idx_ai_usage_bot ON ai_usage_logs (bot_id);
CREATE INDEX IF NOT EXISTS idx_ai_usage_created ON ai_usage_logs (created_at);
