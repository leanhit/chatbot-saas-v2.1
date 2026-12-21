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

@Service
public class FacebookOAuthStateService {

    private static final Duration STATE_TTL = Duration.ofMinutes(10);
    private static final String KEY_PREFIX = "facebook:oauth:state:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final SecureRandom secureRandom = new SecureRandom();

    public FacebookOAuthStateService(
            StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    public String issue(Long tenantId, String ownerId, String botId) {
        if (tenantId == null || ownerId == null || ownerId.isBlank()
                || botId == null || botId.isBlank()) {
            throw new IllegalArgumentException("OAuth state requires tenant, owner and bot");
        }

        byte[] nonce = new byte[32];
        secureRandom.nextBytes(nonce);
        String state = Base64.getUrlEncoder().withoutPadding().encodeToString(nonce);
        try {
            String payload = objectMapper.writeValueAsString(
                    new OAuthState(tenantId, ownerId, botId));
            redisTemplate.opsForValue().set(
                    keyFor(state), payload, STATE_TTL);
            return state;
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to persist Facebook OAuth state", e);
        }
    }

    public OAuthState consume(String state) {
        if (state == null || state.isBlank()) {
            throw new IllegalArgumentException("Facebook OAuth state is required");
        }
        String payload = redisTemplate.opsForValue().getAndDelete(keyFor(state));
        if (payload == null) {
            throw new IllegalArgumentException("Facebook OAuth state is invalid, expired or already used");
        }
        try {
            return objectMapper.readValue(payload, OAuthState.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Stored Facebook OAuth state is invalid", e);
        }
    }

    private String keyFor(String state) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(state.getBytes(StandardCharsets.UTF_8));
            return KEY_PREFIX + HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }

    public record OAuthState(Long tenantId, String ownerId, String botId) {}
}
