package com.chatbot.spokes.facebook.user.service;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import com.chatbot.spokes.facebook.connection.repository.FacebookConnectionRepository;
import com.chatbot.spokes.facebook.handler.FacebookErrorHandler;
import com.chatbot.spokes.facebook.service.FacebookTokenRefreshService;
import com.chatbot.spokes.facebook.user.repository.FacebookUserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FacebookUserServiceLoggingTest {

    @AfterEach
    void clearTenantContext() {
        TenantContext.clear();
    }

    @Test
    void apiErrorResponseDoesNotLogPageToken() {
        String pageToken = "page-access-token-secret";
        String responseBody = "Facebook error echoed " + pageToken;
        WebClientResponseException failure = WebClientResponseException.create(
                401,
                "Unauthorized",
                HttpHeaders.EMPTY,
                responseBody.getBytes(StandardCharsets.UTF_8),
                StandardCharsets.UTF_8);
        WebClient facebookWebClient = WebClient.builder()
                .exchangeFunction(request -> Mono.error(failure))
                .build();
        FacebookConnection connection = new FacebookConnection();
        connection.setPageId("page-123");
        connection.setPageAccessToken(pageToken);
        FacebookConnectionRepository connectionRepository = mock(FacebookConnectionRepository.class);
        when(connectionRepository.findByTenantIdAndPageId(17L, "page-123"))
                .thenReturn(Optional.of(connection));
        FacebookErrorHandler errorHandler = mock(FacebookErrorHandler.class);
        when(errorHandler.isTokenError(failure)).thenReturn(false);
        TenantContext.setTenantId(17L);
        FacebookUserService service = new FacebookUserService(
                facebookWebClient,
                connectionRepository,
                mock(FacebookUserRepository.class),
                errorHandler,
                mock(FacebookTokenRefreshService.class));

        Logger logger = (Logger) LoggerFactory.getLogger(FacebookUserService.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            service.getUserInfo("psid-123", "page-123");

            assertFalse(appender.list.stream()
                    .map(ILoggingEvent::getFormattedMessage)
                    .anyMatch(message -> message.contains(pageToken)));
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }
}
