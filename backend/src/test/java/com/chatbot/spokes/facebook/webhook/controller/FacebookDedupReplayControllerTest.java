package com.chatbot.spokes.facebook.webhook.controller;

import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.kernel.tenant.TenantAccessGuard;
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
    private TenantAccessGuard tenantAccessGuard;
    private FacebookDedupReplayController controller;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(TENANT_ID);
        replayService = mock(FacebookDedupReplayService.class);
        permissionValidator = mock(TenantPermissionValidator.class);
        tenantAccessGuard = mock(TenantAccessGuard.class);
        when(permissionValidator.getCurrentUserEmail()).thenReturn(OWNER);
        when(tenantAccessGuard.allowOwnerOrAdminBreakGlass(
                TENANT_ID, OWNER, "FACEBOOK_WEBHOOK_DEDUP_REPLAY")).thenReturn(true);
        controller = new FacebookDedupReplayController(
                replayService, permissionValidator, tenantAccessGuard);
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
        when(tenantAccessGuard.allowOwnerOrAdminBreakGlass(
                TENANT_ID, OWNER, "FACEBOOK_WEBHOOK_DEDUP_REPLAY")).thenReturn(false);

        assertThrows(InsufficientPermissionException.class,
                () -> controller.replay(
                        new FacebookDedupReplayRequest("page-1", "mid-1")));

        verifyNoInteractions(replayService);
    }
}
