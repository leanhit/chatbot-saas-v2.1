package com.chatbot.core.tenant.port;

import com.chatbot.core.tenant.dto.TenantMembershipStatus;
import com.chatbot.core.tenant.model.Tenant;

import java.util.List;
import java.util.Map;

public interface TenantMembershipDataPort {

    void createOwnerMembership(Long tenantId, Long userId);

    void publishOwnerActivated(
            Long tenantId, Long userId, String userEmail, String userName, String userAvatar);

    boolean isActiveMember(Long tenantId, Long userId);

    List<Long> findTenantIdsByUserId(Long userId);

    List<Tenant> findActiveTenantsByUserId(Long userId);

    Map<Long, TenantMembershipStatus> findStatusesByUserIdAndTenantIds(
            Long userId, List<Long> tenantIds);
}
