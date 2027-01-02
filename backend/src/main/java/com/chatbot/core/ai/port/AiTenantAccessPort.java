package com.chatbot.core.ai.port;

public interface AiTenantAccessPort {

    String getCurrentUserEmail();

    boolean isActiveMember(Long tenantId, String userEmail);

    boolean isOwnerOrEditor(Long tenantId, String userEmail);
}
