package com.chatbot.core.user.port;

public interface TenantMembershipPort {

    boolean isActiveMember(Long tenantId, Long userId);

    void cancelJoinRequest(Long requestId, Long userId, String userEmail);
}
