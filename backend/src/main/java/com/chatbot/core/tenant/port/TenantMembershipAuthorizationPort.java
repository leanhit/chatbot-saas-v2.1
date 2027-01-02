package com.chatbot.core.tenant.port;

public interface TenantMembershipAuthorizationPort {

    boolean isActiveMember(Long tenantId, Long userId);

    boolean isOwner(Long tenantId, Long userId);

    boolean isOwnerOrEditor(Long tenantId, Long userId);

    boolean canAssignRole(Long tenantId, Long userId, boolean targetIsOwner);
}
