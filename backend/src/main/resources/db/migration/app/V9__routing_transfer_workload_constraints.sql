-- One pending transfer per tenant/conversation.
CREATE UNIQUE INDEX IF NOT EXISTS uk_pending_conversation_transfer
    ON conversation_transfers(tenant_id, conversation_id)
    WHERE status = 'PENDING';

-- One workload row per tenant/agent.
CREATE UNIQUE INDEX IF NOT EXISTS uk_agent_workload_tenant_agent
    ON agent_workload(tenant_id, agent_id);
