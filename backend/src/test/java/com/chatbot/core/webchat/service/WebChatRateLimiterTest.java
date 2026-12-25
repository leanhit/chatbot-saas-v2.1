package com.chatbot.core.webchat.service;

import com.chatbot.shared.exceptions.RateLimitExceededException;
import com.chatbot.shared.exceptions.ErrorCodeMapper;
import com.chatbot.shared.exceptions.ServiceUnavailableException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WebChatRateLimiterTest {

    @Mock
    private RedisTemplate<String, String> redisTemplate;

    @Test
    void rejectsRequestWhenRedisIsUnavailable() {
        when(redisTemplate.execute(any(), anyList(), any()))
                .thenThrow(new IllegalStateException("Redis unavailable"));
        WebChatRateLimiter limiter = new WebChatRateLimiter(redisTemplate);

        ServiceUnavailableException exception = assertThrows(ServiceUnavailableException.class,
                () -> limiter.checkAndIncrement(UUID.randomUUID(), "visitor"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,
                ErrorCodeMapper.mapErrorCodeToHttpStatus(exception.getErrorCode()));
    }

    @Test
    void rejectsRequestWhenRedisDoesNotReturnCounter() {
        when(redisTemplate.execute(any(), anyList(), any())).thenReturn(null);
        WebChatRateLimiter limiter = new WebChatRateLimiter(redisTemplate);

        assertThrows(ServiceUnavailableException.class,
                () -> limiter.checkAndIncrement(UUID.randomUUID(), "visitor"));
    }

    @Test
    void rejectsRequestsWithoutRateLimitIdentity() {
        WebChatRateLimiter limiter = new WebChatRateLimiter(redisTemplate);

        assertThrows(IllegalArgumentException.class,
                () -> limiter.checkAndIncrement(UUID.randomUUID(), " "));
        verifyNoInteractions(redisTemplate);
    }

    @Test
    void rejectsRequestsOverConfiguredLimit() {
        when(redisTemplate.execute(any(), anyList(), any())).thenReturn(2L);
        WebChatRateLimiter limiter = new WebChatRateLimiter(redisTemplate);
        ReflectionTestUtils.setField(limiter, "requestsPerMinute", 1);

        assertThrows(RateLimitExceededException.class,
                () -> limiter.checkAndIncrement(UUID.randomUUID(), "visitor"));
    }

    @Test
    void rejectsRequestsOverConfiguredIpLimit() {
        when(redisTemplate.execute(any(), anyList(), any())).thenReturn(3L);
        WebChatRateLimiter limiter = new WebChatRateLimiter(redisTemplate);
        ReflectionTestUtils.setField(limiter, "ipRequestsPerMinute", 2);

        assertThrows(RateLimitExceededException.class,
                () -> limiter.checkIpLimit(UUID.randomUUID(), "203.0.113.10"));
    }
}
