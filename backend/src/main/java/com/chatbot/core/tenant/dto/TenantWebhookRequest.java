package com.chatbot.core.tenant.dto;

import lombok.Builder;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Builder
public record TenantWebhookRequest(
        @NotBlank
        @Size(max = 2048)
        String url,
        @Size(max = 255)
        String secret,
        String events,
        Boolean isActive
) {}
