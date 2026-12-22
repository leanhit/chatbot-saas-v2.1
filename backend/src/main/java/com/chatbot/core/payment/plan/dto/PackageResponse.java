package com.chatbot.core.payment.plan.dto;

import lombok.Builder;

import java.math.BigDecimal;

@Builder
public record PackageResponse(
        Long id,
        String packageId,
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
        String badge,
        String formattedPrice
) {}
