package com.chatbot.core.identity.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Builder;

@Builder
public record CreateTenantInterHubRequest(
        @NotBlank
        String name,
        String description,
        String tenantKey,
        String visibility,
        String ownerEmail
) {}
