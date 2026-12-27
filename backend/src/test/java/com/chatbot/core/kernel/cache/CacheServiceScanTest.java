package com.chatbot.core.kernel.cache;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ScanOptions;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class CacheServiceScanTest {

    @SuppressWarnings("unchecked")
    @Test
    void invalidateTenantCacheUsesScanAndClosesCursorAndConnection() {
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        RedisConnectionFactory connectionFactory = mock(RedisConnectionFactory.class);
        RedisConnection connection = mock(RedisConnection.class);
        Cursor<byte[]> cursor = mock(Cursor.class);

        when(redisTemplate.getConnectionFactory()).thenReturn(connectionFactory);
        when(connectionFactory.getConnection()).thenReturn(connection);
        when(connection.scan(any(ScanOptions.class))).thenReturn(cursor);
        when(cursor.hasNext()).thenReturn(true, true, false);
        when(cursor.next()).thenReturn(
                "tenant:42:a".getBytes(StandardCharsets.UTF_8),
                "tenant:42:b".getBytes(StandardCharsets.UTF_8));

        CacheService cacheService = new CacheService(redisTemplate);
        cacheService.invalidateTenantCache("42");

        ArgumentCaptor<ScanOptions> optionsCaptor = ArgumentCaptor.forClass(ScanOptions.class);
        verify(connection).scan(optionsCaptor.capture());
        assertEquals("tenant:42:*", optionsCaptor.getValue().getPattern());
        assertEquals(200L, optionsCaptor.getValue().getCount());
        verify(connection, never()).keys(any());
        verify(redisTemplate, never()).keys(anyString());
        verify(redisTemplate).delete(List.of("tenant:42:a", "tenant:42:b"));
        verify(cursor).close();
        verify(connection).close();
    }

    @SuppressWarnings("unchecked")
    @Test
    void invalidateUserCacheSkipsDeleteWhenScanReturnsNoKeys() {
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        RedisConnectionFactory connectionFactory = mock(RedisConnectionFactory.class);
        RedisConnection connection = mock(RedisConnection.class);
        Cursor<byte[]> cursor = mock(Cursor.class);

        when(redisTemplate.getConnectionFactory()).thenReturn(connectionFactory);
        when(connectionFactory.getConnection()).thenReturn(connection);
        when(connection.scan(any(ScanOptions.class))).thenReturn(cursor);
        when(cursor.hasNext()).thenReturn(false);

        CacheService cacheService = new CacheService(redisTemplate);
        cacheService.invalidateUserCache("99");

        ArgumentCaptor<ScanOptions> optionsCaptor = ArgumentCaptor.forClass(ScanOptions.class);
        verify(connection).scan(optionsCaptor.capture());
        assertEquals("user:99:*", optionsCaptor.getValue().getPattern());
        verify(redisTemplate, never()).delete(anyCollection());
        verify(cursor).close();
        verify(connection).close();
    }

    @SuppressWarnings("unchecked")
    @Test
    void getStatisticsReturnsZeroHitRateWhenStatsUnavailable() {
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        RedisConnectionFactory connectionFactory = mock(RedisConnectionFactory.class);
        RedisConnection connection = mock(RedisConnection.class);

        Properties mem = new Properties();
        mem.setProperty("used_memory", "1024");
        mem.setProperty("maxmemory", "4096");
        when(redisTemplate.getConnectionFactory()).thenReturn(connectionFactory);
        when(connectionFactory.getConnection()).thenReturn(connection);
        when(connection.info("memory")).thenReturn(mem);
        when(connection.info("stats")).thenReturn(new Properties());
        when(connection.dbSize()).thenReturn(12L);

        CacheService cacheService = new CacheService(redisTemplate);
        CacheStatistics stats = cacheService.getStatistics();

        assertEquals(12, stats.getKeyCount());
        assertEquals(1024L, stats.getUsedMemory());
        assertEquals(4096L, stats.getMaxMemory());
        assertEquals(0.0, stats.getHitRate());
        verify(connection).close();
    }
}
