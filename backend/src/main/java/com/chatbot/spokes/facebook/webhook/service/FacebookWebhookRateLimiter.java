package com.chatbot.spokes.facebook.webhook.service;

import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import com.chatbot.spokes.facebook.connection.repository.FacebookConnectionRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
@Slf4j
public class FacebookWebhookRateLimiter {

    private final RedisTemplate<String, String> redisTemplate;
    private final FacebookConnectionRepository connectionRepository;

    @Value("${facebook.webhook.rate-limit.enabled:true}")
    private boolean enabled;

    @Value("${facebook.webhook.rate-limit.requests-per-minute:5000}")
    private int requestsPerMinute;

    public FacebookWebhookRateLimiter(
            RedisTemplate<String, String> redisTemplate,
            FacebookConnectionRepository connectionRepository) {
        this.redisTemplate = redisTemplate;
        this.connectionRepository = connectionRepository;
    }

    public boolean allow(List<String> pageIds) {
        if (!enabled || pageIds == null || pageIds.isEmpty()) {
            return true;
        }

        Set<String> keys = new LinkedHashSet<>();
        for (String rawPageId : pageIds) {
            if (rawPageId == null || rawPageId.isBlank()) continue;
            String pageId = rawPageId.trim();
            Set<Long> tenantIds = new LinkedHashSet<>();
            try {
                for (FacebookConnection connection :
                        connectionRepository.findByPageIdForWebhook(pageId)) {
                    if (connection.getTenantId() != null) {
                        tenantIds.add(connection.getTenantId());
                    }
                }
            } catch (Exception exception) {
                log.warn("Facebook webhook rate-limit connection lookup failed for page {} ({})",
                        pageId, exception.getClass().getSimpleName());
            }

            if (tenantIds.size() == 1) {
                keys.add("ratelimit:facebook:webhook:tenant:"
                        + tenantIds.iterator().next() + ":page:" + pageId);
            } else {
                keys.add("ratelimit:facebook:webhook:unresolved:page:" + pageId);
            }
        }

        for (String key : keys) {
            try {
                Long count = redisTemplate.opsForValue().increment(key);
                if (count != null && count == 1L) {
                    redisTemplate.expire(key, Duration.ofMinutes(1));
                }
                if (count != null && count > requestsPerMinute) {
                    log.warn("Facebook webhook rate limit exceeded: {}", key);
                    return false;
                }
            } catch (Exception exception) {
                log.warn("Facebook webhook rate limit unavailable; failing open ({})",
                        exception.getClass().getSimpleName());
            }
        }
        return true;
    }
}
