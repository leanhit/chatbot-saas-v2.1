package com.chatbot.core.payment.merchant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public record MerchantApiKeyRequest(
        @NotNull(message = "tenantId is required")
        Long tenantId,
        @NotBlank(message = "name is required")
        String name,
        String description,
        String webhookUrl,
        Boolean isActive,
        Integer rateLimitPerMinute,
        LocalDateTime expiresAt
) {}
