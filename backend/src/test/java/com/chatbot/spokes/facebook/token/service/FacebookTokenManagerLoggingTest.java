package com.chatbot.spokes.facebook.token.service;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.spokes.facebook.api.service.FacebookApiService;
import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import com.chatbot.spokes.facebook.connection.repository.FacebookConnectionRepository;
import com.chatbot.spokes.facebook.metrics.FacebookMetricsService;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class FacebookTokenManagerLoggingTest {

    @AfterEach
    void clearTenantContext() {
        TenantContext.clear();
    }

    @Test
    void refreshFailureDoesNotLogCredentialFromCause() {
        String secret = "stored-user-access-token";
        FacebookApiService apiService = mock(FacebookApiService.class);
        when(apiService.refreshPageAccessToken(secret))
                .thenThrow(new RuntimeException("Request failed: " + secret));
        FacebookTokenManager manager = new FacebookTokenManager(
                mock(FacebookConnectionRepository.class), apiService,
                new FacebookMetricsService(new SimpleMeterRegistry()));
        FacebookConnection connection = new FacebookConnection();
        connection.setPageId("page-123");
        connection.setPageAccessToken("existing-page-token");
        connection.setUserAccessToken(secret);

        Logger logger = (Logger) LoggerFactory.getLogger(FacebookTokenManager.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            assertEquals("existing-page-token", manager.refreshToken(connection));
            assertFalse(appender.list.stream()
                    .map(ILoggingEvent::getFormattedMessage)
                    .anyMatch(message -> message.contains(secret)));
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }

    @Test
    void expiredAndExpiringSoonStatusesAreCounted() {
        FacebookConnectionRepository repository = mock(FacebookConnectionRepository.class);
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        FacebookMetricsService metrics = new FacebookMetricsService(registry);
        FacebookTokenManager manager = new FacebookTokenManager(
                repository, mock(FacebookApiService.class), metrics);
        FacebookConnection expired = new FacebookConnection();
        expired.setPageId("expired-page");
        expired.setTokenExpiresAt(LocalDateTime.now().minusMinutes(1));
        FacebookConnection expiringSoon = new FacebookConnection();
        expiringSoon.setPageId("expiring-page");
        expiringSoon.setTokenExpiresAt(LocalDateTime.now().plusMinutes(30));
        when(repository.findByTenantIdAndPageIdAndIsActiveTrue(44L, "expired-page"))
                .thenReturn(Optional.of(expired));
        when(repository.findByTenantIdAndPageIdAndIsActiveTrue(44L, "expiring-page"))
                .thenReturn(Optional.of(expiringSoon));

        assertEquals(FacebookTokenManager.TokenStatus.EXPIRED, manager.getTokenStatus(44L, "expired-page"));
        assertEquals(FacebookTokenManager.TokenStatus.EXPIRING_SOON, manager.getTokenStatus(44L, "expiring-page"));
        assertEquals(1.0, registry.counter("facebook.token.health.expired").count());
        assertEquals(1.0, registry.counter("facebook.token.health.expiring_soon").count());
    }

    @Test
    void tokenStatusLookupIsScopedToRequestedTenant() {
        FacebookConnectionRepository repository = mock(FacebookConnectionRepository.class);
        FacebookTokenManager manager = new FacebookTokenManager(
                repository, mock(FacebookApiService.class),
                new FacebookMetricsService(new SimpleMeterRegistry()));

        assertEquals(FacebookTokenManager.TokenStatus.NOT_FOUND,
                manager.getTokenStatus(52L, "page-owned-by-another-tenant"));

        verify(repository)
                .findByTenantIdAndPageIdAndIsActiveTrue(52L, "page-owned-by-another-tenant");
        verifyNoMoreInteractions(repository);
    }

    @Test
    void forceRefreshReportsSuccessfulTokenChange() {
        FacebookConnectionRepository repository = mock(FacebookConnectionRepository.class);
        FacebookApiService apiService = mock(FacebookApiService.class);
        FacebookTokenManager manager = new FacebookTokenManager(
                repository, apiService, new FacebookMetricsService(new SimpleMeterRegistry()));
        FacebookConnection connection = new FacebookConnection();
        connection.setPageId("page-123");
        connection.setEnabled(true);
        connection.setActive(true);
        connection.setPageAccessToken("old-token");
        connection.setUserAccessToken("user-token");
        when(repository.findByTenantIdAndPageIdAndIsActiveTrue(44L, "page-123"))
                .thenReturn(Optional.of(connection));
        when(apiService.refreshPageAccessToken("user-token")).thenReturn("new-token");

        assertTrue(manager.forceRefreshToken(44L, "page-123"));
        assertEquals("new-token", connection.getPageAccessToken());
    }

    @Test
    void tenantHealthPageContainsOnlyTokenHealthMetadata() {
        FacebookConnectionRepository repository = mock(FacebookConnectionRepository.class);
        FacebookTokenManager manager = new FacebookTokenManager(
                repository, mock(FacebookApiService.class),
                new FacebookMetricsService(new SimpleMeterRegistry()));
        FacebookConnection connection = new FacebookConnection();
        connection.setPageId("tenant-page");
        connection.setPageAccessToken("must-not-be-returned");
        connection.setTokenExpiresAt(LocalDateTime.now().plusDays(4));
        connection.setEnabled(true);
        when(repository.findByTenantIdAndIsActiveTrue(44L, PageRequest.of(0, 10)))
                .thenReturn(new PageImpl<>(List.of(connection)));

        Page<com.chatbot.spokes.facebook.token.dto.FacebookPageTokenHealth> health =
                manager.getTokenHealth(44L, PageRequest.of(0, 10));

        assertEquals(1, health.getTotalElements());
        assertEquals("tenant-page", health.getContent().get(0).pageId());
        assertEquals(FacebookTokenManager.TokenStatus.VALID, health.getContent().get(0).status());
        verify(repository).findByTenantIdAndIsActiveTrue(44L, PageRequest.of(0, 10));
    }
}
