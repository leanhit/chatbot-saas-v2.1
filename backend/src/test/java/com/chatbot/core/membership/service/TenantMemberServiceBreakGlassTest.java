package com.chatbot.core.membership.service;

import com.chatbot.core.membership.mapper.MembershipMapper;
import com.chatbot.core.membership.model.MembershipStatus;
import com.chatbot.core.membership.model.TenantMember;
import com.chatbot.core.membership.model.TenantRole;
import com.chatbot.core.membership.repository.TenantMemberRepository;
import com.chatbot.core.tenant.repository.TenantRepository;
import com.chatbot.core.tenant.guard.TenantAccessGuard;
import com.chatbot.core.tenant.service.TenantAuditLogService;
import com.chatbot.core.tenant.guard.TenantPermissionValidator;
import com.chatbot.core.user.model.User;
import com.chatbot.core.user.repository.AuthRepository;
import com.chatbot.core.user.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TenantMemberServiceBreakGlassTest {

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void updateRoleRoutesAdminBypassThroughTenantAccessGuard() {
        String adminEmail = "admin@platform.test";
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(adminEmail, null, List.of()));

        TenantMemberRepository memberRepo = mock(TenantMemberRepository.class);
        TenantAuditLogService auditLogService = mock(TenantAuditLogService.class);
        TenantPermissionValidator permissionValidator = mock(TenantPermissionValidator.class);
        TenantAccessGuard tenantAccessGuard = mock(TenantAccessGuard.class);
        AuthRepository authRepository = mock(AuthRepository.class);

        User adminUser = User.builder().id(10L).email(adminEmail).build();
        TenantMember actorMembership = new TenantMember();
        actorMembership.setUserId(10L);
        actorMembership.setRole(TenantRole.MEMBER);
        actorMembership.setStatus(MembershipStatus.ACTIVE);

        TenantMember targetMembership = new TenantMember();
        targetMembership.setUserId(20L);
        targetMembership.setRole(TenantRole.MEMBER);
        targetMembership.setStatus(MembershipStatus.ACTIVE);

        when(authRepository.findByEmail(adminEmail)).thenReturn(Optional.of(adminUser));
        when(memberRepo.findByTenantIdAndUserIdAndStatus(99L, 10L, MembershipStatus.ACTIVE))
                .thenReturn(Optional.of(actorMembership));
        when(tenantAccessGuard.allowAdminBreakGlass(99L, adminEmail, "TENANT_MEMBER_MANAGE"))
                .thenReturn(true);
        when(permissionValidator.canAssignRole(99L, adminEmail, false))
                .thenReturn(false);
        when(tenantAccessGuard.allowAdminBreakGlass(
                99L, adminEmail, "TENANT_MEMBER_ROLE_ASSIGN")).thenReturn(true);
        when(memberRepo.findByTenantIdAndUserIdWithLock(99L, 20L))
                .thenReturn(Optional.of(targetMembership));

        TenantMemberService service = new TenantMemberService(
                memberRepo,
                mock(TenantRepository.class),
                auditLogService,
                permissionValidator,
                tenantAccessGuard,
                mock(UserRepository.class),
                authRepository,
                mock(ApplicationEventPublisher.class),
                mock(MembershipMapper.class));

        service.updateRole(99L, 20L, TenantRole.EDITOR);

        verify(tenantAccessGuard).allowAdminBreakGlass(99L, adminEmail, "TENANT_MEMBER_MANAGE");
        verify(tenantAccessGuard).allowAdminBreakGlass(99L, adminEmail, "TENANT_MEMBER_ROLE_ASSIGN");
        verify(auditLogService).logAction(99L, adminEmail, "UPDATE_MEMBER_ROLE",
                "Changed userId=20 role to EDITOR");
    }

    @Test
    void activeMembershipQueryUsesMembershipStatus() {
        TenantMemberRepository memberRepo = mock(TenantMemberRepository.class);
        TenantMemberService service = new TenantMemberService(
                memberRepo,
                mock(TenantRepository.class),
                mock(TenantAuditLogService.class),
                mock(TenantPermissionValidator.class),
                mock(TenantAccessGuard.class),
                mock(UserRepository.class),
                mock(AuthRepository.class),
                mock(ApplicationEventPublisher.class),
                mock(MembershipMapper.class));
        when(memberRepo.existsByTenantIdAndUserIdAndStatus(10L, 20L, MembershipStatus.ACTIVE))
                .thenReturn(true);

        assertTrue(service.isActiveMember(10L, 20L));

        verify(memberRepo).existsByTenantIdAndUserIdAndStatus(10L, 20L, MembershipStatus.ACTIVE);
    }
}
