package com.chatbot.core.tenant.port;

public interface TenantMembershipCleanupPort {

    void cleanupTenantMembershipData(Long tenantId);
}
