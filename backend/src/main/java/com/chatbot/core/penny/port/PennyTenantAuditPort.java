package com.chatbot.core.penny.port;

public interface PennyTenantAuditPort {

    void logActionAsync(Long tenantId, String userEmail, String action, String details);
}
