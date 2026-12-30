package com.chatbot.core.identity.service;

import com.chatbot.core.identity.constants.IdentityConstants;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
public class TokenBlacklistService {
    
    private final RedisTemplate<String, String> redisTemplate;
    
    public TokenBlacklistService(RedisTemplate<String, String> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }
    
    /**
     * Add token to blacklist
     */
    public void blacklistToken(String token) {
        String key = IdentityConstants.BLACKLIST_PREFIX + token;
        redisTemplate.opsForValue().set(key, "true", Duration.ofHours(24));
    }
    
    /**
     * Check if token is blacklisted
     */
    public boolean isTokenBlacklisted(String token) {
        String key = IdentityConstants.BLACKLIST_PREFIX + token;
        return Boolean.TRUE.equals(redisTemplate.hasKey(key));
    }
    
    /**
     * Remove token from blacklist
     */
    public void removeFromBlacklist(String token) {
        String key = IdentityConstants.BLACKLIST_PREFIX + token;
        redisTemplate.delete(key);
    }
    
    /**
     * Blacklist all tokens for a user issued BEFORE now (used on password change / logout).
     * Stores blacklist timestamp (epoch millis) so tokens issued AFTER this moment remain valid.
     */
    public void blacklistAllUserTokens(String userEmail) {
        String key = IdentityConstants.BLACKLIST_PREFIX + "user:" + userEmail;
        redisTemplate.opsForValue().set(key, String.valueOf(System.currentTimeMillis()), Duration.ofHours(24));
    }

    /**
     * Check if a token issued at {@code tokenIssuedAtMillis} is covered by the user blacklist.
     * Only tokens issued at or before the blacklist timestamp are rejected.
     */
    public boolean areUserTokensBlacklisted(String userEmail, long tokenIssuedAtMillis) {
        String key = IdentityConstants.BLACKLIST_PREFIX + "user:" + userEmail;
        String value = redisTemplate.opsForValue().get(key);
        if (value == null) {
            return false;
        }
        try {
            long blacklistAt = Long.parseLong(value);
            return tokenIssuedAtMillis <= blacklistAt;
        } catch (NumberFormatException e) {
            // Legacy "true" value — treat as blacklist everything
            return true;
        }
    }
}
