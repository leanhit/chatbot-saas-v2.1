package com.chatbot.core.ai.service;

import com.chatbot.shared.exceptions.RateLimitExceededException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Rate limit cho AI suggestion generation theo tenant (Epic 3.2).
 * Key: ai:suggest:rl:{tenantId}, window cố định 60s. Fail-open khi Redis lỗi.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AiSuggestionRateLimiter {

    private static final DefaultRedisScript<Long> INCR_WITH_TTL = new DefaultRedisScript<>(
            "local c = redis.call('INCR', KEYS[1]) " +
            "if c == 1 then redis.call('EXPIRE', KEYS[1], ARGV[1]) end " +
            "return c",
            Long.class);

    private static final long WINDOW_SECONDS = 60L;

    private final RedisTemplate<String, String> redisTemplate;

    @Value("${ai.suggestion.rate-limit.per-minute:20}")
    private int requestsPerMinute;

    public void checkAndIncrement(Long tenantId) {
        if (tenantId == null) {
            return;
        }
        String key = "ai:suggest:rl:" + tenantId;
        try {
            Long count = redisTemplate.execute(
                    INCR_WITH_TTL, List.of(key), String.valueOf(WINDOW_SECONDS));
            if (count != null && count > requestsPerMinute) {
                log.warn("⚠️ [AI Suggestion] Rate limit exceeded for tenant {}", tenantId);
                throw new RateLimitExceededException("Too many AI suggestion requests, please slow down");
            }
        } catch (RateLimitExceededException e) {
            throw e;
        } catch (Exception e) {
            log.error("❌ [AI Suggestion] Rate limiter error (fail-close): {}", e.getMessage());
            throw new RateLimitExceededException("AI suggestion rate limiter unavailable");
        }
    }
}
