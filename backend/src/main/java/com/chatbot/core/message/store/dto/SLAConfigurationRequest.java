package com.chatbot.core.message.store.dto;

import jakarta.validation.constraints.NotBlank;

public record SLAConfigurationRequest(
        @NotBlank(message = "customerTier is required")
        String customerTier,
        Long expectedResponseTime,
        Integer maxBreachCount,
        Boolean active,
        String description
) {}
