package com.chatbot.core.tenant.mapper;

import com.chatbot.core.tenant.dto.TenantWebhookDeliveryResponse;
import com.chatbot.core.tenant.dto.TenantWebhookResponse;
import com.chatbot.core.tenant.model.TenantWebhook;
import com.chatbot.core.tenant.model.TenantWebhookDelivery;
import com.chatbot.shared.utils.DateUtils;
import org.springframework.stereotype.Component;

/**
 * Mapping TenantWebhook/TenantWebhookDelivery → response DTOs.
 */
@Component
public class TenantWebhookMapper {

    public TenantWebhookResponse toResponse(TenantWebhook w) {
        if (w == null) return null;
        return TenantWebhookResponse.builder()
                .id(w.getId())
                .tenantId(w.getTenantId())
                .url(w.getUrl())
                .events(w.getEvents())
                .isActive(w.getIsActive())
                .createdBy(w.getCreatedBy())
                .updatedBy(w.getUpdatedBy())
                .createdAt(DateUtils.toInstant(w.getCreatedAt()))
                .updatedAt(DateUtils.toInstant(w.getUpdatedAt()))
                .build();
    }

    public TenantWebhookDeliveryResponse toResponse(TenantWebhookDelivery d) {
        if (d == null) return null;
        return TenantWebhookDeliveryResponse.builder()
                .id(d.getId()).tenantId(d.getTenantId()).webhookId(d.getWebhookId())
                .eventType(d.getEventType()).conversationId(d.getConversationId())
                .deliveryKey(d.getDeliveryKey()).payload(d.getPayload())
                .status(d.getStatus() != null ? d.getStatus().name() : null)
                .attempts(d.getAttempts()).nextRetryAt(DateUtils.toInstant(d.getNextRetryAt()))
                .lastError(d.getLastError()).deliveredAt(DateUtils.toInstant(d.getDeliveredAt()))
                .createdAt(DateUtils.toInstant(d.getCreatedAt())).updatedAt(DateUtils.toInstant(d.getUpdatedAt()))
                .build();
    }
}
