package com.chatbot.spokes.facebook.webhook.service;

import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import com.chatbot.spokes.facebook.connection.repository.FacebookConnectionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FacebookWebhookRateLimiterTest {

    @Test
    void rejectsTenantPageAfterConfiguredRequestLimit() {
        FacebookConnectionRepository repository =
                mock(FacebookConnectionRepository.class);
        FacebookConnection connection = new FacebookConnection();
        connection.setTenantId(7L);
        when(repository.findByPageIdForWebhook("page-1"))
                .thenReturn(List.of(connection));

        RedisTemplate<String, String> redisTemplate =
                mock(RedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> valueOperations =
                mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment(anyString()))
                .thenReturn(1L, 2L, 3L);

        FacebookWebhookRateLimiter limiter =
                new FacebookWebhookRateLimiter(redisTemplate, repository);
        ReflectionTestUtils.setField(limiter, "enabled", true);
        ReflectionTestUtils.setField(limiter, "requestsPerMinute", 2);

        assertTrue(limiter.allow(List.of("page-1")));
        assertTrue(limiter.allow(List.of("page-1")));
        assertFalse(limiter.allow(List.of("page-1")));
    }

    @Test
    void failsOpenWhenRedisIsUnavailable() {
        FacebookConnectionRepository repository =
                mock(FacebookConnectionRepository.class);
        RedisTemplate<String, String> redisTemplate =
                mock(RedisTemplate.class);
        when(redisTemplate.opsForValue())
                .thenThrow(new IllegalStateException("redis unavailable"));
        FacebookWebhookRateLimiter limiter =
                new FacebookWebhookRateLimiter(redisTemplate, repository);
        ReflectionTestUtils.setField(limiter, "enabled", true);
        ReflectionTestUtils.setField(limiter, "requestsPerMinute", 1);

        assertTrue(limiter.allow(List.of("page-1")));
    }

    @Test
    void disabledRateLimiterAllowsRequests() {
        FacebookWebhookRateLimiter limiter =
                new FacebookWebhookRateLimiter(
                        mock(RedisTemplate.class),
                        mock(FacebookConnectionRepository.class));
        ReflectionTestUtils.setField(limiter, "enabled", false);

        assertTrue(limiter.allow(List.of("page-1")));
    }
}
