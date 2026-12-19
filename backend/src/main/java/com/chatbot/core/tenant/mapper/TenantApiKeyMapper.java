package com.chatbot.core.tenant.mapper;

import com.chatbot.core.tenant.dto.TenantApiKeyResponse;
import com.chatbot.core.tenant.model.TenantApiKey;
import com.chatbot.shared.utils.DateUtils;
import org.springframework.stereotype.Component;

/**
 * Mapping TenantApiKey → TenantApiKeyResponse.
 */
@Component
public class TenantApiKeyMapper {

    public TenantApiKeyResponse toResponse(TenantApiKey k) {
        if (k == null) return null;
        return TenantApiKeyResponse.builder()
                .id(k.getId())
                .tenantId(k.getTenantId())
                .name(k.getName())
                .keyPrefix(k.getKeyPrefix())
                .role(k.getRole() != null ? k.getRole().name() : null)
                .isActive(k.getIsActive())
                .lastUsedAt(DateUtils.toInstant(k.getLastUsedAt()))
                .usageCount(k.getUsageCount())
                .expiresAt(DateUtils.toInstant(k.getExpiresAt()))
                .createdBy(k.getCreatedBy())
                .createdAt(DateUtils.toInstant(k.getCreatedAt()))
                .updatedAt(DateUtils.toInstant(k.getUpdatedAt()))
                .build();
    }
}
