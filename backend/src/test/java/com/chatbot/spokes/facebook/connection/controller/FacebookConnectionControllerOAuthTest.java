package com.chatbot.spokes.facebook.connection.controller;

import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import com.chatbot.spokes.facebook.connection.dto.CreateFacebookConnectionRequest;
import com.chatbot.spokes.facebook.connection.dto.UpdateFacebookConnectionRequest;
import com.chatbot.spokes.facebook.connection.service.FacebookConnectionService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class FacebookConnectionControllerOAuthTest {

    private static final Long TENANT_ID = 7L;
    private static final String OWNER = "owner@example.com";
    private final FacebookConnectionService connectionService =
            mock(FacebookConnectionService.class);
    private final TenantPermissionValidator permissionValidator =
            mock(TenantPermissionValidator.class);
    private FacebookConnectionController controller;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(TENANT_ID);
        when(permissionValidator.getCurrentUserEmail()).thenReturn(OWNER);
        when(permissionValidator.isOwnerOrEditor(TENANT_ID, OWNER)).thenReturn(true);
        controller = new FacebookConnectionController(connectionService, permissionValidator);
    }

    @AfterEach
    void clearTenantContext() {
        TenantContext.clear();
    }

    @Test
    void rejectsLegacyCreateRequestWithPageToken() {
        CreateFacebookConnectionRequest request = CreateFacebookConnectionRequest.builder()
                .botId("bot-1")
                .pageId("page-1")
                .pageAccessToken("raw-token")
                .build();

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> controller.createConnection(request, () -> OWNER));

        assertEquals(HttpStatus.GONE, exception.getStatusCode());
        verifyNoInteractions(connectionService);
    }

    @Test
    void rejectsLegacyTokenQueryEndpoint() {
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> controller.createConnectionWithLongLivedToken(
                        "raw-token", "page-1", "Page", () -> OWNER));

        assertEquals(HttpStatus.GONE, exception.getStatusCode());
        verifyNoInteractions(connectionService);
    }

    @Test
    void rejectsTokenUpdatesButAllowsTokenlessConnectionEdits() {
        UpdateFacebookConnectionRequest request = new UpdateFacebookConnectionRequest(
                null, null, null, null, "raw-token", null, null, null,
                null, null, null, null, null, null, null, null);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> controller.updateConnection(UUID.randomUUID(), request, () -> OWNER));

        assertEquals(HttpStatus.GONE, exception.getStatusCode());
        verify(connectionService, never()).updateConnection(any(), any(), any());
    }
}
