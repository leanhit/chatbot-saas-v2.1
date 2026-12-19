package com.chatbot.core.payment.gateway.dto;

import lombok.Builder;

import java.time.LocalDateTime;
import java.util.Set;

/**
 * Webhook API response. The signing secret is NEVER exposed.
 */
@Builder
public record WebhookResponse(
        Long id,
        String name,
        String url,
        Boolean isActive,
        Set<String> eventTypes,
        Integer retryCount,
        Integer currentRetryAttempt,
        Integer timeoutSeconds,
        LocalDateTime nextRetryAt,
        String lastError,
        String status,
        LocalDateTime lastTriggeredAt,
        Integer successCount,
        Integer failureCount,
        String description,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
