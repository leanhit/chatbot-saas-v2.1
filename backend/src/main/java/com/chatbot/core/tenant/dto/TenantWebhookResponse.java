package com.chatbot.core.tenant.dto;

import lombok.Builder;
import java.time.Instant;

@Builder
public record TenantWebhookResponse(
        Long id,
        Long tenantId,
        String url,
        String events,
        Boolean isActive,
        String createdBy,
        String updatedBy,
        Instant createdAt,
        Instant updatedAt
) {}
