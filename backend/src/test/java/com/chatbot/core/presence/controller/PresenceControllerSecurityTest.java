package com.chatbot.core.presence.controller;

import com.chatbot.core.presence.service.PresenceService;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.tenant.service.TenantService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class PresenceControllerSecurityTest {

    @Test
    void getOnlineMembersRejectsNonActiveMember() {
        PresenceService presenceService = mock(PresenceService.class);
        TenantService tenantService = mock(TenantService.class);
        TenantPermissionValidator permissionValidator = mock(TenantPermissionValidator.class);
        when(tenantService.getTenantIdByKey("tenant-key")).thenReturn(7L);
        when(permissionValidator.getCurrentUserEmail()).thenReturn("outsider@x.com");
        when(permissionValidator.isActiveMember(7L, "outsider@x.com")).thenReturn(false);

        PresenceController controller = new PresenceController(
                presenceService, tenantService, permissionValidator);

        assertThrows(InsufficientPermissionException.class, () -> controller.getOnlineMembers("tenant-key"));
        verifyNoInteractions(presenceService);
    }
}
