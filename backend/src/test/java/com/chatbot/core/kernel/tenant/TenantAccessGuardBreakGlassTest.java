package com.chatbot.core.kernel.tenant;

import com.chatbot.core.kernel.tenant.TenantAccessGuard;

import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.tenant.service.TenantAuditLogService;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class TenantAccessGuardBreakGlassTest {

    @Test
    void allowAdminBreakGlassLogsAuditForAdminWithValidTenant() {
        TenantPermissionValidator validator = mock(TenantPermissionValidator.class);
        TenantAuditLogService auditLogService = mock(TenantAuditLogService.class);
        TenantAccessGuard guard = new TenantAccessGuard(validator, auditLogService);

        when(validator.isAdmin("admin@platform.test")).thenReturn(true);

        boolean allowed = guard.allowAdminBreakGlass(42L, "admin@platform.test", "PENNY_BOT_CREATE");

        assertTrue(allowed);
        verify(auditLogService).logAction(
                42L,
                "admin@platform.test",
                "ADMIN_BREAK_GLASS_TENANT_ACCESS",
                "PENNY_BOT_CREATE");
    }

    @Test
    void allowOwnerOrAdminBreakGlassAuditsAdminAccess() {
        TenantPermissionValidator validator = mock(TenantPermissionValidator.class);
        TenantAuditLogService auditLogService = mock(TenantAuditLogService.class);
        TenantAccessGuard guard = new TenantAccessGuard(validator, auditLogService);
        when(validator.isOwner(42L, "admin@platform.test")).thenReturn(false);
        when(validator.isAdmin("admin@platform.test")).thenReturn(true);

        assertTrue(guard.allowOwnerOrAdminBreakGlass(
                42L, "admin@platform.test", "TENANT_DELETE"));

        verify(auditLogService).logAction(
                42L,
                "admin@platform.test",
                "ADMIN_BREAK_GLASS_TENANT_ACCESS",
                "TENANT_DELETE");
    }

    @Test
    void allowOwnerOrAdminBreakGlassDoesNotAuditTenantOwner() {
        TenantPermissionValidator validator = mock(TenantPermissionValidator.class);
        TenantAuditLogService auditLogService = mock(TenantAuditLogService.class);
        TenantAccessGuard guard = new TenantAccessGuard(validator, auditLogService);
        when(validator.isOwner(42L, "owner@tenant.test")).thenReturn(true);

        assertTrue(guard.allowOwnerOrAdminBreakGlass(
                42L, "owner@tenant.test", "TENANT_DELETE"));

        verifyNoInteractions(auditLogService);
    }

    @Test
    void allowOwnerOrAdminBreakGlassRejectsMissingTenantWithoutLookup() {
        TenantPermissionValidator validator = mock(TenantPermissionValidator.class);
        TenantAuditLogService auditLogService = mock(TenantAuditLogService.class);
        TenantAccessGuard guard = new TenantAccessGuard(validator, auditLogService);

        assertFalse(guard.allowOwnerOrAdminBreakGlass(
                null, "admin@platform.test", "TENANT_DELETE"));

        verifyNoInteractions(validator, auditLogService);
    }

    @Test
    void allowAdminBreakGlassReturnsFalseWithoutAuditForNonAdmin() {
        TenantPermissionValidator validator = mock(TenantPermissionValidator.class);
        TenantAuditLogService auditLogService = mock(TenantAuditLogService.class);
        TenantAccessGuard guard = new TenantAccessGuard(validator, auditLogService);

        when(validator.isAdmin("manager@platform.test")).thenReturn(false);

        assertFalse(guard.allowAdminBreakGlass(42L, "manager@platform.test", "FACEBOOK_CONNECTION_VIEW"));
        verifyNoInteractions(auditLogService);
    }

    @Test
    void allowAdminBreakGlassRejectsNullTenantOrBlankEmailWithoutAudit() {
        TenantPermissionValidator validator = mock(TenantPermissionValidator.class);
        TenantAuditLogService auditLogService = mock(TenantAuditLogService.class);
        TenantAccessGuard guard = new TenantAccessGuard(validator, auditLogService);

        assertFalse(guard.allowAdminBreakGlass(null, "admin@platform.test", "FACEBOOK_CONNECTION_DELETE"));
        assertFalse(guard.allowAdminBreakGlass(42L, "  ", "FACEBOOK_CONNECTION_DELETE"));
        assertFalse(guard.allowAdminBreakGlass(42L, null, "FACEBOOK_CONNECTION_DELETE"));
        verifyNoInteractions(validator, auditLogService);
    }

    @Test
    void requireOwnerRejectsNullTenantEvenForAdminWithoutAudit() {
        TenantPermissionValidator validator = mock(TenantPermissionValidator.class);
        TenantAuditLogService auditLogService = mock(TenantAuditLogService.class);
        TenantAccessGuard guard = new TenantAccessGuard(validator, auditLogService);

        when(validator.isOwner(null, "admin@platform.test")).thenReturn(false);

        assertThrows(InsufficientPermissionException.class,
                () -> guard.requireOwner(null, "admin@platform.test", "TENANT_DELETE"));
        verify(validator).isOwner(null, "admin@platform.test");
        verifyNoMoreInteractions(validator);
        verifyNoInteractions(auditLogService);
    }
}
