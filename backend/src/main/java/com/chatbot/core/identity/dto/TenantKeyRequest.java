package com.chatbot.core.identity.dto;

import jakarta.validation.constraints.NotBlank;

public record TenantKeyRequest(
        @NotBlank
        String tenantKey
) {}
