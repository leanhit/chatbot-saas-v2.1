package com.chatbot.spokes.facebook.autoconnect.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

/**
 * Stores short-lived Facebook OAuth sessions in Redis so the SPA can pick
 * which pages to connect after the OAuth callback redirect. Page access
 * tokens never leave the backend — they live only inside this session.
 */
@Service
public class FacebookOAuthSessionService {

    private static final Duration SESSION_TTL = Duration.ofMinutes(10);
    private static final String KEY_PREFIX = "facebook:oauth:session:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final SecureRandom secureRandom = new SecureRandom();

    public FacebookOAuthSessionService(
            StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    public String issue(Long tenantId, String ownerId, String botId,
                        String fbUserId, List<Map<String, Object>> pages) {
        if (tenantId == null || ownerId == null || ownerId.isBlank()
                || botId == null || botId.isBlank()) {
            throw new IllegalArgumentException("OAuth session requires tenant, owner and bot");
        }

        byte[] nonce = new byte[32];
        secureRandom.nextBytes(nonce);
        String sessionId = Base64.getUrlEncoder().withoutPadding().encodeToString(nonce);
        try {
            String payload = objectMapper.writeValueAsString(
                    new OAuthSession(tenantId, ownerId, botId, fbUserId, pages));
            redisTemplate.opsForValue().set(keyFor(sessionId), payload, SESSION_TTL);
            return sessionId;
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to persist Facebook OAuth session", e);
        }
    }

    public OAuthSession get(String sessionId) {
        String payload = redisTemplate.opsForValue().get(keyFor(sessionId));
        if (payload == null) {
            throw new IllegalArgumentException("Facebook OAuth session is invalid or expired");
        }
        return deserialize(payload);
    }

    public OAuthSession consume(String sessionId) {
        String payload = redisTemplate.opsForValue().getAndDelete(keyFor(sessionId));
        if (payload == null) {
            throw new IllegalArgumentException("Facebook OAuth session is invalid, expired or already used");
        }
        return deserialize(payload);
    }

    private OAuthSession deserialize(String payload) {
        try {
            return objectMapper.readValue(payload, OAuthSession.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Stored Facebook OAuth session is invalid", e);
        }
    }

    private String keyFor(String sessionId) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(sessionId.getBytes(StandardCharsets.UTF_8));
            return KEY_PREFIX + HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }

    public record OAuthSession(Long tenantId, String ownerId, String botId,
                               String fbUserId, List<Map<String, Object>> pages) {}
}
