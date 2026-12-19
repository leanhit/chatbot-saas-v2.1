package com.chatbot.core.membership.dto;

import lombok.Builder;
import com.chatbot.core.tenant.model.TenantStatus;
import com.chatbot.core.tenant.model.TenantVisibility;
import java.time.LocalDateTime;

@Builder
public record TenantPendingResponse(
        Long id,
        String tenantKey,
        String name,
        TenantStatus status,
        TenantVisibility visibility,
        LocalDateTime requestedAt,
        String logoUrl
) {}
