package com.chatbot.core.tenant.dto;

import lombok.Builder;
import java.time.Instant;

@Builder
public record TenantWebhookDeliveryResponse(
        Long id,
        Long tenantId,
        Long webhookId,
        String eventType,
        Long conversationId,
        String deliveryKey,
        String payload,
        String status,
        Integer attempts,
        Instant nextRetryAt,
        String lastError,
        Instant deliveredAt,
        Instant createdAt,
        Instant updatedAt
) {}
