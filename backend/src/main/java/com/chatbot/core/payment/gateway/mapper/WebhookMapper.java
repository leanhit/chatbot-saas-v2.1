package com.chatbot.core.payment.gateway.mapper;

import com.chatbot.core.payment.gateway.dto.WebhookResponse;
import com.chatbot.core.payment.gateway.model.Webhook;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * Mapping Webhook → WebhookResponse.
 */
@Component
public class WebhookMapper {

    public WebhookResponse toResponse(Webhook w) {
        if (w == null) return null;
        Set<String> events = w.getEventTypes() == null ? null
                : w.getEventTypes().stream().map(Enum::name).collect(Collectors.toSet());
        return WebhookResponse.builder()
                .id(w.getId())
                .name(w.getName())
                .url(w.getUrl())
                .isActive(w.getIsActive())
                .eventTypes(events)
                .retryCount(w.getRetryCount())
                .currentRetryAttempt(w.getCurrentRetryAttempt())
                .timeoutSeconds(w.getTimeoutSeconds())
                .nextRetryAt(w.getNextRetryAt())
                .lastError(w.getLastError())
                .status(w.getStatus())
                .lastTriggeredAt(w.getLastTriggeredAt())
                .successCount(w.getSuccessCount())
                .failureCount(w.getFailureCount())
                .description(w.getDescription())
                .createdAt(w.getCreatedAt())
                .updatedAt(w.getUpdatedAt())
                .build();
    }
}
