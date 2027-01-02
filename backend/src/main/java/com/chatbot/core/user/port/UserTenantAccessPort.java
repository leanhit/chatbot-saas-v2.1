package com.chatbot.core.user.port;

import com.chatbot.core.user.model.User;

public interface UserTenantAccessPort {

    String getCurrentUserEmail();

    User getCurrentUser();

    boolean isSystemAdmin(String userEmail);

    boolean isTenantAdmin(Long tenantId, String userEmail);

    boolean isTenantOwner(Long tenantId, String userEmail);
}
