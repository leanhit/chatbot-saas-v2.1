package com.chatbot.core.message.store.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record EscalationTierRequest(
        @NotNull(message = "level is required")
        Integer level,
        @NotBlank(message = "name is required")
        String name,
        Long timeoutSeconds,
        Boolean active,
        String description,
        String requiredRole
) {}
