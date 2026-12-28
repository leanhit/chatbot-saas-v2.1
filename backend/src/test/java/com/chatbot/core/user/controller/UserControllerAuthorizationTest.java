package com.chatbot.core.user.controller;

import com.chatbot.core.identity.model.SystemRole;
import com.chatbot.core.membership.model.MembershipStatus;
import com.chatbot.core.membership.repository.TenantMemberRepository;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.tenant.service.TenantPackageService;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.user.mapper.UserMapper;
import com.chatbot.core.user.model.User;
import com.chatbot.core.user.service.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class UserControllerAuthorizationTest {

    private final UserService userService = mock(UserService.class);
    private final UserMapper userMapper = mock(UserMapper.class);
    private final TenantPackageService tenantPackageService = mock(TenantPackageService.class);
    private final TenantPermissionValidator permissionValidator = mock(TenantPermissionValidator.class);
    private final TenantMemberRepository tenantMemberRepository = mock(TenantMemberRepository.class);
    private final UserController controller = new UserController(
            userService, userMapper, tenantPackageService,
            permissionValidator, tenantMemberRepository);

    @AfterEach
    void clearContext() {
        TenantContext.clear();
    }

    @Test
    void tenantOwnerCannotSearchGlobalUsers() {
        when(permissionValidator.getCurrentUserEmail()).thenReturn("owner@example.com");
        when(permissionValidator.isAdmin("owner@example.com")).thenReturn(false);

        assertThrows(InsufficientPermissionException.class,
                () -> controller.searchUsers(null, null, 0, 20));
    }

    @Test
    void tenantOwnerCannotReadUserOutsideTenant() {
        User current = User.builder()
                .id(1L).email("owner@example.com").systemRole(SystemRole.USER).build();
        when(permissionValidator.getCurrentUser()).thenReturn(current);
        when(permissionValidator.isAdmin("owner@example.com")).thenReturn(false);
        TenantContext.setTenantId(10L);
        when(tenantMemberRepository.existsByTenantIdAndUserIdAndStatus(
                10L, 99L, MembershipStatus.ACTIVE)).thenReturn(false);

        assertThrows(InsufficientPermissionException.class,
                () -> controller.getUserProfile(99L));
    }

    @Test
    void systemAdminCanSearchUsers() {
        when(permissionValidator.getCurrentUserEmail()).thenReturn("admin@example.com");
        when(permissionValidator.isAdmin("admin@example.com")).thenReturn(true);

        controller.searchUsers(null, null, 0, 20);

        verify(userService).searchUsers(eq(null), eq(null), any());
    }
}
