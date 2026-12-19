package com.chatbot.core.message.store.dto;

import lombok.Builder;

@Builder
public record SLAConfigurationResponse(
        Long id,
        String customerTier,
        Long expectedResponseTime,
        Integer maxBreachCount,
        Boolean active,
        String description,
        Long tenantId
) {}
