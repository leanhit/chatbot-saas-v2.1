package com.chatbot.core.tenant.dto;

import com.chatbot.core.tenant.model.TenantApiKey;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record CreateTenantApiKeyRequest(
        @NotBlank
        @Size(max = 255)
        String name,
        TenantApiKey.KeyRole role,
        LocalDateTime expiresAt
) {}
