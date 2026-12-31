package com.chatbot.spokes.facebook.connection.service;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.chatbot.core.membership.model.MembershipStatus;
import com.chatbot.core.membership.model.TenantMember;
import com.chatbot.core.membership.model.TenantRole;
import com.chatbot.core.penny.model.PennyBot;
import com.chatbot.core.penny.service.PennyBotManager;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.tenant.guard.TenantAccessGuard;
import com.chatbot.core.tenant.service.PackageLimitValidationService;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.user.model.User;
import com.chatbot.core.user.repository.UserRepository;
import com.chatbot.core.membership.repository.TenantMemberRepository;
import com.chatbot.spokes.facebook.api.service.FacebookApiService;
import com.chatbot.spokes.facebook.connection.dto.CreateFacebookConnectionRequest;
import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import com.chatbot.spokes.facebook.connection.mapper.FacebookConnectionResponseMapper;
import com.chatbot.spokes.facebook.connection.repository.FacebookConnectionRepository;
import com.chatbot.spokes.facebook.events.FacebookEventProducer;
import com.chatbot.spokes.facebook.handler.FacebookErrorHandler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FacebookConnectionServiceLoggingTest {

    @AfterEach
    void clearTenantContext() {
        TenantContext.clear();
    }

    @Test
    void editorCannotCreateConnectionForAnotherUsersBot() {
        String editorEmail = "editor@example.com";
        String botId = UUID.randomUUID().toString();
        UserRepository userRepository = mock(UserRepository.class);
        TenantMemberRepository tenantMemberRepository = mock(TenantMemberRepository.class);
        PennyBotManager pennyBotManager = mock(PennyBotManager.class);
        User editor = mock(User.class);
        TenantMember membership = mock(TenantMember.class);
        PennyBot bot = mock(PennyBot.class);

        when(userRepository.findByEmail(editorEmail)).thenReturn(Optional.of(editor));
        when(editor.getId()).thenReturn(22L);
        when(tenantMemberRepository.findByTenant_IdAndUserId(11L, 22L))
                .thenReturn(Optional.of(membership));
        when(membership.getStatus()).thenReturn(MembershipStatus.ACTIVE);
        when(membership.getRole()).thenReturn(TenantRole.EDITOR);
        when(pennyBotManager.getBot(UUID.fromString(botId))).thenReturn(bot);
        when(bot.getOwnerId()).thenReturn("another-user@example.com");

        FacebookConnectionService service = new FacebookConnectionService(
                mock(FacebookConnectionRepository.class),
                pennyBotManager,
                userRepository,
                tenantMemberRepository,
                mock(FacebookApiService.class),
                mock(WebClient.class),
                mock(FacebookErrorHandler.class),
                mock(FacebookEventProducer.class),
                mock(FacebookConnectionResponseMapper.class),
                mock(PackageLimitValidationService.class),
                mock(TenantAccessGuard.class),
                mock(com.chatbot.spokes.facebook.webhook.service.FacebookApiGraphService.class),
                mock(com.chatbot.spokes.facebook.outbound.repository.FacebookOutboundMessageRepository.class));
        TenantContext.setTenantId(11L);

        assertThrows(InsufficientPermissionException.class,
                () -> service.assertCanCreateConnection(editorEmail, botId));
    }

    @Test
    void tenantOwnerCanCreateConnectionForAnyBot() {
        String ownerEmail = "owner@example.com";
        String botId = UUID.randomUUID().toString();
        UserRepository userRepository = mock(UserRepository.class);
        TenantMemberRepository tenantMemberRepository = mock(TenantMemberRepository.class);
        User owner = mock(User.class);
        TenantMember membership = mock(TenantMember.class);

        when(userRepository.findByEmail(ownerEmail)).thenReturn(Optional.of(owner));
        when(owner.getId()).thenReturn(33L);
        when(tenantMemberRepository.findByTenant_IdAndUserId(11L, 33L))
                .thenReturn(Optional.of(membership));
        when(membership.getStatus()).thenReturn(MembershipStatus.ACTIVE);
        when(membership.getRole()).thenReturn(TenantRole.OWNER);

        FacebookConnectionService service = new FacebookConnectionService(
                mock(FacebookConnectionRepository.class),
                mock(PennyBotManager.class),
                userRepository,
                tenantMemberRepository,
                mock(FacebookApiService.class),
                mock(WebClient.class),
                mock(FacebookErrorHandler.class),
                mock(FacebookEventProducer.class),
                mock(FacebookConnectionResponseMapper.class),
                mock(PackageLimitValidationService.class),
                mock(TenantAccessGuard.class),
                mock(com.chatbot.spokes.facebook.webhook.service.FacebookApiGraphService.class),
                mock(com.chatbot.spokes.facebook.outbound.repository.FacebookOutboundMessageRepository.class));
        TenantContext.setTenantId(11L);

        service.assertCanCreateConnection(ownerEmail, botId);
    }

    @Test
    void tokenExchangeFailureDoesNotLeakCredentialToLogOrException() {
        String ownerEmail = "owner@example.com";
        String botId = UUID.randomUUID().toString();
        String secretToken = "user-access-token-secret";
        FacebookConnectionRepository connectionRepository = mock(FacebookConnectionRepository.class);
        PennyBotManager pennyBotManager = mock(PennyBotManager.class);
        UserRepository userRepository = mock(UserRepository.class);
        FacebookApiService facebookApiService = mock(FacebookApiService.class);
        TenantAccessGuard tenantAccessGuard = mock(TenantAccessGuard.class);
        PennyBot bot = mock(PennyBot.class);

        when(tenantAccessGuard.allowAdminBreakGlass(11L, ownerEmail, "FACEBOOK_CONNECTION_CREATE"))
                .thenReturn(true);
        when(pennyBotManager.getBot(UUID.fromString(botId))).thenReturn(bot);
        when(bot.getBotName()).thenReturn("Test bot");
        when(connectionRepository.findByTenantIdAndPageIdAndIsActiveTrue(11L, "page-123"))
                .thenReturn(Optional.empty());
        when(facebookApiService.getLongLivedUserToken(secretToken))
                .thenThrow(new RuntimeException("Request failed: " + secretToken));

        FacebookConnectionService service = new FacebookConnectionService(
                connectionRepository,
                pennyBotManager,
                userRepository,
                mock(TenantMemberRepository.class),
                facebookApiService,
                mock(WebClient.class),
                mock(FacebookErrorHandler.class),
                mock(FacebookEventProducer.class),
                mock(FacebookConnectionResponseMapper.class),
                mock(PackageLimitValidationService.class),
                tenantAccessGuard,
                mock(com.chatbot.spokes.facebook.webhook.service.FacebookApiGraphService.class),
                mock(com.chatbot.spokes.facebook.outbound.repository.FacebookOutboundMessageRepository.class));
        TenantContext.setTenantId(11L);
        CreateFacebookConnectionRequest request = CreateFacebookConnectionRequest.builder()
                .botId(botId)
                .botName("Test bot")
                .pageId("page-123")
                .pageAccessToken("page-access-token")
                .userAccessToken(secretToken)
                .fanpageUrl("https://facebook.com/page-123")
                .isEnabled(true)
                .build();

        Logger logger = (Logger) LoggerFactory.getLogger(FacebookConnectionService.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            RuntimeException exception = assertThrows(RuntimeException.class,
                    () -> service.createConnection(ownerEmail, request));

            assertEquals("Token exchange failed", exception.getMessage());
            assertFalse(appender.list.stream()
                    .map(ILoggingEvent::getFormattedMessage)
                    .anyMatch(message -> message.contains(secretToken)));
            verify(tenantAccessGuard).allowAdminBreakGlass(11L, ownerEmail, "FACEBOOK_CONNECTION_CREATE");
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }

    @Test
    void healthCheckFailureDoesNotLogTokenEchoedByGraphApi() {
        String secretToken = "page-access-token-secret";
        String responseBody = "Facebook rejected token " + secretToken;
        WebClientResponseException failure = WebClientResponseException.create(
                401,
                "Unauthorized",
                HttpHeaders.EMPTY,
                responseBody.getBytes(StandardCharsets.UTF_8),
                StandardCharsets.UTF_8);
        WebClient facebookWebClient = WebClient.builder()
                .exchangeFunction(request -> Mono.error(failure))
                .build();
        FacebookConnectionRepository connectionRepository = mock(FacebookConnectionRepository.class);
        FacebookErrorHandler errorHandler = mock(FacebookErrorHandler.class);
        UUID connectionId = UUID.randomUUID();
        FacebookConnection connection = new FacebookConnection();
        connection.setId(connectionId);
        connection.setPageId("page-123");
        connection.setPageAccessToken(secretToken);
        when(connectionRepository.findById(connectionId)).thenReturn(Optional.of(connection));
        when(errorHandler.isTokenError(responseBody)).thenReturn(false);

        FacebookConnectionService service = new FacebookConnectionService(
                connectionRepository,
                mock(PennyBotManager.class),
                mock(UserRepository.class),
                mock(TenantMemberRepository.class),
                mock(FacebookApiService.class),
                facebookWebClient,
                errorHandler,
                mock(FacebookEventProducer.class),
                mock(FacebookConnectionResponseMapper.class),
                mock(PackageLimitValidationService.class),
                mock(TenantAccessGuard.class),
                mock(com.chatbot.spokes.facebook.webhook.service.FacebookApiGraphService.class),
                mock(com.chatbot.spokes.facebook.outbound.repository.FacebookOutboundMessageRepository.class));

        Logger logger = (Logger) LoggerFactory.getLogger(FacebookConnectionService.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            service.performHealthCheck(connectionId);

            List<String> messages = appender.list.stream()
                    .map(ILoggingEvent::getFormattedMessage)
                    .toList();
            assertFalse(messages.stream().anyMatch(message -> message.contains(secretToken)));
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }
}
