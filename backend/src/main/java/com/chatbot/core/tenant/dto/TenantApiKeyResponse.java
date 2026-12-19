package com.chatbot.core.tenant.dto;

import lombok.Builder;
import com.chatbot.core.tenant.model.TenantApiKey;
import com.chatbot.shared.utils.DateUtils;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.Instant;

@Builder
public record TenantApiKeyResponse(
        Long id,
        Long tenantId,
        String name,
        String keyPrefix,
        String role,
        Boolean isActive,
        Instant lastUsedAt,
        Long usageCount,
        Instant expiresAt,
        String createdBy,
        Instant createdAt,
        Instant updatedAt
) {}
