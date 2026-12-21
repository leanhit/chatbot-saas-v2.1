package com.chatbot.spokes.facebook.webhook.controller;

import com.chatbot.core.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.tenant.infra.TenantContext;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import com.chatbot.spokes.facebook.webhook.dto.FacebookDedupReplayRequest;
import com.chatbot.spokes.facebook.webhook.service.FacebookDedupReplayService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class FacebookDedupReplayControllerTest {

    private static final Long TENANT_ID = 7L;
    private static final String OWNER = "owner@example.test";

    private FacebookDedupReplayService replayService;
    private TenantPermissionValidator permissionValidator;
    private FacebookDedupReplayController controller;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(TENANT_ID);
        replayService = mock(FacebookDedupReplayService.class);
        permissionValidator = mock(TenantPermissionValidator.class);
        when(permissionValidator.getCurrentUserEmail()).thenReturn(OWNER);
        when(permissionValidator.isAdminOrOwner(TENANT_ID, OWNER)).thenReturn(true);
        controller = new FacebookDedupReplayController(replayService, permissionValidator);
    }

    @AfterEach
    void clearTenantContext() {
        TenantContext.clear();
    }

    @Test
    void ownerOrAdminCanResetTerminalDedupForRedelivery() {
        when(replayService.resetForReplay("page-1", "mid-1")).thenReturn(true);

        var response = controller.replay(
                new FacebookDedupReplayRequest("page-1", "mid-1"));

        assertEquals(200, response.getStatusCode().value());
        verify(replayService).resetForReplay("page-1", "mid-1");
    }

    @Test
    void unauthorizedMemberCannotReplayDedup() {
        when(permissionValidator.isAdminOrOwner(TENANT_ID, OWNER)).thenReturn(false);

        assertThrows(InsufficientPermissionException.class,
                () -> controller.replay(
                        new FacebookDedupReplayRequest("page-1", "mid-1")));

        verifyNoInteractions(replayService);
    }
}
