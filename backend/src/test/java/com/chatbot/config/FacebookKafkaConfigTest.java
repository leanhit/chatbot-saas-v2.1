package com.chatbot.config;

import com.chatbot.spokes.facebook.metrics.FacebookMetricsService;
import com.chatbot.core.kernel.messaging.KafkaTopics;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.listener.RetryListener;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class FacebookKafkaConfigTest {

    @Test
    void facebookListenerHasDedicatedRetryAndDeadLetterHandler() {
        KafkaConfig config = new KafkaConfig();
        ReflectionTestUtils.setField(config, "bootstrapServers", "localhost:9092");
        FacebookMetricsService metrics =
                new FacebookMetricsService(new SimpleMeterRegistry());
        DefaultErrorHandler errorHandler = config.facebookEventErrorHandler(
                config.facebookDltMetricsRetryListener(metrics));

        ConcurrentKafkaListenerContainerFactory<String, String> factory =
                config.facebookKafkaListenerContainerFactory(errorHandler);

        assertInstanceOf(DefaultErrorHandler.class, errorHandler);
        assertEquals(ContainerProperties.AckMode.RECORD,
                factory.getContainerProperties().getAckMode());
        assertEquals("facebook-events.DLT", config.facebookEventDltTopic().name());
        assertEquals(3, config.facebookEventDltTopic().numPartitions());
    }

    @Test
    void deadLetterMetricIsRecordedOnlyForRecoveredFacebookEvents() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        KafkaConfig config = new KafkaConfig();
        RetryListener listener = config.facebookDltMetricsRetryListener(
                new FacebookMetricsService(registry));

        listener.recovered(new ConsumerRecord<>(
                KafkaTopics.FACEBOOK_EVENT_TOPIC, 0, 0L, "key", "payload"),
                new IllegalStateException("processor failed"));
        listener.recovered(new ConsumerRecord<>(
                KafkaTopics.MINIO_EVENT_TOPIC, 0, 0L, "key", "payload"),
                new IllegalStateException("processor failed"));

        assertEquals(1.0, registry.counter("facebook.webhook.kafka.dlt").count());
    }
}
