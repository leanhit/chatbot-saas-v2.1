package com.chatbot.core.payment.merchant.dto;

import lombok.Builder;

import java.time.LocalDateTime;

/**
 * API response for merchant API keys. Secrets are NEVER included by default;
 * they are only populated on create/regenerate responses (show-once contract).
 */
@Builder
public record MerchantApiKeyResponse(
        Long id,
        Long tenantId,
        String apiKey,
        String name,
        String description,
        String webhookUrl,
        Boolean isActive,
        Integer rateLimitPerMinute,
        LocalDateTime lastUsedAt,
        Long usageCount,
        LocalDateTime expiresAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        String apiSecret,
        String webhookSecret
) {}
