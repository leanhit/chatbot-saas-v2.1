package com.chatbot.spokes.facebook.autoconnect.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class FacebookOAuthStateServiceTest {

    @SuppressWarnings("unchecked")
    @Test
    void storesOnlyHashedStateKeyWithShortTtl() {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        FacebookOAuthStateService service =
                new FacebookOAuthStateService(redisTemplate, new ObjectMapper());

        String state = service.issue(7L, "owner@example.com", "bot-1");

        verify(valueOperations).set(
                argThat(key -> key.startsWith("facebook:oauth:state:")
                        && !key.contains(state)),
                anyString(),
                eq(Duration.ofMinutes(10)));
    }

    @SuppressWarnings("unchecked")
    @Test
    void consumesStateAtomicallyAndRejectsReplay() {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.getAndDelete(anyString()))
                .thenReturn("{\"tenantId\":7,\"ownerId\":\"owner@example.com\",\"botId\":\"bot-1\"}")
                .thenReturn(null);
        FacebookOAuthStateService service =
                new FacebookOAuthStateService(redisTemplate, new ObjectMapper());

        FacebookOAuthStateService.OAuthState first = service.consume("opaque-state");

        assertEquals(7L, first.tenantId());
        assertEquals("owner@example.com", first.ownerId());
        assertEquals("bot-1", first.botId());
        assertThrows(IllegalArgumentException.class,
                () -> service.consume("opaque-state"));
        verify(valueOperations, times(2)).getAndDelete(anyString());
    }
}
