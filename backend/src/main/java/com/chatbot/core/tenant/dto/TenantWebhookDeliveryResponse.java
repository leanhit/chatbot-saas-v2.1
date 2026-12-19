package com.chatbot.core.tenant.dto;

import lombok.Builder;
import com.chatbot.core.tenant.model.TenantWebhookDelivery;
import com.chatbot.shared.utils.DateUtils;
import com.fasterxml.jackson.annotation.JsonFormat;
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
