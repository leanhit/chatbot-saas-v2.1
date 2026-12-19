package com.chatbot.spokes.facebook.webhook.dto;

import lombok.Builder;

/**
 * DTO for passing Facebook webhook events through Kafka.
 * Partitioned by senderId to guarantee order.
 */
@Builder
public record FacebookKafkaEvent(
        Long tenantId,
        String pageId,
        String senderId,
        WebhookRequest.Messaging messaging
) {}
