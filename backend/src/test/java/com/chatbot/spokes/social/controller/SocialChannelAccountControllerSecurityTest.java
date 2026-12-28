package com.chatbot.spokes.social.controller;

import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.spokes.social.service.SocialChannelAccountService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.security.Principal;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class SocialChannelAccountControllerSecurityTest {

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void listRejectsNonActiveMember() {
        SocialChannelAccountService service = mock(SocialChannelAccountService.class);
        TenantPermissionValidator permissionValidator = mock(TenantPermissionValidator.class);
        Principal principal = () -> "outsider@x.com";
        TenantContext.setTenantId(7L);
        when(permissionValidator.isActiveMember(7L, "outsider@x.com")).thenReturn(false);

        SocialChannelAccountController controller = new SocialChannelAccountController(service, permissionValidator);

        assertThrows(InsufficientPermissionException.class, () -> controller.list(principal));
        verifyNoInteractions(service);
    }
}
