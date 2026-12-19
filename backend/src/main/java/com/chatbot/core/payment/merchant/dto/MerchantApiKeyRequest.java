package com.chatbot.core.payment.merchant.dto;

import jakarta.validation.constraints.NotBlank;

import java.time.LocalDateTime;

public record MerchantApiKeyRequest(
        Long tenantId,
        @NotBlank(message = "name is required")
        String name,
        String description,
        String webhookUrl,
        Boolean isActive,
        Integer rateLimitPerMinute,
        LocalDateTime expiresAt
) {}
