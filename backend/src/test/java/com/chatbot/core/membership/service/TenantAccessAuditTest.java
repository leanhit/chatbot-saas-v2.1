package com.chatbot.core.membership.service;

import com.chatbot.core.membership.mapper.MembershipMapper;
import com.chatbot.core.membership.repository.TenantInvitationRepository;
import com.chatbot.core.membership.repository.TenantJoinRequestRepository;
import com.chatbot.core.membership.repository.TenantMemberRepository;
import com.chatbot.core.tenant.repository.TenantRepository;
import com.chatbot.core.tenant.security.TenantAccessGuard;
import com.chatbot.core.tenant.service.TenantAuditLogService;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import com.chatbot.core.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TenantAccessAuditTest {

    @Test
    void systemAdminListingInvitationsUsesAuditedTenantAccessGuard() {
        long tenantId = 12L;
        String adminEmail = "admin@platform.test";
        TenantInvitationRepository invitations = mock(TenantInvitationRepository.class);
        TenantPermissionValidator permissionValidator = mock(TenantPermissionValidator.class);
        TenantAccessGuard accessGuard = mock(TenantAccessGuard.class);
        when(permissionValidator.getCurrentUserEmail()).thenReturn(adminEmail);
        when(accessGuard.allowOwnerOrAdminBreakGlass(
                tenantId, adminEmail, "TENANT_INVITATION_LIST")).thenReturn(true);
        when(invitations.findByTenantId(tenantId)).thenReturn(List.of());

        TenantInvitationService service = new TenantInvitationService(
                invitations,
                mock(TenantRepository.class),
                mock(TenantMemberRepository.class),
                mock(UserRepository.class),
                mock(TenantNotificationService.class),
                mock(TenantAuditLogService.class),
                permissionValidator,
                accessGuard,
                mock(ApplicationEventPublisher.class),
                mock(MembershipMapper.class));

        assertTrue(service.listInvitations(tenantId).isEmpty());
        verify(accessGuard).allowOwnerOrAdminBreakGlass(
                tenantId, adminEmail, "TENANT_INVITATION_LIST");
    }

    @Test
    void systemAdminListingJoinRequestsUsesAuditedTenantAccessGuard() {
        long tenantId = 34L;
        String adminEmail = "admin@platform.test";
        TenantJoinRequestRepository joinRequests = mock(TenantJoinRequestRepository.class);
        TenantPermissionValidator permissionValidator = mock(TenantPermissionValidator.class);
        TenantAccessGuard accessGuard = mock(TenantAccessGuard.class);
        when(permissionValidator.getCurrentUserEmail()).thenReturn(adminEmail);
        when(accessGuard.allowOwnerOrAdminBreakGlass(
                tenantId, adminEmail, "TENANT_JOIN_REQUEST_LIST")).thenReturn(true);
        when(joinRequests.findByTenant_IdOrderByCreatedAtDesc(tenantId)).thenReturn(List.of());

        TenantJoinRequestService service = new TenantJoinRequestService(
                mock(TenantMemberRepository.class),
                joinRequests,
                mock(TenantRepository.class),
                mock(TenantNotificationService.class),
                mock(TenantAuditLogService.class),
                mock(UserRepository.class),
                permissionValidator,
                accessGuard,
                mock(ApplicationEventPublisher.class),
                mock(MembershipMapper.class));

        assertTrue(service.getPendingRequests(tenantId).isEmpty());
        verify(accessGuard).allowOwnerOrAdminBreakGlass(
                tenantId, adminEmail, "TENANT_JOIN_REQUEST_LIST");
    }
}
