package com.chatbot.config;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class UnifiedRedisConfigConnectionTest {

    @Test
    void appliesDatabaseCredentialsTlsAndCommandTimeout() {
        UnifiedRedisConfig config = new UnifiedRedisConfig();
        ReflectionTestUtils.setField(config, "redisHost", "redis.example.test");
        ReflectionTestUtils.setField(config, "redisPort", 6380);
        ReflectionTestUtils.setField(config, "redisUsername", "cache-user");
        ReflectionTestUtils.setField(config, "redisPassword", "cache-password");
        ReflectionTestUtils.setField(config, "redisDatabase", 4);
        ReflectionTestUtils.setField(config, "redisSslEnabled", true);
        ReflectionTestUtils.setField(config, "redisTimeout", Duration.ofSeconds(3));

        LettuceConnectionFactory factory = config.redisConnectionFactory();
        try {
            RedisStandaloneConfiguration standalone = factory.getStandaloneConfiguration();
            assertEquals(4, standalone.getDatabase());
            assertEquals("cache-user", standalone.getUsername());
            assertArrayEquals("cache-password".toCharArray(), standalone.getPassword().get());
            assertTrue(factory.getClientConfiguration().isUseSsl());
            assertEquals(Duration.ofSeconds(3), factory.getClientConfiguration().getCommandTimeout());
        } finally {
            factory.destroy();
        }
    }
}
