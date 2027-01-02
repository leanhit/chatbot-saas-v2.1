package com.chatbot.core.tenant.guard;

import com.chatbot.core.user.model.SystemRole;
import com.chatbot.core.tenant.port.TenantMembershipAuthorizationPort;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.user.model.User;
import com.chatbot.core.user.repository.AuthRepository;
import com.chatbot.core.user.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TenantPermissionValidatorTest {

    @Mock private UserRepository userRepository;
    @Mock private AuthRepository authRepository;
    @Mock private TenantMembershipAuthorizationPort tenantMembershipAuthorizationPort;

    @InjectMocks
    private TenantPermissionValidator validator;

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(String email) {
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(email, null, java.util.List.of()));
    }

    private User user(Long id, SystemRole role) {
        User u = new User();
        u.setId(id);
        u.setEmail("u@test.com");
        u.setSystemRole(role);
        return u;
    }

    // ---------- getCurrentUserEmail ----------

    @Test
    void getCurrentUserEmailThrowsWhenUnauthenticated() {
        SecurityContextHolder.clearContext();
        assertThrows(InsufficientPermissionException.class, validator::getCurrentUserEmail);
    }

    @Test
    void getCurrentUserEmailReturnsAuthenticatedName() {
        authenticateAs("agent@test.com");
        assertEquals("agent@test.com", validator.getCurrentUserEmail());
    }

    // ---------- getCurrentUser ----------

    @Test
    void getCurrentUserReturnsUserFromAuthRepository() {
        authenticateAs("agent@test.com");
        User u = user(1L, SystemRole.USER);
        when(authRepository.findByEmail("agent@test.com")).thenReturn(Optional.of(u));
        assertEquals(1L, validator.getCurrentUser().getId());
    }

    @Test
    void getCurrentUserThrowsWhenUserMissing() {
        authenticateAs("ghost@test.com");
        when(authRepository.findByEmail("ghost@test.com")).thenReturn(Optional.empty());
        assertThrows(com.chatbot.shared.exceptions.ResourceNotFoundException.class,
            validator::getCurrentUser);
    }

    // ---------- isAdmin ----------

    @Test
    void isAdminTrueForAdminRole() {
        when(userRepository.findByEmail("admin@test.com"))
            .thenReturn(Optional.of(user(1L, SystemRole.ADMIN)));
        assertTrue(validator.isAdmin("admin@test.com"));
    }

    @Test
    void isAdminFalseForRegularUser() {
        when(userRepository.findByEmail("u@test.com"))
            .thenReturn(Optional.of(user(1L, SystemRole.USER)));
        assertFalse(validator.isAdmin("u@test.com"));
    }

    @Test
    void isAdminFalseWhenUserNotFound() {
        when(userRepository.findByEmail("none@test.com")).thenReturn(Optional.empty());
        assertFalse(validator.isAdmin("none@test.com"));
    }

    // ---------- isOwner / isActiveMember / isOwnerOrEditor ----------

    @Test
    void isOwnerTrueForOwnerMember() {
        when(authRepository.findByEmail("o@test.com")).thenReturn(Optional.of(user(1L, null)));
        when(tenantMembershipAuthorizationPort.isOwner(1L, 1L)).thenReturn(true);
        assertTrue(validator.isOwner(1L, "o@test.com"));
    }

    @Test
    void isOwnerFalseForEditor() {
        when(authRepository.findByEmail("e@test.com")).thenReturn(Optional.of(user(2L, null)));
        when(tenantMembershipAuthorizationPort.isOwner(1L, 2L)).thenReturn(false);
        assertFalse(validator.isOwner(1L, "e@test.com"));
    }

    @Test
    void isOwnerFalseWhenUserUnknown() {
        when(authRepository.findByEmail("x@test.com")).thenReturn(Optional.empty());
        assertFalse(validator.isOwner(1L, "x@test.com"));
        verifyNoInteractions(tenantMembershipAuthorizationPort);
    }

    @Test
    void isActiveMemberTrueWhenMembershipExists() {
        when(authRepository.findByEmail("m@test.com")).thenReturn(Optional.of(user(3L, null)));
        when(tenantMembershipAuthorizationPort.isActiveMember(1L, 3L)).thenReturn(true);
        assertTrue(validator.isActiveMember(1L, "m@test.com"));
    }

    @Test
    void isOwnerOrEditorTrueForBothRoles() {
        when(authRepository.findByEmail("o@test.com")).thenReturn(Optional.of(user(1L, null)));
        when(tenantMembershipAuthorizationPort.isOwnerOrEditor(1L, 1L)).thenReturn(true);
        assertTrue(validator.isOwnerOrEditor(1L, "o@test.com"));

        when(authRepository.findByEmail("e@test.com")).thenReturn(Optional.of(user(2L, null)));
        when(tenantMembershipAuthorizationPort.isOwnerOrEditor(1L, 2L)).thenReturn(true);
        assertTrue(validator.isOwnerOrEditor(1L, "e@test.com"));
    }

    // ---------- isTenantAdmin ----------

    @Test
    void isTenantAdminTrueForOwner() {
        when(authRepository.findByEmail("o@test.com")).thenReturn(Optional.of(user(1L, null)));
        when(tenantMembershipAuthorizationPort.isOwner(1L, 1L)).thenReturn(true);
        assertTrue(validator.isTenantAdmin(1L, "o@test.com"));
    }

    @Test
    void isTenantAdminFalseForEditorAndMember() {
        when(authRepository.findByEmail("e@test.com")).thenReturn(Optional.of(user(2L, null)));
        when(tenantMembershipAuthorizationPort.isOwner(1L, 2L)).thenReturn(false);
        assertFalse(validator.isTenantAdmin(1L, "e@test.com"));

        when(authRepository.findByEmail("m@test.com")).thenReturn(Optional.of(user(3L, null)));
        when(tenantMembershipAuthorizationPort.isOwner(1L, 3L)).thenReturn(false);
        assertFalse(validator.isTenantAdmin(1L, "m@test.com"));
    }

    @Test
    void isTenantAdminFalseForUnknownUser() {
        when(authRepository.findByEmail("ghost@test.com")).thenReturn(Optional.empty());
        assertFalse(validator.isTenantAdmin(1L, "ghost@test.com"));
    }

    // ---------- canAssignRole ----------

    @Test
    void canAssignRoleDoesNotGrantSystemAdminImplicitTenantAccess() {
        when(authRepository.findByEmail("admin@test.com")).thenReturn(Optional.empty());
        assertFalse(validator.canAssignRole(1L, "admin@test.com", true));
    }

    @Test
    void canAssignRoleOwnerCannotAssignOwner() {
        when(authRepository.findByEmail("o@test.com")).thenReturn(Optional.of(user(1L, null)));
        when(tenantMembershipAuthorizationPort.canAssignRole(1L, 1L, true))
            .thenReturn(false);
        when(tenantMembershipAuthorizationPort.canAssignRole(1L, 1L, false))
            .thenReturn(true);
        assertFalse(validator.canAssignRole(1L, "o@test.com", true));
        assertTrue(validator.canAssignRole(1L, "o@test.com", false));
    }

    @Test
    void canAssignRoleEditorCannotAssign() {
        when(authRepository.findByEmail("e@test.com")).thenReturn(Optional.of(user(2L, null)));
        when(tenantMembershipAuthorizationPort.canAssignRole(1L, 2L, false))
            .thenReturn(false);
        assertFalse(validator.canAssignRole(1L, "e@test.com", false));
    }

    @Test
    void canAssignRoleFalseForUnknownUser() {
        when(authRepository.findByEmail("ghost@test.com")).thenReturn(Optional.empty());
        assertFalse(validator.canAssignRole(1L, "ghost@test.com", false));
    }
}
