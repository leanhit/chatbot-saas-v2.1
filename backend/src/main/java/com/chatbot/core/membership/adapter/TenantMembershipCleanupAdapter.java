package com.chatbot.core.membership.adapter;

import com.chatbot.core.membership.repository.TenantInvitationRepository;
import com.chatbot.core.membership.repository.TenantJoinRequestRepository;
import com.chatbot.core.membership.repository.TenantMemberRepository;
import com.chatbot.core.tenant.port.TenantMembershipCleanupPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class TenantMembershipCleanupAdapter implements TenantMembershipCleanupPort {

    private final TenantMemberRepository tenantMemberRepository;
    private final TenantInvitationRepository tenantInvitationRepository;
    private final TenantJoinRequestRepository tenantJoinRequestRepository;

    @Override
    public void cleanupTenantMembershipData(Long tenantId) {
        log.info("[TenantMembershipCleanup] Deleting members for tenant: {}", tenantId);
        tenantMemberRepository.deleteByTenantId(tenantId);
        log.info("[TenantMembershipCleanup] Deleting invitations for tenant: {}", tenantId);
        tenantInvitationRepository.deleteByTenantId(tenantId);
        log.info("[TenantMembershipCleanup] Deleting join requests for tenant: {}", tenantId);
        tenantJoinRequestRepository.deleteByTenantId(tenantId);
    }
}
