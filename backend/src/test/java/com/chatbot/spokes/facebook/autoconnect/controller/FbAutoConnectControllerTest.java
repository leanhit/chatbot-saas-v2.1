package com.chatbot.spokes.facebook.autoconnect.controller;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.tenant.guard.TenantPermissionValidator;
import com.chatbot.spokes.facebook.autoconnect.dto.AutoConnectResponse;
import com.chatbot.spokes.facebook.autoconnect.dto.AutoConnectClientRequest;
import com.chatbot.spokes.facebook.autoconnect.dto.CreateFbAutoConnectRequest;
import com.chatbot.spokes.facebook.autoconnect.dto.FacebookOAuthStartResponse;
import com.chatbot.spokes.facebook.autoconnect.service.FbAutoConnectService;
import com.chatbot.spokes.facebook.autoconnect.service.FacebookOAuthFlowService;
import com.chatbot.spokes.facebook.autoconnect.service.FacebookOAuthSessionService;
import com.chatbot.spokes.facebook.webhook.service.FacebookApiGraphService;
import com.chatbot.spokes.facebook.autoconnect.service.FacebookOAuthStateService;
import com.chatbot.spokes.facebook.connection.service.FacebookConnectionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FbAutoConnectControllerTest {

    private static final Long TENANT_ID = 7L;
    private static final String OWNER_EMAIL = "owner@example.com";
    private final FbAutoConnectService autoConnectService = mock(FbAutoConnectService.class);
    private final FacebookConnectionService connectionService = mock(FacebookConnectionService.class);
    private final TenantPermissionValidator permissionValidator = mock(TenantPermissionValidator.class);
    private final FacebookOAuthFlowService oauthFlowService = mock(FacebookOAuthFlowService.class);
    private final FacebookApiGraphService facebookApiGraphService = mock(FacebookApiGraphService.class);
    private final FacebookOAuthSessionService facebookOAuthSessionService = mock(FacebookOAuthSessionService.class);
    private FbAutoConnectController controller;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(TENANT_ID);
        controller = new FbAutoConnectController(
                autoConnectService, connectionService, permissionValidator, oauthFlowService,
                facebookApiGraphService, facebookOAuthSessionService);
    }

    @AfterEach
    void clearTenantContext() {
        TenantContext.clear();
    }

    @Test
    void autoConnectDoesNotWriteAccessTokenToLogs() {
        ReflectionTestUtils.setField(controller, "legacyTokenEndpointsEnabled", true);
        String secretToken = "user-access-token-secret";
        when(permissionValidator.getCurrentUserEmail()).thenReturn(OWNER_EMAIL);
        when(permissionValidator.isOwnerOrEditor(TENANT_ID, OWNER_EMAIL)).thenReturn(true);
        when(autoConnectService.autoConnect(OWNER_EMAIL, "bot-123", secretToken))
                .thenReturn(AutoConnectResponse.builder().isSuccess(true).build());

        Logger logger = (Logger) LoggerFactory.getLogger(FbAutoConnectController.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            CreateFbAutoConnectRequest request = new CreateFbAutoConnectRequest("bot-123", secretToken);
            Principal principal = () -> OWNER_EMAIL;
            controller.autoConnect(request, principal);

            assertTrue(appender.list.stream().anyMatch(event ->
                    event.getFormattedMessage().contains("bot-123")));
            assertFalse(appender.list.stream().anyMatch(event ->
                    event.getFormattedMessage().contains(secretToken)));
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }

    @Test
    void autoConnectRejectsNonEditorsBeforeProcessing() {
        when(permissionValidator.getCurrentUserEmail()).thenReturn(OWNER_EMAIL);
        when(permissionValidator.isOwnerOrEditor(TENANT_ID, OWNER_EMAIL)).thenReturn(false);
        Principal principal = () -> OWNER_EMAIL;

        assertThrows(InsufficientPermissionException.class,
                () -> controller.autoConnect(
                        new CreateFbAutoConnectRequest("bot-123", "user-access-token-secret"), principal));

        verify(autoConnectService, never()).autoConnect(OWNER_EMAIL, "bot-123", "user-access-token-secret");
    }

    @Test
    void autoConnectClientRejectsNonEditorsBeforeProcessing() {
        when(permissionValidator.getCurrentUserEmail()).thenReturn(OWNER_EMAIL);
        when(permissionValidator.isOwnerOrEditor(TENANT_ID, OWNER_EMAIL)).thenReturn(false);
        Principal principal = () -> OWNER_EMAIL;
        AutoConnectClientRequest request = AutoConnectClientRequest.builder()
                .connections(List.of())
                .build();

        assertThrows(InsufficientPermissionException.class,
                () -> controller.autoConnectClient(request, principal));

        verify(connectionService, never()).createConnection(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.any());
    }

    @Test
    void autoConnectClientDoesNotLogTokenFromConnectionFailure() {
        ReflectionTestUtils.setField(controller, "legacyTokenEndpointsEnabled", true);
        String secretToken = "user-access-token-in-error";
        when(permissionValidator.getCurrentUserEmail()).thenReturn(OWNER_EMAIL);
        when(permissionValidator.isOwnerOrEditor(TENANT_ID, OWNER_EMAIL)).thenReturn(true);
        when(connectionService.createConnection(org.mockito.ArgumentMatchers.eq(OWNER_EMAIL), any()))
                .thenThrow(new RuntimeException(secretToken));
        AutoConnectClientRequest request = AutoConnectClientRequest.builder()
                .connections(List.of(AutoConnectClientRequest.ConnectionData.builder()
                        .botId("bot-123")
                        .botName("Bot")
                        .pageId("page-123")
                        .fanpageUrl("https://facebook.com/page-123")
                        .userAccessToken(secretToken)
                        .build()))
                .build();

        Logger logger = (Logger) LoggerFactory.getLogger(FbAutoConnectController.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            controller.autoConnectClient(request, () -> OWNER_EMAIL);

            assertFalse(appender.list.stream().anyMatch(event ->
                    event.getFormattedMessage().contains(secretToken)));
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }

    @Test
    void directTokenEndpointsAreDisabledByDefault() {
        when(permissionValidator.getCurrentUserEmail()).thenReturn(OWNER_EMAIL);
        when(permissionValidator.isOwnerOrEditor(TENANT_ID, OWNER_EMAIL)).thenReturn(true);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> controller.autoConnect(
                        new CreateFbAutoConnectRequest("bot-123", "raw-token"),
                        () -> OWNER_EMAIL));

        assertEquals(HttpStatus.GONE, exception.getStatusCode());
        verify(autoConnectService, never()).autoConnect(any(), any(), any());
    }

    @Test
    void manualTokenEndpointIsDisabledByDefault() {
        when(permissionValidator.getCurrentUserEmail()).thenReturn(OWNER_EMAIL);
        when(permissionValidator.isOwnerOrEditor(TENANT_ID, OWNER_EMAIL)).thenReturn(true);
        AutoConnectClientRequest request = AutoConnectClientRequest.builder()
                .connections(List.of())
                .build();

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> controller.autoConnectClient(request, () -> OWNER_EMAIL));

        assertEquals(HttpStatus.GONE, exception.getStatusCode());
        verify(connectionService, never()).createConnection(any(), any());
    }

    @Test
    void oauthStartRequiresOwnerAndReturnsAuthorizationUrl() {
        when(permissionValidator.getCurrentUserEmail()).thenReturn(OWNER_EMAIL);
        when(permissionValidator.isOwnerOrEditor(TENANT_ID, OWNER_EMAIL)).thenReturn(true);
        FacebookOAuthStartResponse startResponse = new FacebookOAuthStartResponse(
                "https://www.facebook.com/dialog/oauth?state=opaque", 600);
        when(oauthFlowService.start(TENANT_ID, OWNER_EMAIL, "bot-123"))
                .thenReturn(startResponse);

        var response = controller.startOAuth("bot-123", () -> OWNER_EMAIL);

        assertEquals(startResponse, response.getBody().getData());
        verify(connectionService).assertCanCreateConnection(OWNER_EMAIL, "bot-123");
    }

    @Test
    void callbackStoresSessionAndRedirectsToSpa() {
        FacebookOAuthStateService.OAuthState state =
                new FacebookOAuthStateService.OAuthState(TENANT_ID, OWNER_EMAIL, "bot-123");
        when(oauthFlowService.consumeState("state-value")).thenReturn(state);
        when(oauthFlowService.exchangeAuthorizationCode("code-value"))
                .thenReturn("exchanged-access-token");
        when(facebookApiGraphService.getUserIdFromToken("exchanged-access-token"))
                .thenReturn("fb-user-1");
        when(facebookApiGraphService.getUserPages("exchanged-access-token"))
                .thenReturn(java.util.List.of());
        when(facebookOAuthSessionService.issue(
                TENANT_ID, OWNER_EMAIL, "bot-123", "fb-user-1", java.util.List.of()))
                .thenReturn("session-id-1");

        var response = controller.oauthCallback("code-value", "state-value", null);

        assertEquals(302, response.getStatusCode().value());
        assertTrue(response.getHeaders().getLocation().toString()
                .contains("fbOAuthSession=session-id-1"));
        verify(oauthFlowService).consumeState("state-value");
        verify(facebookOAuthSessionService).issue(
                TENANT_ID, OWNER_EMAIL, "bot-123", "fb-user-1", java.util.List.of());
    }
}
