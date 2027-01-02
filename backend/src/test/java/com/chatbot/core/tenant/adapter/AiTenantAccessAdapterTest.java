package com.chatbot.core.tenant.adapter;

import com.chatbot.core.tenant.guard.TenantPermissionValidator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

class AiTenantAccessAdapterTest {

    private final TenantPermissionValidator permissionValidator = mock(TenantPermissionValidator.class);
    private final AiTenantAccessAdapter adapter = new AiTenantAccessAdapter(permissionValidator);

    @Test
    void delegatesAiTenantChecksToTenantPermissionValidator() {
        when(permissionValidator.getCurrentUserEmail()).thenReturn("member@example.com");
        when(permissionValidator.isActiveMember(7L, "member@example.com")).thenReturn(true);
        when(permissionValidator.isOwnerOrEditor(7L, "member@example.com")).thenReturn(true);

        assertEquals("member@example.com", adapter.getCurrentUserEmail());
        assertTrue(adapter.isActiveMember(7L, "member@example.com"));
        assertTrue(adapter.isOwnerOrEditor(7L, "member@example.com"));
    }
}
