-- Epic 3.3: Chatbot flow builder — graph JSON typed + version draft/published

CREATE TABLE IF NOT EXISTS bot_flows (
    id uuid PRIMARY KEY,
    bot_id uuid NOT NULL,
    tenant_id bigint NOT NULL,
    name varchar(200) NOT NULL,
    status varchar(20) NOT NULL DEFAULT 'DRAFT',
    draft_graph text,
    current_version integer NOT NULL DEFAULT 0,
    published_at timestamp,
    published_by varchar(200),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_at timestamp NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_bot_flow_bot ON bot_flows (bot_id);
CREATE INDEX IF NOT EXISTS idx_bot_flow_tenant ON bot_flows (tenant_id);

CREATE TABLE IF NOT EXISTS bot_flow_versions (
    id uuid PRIMARY KEY,
    flow_id uuid NOT NULL,
    version integer NOT NULL,
    graph_json text NOT NULL,
    action varchar(20) NOT NULL,
    published_by varchar(200),
    created_at timestamp NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_bot_flow_version_flow ON bot_flow_versions (flow_id);
