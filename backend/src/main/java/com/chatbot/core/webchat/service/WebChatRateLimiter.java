package com.chatbot.core.webchat.service;

import com.chatbot.shared.exceptions.RateLimitExceededException;
import com.chatbot.shared.exceptions.ServiceUnavailableException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * Rate limit theo visitor cho public webchat endpoints.
 * Key: webchat:rl:{connectionId}:{visitorId}, window cố định 60s.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class WebChatRateLimiter {

    private static final DefaultRedisScript<Long> INCR_WITH_TTL = new DefaultRedisScript<>(
            "local c = redis.call('INCR', KEYS[1]) " +
            "if c == 1 then redis.call('EXPIRE', KEYS[1], ARGV[1]) end " +
            "return c",
            Long.class);

    private static final long WINDOW_SECONDS = 60L;

    private final RedisTemplate<String, String> redisTemplate;

    @Value("${webchat.rate-limit.requests-per-minute:30}")
    private int requestsPerMinute;

    /**
     * Kiểm tra và tăng counter cho visitor. Throw {@link RateLimitExceededException} nếu vượt limit.
     */
    public void checkAndIncrement(UUID connectionId, String visitorId) {
        if (connectionId == null || visitorId == null || visitorId.isBlank()) {
            throw new IllegalArgumentException("Web chat rate limit identity is required");
        }
        String key = "webchat:rl:" + connectionId + ":" + visitorId;
        try {
            Long count = redisTemplate.execute(
                    INCR_WITH_TTL, List.of(key), String.valueOf(WINDOW_SECONDS));
            if (count == null) {
                throw new ServiceUnavailableException("Web chat rate limiter unavailable");
            }
            if (count > requestsPerMinute) {
                log.warn("⚠️ [WebChat] Rate limit exceeded for connection {}", connectionId);
                throw new RateLimitExceededException("Too many messages, please slow down");
            }
        } catch (RateLimitExceededException e) {
            throw e;
        } catch (ServiceUnavailableException e) {
            throw e;
        } catch (Exception e) {
            log.error("❌ [WebChat] Rate limiter unavailable; rejecting request", e);
            throw new ServiceUnavailableException("Web chat rate limiter unavailable", e);
        }
    }
}
