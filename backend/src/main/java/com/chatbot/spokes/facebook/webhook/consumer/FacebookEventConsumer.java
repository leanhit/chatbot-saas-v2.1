package com.chatbot.spokes.facebook.webhook.consumer;

import com.chatbot.core.kernel.messaging.KafkaTopics;
import com.chatbot.spokes.facebook.webhook.dto.FacebookKafkaEvent;
import com.chatbot.spokes.facebook.webhook.processor.FacebookEventProcessor;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import java.io.IOException;

/**
 * Kafka consumer that processes Facebook webhook events asynchronously by delegating to FacebookEventProcessor.
 */
@Service("facebookWebhookEventConsumer")
@ConditionalOnProperty(name = "kafka.enabled", havingValue = "true", matchIfMissing = false)
@RequiredArgsConstructor
public class FacebookEventConsumer {

    private final FacebookEventProcessor eventProcessor;
    private final ObjectMapper objectMapper;

    @KafkaListener(topics = KafkaTopics.FACEBOOK_EVENT_TOPIC, groupId = "facebook-consumer-group", containerFactory = "facebookKafkaListenerContainerFactory")
    public void consume(String messageJson) {
        FacebookKafkaEvent event;
        try {
            event = objectMapper.readValue(messageJson, FacebookKafkaEvent.class);
        } catch (IOException e) {
            throw new IllegalArgumentException("Invalid Facebook Kafka event JSON", e);
        }

        if (event == null || event.tenantId() == null
                || event.pageId() == null || event.pageId().isBlank()
                || event.senderId() == null || event.senderId().isBlank()
                || event.messaging() == null) {
            throw new IllegalArgumentException("Facebook Kafka event is missing required fields");
        }
        eventProcessor.processEvent(event);
    }

    /**
     * Legacy method delegate for compatibility
     */
    public void processEvent(FacebookKafkaEvent event) {
        eventProcessor.processEvent(event);
    }
}

