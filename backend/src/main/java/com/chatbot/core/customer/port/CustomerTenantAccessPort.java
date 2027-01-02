package com.chatbot.core.customer.port;

public interface CustomerTenantAccessPort {

    String getCurrentUserEmail();

    boolean isActiveMember(Long tenantId, String userEmail);

    boolean isOwnerOrEditor(Long tenantId, String userEmail);
}
