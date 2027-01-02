package com.chatbot.core.customer.port;

public interface CustomerAuditPort {

    void logActionAsync(Long tenantId, String userEmail, String action, String details);
}
