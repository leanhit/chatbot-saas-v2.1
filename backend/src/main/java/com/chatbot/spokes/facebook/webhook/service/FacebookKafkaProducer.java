package com.chatbot.spokes.facebook.webhook.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import com.chatbot.core.kernel.messaging.KafkaTopics;
import com.fasterxml.jackson.core.JsonProcessingException;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Kafka producer that forwards Facebook webhook payloads to the {@code facebook-events}
 * topic. The payload is serialized as JSON string. This enables asynchronous
 * processing of webhook events by a downstream consumer.
 */
@Service
@Slf4j
public class FacebookKafkaProducer {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Value("${facebook.webhook.kafka.send-timeout-ms:3000}")
    private long sendTimeoutMs;

    public FacebookKafkaProducer(@Autowired(required = false) KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    /**
     * Check if Kafka producer is enabled and configured.
     */
    public boolean isEnabled() {
        return kafkaTemplate != null;
    }

    /**
     * Sends a payload to Kafka with a partition key.
     *
     * @param key     the partition key (e.g. senderId) to guarantee ordering
     * @param payload the object to be sent; it will be converted to a JSON string
     */
    public void send(String key, Object payload) {
        if (kafkaTemplate == null) {
            log.warn("[Kafka] Kafka disabled, cannot send message for key: {}", key);
            throw new IllegalStateException("Kafka producer is disabled (kafkaTemplate is null)");
        }
        String json;
        try {
            json = objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Failed to serialize Facebook Kafka event", e);
        }

        try {
            kafkaTemplate.send(
                    new ProducerRecord<>(KafkaTopics.FACEBOOK_EVENT_TOPIC, key, json))
                    .get(sendTimeoutMs, TimeUnit.MILLISECONDS);
            log.info("[Kafka] Published event to topic {}", KafkaTopics.FACEBOOK_EVENT_TOPIC);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while publishing Facebook Kafka event", e);
        } catch (ExecutionException | TimeoutException e) {
            throw new IllegalStateException("Failed to publish Facebook Kafka event", e);
        }
    }
}

