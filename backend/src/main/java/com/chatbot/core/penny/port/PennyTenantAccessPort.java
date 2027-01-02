package com.chatbot.core.penny.port;

public interface PennyTenantAccessPort {

    String getCurrentUserEmail();

    boolean isActiveMember(Long tenantId, String userEmail);

    boolean isOwnerOrEditor(Long tenantId, String userEmail);

    boolean allowAdminBreakGlass(Long tenantId, String userEmail, String action);
}
