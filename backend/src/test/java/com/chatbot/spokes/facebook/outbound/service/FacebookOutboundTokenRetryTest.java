package com.chatbot.spokes.facebook.outbound.service;

import com.chatbot.core.message.store.model.Channel;
import com.chatbot.core.message.store.repository.MessageRepository;
import com.chatbot.spokes.facebook.api.service.FacebookApiService;
import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import com.chatbot.spokes.facebook.connection.repository.FacebookConnectionRepository;
import com.chatbot.spokes.facebook.handler.FacebookErrorHandler;
import com.chatbot.spokes.facebook.metrics.FacebookMetricsService;
import com.chatbot.spokes.facebook.outbound.model.FacebookOutboundMessage;
import com.chatbot.spokes.facebook.outbound.repository.FacebookOutboundMessageRepository;
import com.chatbot.spokes.facebook.token.service.FacebookTokenManager;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FacebookOutboundTokenRetryTest {

    @Test
    void refreshesExpiredTokenAndRetriesExactlyOnce() {
        TestFixture fixture = new TestFixture("refreshed-page-token");

        FacebookOutboundMessage result = fixture.service.sendNow(fixture.outbound);

        assertEquals(FacebookOutboundMessage.Status.SENT, result.getStatus());
        assertEquals("provider-message-1", result.getProviderMessageId());
        assertEquals(List.of(
                "Bearer expired-page-token",
                "Bearer refreshed-page-token"), fixture.authorizationHeaders);
        assertEquals("refreshed-page-token", fixture.connection.getPageAccessToken());
        verify(fixture.facebookApiService)
                .refreshPageAccessToken("test-user-access-token");
        verify(fixture.connectionRepository).save(fixture.connection);
    }

    @Test
    void doesNotRetryWhenRefreshReturnsTheExpiredToken() {
        TestFixture fixture = new TestFixture("expired-page-token");

        FacebookOutboundMessage result = fixture.service.sendNow(fixture.outbound);

        assertEquals(FacebookOutboundMessage.Status.DLQ, result.getStatus());
        assertEquals(List.of("Bearer expired-page-token"), fixture.authorizationHeaders);
        verify(fixture.facebookApiService)
                .refreshPageAccessToken("test-user-access-token");
    }

    private static class TestFixture {
        private final FacebookConnection connection;
        private final FacebookOutboundMessage outbound;
        private final FacebookConnectionRepository connectionRepository;
        private final FacebookApiService facebookApiService;
        private final FacebookOutboundService service;
        private final List<String> authorizationHeaders = new ArrayList<>();

        private TestFixture(String refreshResult) {
            UUID connectionId = UUID.randomUUID();
            UUID outboundId = UUID.randomUUID();
            connection = new FacebookConnection();
            connection.setId(connectionId);
            connection.setTenantId(81L);
            connection.setPageId("page-token-retry-test");
            connection.setPageAccessToken("expired-page-token");
            connection.setUserAccessToken("test-user-access-token");
            connection.setActive(true);

            connectionRepository = mock(FacebookConnectionRepository.class);
            when(connectionRepository.findById(connectionId))
                    .thenReturn(Optional.of(connection));

            FacebookOutboundMessageRepository outboundRepository =
                    mock(FacebookOutboundMessageRepository.class);
            when(outboundRepository.claimPendingMessage(
                    eq(outboundId), any(LocalDateTime.class)))
                    .thenReturn(1);
            when(outboundRepository.save(any(FacebookOutboundMessage.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            MessageRepository messageRepository = mock(MessageRepository.class);
            when(messageRepository.findLastUserMessageAt(
                    81L, connectionId, "user-token-retry-test", Channel.FACEBOOK))
                    .thenReturn(LocalDateTime.now().minusMinutes(1));

            facebookApiService = mock(FacebookApiService.class);
            if ("expired-page-token".equals(refreshResult)) {
                when(facebookApiService.refreshPageAccessToken("test-user-access-token"))
                        .thenThrow(new IllegalStateException("refresh unavailable"));
            } else {
                when(facebookApiService.refreshPageAccessToken("test-user-access-token"))
                        .thenReturn(refreshResult);
            }
            FacebookTokenManager tokenManager = new FacebookTokenManager(
                    connectionRepository,
                    facebookApiService,
                    new FacebookMetricsService(new SimpleMeterRegistry()));

            AtomicInteger requestCount = new AtomicInteger();
            WebClient webClient = WebClient.builder()
                    .exchangeFunction(request -> {
                        authorizationHeaders.add(
                                request.headers().getFirst(HttpHeaders.AUTHORIZATION));
                        if (requestCount.getAndIncrement() == 0) {
                            return Mono.just(ClientResponse.create(HttpStatus.BAD_REQUEST)
                                    .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                                    .body("""
                                            {"error":{"message":"Expired","type":"OAuthException","code" : 190}}
                                            """)
                                    .build());
                        }
                        return Mono.just(ClientResponse.create(HttpStatus.OK)
                                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                                .body("{\"message_id\":\"provider-message-1\"}")
                                .build());
                    })
                    .build();

            outbound = FacebookOutboundMessage.builder()
                    .id(outboundId)
                    .tenantId(81L)
                    .connectionId(connectionId)
                    .pageId(connection.getPageId())
                    .recipientPsid("user-token-retry-test")
                    .idempotencyKey("facebook:retry:test")
                    .payload("{\"text\":\"reply\"}")
                    .messageType("TEXT")
                    .status(FacebookOutboundMessage.Status.PENDING)
                    .attempts(0)
                    .build();

            service = new FacebookOutboundService(
                    outboundRepository,
                    connectionRepository,
                    messageRepository,
                    new FacebookMetricsService(new SimpleMeterRegistry()),
                    webClient,
                    new ObjectMapper(),
                    new FacebookMessagingWindowPolicy(),
                    new FacebookErrorHandler(),
                    tokenManager,
                    new FacebookOutboundClaimService(outboundRepository));
            ReflectionTestUtils.setField(service, "graphApiUrl", "https://graph.facebook.com");
        }
    }
}
