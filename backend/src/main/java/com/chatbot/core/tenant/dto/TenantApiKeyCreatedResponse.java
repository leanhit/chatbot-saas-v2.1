package com.chatbot.core.tenant.dto;

public record TenantApiKeyCreatedResponse(
        TenantApiKeyResponse apiKey,
        String rawKey,
        String warning
) {}
