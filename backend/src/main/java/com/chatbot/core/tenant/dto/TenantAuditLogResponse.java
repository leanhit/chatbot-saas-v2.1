package com.chatbot.core.tenant.dto;

import lombok.Builder;
import java.time.Instant;

@Builder
public record TenantAuditLogResponse(
        Long id,
        Long tenantId,
        String userEmail,
        String action,
        String details,
        Instant createdAt
) {}
