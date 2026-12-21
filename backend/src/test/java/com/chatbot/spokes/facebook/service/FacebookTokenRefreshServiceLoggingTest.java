package com.chatbot.spokes.facebook.service;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import com.chatbot.spokes.facebook.connection.repository.FacebookConnectionRepository;
import com.chatbot.spokes.facebook.handler.FacebookErrorHandler;
import com.chatbot.spokes.facebook.metrics.FacebookMetricsService;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.reactive.function.client.ClientResponse;
import reactor.core.publisher.Mono;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;

class FacebookTokenRefreshServiceLoggingTest {

    @Test
    void refreshFailureDoesNotLogTokenExchangeCredentials() {
        String pageToken = "page-access-token-secret";
        String userToken = "user-access-token-secret";
        String appSecret = "facebook-app-secret";
        WebClient webClient = WebClient.builder()
                .exchangeFunction(request -> {
                    if (request.url().getPath().endsWith("/me")) {
                        return Mono.just(ClientResponse.create(HttpStatus.OK)
                                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                                .body("{\"error\":\"invalid token\"}")
                                .build());
                    }
                    return Mono.error(new WebClientRequestException(
                            new IllegalStateException("connection failed"),
                            request.method(),
                            request.url(),
                            request.headers()));
                })
                .build();
        FacebookTokenRefreshService service = new FacebookTokenRefreshService(
                mock(FacebookConnectionRepository.class),
                mock(FacebookErrorHandler.class),
                webClient,
                new FacebookMetricsService(new SimpleMeterRegistry()));
        ReflectionTestUtils.setField(service, "appId", "facebook-app-id");
        ReflectionTestUtils.setField(service, "appSecret", appSecret);

        FacebookConnection connection = new FacebookConnection();
        connection.setPageId("page-123");
        connection.setPageAccessToken(pageToken);
        connection.setUserAccessToken(userToken);

        Logger logger = (Logger) LoggerFactory.getLogger(FacebookTokenRefreshService.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            service.refreshToken(connection);

            assertFalse(appender.list.stream()
                    .map(ILoggingEvent::getFormattedMessage)
                    .anyMatch(message -> message.contains(pageToken)
                            || message.contains(userToken)
                            || message.contains(appSecret)));
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }

    @Test
    void suspectedRevocationIsRecordedWithoutPageIdMetricLabels() {
        FacebookConnectionRepository repository = mock(FacebookConnectionRepository.class);
        FacebookMetricsService metrics = mock(FacebookMetricsService.class);
        FacebookTokenRefreshService service = new FacebookTokenRefreshService(
                repository,
                mock(FacebookErrorHandler.class),
                WebClient.builder().build(),
                metrics);
        ReflectionTestUtils.setField(service, "refreshFailureCounts",
                java.util.Map.of("page-456", new java.util.concurrent.atomic.AtomicInteger(5)));
        FacebookConnection connection = new FacebookConnection();
        connection.setPageId("page-456");

        org.junit.jupiter.api.Assertions.assertFalse(service.refreshToken(connection));

        verify(metrics).recordTokenExpired();
        verify(metrics).recordTokenRevocationSuspected();
    }
}
