package com.chatbot.config;

import com.chatbot.core.kernel.messaging.RedisPubSubTopics;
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

    @Bean
    RedisMessageListenerContainer redisMessageListenerContainer(RedisConnectionFactory connectionFactory,
                                                                MessageListenerAdapter takeoverListener,
                                                                MessageListenerAdapter notificationListener,
                                                                MessageListenerAdapter presenceListener) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);

        // Subscribe to takeover events
        container.addMessageListener(takeoverListener,
                new PatternTopic(RedisPubSubTopics.WEBSOCKET_TAKEOVER_TOPIC));

        // Subscribe to notification events
        container.addMessageListener(notificationListener,
                new PatternTopic(RedisPubSubTopics.WEBSOCKET_NOTIFICATION_TOPIC));

        // Subscribe to presence events
        container.addMessageListener(presenceListener,
                new PatternTopic(RedisPubSubTopics.WEBSOCKET_PRESENCE_TOPIC));

        log.info("✅ Redis Pub/Sub container configured for topics: {}, {}, {}",
                 RedisPubSubTopics.WEBSOCKET_TAKEOVER_TOPIC,
                 RedisPubSubTopics.WEBSOCKET_NOTIFICATION_TOPIC,
                 RedisPubSubTopics.WEBSOCKET_PRESENCE_TOPIC);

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
