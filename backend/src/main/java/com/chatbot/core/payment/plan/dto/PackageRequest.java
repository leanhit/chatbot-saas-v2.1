package com.chatbot.core.payment.plan.dto;

import jakarta.validation.constraints.NotBlank;

import java.math.BigDecimal;

public record PackageRequest(
        @NotBlank(message = "packageId is required")
        String packageId,
        @NotBlank(message = "name is required")
        String name,
        BigDecimal price,
        String currency,
        String duration,
        String description,
        Integer messageLimit,
        Integer chatbotLimit,
        Integer aiTokenLimit,
        Integer channelLimit,
        Boolean hasPrioritySupport,
        Boolean hasAnalytics,
        Boolean hasAdvancedAnalytics,
        Boolean hasCustomIntegrations,
        Boolean hasDedicatedSupport,
        Boolean hasCustomFeatures,
        Boolean hasSlaGuarantee,
        Boolean isActive,
        Integer sortOrder,
        String badge
) {}
