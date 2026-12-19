package com.chatbot.spokes.facebook.autoconnect.controller;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.chatbot.core.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.tenant.infra.TenantContext;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import com.chatbot.spokes.facebook.autoconnect.dto.AutoConnectResponse;
import com.chatbot.spokes.facebook.autoconnect.dto.CreateFbAutoConnectRequest;
import com.chatbot.spokes.facebook.autoconnect.service.FbAutoConnectService;
import com.chatbot.spokes.facebook.connection.service.FacebookConnectionService;
import com.chatbot.spokes.facebook.autoconnect.dto.AutoConnectClientRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.slf4j.LoggerFactory;

import java.security.Principal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
    private FbAutoConnectController controller;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(TENANT_ID);
        controller = new FbAutoConnectController(autoConnectService, connectionService, permissionValidator);
    }

    @AfterEach
    void clearTenantContext() {
        TenantContext.clear();
    }

    @Test
    void autoConnectDoesNotWriteAccessTokenToLogs() {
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
}
