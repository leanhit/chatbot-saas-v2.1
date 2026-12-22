package com.chatbot.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.PatternTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.data.redis.listener.adapter.MessageListenerAdapter;

/**
 * Redis Pub/Sub configuration for WebSocket cluster-mode broadcasting.
 * Enables WebSocket events to be broadcast across multiple backend instances.
 */
@Configuration
@RequiredArgsConstructor
@Slf4j
public class RedisPubSubConfig {

    public static final String WEBSOCKET_TAKEOVER_TOPIC = "websocket:takeover";
    public static final String WEBSOCKET_NOTIFICATION_TOPIC = "websocket:notification";
    public static final String WEBSOCKET_PRESENCE_TOPIC = "websocket:presence";

    @Bean
    RedisMessageListenerContainer redisMessageListenerContainer(RedisConnectionFactory connectionFactory,
                                                                MessageListenerAdapter takeoverListener,
                                                                MessageListenerAdapter notificationListener,
                                                                MessageListenerAdapter presenceListener) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);

        // Subscribe to takeover events
        container.addMessageListener(takeoverListener, new PatternTopic(WEBSOCKET_TAKEOVER_TOPIC));

        // Subscribe to notification events
        container.addMessageListener(notificationListener, new PatternTopic(WEBSOCKET_NOTIFICATION_TOPIC));

        // Subscribe to presence events
        container.addMessageListener(presenceListener, new PatternTopic(WEBSOCKET_PRESENCE_TOPIC));

        log.info("✅ Redis Pub/Sub container configured for topics: {}, {}, {}",
                 WEBSOCKET_TAKEOVER_TOPIC, WEBSOCKET_NOTIFICATION_TOPIC, WEBSOCKET_PRESENCE_TOPIC);

        return container;
    }

    @Bean
    MessageListenerAdapter takeoverListener(RedisTakeoverMessageListener listener) {
        return new MessageListenerAdapter(listener, "handleMessage");
    }

    @Bean
    MessageListenerAdapter notificationListener(RedisNotificationMessageListener listener) {
        return new MessageListenerAdapter(listener, "handleMessage");
    }

    @Bean
    MessageListenerAdapter presenceListener(RedisPresenceMessageListener listener) {
        return new MessageListenerAdapter(listener, "handleMessage");
    }
}
