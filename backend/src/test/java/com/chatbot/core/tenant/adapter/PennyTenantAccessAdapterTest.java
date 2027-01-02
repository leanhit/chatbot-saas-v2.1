package com.chatbot.core.tenant.adapter;

import com.chatbot.core.tenant.guard.TenantAccessGuard;
import com.chatbot.core.tenant.guard.TenantPermissionValidator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PennyTenantAccessAdapterTest {

    @Test
    void delegatesPermissionAndBreakGlassChecksToTenantGuards() {
        TenantPermissionValidator permissionValidator = mock(TenantPermissionValidator.class);
        TenantAccessGuard tenantAccessGuard = mock(TenantAccessGuard.class);
        PennyTenantAccessAdapter adapter =
            new PennyTenantAccessAdapter(permissionValidator, tenantAccessGuard);

        when(permissionValidator.isActiveMember(4L, "member@example.test")).thenReturn(true);
        when(permissionValidator.isOwnerOrEditor(4L, "owner@example.test")).thenReturn(true);
        when(tenantAccessGuard.allowAdminBreakGlass(4L, "admin@example.test", "PENNY_BOT_CREATE"))
            .thenReturn(true);

        assertTrue(adapter.isActiveMember(4L, "member@example.test"));
        assertTrue(adapter.isOwnerOrEditor(4L, "owner@example.test"));
        assertTrue(adapter.allowAdminBreakGlass(4L, "admin@example.test", "PENNY_BOT_CREATE"));

        verify(permissionValidator).isActiveMember(4L, "member@example.test");
        verify(permissionValidator).isOwnerOrEditor(4L, "owner@example.test");
        verify(tenantAccessGuard).allowAdminBreakGlass(4L, "admin@example.test", "PENNY_BOT_CREATE");
    }
}
