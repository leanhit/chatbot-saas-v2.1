package com.chatbot.core.user.controller;

import com.chatbot.core.user.model.SystemRole;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.user.mapper.UserMapper;
import com.chatbot.core.user.model.User;
import com.chatbot.core.user.port.TenantMembershipPort;
import com.chatbot.core.user.port.UserTenantAccessPort;
import com.chatbot.core.user.port.UserTenantPackagePort;
import com.chatbot.core.user.port.UserTenantPackagePort.PackageSummary;
import com.chatbot.core.user.service.UserService;
import com.chatbot.core.identity.security.CustomUserDetails;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class UserControllerAuthorizationTest {

    private final UserService userService = mock(UserService.class);
    private final UserMapper userMapper = mock(UserMapper.class);
    private final UserTenantPackagePort userTenantPackagePort = mock(UserTenantPackagePort.class);
    private final UserTenantAccessPort userTenantAccessPort = mock(UserTenantAccessPort.class);
    private final TenantMembershipPort tenantMembershipPort = mock(TenantMembershipPort.class);
    private final UserController controller = new UserController(
            userService, userMapper, userTenantPackagePort,
            userTenantAccessPort, tenantMembershipPort);

    @AfterEach
    void clearContext() {
        TenantContext.clear();
    }

    @Test
    void tenantOwnerCannotSearchGlobalUsers() {
        when(userTenantAccessPort.getCurrentUserEmail()).thenReturn("owner@example.com");
        when(userTenantAccessPort.isSystemAdmin("owner@example.com")).thenReturn(false);

        assertThrows(InsufficientPermissionException.class,
                () -> controller.searchUsers(null, null, 0, 20));
    }

    @Test
    void tenantOwnerCannotReadUserOutsideTenant() {
        User current = User.builder()
                .id(1L).email("owner@example.com").systemRole(SystemRole.USER).build();
        when(userTenantAccessPort.getCurrentUser()).thenReturn(current);
        when(userTenantAccessPort.isSystemAdmin("owner@example.com")).thenReturn(false);
        TenantContext.setTenantId(10L);
        when(tenantMembershipPort.isActiveMember(10L, 99L)).thenReturn(false);

        assertThrows(InsufficientPermissionException.class,
                () -> controller.getUserProfile(99L));
    }

    @Test
    void tenantOwnerCanReadActiveMemberProfile() {
        User current = User.builder()
                .id(1L).email("owner@example.com").systemRole(SystemRole.USER).build();
        when(userTenantAccessPort.getCurrentUser()).thenReturn(current);
        when(userTenantAccessPort.isSystemAdmin("owner@example.com")).thenReturn(false);
        when(userTenantAccessPort.isTenantOwner(10L, "owner@example.com")).thenReturn(true);
        when(tenantMembershipPort.isActiveMember(10L, 99L)).thenReturn(true);
        TenantContext.setTenantId(10L);

        controller.getUserProfile(99L);

        verify(userService).getProfile(99L);
    }

    @Test
    void cancellingJoinRequestUsesMembershipPort() {
        User current = User.builder().id(7L).email("member@example.com").build();

        controller.cancelJoinRequest(new CustomUserDetails(current), 42L);

        verify(tenantMembershipPort).cancelJoinRequest(42L, 7L, "member@example.com");
    }

    @Test
    void systemAdminCanSearchUsers() {
        when(userTenantAccessPort.getCurrentUserEmail()).thenReturn("admin@example.com");
        when(userTenantAccessPort.isSystemAdmin("admin@example.com")).thenReturn(true);

        controller.searchUsers(null, null, 0, 20);

        verify(userService).searchUsers(eq(null), eq(null), any());
    }

    @Test
    void currentPackageResponseKeepsPackageDetailsAndFallbackDuration() {
        User current = User.builder().id(7L).email("member@example.com").build();
        TenantContext.setTenantId(10L);
        when(userTenantPackagePort.getCurrentTenantPackage(10L)).thenReturn(new PackageSummary(
                "pro", "Pro", new BigDecimal("19.99"), 1000, 5,
                true, true, false, true, false, true, false));

        var response = controller.getCurrentPackage(new CustomUserDetails(current));

        assertEquals(200, response.getStatusCode().value());
        Map<?, ?> data = response.getBody().getData();
        Map<?, ?> packageDetails = assertInstanceOf(Map.class, data.get("currentPackage"));
        assertEquals("pro", packageDetails.get("id"));
        assertEquals("Pro", packageDetails.get("name"));
        assertEquals(new BigDecimal("19.99"), packageDetails.get("price"));
        assertEquals("Vĩnh viễn", packageDetails.get("duration"));
        assertEquals(1000, packageDetails.get("messageLimit"));
        assertEquals(5, packageDetails.get("chatbotLimit"));
        assertEquals(true, packageDetails.get("hasPrioritySupport"));
        assertEquals(true, packageDetails.get("hasAnalytics"));
        assertEquals(false, packageDetails.get("hasAdvancedAnalytics"));
        assertEquals(true, packageDetails.get("hasCustomIntegrations"));
        assertEquals(false, packageDetails.get("hasDedicatedSupport"));
        assertEquals(true, packageDetails.get("hasCustomFeatures"));
        assertEquals(false, packageDetails.get("hasSlaGuarantee"));
    }
}
